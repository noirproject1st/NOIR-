package com.example.noir.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable

enum class PrimaryTab {
    MUSIC, PHOTOS, VIDEOS, FILES
}

enum class MediaType {
    MUSIC, PHOTO, VIDEO, FILE
}

enum class ViewMode {
    GRID, LIST, COMPACT, LARGE_THUMBNAIL
}

enum class SortField {
    DATE, NAME, SIZE, TYPE, RESOLUTION, CREATION_TIME, MODIFIED_TIME, PLAY_COUNT
}

enum class SortOrder {
    ASC, DESC
}

enum class PhotoFilterCategory {
    ALL,
    PHOTO,
    VIDEOS,
    MOTION_PHOTO,
    SCREENSHOTS_RECORDINGS,
    FAVOURITES,
    HIDE_CUSTOM_ALBUMS
}

enum class ThemeMode {
    DARK, LIGHT, SYSTEM
}

enum class AccentPreset(val key: String, val label: String) {
    OBSIDIAN_CYAN("OBSIDIAN_CYAN", "Obsidian Cyan"),
    AMETHYST_GLASS("AMETHYST_GLASS", "Amethyst Glass"),
    EMERALD_NOIR("EMERALD_NOIR", "Emerald Noir"),
    CRIMSON_VELVET("CRIMSON_VELVET", "Crimson Velvet"),
    AURORA_GOLD("AURORA_GOLD", "Aurora Gold")
}

enum class ExperienceProfile(val key: String, val label: String) {
    PREMIUM("PREMIUM", "Premium Mode"),
    MINIMAL("MINIMAL", "Minimal Mode"),
    PERFORMANCE("PERFORMANCE", "Performance Mode"),
    BATTERY_SAVER("BATTERY_SAVER", "Battery Saver"),
    CREATOR("CREATOR", "Creator Mode"),
    PRIVACY("PRIVACY", "Privacy Mode")
}

enum class RepeatModeState {
    OFF, ONE, ALL
}

enum class VisualizerStyle {
    SPECTRUM_BARS, WAVEFORM, CIRCULAR, PARTICLES
}

enum class FileCategory {
    ALL, IMAGES, VIDEOS, AUDIO, DOCUMENTS, APK, ARCHIVES, DOWNLOADS, LARGE_FILES, RECENT
}

@Serializable
data class AudioTrack(
    val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val folderName: String,
    val filePath: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 44100,
    val year: Int = 0,
    val trackNumber: Int = 0,
    val albumArtUri: String? = null,
    val isFavourite: Boolean = false,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedMs: Long = 0L,
    val isDownloaded: Boolean = false
)

@Serializable
data class PhotoItem(
    val id: Long,
    val uri: String,
    val title: String,
    val albumName: String,
    val folderPath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateTakenMs: Long,
    val dateModifiedMs: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String? = null,
    val isMotionPhoto: Boolean = false,
    val motionVideoOffsetBytes: Long = -1L,
    val isVideoEntry: Boolean = false,
    val durationMs: Long = 0L,
    val isScreenshot: Boolean = false,
    val isCamera: Boolean = false,
    val isDownload: Boolean = false,
    val isCustomAlbum: Boolean = false,
    val isHidden: Boolean = false,
    val isFavourite: Boolean = false,
    val lastViewedMs: Long = 0L,
    val viewCount: Int = 0,
    val aiLabels: List<String> = emptyList(),
    val ocrText: String = "",
    val qualityScore: Int = 0,
    val qualityNotes: String = ""
)

@Serializable
data class VideoItem(
    val id: Long,
    val uri: String,
    val title: String,
    val folderName: String,
    val filePath: String,
    val mimeType: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val bitrateBps: Long = 0L,
    val frameRate: Float = 0f,
    val codecInfo: String = "H.264 / AAC",
    val dateAddedSec: Long,
    val isScreenRecording: Boolean = false,
    val isDownloaded: Boolean = false,
    val isFavourite: Boolean = false,
    val lastPositionMs: Long = 0L,
    val totalWatchedMs: Long = 0L,
    val lastWatchedMs: Long = 0L,
    val isCompleted: Boolean = false
) {
    val resolutionTier: String
        get() = when {
            width >= 15360 || height >= 8640 -> "16K"
            width >= 7680 || height >= 4320 -> "8K"
            width >= 3840 || height >= 2160 -> "4K"
            width >= 2560 || height >= 1440 -> "2K"
            width >= 1920 || height >= 1080 -> "1080p"
            width >= 1280 || height >= 720 -> "720p"
            else -> "SD"
        }
}

