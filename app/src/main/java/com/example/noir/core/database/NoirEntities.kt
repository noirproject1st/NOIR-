package com.example.noir.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "playlists",
    indices = [Index(value = ["name"])]
)
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val isSmart: Boolean = false,
    val ruleType: String = "MANUAL", // MANUAL, RECENTLY_PLAYED, MOST_PLAYED, FAVOURITES, RECENTLY_ADDED, SKIPPED, MOOD, GENRE, ARTIST
    val ruleValue: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackUri"],
    indices = [Index(value = ["playlistId"]), Index(value = ["trackUri"])]
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackUri: String,
    val trackTitle: String,
    val trackArtist: String,
    val position: Int = 0,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "music_stats",
    indices = [Index(value = ["lastPlayedMs"]), Index(value = ["playCount"])]
)
data class MusicStatsEntity(
    @PrimaryKey val trackUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val totalListeningMs: Long = 0L,
    val lastPlayedMs: Long = 0L,
    val isFavourite: Boolean = false,
    val customArtPath: String? = null
)

@Entity(
    tableName = "listening_events",
    indices = [Index(value = ["playedAtMs"])]
)
data class ListeningEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationListenedMs: Long,
    val playedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "photo_metadata",
    indices = [Index(value = ["lastViewedMs"]), Index(value = ["isFavourite"])]
)
data class PhotoMetadataEntity(
    @PrimaryKey val photoUri: String,
    val title: String,
    val isFavourite: Boolean = false,
    val isHidden: Boolean = false,
    val customAlbum: String? = null,
    val lastViewedMs: Long = 0L,
    val viewCount: Int = 0,
    val aiLabelsCsv: String = "",
    val ocrText: String = "",
    val qualityScore: Int = 0,
    val qualityNotes: String = ""
)

@Entity(
    tableName = "face_clusters",
    indices = [Index(value = ["clusterLabel"])]
)
data class FaceClusterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val clusterKey: String,
    val clusterLabel: String,
    val photoUri: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "video_progress",
    indices = [Index(value = ["lastWatchedMs"])]
)
data class VideoProgressEntity(
    @PrimaryKey val videoUri: String,
    val title: String,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val totalWatchedMs: Long = 0L,
    val lastWatchedMs: Long = 0L,
    val isCompleted: Boolean = false,
    val isFavourite: Boolean = false,
    val subtitleUri: String? = null,
    val subtitleOffsetMs: Long = 0L
)

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["mediaType"]), Index(value = ["createdAtMs"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaType: String, // MUSIC, PHOTO, VIDEO, FILE
    val title: String,
    val uriOrPath: String,
    val timestampMs: Long = 0L,
    val note: String = "",
    val collectionTag: String = "General",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recycle_bin",
    indices = [Index(value = ["deletedAtMs"])]
)
data class RecycleBinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaType: String,
    val title: String,
    val originalPath: String,
    val trashFilePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val deletedAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long
)

@Entity(
    tableName = "vault_items",
    indices = [Index(value = ["mediaType"]), Index(value = ["importedAtMs"])]
)
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaType: String,
    val displayName: String,
    val originalPath: String,
    val encryptedFilePath: String,
    val mimeType: String,
    val originalSizeBytes: Long,
    val importedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "downloads",
    indices = [Index(value = ["status"]), Index(value = ["createdAtMs"])]
)
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val url: String,
    val localPath: String,
    val category: String, // MUSIC, PHOTO, VIDEO, DOCUMENT, OTHER
    val mimeType: String,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: String = "QUEUED", // QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_rules")
data class AutomationRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val triggerType: String, // SCHEDULED_SCAN, LOW_STORAGE_ALERT, NEW_SCREENSHOT_ALBUM, SCHEDULED_PLAYBACK, AUTO_SMART_PLAYLIST
    val conditionValue: String,
    val actionDescription: String,
    val isEnabled: Boolean = true,
    val lastTriggeredMs: Long = 0L
)

@Entity(tableName = "creative_projects")
data class CreativeProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectType: String, // PHOTO, VIDEO, AUDIO
    val title: String,
    val sourceUri: String,
    val notes: String = "",
    val stateJson: String = "{}",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "network_profiles")
data class NetworkProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val protocol: String, // WEBDAV, SMB
    val hostUrl: String,
    val username: String,
    val encryptedPassword: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_lyrics")
data class CachedLyricsEntity(
    @PrimaryKey val trackKey: String, // normalized artist|title
    val title: String,
    val artist: String,
    val syncedLrc: String?,
    val plainLyrics: String,
    val source: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "operation_history")
data class OperationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val operationType: String,
    val summary: String,
    val status: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "access_audit_log")
data class AccessAuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventType: String, // VAULT_UNLOCK, VAULT_FAIL, APP_UNLOCK, PERMISSION_CHANGE
    val detail: String,
    val success: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)
