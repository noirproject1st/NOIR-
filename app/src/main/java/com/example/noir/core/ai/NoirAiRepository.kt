package com.example.noir.core.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "NoirAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class ParsedSearchIntent(
    val keywords: List<String>,
    val mediaTypeFilter: String, // ALL, MUSIC, PHOTO, VIDEO, FILE
    val timeHint: String, // ANY, TODAY, LAST_WEEK, THIS_MONTH
    val sortPreference: String, // RELEVANCE, MOST_PLAYED, LONGEST, LARGEST, NEWEST
    val explanation: String
)

class NoirAiRepository {

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemText: String? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemText?.let { content { text(it) } }
    )

    private val querySchema = Schema.obj(
        properties = mapOf(
            "keywords" to Schema.array(Schema.string(), description = "Core search terms"),
            "mediaTypeFilter" to Schema.enumeration(listOf("ALL", "MUSIC", "PHOTO", "VIDEO", "FILE")),
            "timeHint" to Schema.enumeration(listOf("ANY", "TODAY", "LAST_WEEK", "THIS_MONTH")),
            "sortPreference" to Schema.enumeration(listOf("RELEVANCE", "MOST_PLAYED", "LONGEST", "LARGEST", "NEWEST")),
            "explanation" to Schema.string(description = "Brief human-readable explanation")
        )
    )

    private fun createStructuredModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = querySchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createTextModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemText = "You are the NOIR Media Ecosystem Assistant. Help users organize, search, edit, and understand their music, photos, videos, and files concisely in English or Bangla matching the user's language. Never fabricate file paths or metadata. Always recommend confirmation before destructive file actions."
        )
    }

    private val fallbackChatModel by lazy {
        createTextModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemText = "You are the NOIR Media Ecosystem Assistant. Help users organize, search, edit, and understand their music, photos, videos, and files concisely in English or Bangla matching the user's language. Never fabricate file paths or metadata. Always recommend confirmation before destructive file actions."
        )
    }

    private val primaryStructuredModel by lazy {
        createStructuredModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackStructuredModel by lazy {
        createStructuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val albumCoverImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryChatModel,
        fallback: GenerativeModel = fallbackChatModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamAssistantResponse(
        userPrompt: String,
        currentModuleContext: String,
        selectedMediaSummary: String?
    ): Flow<Result<String>> = flow {
        val fullPrompt = buildString {
            appendLine("Active NOIR Module: $currentModuleContext")
            if (!selectedMediaSummary.isNullOrBlank()) {
                appendLine("Selected Media Context: $selectedMediaSummary")
            }
            appendLine("User Request: $userPrompt")
        }
        try {
            val finalOutput = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        emit(Result.success(sb.toString()))
                    }
                }
                sb.toString()
            }
            if (finalOutput.isBlank()) {
                emit(Result.failure(IllegalStateException("Model returned an empty response.")))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI assistant streaming failed", e)
            emit(Result.failure(e))
        }
    }

    suspend fun analyzePhotoCreativeAdvice(bitmap: Bitmap, promptText: String): Result<String> {
        return try {
            val reply = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(
                    content {
                        image(bitmap)
                        text(promptText)
                    }
                ).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) sb.append(delta)
                }
                sb.toString()
            }
            if (reply.isBlank()) Result.failure(IllegalStateException("Empty vision response"))
            else Result.success(reply)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Multimodal vision analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun parseNaturalLanguageQueryCloud(query: String): Result<ParsedSearchIntent> {
        return try {
            val jsonText = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(
                    "Parse this English or Bangla media library search query into structured search filters: \"$query\""
                ).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonText.isBlank()) return Result.failure(IllegalStateException("Empty structured JSON"))
            val obj = JSONObject(jsonText)
            val arr = obj.optJSONArray("keywords")
            val keywords = if (arr != null) {
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            } else emptyList()
            Result.success(
                ParsedSearchIntent(
                    keywords = keywords,
                    mediaTypeFilter = obj.optString("mediaTypeFilter", "ALL"),
                    timeHint = obj.optString("timeHint", "ANY"),
                    sortPreference = obj.optString("sortPreference", "RELEVANCE"),
                    explanation = obj.optString("explanation", "AI parsed search")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Structured query parsing failed", e)
            Result.failure(e)
        }
    }

    /**
     * Pure on-device offline natural language parser supporting English and Bangla queries.
     */
    fun parseNaturalLanguageQueryOffline(query: String): ParsedSearchIntent {
        val lower = query.lowercase()
        val mediaType = when {
            listOf("song", "music", "track", "audio", "album", "artist", "গান", "সংগীত", "অডিও").any { it in lower } -> "MUSIC"
            listOf("photo", "picture", "pic", "image", "selfie", "screenshot", "ছবি", "ফটো", "স্ক্রিনশট").any { it in lower } -> "PHOTO"
            listOf("video", "movie", "clip", "4k", "ভিডিও", "ক্লিপ").any { it in lower } -> "VIDEO"
            listOf("file", "pdf", "doc", "zip", "apk", "download", "ফাইল", "ডাউনলোড").any { it in lower } -> "FILE"
            else -> "ALL"
        }
        val timeHint = when {
            listOf("today", "আজ", "আজকের").any { it in lower } -> "TODAY"
            listOf("last week", "friday", "গত সপ্তাহ", "গতকাল", "শুক্রবার").any { it in lower } -> "LAST_WEEK"
            listOf("this month", "এই মাস").any { it in lower } -> "THIS_MONTH"
            else -> "ANY"
        }
        val sortPref = when {
            listOf("most played", "most listened", "বেশি শোনা", "সেরা").any { it in lower } -> "MOST_PLAYED"
            listOf("longest", "দীর্ঘতম", "বড়").any { it in lower } -> "LONGEST"
            listOf("largest", "biggest", "large", "বড় ফাইল").any { it in lower } -> "LARGEST"
            listOf("recent", "latest", "new", "সাম্প্রতিক", "নতুন").any { it in lower } -> "NEWEST"
            else -> "RELEVANCE"
        }
        val stopWords = setOf(
            "show", "find", "play", "my", "the", "i", "took", "watched", "listened", "containing",
            "pictures", "photos", "videos", "songs", "files", "me", "of", "from", "with", "in",
            "আমার", "দেখাও", "খুঁজে", "দাও", "সব", "ছবি", "গান", "ভিডিও", "ফাইল"
        )
        val keywords = lower.split(Regex("\\s+"))
            .map { it.trim(',', '.', '?', '!') }
            .filter { it.length >= 2 && it !in stopWords }

        return ParsedSearchIntent(
            keywords = keywords,
            mediaTypeFilter = mediaType,
            timeHint = timeHint,
            sortPreference = sortPref,
            explanation = "On-device offline intent: $mediaType | $sortPref | $timeHint"
        )
    }

    suspend fun generateAlbumCoverBitmap(prompt: String): Result<Bitmap> {
        return try {
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = albumCoverImageModel.generateContent(prompt)
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                    ?.image
            }
            if (bitmap != null) Result.success(bitmap)
            else Result.failure(IllegalStateException("No image was returned by Gemini Nano Banana 2.1."))
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Album cover generation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Album cover generation failed", e)
            Result.failure(e)
        }
    }
}
