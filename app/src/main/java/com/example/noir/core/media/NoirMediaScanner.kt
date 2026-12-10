package com.example.noir.core.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.example.noir.core.model.AudioTrack
import com.example.noir.core.model.PhotoItem
import com.example.noir.core.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class NoirMediaScanner(private val context: Context) {

    suspend fun scanAudioTracks(excludedFolders: Set<String> = emptySet()): List<AudioTrack> =
        withContext(Dispatchers.IO) {
            val result = mutableListOf<AudioTrack>()
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.TRACK
            )

            try {
                context.contentResolver.query(
                    collection,
                    projection,
                    "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} > 5000",
                    null,
                    "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                    val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                    val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                    val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val path = cursor.getString(dataCol).orEmpty()
                        val parentFolder = File(path).parent ?: "Unknown"
                        if (excludedFolders.any { parentFolder.contains(it, ignoreCase = true) }) continue

                        val albumId = cursor.getLong(albumIdCol)
                        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                        val artUri = ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId
                        )
                        val duration = cursor.getLong(durCol).coerceAtLeast(0L)
                        val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                        val bitrate = if (duration > 0) ((size * 8L) / duration).toInt() else 0

                        result += AudioTrack(
                            id = id,
                            uri = uri.toString(),
                            title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: File(path).nameWithoutExtension,
                            artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist",
                            album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() } ?: "Single",
                            genre = inferGenreFromPath(path),
                            folderName = File(parentFolder).name.ifBlank { "Music" },
                            filePath = path,
                            durationMs = duration,
                            sizeBytes = size,
                            dateAddedSec = cursor.getLong(dateCol),
                            bitrateKbps = bitrate,
                            year = if (yearCol >= 0) cursor.getInt(yearCol) else 0,
                            trackNumber = if (trackCol >= 0) cursor.getInt(trackCol) else 0,
                            albumArtUri = artUri.toString(),
                            isDownloaded = path.contains("Download", ignoreCase = true)
                        )
                    }
                }
            } catch (_: SecurityException) {
                // Handled gracefully when media permission is not granted
            } catch (_: Exception) {
            }
            result
        }

    suspend fun scanPhotos(excludedFolders: Set<String> = emptySet()): List<PhotoItem> =
        withContext(Dispatchers.IO) {
            val result = mutableListOf<PhotoItem>()
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Images.Media.DATA,
                MediaStore.Images.Media.MIME_TYPE,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT,
                MediaStore.Images.Media.DATE_TAKEN,
                MediaStore.Images.Media.DATE_MODIFIED
            )

            try {
                context.contentResolver.query(
                    collection,
                    projection,
                    null,
                    null,
                    "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                    val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                    val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                    val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                    val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                    val takenCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                    val modCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val path = cursor.getString(dataCol).orEmpty()
                        val parent = File(path).parent ?: ""
                        if (excludedFolders.any { parent.contains(it, ignoreCase = true) }) continue

                        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                        val title = cursor.getString(nameCol) ?: "Photo_$id"
                        val bucket = cursor.getString(bucketCol) ?: "Gallery"
                        val modifiedMs = cursor.getLong(modCol) * 1000L
                        val takenMs = cursor.getLong(takenCol).takeIf { it > 0L } ?: modifiedMs

                        var lat: Double? = null
                        var lon: Double? = null
                        var isMotion = false
                        var motionOffset = -1L

                        if (result.size < 250) {
                            try {
                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                    val exif = ExifInterface(stream)
                                    val latLong = exif.latLong
                                    if (latLong != null) {
                                        lat = latLong[0]
                                        lon = latLong[1]
                                    }
                                    val xmp = exif.getAttribute(ExifInterface.TAG_XMP)
                                    if (!xmp.isNullOrEmpty() && (xmp.contains("MotionPhoto") || xmp.contains("MicroVideo"))) {
                                        isMotion = true
                                        motionOffset = parseMotionOffset(xmp)
                                    }
                                }
                            } catch (_: Exception) {
                            }
                        }

                        if (!isMotion && (title.contains("MVIMG", ignoreCase = true) || title.contains("MP_", ignoreCase = true))) {
                            isMotion = true
                        }

                        result += PhotoItem(
                            id = id,
                            uri = uri.toString(),
                            title = title,
                            albumName = bucket,
                            folderPath = parent,
                            mimeType = cursor.getString(mimeCol) ?: "image/jpeg",
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            width = cursor.getInt(widthCol),
                            height = cursor.getInt(heightCol),
                            dateTakenMs = takenMs,
                            dateModifiedMs = modifiedMs,
                            latitude = lat,
                            longitude = lon,
                            locationLabel = if (lat != null && lon != null) String.format("%.3f, %.3f", lat, lon) else null,
                            isMotionPhoto = isMotion,
                            motionVideoOffsetBytes = motionOffset,
                            isScreenshot = bucket.contains("Screenshot", true) || path.contains("Screenshot", true),
                            isCamera = bucket.contains("Camera", true) || path.contains("DCIM/Camera", true),
                            isDownload = bucket.contains("Download", true) || path.contains("Download", true)
                        )
                    }
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
            result
        }

    suspend fun scanVideos(excludedFolders: Set<String> = emptySet()): List<VideoItem> =
        withContext(Dispatchers.IO) {
            val result = mutableListOf<VideoItem>()
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Video.Media.DATA,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.DATE_ADDED
            )

            try {
                context.contentResolver.query(
                    collection,
                    projection,
                    null,
                    null,
                    "${MediaStore.Video.Media.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                    val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                    val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                    val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                    val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val path = cursor.getString(dataCol).orEmpty()
                        val parent = File(path).parent ?: ""
                        if (excludedFolders.any { parent.contains(it, ignoreCase = true) }) continue

                        val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                        val title = cursor.getString(nameCol) ?: "Video_$id"
                        val bucket = cursor.getString(bucketCol) ?: "Videos"
                        val dur = cursor.getLong(durCol).coerceAtLeast(0L)
                        val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                        val bitrate = if (dur > 0) (size * 8000L) / dur else 0L

                        result += VideoItem(
                            id = id,
                            uri = uri.toString(),
                            title = title,
                            folderName = bucket,
                            filePath = path,
                            mimeType = cursor.getString(mimeCol) ?: "video/mp4",
                            durationMs = dur,
                            sizeBytes = size,
                            width = cursor.getInt(widthCol),
                            height = cursor.getInt(heightCol),
                            bitrateBps = bitrate,
                            dateAddedSec = cursor.getLong(dateCol),
                            isScreenRecording = bucket.contains("Screen", true) || title.contains("screen", true),
                            isDownloaded = path.contains("Download", true)
                        )
                    }
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
            result
        }

    private fun parseMotionOffset(xmp: String): Long {
        val regex = Regex("""(?:MicroVideoOffset|Item:Length)="(\d+)"""")
        return regex.find(xmp)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: -1L
    }

    private fun inferGenreFromPath(path: String): String {
        val lower = path.lowercase()
        return when {
            lower.contains("lofi") -> "Lo-Fi"
            lower.contains("rock") -> "Rock"
            lower.contains("jazz") -> "Jazz"
            lower.contains("classical") -> "Classical"
            lower.contains("bangla") || lower.contains("rabindra") -> "Bangla"
            lower.contains("podcast") -> "Podcast"
            else -> "Music"
        }
    }
}
