package com.example.noir.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface NoirDao {

    // --- Playlists ---
    @Query("SELECT * FROM playlists ORDER BY isSmart DESC, updatedAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC, addedAtMs DESC")
    fun observePlaylistTracks(playlistId: Long): Flow<List<PlaylistTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(track: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackUri = :trackUri")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackUri: String)

    // --- Music Stats & Listening History ---
    @Query("SELECT * FROM music_stats")
    fun observeAllMusicStats(): Flow<List<MusicStatsEntity>>

    @Query("SELECT * FROM music_stats WHERE trackUri = :uri")
    suspend fun getMusicStats(uri: String): MusicStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMusicStats(stats: MusicStatsEntity)

    @Query("SELECT * FROM music_stats ORDER BY lastPlayedMs DESC LIMIT 1")
    fun observeLastPlayedMusic(): Flow<MusicStatsEntity?>

    @Query("SELECT * FROM music_stats WHERE playCount > 0 ORDER BY playCount DESC LIMIT 30")
    fun observeMostPlayedMusic(): Flow<List<MusicStatsEntity>>

    @Query("SELECT * FROM music_stats WHERE lastPlayedMs > 0 ORDER BY lastPlayedMs DESC LIMIT 30")
    fun observeRecentlyPlayedMusic(): Flow<List<MusicStatsEntity>>

    @Query("SELECT * FROM music_stats WHERE isFavourite = 1 ORDER BY title ASC")
    fun observeFavouriteMusic(): Flow<List<MusicStatsEntity>>

    @Insert
    suspend fun insertListeningEvent(event: ListeningEventEntity)

    @Query("SELECT * FROM listening_events ORDER BY playedAtMs DESC LIMIT 100")
    fun observeListeningEvents(): Flow<List<ListeningEventEntity>>

    @Query("SELECT COALESCE(SUM(durationListenedMs), 0) FROM listening_events WHERE playedAtMs >= :sinceMs")
    fun observeListeningTimeSince(sinceMs: Long): Flow<Long>

    @Query("DELETE FROM listening_events")
    suspend fun clearListeningEvents()

    @Query("UPDATE music_stats SET playCount = 0, totalListeningMs = 0, lastPlayedMs = 0")
    suspend fun clearMusicPlayStats()

    // --- Photo Metadata & Face Clusters ---
    @Query("SELECT * FROM photo_metadata")
    fun observeAllPhotoMetadata(): Flow<List<PhotoMetadataEntity>>

    @Query("SELECT * FROM photo_metadata WHERE photoUri = :uri")
    suspend fun getPhotoMetadata(uri: String): PhotoMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPhotoMetadata(meta: PhotoMetadataEntity)

    @Query("SELECT * FROM photo_metadata WHERE lastViewedMs > 0 ORDER BY lastViewedMs DESC LIMIT 1")
    fun observeLastViewedPhoto(): Flow<PhotoMetadataEntity?>

    @Query("SELECT * FROM photo_metadata WHERE lastViewedMs > 0 ORDER BY lastViewedMs DESC LIMIT 40")
    fun observeRecentlyViewedPhotos(): Flow<List<PhotoMetadataEntity>>

    @Query("SELECT * FROM face_clusters ORDER BY clusterLabel ASC")
    fun observeFaceClusters(): Flow<List<FaceClusterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFaceCluster(cluster: FaceClusterEntity)

    @Query("UPDATE face_clusters SET clusterLabel = :newLabel WHERE clusterKey = :clusterKey")
    suspend fun renameFaceCluster(clusterKey: String, newLabel: String)

    @Query("UPDATE face_clusters SET clusterKey = :targetKey, clusterLabel = :targetLabel WHERE clusterKey = :sourceKey")
    suspend fun mergeFaceClusters(sourceKey: String, targetKey: String, targetLabel: String)

    @Query("DELETE FROM face_clusters WHERE clusterKey = :clusterKey AND photoUri = :photoUri")
    suspend fun removePhotoFromFaceCluster(clusterKey: String, photoUri: String)

    // --- Video Progress & History ---
    @Query("SELECT * FROM video_progress")
    fun observeAllVideoProgress(): Flow<List<VideoProgressEntity>>

    @Query("SELECT * FROM video_progress WHERE videoUri = :uri")
    suspend fun getVideoProgress(uri: String): VideoProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoProgress(progress: VideoProgressEntity)

    @Query("SELECT * FROM video_progress WHERE lastWatchedMs > 0 ORDER BY lastWatchedMs DESC LIMIT 1")
    fun observeLastPlayedVideo(): Flow<VideoProgressEntity?>

    @Query("SELECT COALESCE(SUM(totalWatchedMs), 0) FROM video_progress")
    fun observeTotalVideoWatchTime(): Flow<Long>

    @Query("DELETE FROM video_progress")
    suspend fun clearVideoHistory()

    // --- Bookmarks ---
    @Query("SELECT * FROM bookmarks ORDER BY createdAtMs DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    // --- Recycle Bin ---
    @Query("SELECT * FROM recycle_bin ORDER BY deletedAtMs DESC")
    fun observeRecycleBin(): Flow<List<RecycleBinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecycleBinEntry(entry: RecycleBinEntity): Long

    @Query("DELETE FROM recycle_bin WHERE id = :id")
    suspend fun deleteRecycleBinEntry(id: Long)

    @Query("SELECT * FROM recycle_bin WHERE expiresAtMs <= :nowMs")
    suspend fun getExpiredRecycleBinEntries(nowMs: Long): List<RecycleBinEntity>

    // --- Secure Vault ---
    @Query("SELECT * FROM vault_items ORDER BY importedAtMs DESC")
    fun observeVaultItems(): Flow<List<VaultItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultItem(item: VaultItemEntity): Long

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteVaultItem(id: Long)

    // --- Downloads ---
    @Query("SELECT * FROM downloads ORDER BY createdAtMs DESC")
    fun observeDownloads(): Flow<List<DownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(download: DownloadEntity): Long

    @Query("UPDATE downloads SET downloadedBytes = :downloaded, totalBytes = :total, speedBytesPerSec = :speed, status = :status, errorMessage = :error WHERE id = :id")
    suspend fun updateDownloadProgress(id: Long, downloaded: Long, total: Long, speed: Long, status: String, error: String?)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownload(id: Long)

    // --- Automation Rules ---
    @Query("SELECT * FROM automation_rules ORDER BY id ASC")
    fun observeAutomationRules(): Flow<List<AutomationRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAutomationRule(rule: AutomationRuleEntity): Long

    @Query("UPDATE automation_rules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setAutomationRuleEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM automation_rules WHERE id = :id")
    suspend fun deleteAutomationRule(id: Long)

    // --- Creative Projects ---
    @Query("SELECT * FROM creative_projects ORDER BY updatedAtMs DESC")
    fun observeCreativeProjects(): Flow<List<CreativeProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCreativeProject(project: CreativeProjectEntity): Long

    @Query("DELETE FROM creative_projects WHERE id = :id")
    suspend fun deleteCreativeProject(id: Long)

    // --- Network Profiles ---
    @Query("SELECT * FROM network_profiles ORDER BY createdAtMs DESC")
    fun observeNetworkProfiles(): Flow<List<NetworkProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNetworkProfile(profile: NetworkProfileEntity): Long

    @Query("DELETE FROM network_profiles WHERE id = :id")
    suspend fun deleteNetworkProfile(id: Long)

    // --- Cached Lyrics ---
    @Query("SELECT * FROM cached_lyrics WHERE trackKey = :trackKey")
    suspend fun getCachedLyrics(trackKey: String): CachedLyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedLyrics(lyrics: CachedLyricsEntity)

    // --- Search History ---
    @Query("SELECT * FROM search_history ORDER BY searchedAtMs DESC LIMIT 15")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearchHistory(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    // --- Operation & Access Audit Logs ---
    @Query("SELECT * FROM operation_history ORDER BY timestampMs DESC LIMIT 50")
    fun observeOperationHistory(): Flow<List<OperationHistoryEntity>>

    @Insert
    suspend fun insertOperationHistory(entry: OperationHistoryEntity)

    @Query("DELETE FROM operation_history")
    suspend fun clearOperationHistory()

    @Query("SELECT * FROM access_audit_log ORDER BY timestampMs DESC LIMIT 50")
    fun observeAccessAuditLogs(): Flow<List<AccessAuditEntity>>

    @Insert
    suspend fun insertAccessAudit(entry: AccessAuditEntity)

    @Query("DELETE FROM access_audit_log")
    suspend fun clearAccessAuditLogs()

    @Transaction
    suspend fun clearAllActivityHistory() {
        clearListeningEvents()
        clearMusicPlayStats()
        clearVideoHistory()
        clearSearchHistory()
        clearOperationHistory()
    }
}