@Serializable
data class FileNode(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val extension: String,
    val mimeType: String,
    val isHidden: Boolean,
    val isSafUri: Boolean = false,
    val childCount: Int = 0,
    val isFavourite: Boolean = false
)

@Serializable
data class TrendingTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val region: String, // "Bangladesh", "India", "Global Reels/Trends"
    val rank: Int,
    val artworkUrl: String?,
    val previewUrl: String?,
    val releaseDate: String?,
    val sourceAttribution: String
)

@Serializable
data class OnlinePhotoItem(
    val id: String,
    val title: String,
    val creator: String,
    val category: String,
    val thumbnailUrl: String,
    val fullUrl: String,
    val license: String,
    val sourceAttribution: String
)

@Serializable
data class OnlineVideoItem(
    val id: String,
    val title: String,
    val creator: String,
    val category: String,
    val thumbnailUrl: String?,
    val streamUrl: String,
    val durationLabel: String,
    val sourceAttribution: String
)

@Serializable
data class LyricLine(
    val timeMs: Long,
    val text: String
)

@Serializable
data class SubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

@Serializable
data class DuplicateGroup(
    val groupId: String,
    val mediaType: MediaType,
    val matchReason: String,
    val totalReclaimableBytes: Long,
    val items: List<DuplicateCandidate>
)

@Serializable
data class DuplicateCandidate(
    val uriOrPath: String,
    val title: String,
    val sizeBytes: Long,
    val resolutionOrDuration: String,
    val recommendedKeep: Boolean
)

@Serializable
data class StorageBreakdown(
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
    val audioBytes: Long,
    val photoBytes: Long,
    val videoBytes: Long,
    val documentsBytes: Long,
    val archivesAndApkBytes: Long,
    val cacheJunkBytes: Long
)

@Serializable
data class MemoryCollection(
    val id: String,
    val title: String,
    val subtitle: String,
    val photos: List<PhotoItem>
)

@Serializable
data class PeopleCluster(
    val clusterId: String,
    val label: String,
    val coverPhotoUri: String,
    val photoUris: List<String>
)

@Serializable
data class AudioAnalysisReport(
    val title: String,
    val sampleRateHz: Int,
    val channels: Int,
    val bitrateKbps: Int,
    val durationMs: Long,
    val peakDb: Float,
    val rmsDb: Float,
    val clippingSamples: Int,
    val silenceSegments: Int,
    val waveformSamples: List<Float>,
    val spectrumBands: List<Float>
)

@Serializable
data class UniversalSearchResult(
    val id: String,
    val mediaType: MediaType,
    val title: String,
    val subtitle: String,
    val uriOrPath: String,
    val matchReason: String,
    val score: Int
)

@Serializable
data class GestureConfig(
    val swipeHorizontalAction: String = "NEXT_PREV",
    val swipeVerticalLeftAction: String = "BRIGHTNESS",
    val swipeVerticalRightAction: String = "VOLUME",
    val doubleTapAction: String = "PLAY_PAUSE",
    val longPressAction: String = "OPTIONS_OR_SPEED",
    val sensitivity: Float = 1.0f
)

// --- Firestore Sync Models (Strict Code-to-Rules Parity) ---

@Keep
@IgnoreExtraProperties
data class SyncedPlaylist(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String? = null,
    val trackTitles: List<String> = emptyList(),
    val smart: Boolean = false,
    val ruleSummary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedBookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mediaType: String = "MUSIC",
    val title: String = "",
    val uriOrPath: String = "",
    val timestampMs: Long = 0L,
    val note: String? = null,
    val collectionTag: String = "General",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val languageCode: String = "en",
    val themeMode: String = "DARK",
    val accentKey: String = "OBSIDIAN_CYAN",
    val glassIntensity: Double = 0.78,
    val navIconsOnly: Boolean = false,
    val experienceProfile: String = "PREMIUM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
