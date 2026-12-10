package com.example.noir.core.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.abs

data class PhotoOnDeviceAnalysis(
    val labels: List<String>,
    val ocrText: String,
    val faceCount: Int,
    val qualityScore: Int,
    val qualityNotes: String,
    val averageHash: Long
)

class OnDeviceVisionEngine(private val context: Context) {

    private val faceDetector by lazy {
        val opts = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .build()
        FaceDetection.getClient(opts)
    }

    private val imageLabeler by lazy {
        val opts = ImageLabelerOptions.Builder()
            .setConfidenceThreshold(0.55f)
            .build()
        ImageLabeling.getClient(opts)
    }

    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val barcodeScanner by lazy {
        BarcodeScanning.getClient()
    }

    suspend fun analyzePhotoUri(uri: Uri, enableFaces: Boolean): Result<PhotoOnDeviceAnalysis> =
        withContext(Dispatchers.Default) {
            try {
                val bitmap = decodeSampledBitmap(uri, 512)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to decode image"))
                val inputImage = InputImage.fromBitmap(bitmap, 0)

                val labels = detectLabels(inputImage)
                val ocr = recognizeText(inputImage)
                val faces = if (enableFaces) detectFacesCount(inputImage) else 0
                val (qualityScore, notes) = inspectBitmapQuality(bitmap)
                val aHash = computeAverageHash(bitmap)

                Result.success(
                    PhotoOnDeviceAnalysis(
                        labels = labels,
                        ocrText = ocr,
                        faceCount = faces,
                        qualityScore = qualityScore,
                        qualityNotes = notes,
                        averageHash = aHash
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun scanQrFromUri(uri: Uri): Result<String> = withContext(Dispatchers.Default) {
        try {
            val bitmap = decodeSampledBitmap(uri, 1024)
                ?: return@withContext Result.failure(IllegalStateException("Could not decode QR image"))
            val input = InputImage.fromBitmap(bitmap, 0)
            val codes = suspendCancellableCoroutine<List<String>> { cont ->
                barcodeScanner.process(input)
                    .addOnSuccessListener { list ->
                        cont.resume(list.mapNotNull { it.rawValue })
                    }
                    .addOnFailureListener {
                        cont.resume(emptyList())
                    }
            }
            val value = codes.firstOrNull()
            if (value != null) Result.success(value)
            else Result.failure(NoSuchElementException("No QR code detected in image"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeSampledBitmap(uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (maxSide / sampleSize > maxDim * 2) sampleSize *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun detectLabels(image: InputImage): List<String> =
        suspendCancellableCoroutine { cont ->
            imageLabeler.process(image)
                .addOnSuccessListener { labels ->
                    cont.resume(labels.map { it.text }.take(8))
                }
                .addOnFailureListener { cont.resume(emptyList()) }
        }

    private suspend fun recognizeText(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            textRecognizer.process(image)
                .addOnSuccessListener { text -> cont.resume(text.text.take(400)) }
                .addOnFailureListener { cont.resume("") }
        }

    private suspend fun detectFacesCount(image: InputImage): Int =
        suspendCancellableCoroutine { cont ->
            faceDetector.process(image)
                .addOnSuccessListener { faces -> cont.resume(faces.size) }
                .addOnFailureListener { cont.resume(0) }
        }

    /**
     * Local image quality inspector: measures luminance exposure balance + Laplacian edge sharpness.
     */
    fun inspectBitmapQuality(bitmap: Bitmap): Pair<Int, String> {
        val w = bitmap.width.coerceAtMost(128)
        val h = bitmap.height.coerceAtMost(128)
        val scaled = if (bitmap.width > 128 || bitmap.height > 128) {
            Bitmap.createScaledBitmap(bitmap, w, h, true)
        } else bitmap

        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)

        var lumSum = 0.0
        var edgeSum = 0.0
        val lumGrid = DoubleArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = 0.299 * r + 0.587 * g + 0.114 * b
            lumGrid[i] = lum
            lumSum += lum
        }

        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val idx = y * w + x
                val lap = abs(
                    lumGrid[idx - 1] + lumGrid[idx + 1] + lumGrid[idx - w] + lumGrid[idx + w] - 4.0 * lumGrid[idx]
                )
                edgeSum += lap
            }
        }

        val avgLum = lumSum / pixels.size.coerceAtLeast(1)
        val avgEdge = edgeSum / ((w - 2) * (h - 2)).coerceAtLeast(1)

        var score = 85
        val notes = mutableListOf<String>()
        if (avgEdge < 8.0) {
            score -= 28
            notes += "Soft focus / potential blur"
        } else if (avgEdge > 22.0) {
            score += 8
            notes += "Crisp edge sharpness"
        }
        if (avgLum < 45.0) {
            score -= 18
            notes += "Underexposed / low light"
        } else if (avgLum > 215.0) {
            score -= 18
            notes += "Overexposed highlights"
        } else {
            notes += "Balanced exposure"
        }
        return score.coerceIn(10, 100) to notes.joinToString(" • ")
    }

    /**
     * 64-bit perceptual average hash (aHash) for near-duplicate photo grouping.
     */
    fun computeAverageHash(bitmap: Bitmap): Long {
        val small = Bitmap.createScaledBitmap(bitmap, 8, 8, true)
        val pixels = IntArray(64)
        small.getPixels(pixels, 0, 8, 0, 0, 8, 8)
        val lums = pixels.map { c ->
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            (0.299 * r + 0.587 * g + 0.114 * b)
        }
        val avg = lums.average()
        var hash = 0L
        lums.forEachIndexed { idx, l ->
            if (l >= avg) hash = hash or (1L shl idx)
        }
        return hash
    }

    fun hammingDistance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)
}
