package com.example.noir.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.noir.core.ai.NoirAiRepository
import com.example.noir.core.ai.OnDeviceVisionEngine
import com.example.noir.core.ai.ParsedSearchIntent
import com.example.noir.core.database.AccessAuditEntity
import com.example.noir.core.database.AutomationRuleEntity
import com.example.noir.core.database.BookmarkEntity
import com.example.noir.core.database.CachedLyricsEntity
import com.example.noir.core.database.CreativeProjectEntity
import com.example.noir.core.database.DownloadEntity
import com.example.noir.core.database.FaceClusterEntity
import com.example.noir.core.database.ListeningEventEntity
import com.example.noir.core.database.MusicStatsEntity
import com.example.noir.core.database.NetworkProfileEntity
import com.example.noir.core.database.NoirDatabase
import com.example.noir.core.database.OperationHistoryEntity
import com.example.noir.core.database.PhotoMetadataEntity
import com.example.noir.core.database.PlaylistEntity
import com.example.noir.core.database.PlaylistTrackEntity
import com.example.noir.core.database.RecycleBinEntity
import com.example.noir.core.database.SearchHistoryEntity
import com.example.noir.core.database.VaultItemEntity
import com.example.noir.core.database.VideoProgressEntity
import com.example.noir.core.datastore.ModuleDisplayPrefs
import com.example.noir.core.datastore.NoirPreferencesStore
import com.example.noir.core.datastore.NoirSettingsState
import com.example.noir.core.media.AudioLabState
import com.example.noir.core.media.NoirMediaScanner
import com.example.noir.core.media.NoirPlaybackService
import com.example.noir.core.model.AudioAnalysisReport
import com.example.noir.core.model.AudioTrack
import com.example.noir.core.model.DuplicateGroup
import com.example.noir.core.model.ExperienceProfile
import com.example.noir.core.model.FileNode
import com.example.noir.core.model.LyricLine
import com.example.noir.core.model.MediaType
import com.example.noir.core.model.MemoryCollection
import com.example.noir.core.model.OnlinePhotoItem
import com.example.noir.core.model.OnlineVideoItem
import com.example.noir.core.model.PeopleCluster
import com.example.noir.core.model.PhotoFilterCategory
import com.example.noir.core.model.PhotoItem
import com.example.noir.core.model.PrimaryTab
import com.example.noir.core.model.RepeatModeState
import com.example.noir.core.model.StorageBreakdown
import com.example.noir.core.model.SyncedPreferences
import com.example.noir.core.model.TrendingTrack
import com.example.noir.core.model.UniversalSearchResult
import com.example.noir.core.model.VideoItem
import com.example.noir.core.network.OnlineDiscoveryClient
import com.example.noir.core.network.RemoteDavEntry
import com.example.noir.core.security.NoirCryptoManager
import com.example.noir.core.storage.ArchiveEntryInfo
import com.example.noir.core.storage.JunkCategoryReport
import com.example.noir.core.storage.NoirFileEngine
import com.example.noir.core.storage.NoirMediaEditorEngine
import com.example.noir.core.storage.PhotoEditParams
import com.example.noir.core.sync.NoirCloudSyncRepository
import com.example.noir.widget.NoirMediaWidgetProvider
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

sealed interface CoverGenUiState {
    data object Idle : CoverGenUiState
    data object Loading : CoverGenUiState
    data class Success(val bitmap: Bitmap) : CoverGenUiState
    data class Error(val message: String) : CoverGenUiState
}

data class ClipboardItem(
    val mediaType: MediaType,
    val title: String,
    val uriOrPath: String,
    val isMove: Boolean = false
)

class NoirEcosystemViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val ctx: Context = application.applicationContext
    private val db = NoirDatabase.getInstance(ctx)
    val dao = db.noirDao()
    val prefs = NoirPreferencesStore(ctx)
    val scanner = NoirMediaScanner(ctx)
    val discovery = OnlineDiscoveryClient()
    val aiRepo = NoirAiRepository()
    val vision = OnDeviceVisionEngine(ctx)
    val fileEngine = NoirFileEngine(ctx)
    val editorEngine = NoirMediaEditorEngine(ctx)
    val cloudSync by lazy { NoirCloudSyncRepository(ctx) }

    // --- Navigation & Shell State ---
    private val _activeTab = MutableStateFlow(PrimaryTab.MUSIC)
    val activeTab: StateFlow<PrimaryTab> = _activeTab.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()

    private val _appUnlocked = MutableStateFlow(false)
    val appUnlocked: StateFlow<Boolean> = _appUnlocked.asStateFlow()

    // --- Settings State ---
    val settings: StateFlow<NoirSettingsState> = prefs.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        NoirSettingsState()
    )

    // --- Raw Scanned Libraries + Room Metadata Merged ---
    private val _rawTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    private val _rawPhotos = MutableStateFlow<List<PhotoItem>>(emptyList())
    private val _rawVideos = MutableStateFlow<List<VideoItem>>(emptyList())

    val tracks: StateFlow<List<AudioTrack>> = combine(
        _rawTracks,
        dao.observeAllMusicStats()
    ) { raw, statsList ->
        val statsMap = statsList.associateBy { it.trackUri }
        raw.map { t ->
            val st = statsMap[t.uri]
            if (st != null) {
                t.copy(
                    isFavourite = st.isFavourite,
                    playCount = st.playCount,
                    skipCount = st.skipCount,
                    lastPlayedMs = st.lastPlayedMs,
                    albumArtUri = st.customArtPath ?: t.albumArtUri
                )
            } else t
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val photos: StateFlow<List<PhotoItem>> = combine(
        _rawPhotos,
        dao.observeAllPhotoMetadata()
    ) { raw, metaList ->
        val metaMap = metaList.associateBy { it.photoUri }
        raw.map { p ->
            val m = metaMap[p.uri]
            if (m != null) {
                p.copy(
                    isFavourite = m.isFavourite,
                    isHidden = m.isHidden,
                    isCustomAlbum = !m.customAlbum.isNullOrBlank(),
                    albumName = m.customAlbum ?: p.albumName,
                    lastViewedMs = m.lastViewedMs,
                    viewCount = m.viewCount,
                    aiLabels = m.aiLabelsCsv.split(",").filter { it.isNotBlank() },
                    ocrText = m.ocrText,
                    qualityScore = m.qualityScore,
                    qualityNotes = m.qualityNotes
                )
            } else p
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val videos: StateFlow<List<VideoItem>> = combine(
        _rawVideos,
        dao.observeAllVideoProgress()
    ) { raw, progList ->
        val progMap = progList.associateBy { it.videoUri }
        raw.map { v ->
            val pr = progMap[v.uri]
            if (pr != null) {
                v.copy(
                    isFavourite = pr.isFavourite,
                    lastPositionMs = pr.lastPositionMs,
                    totalWatchedMs = pr.totalWatchedMs,
                    lastWatchedMs = pr.lastWatchedMs,
                    isCompleted = pr.isCompleted
                )
            } else v
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- Room Reactive Streams ---
    val playlists = dao.observePlaylists().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val bookmarks = dao.observeBookmarks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val recycleBin = dao.observeRecycleBin().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val vaultItems = dao.observeVaultItems().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val downloads = dao.observeDownloads().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val automationRules = dao.observeAutomationRules().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val creativeProjects = dao.observeCreativeProjects().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val networkProfiles = dao.observeNetworkProfiles().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val searchHistory = dao.observeSearchHistory().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val operationHistory = dao.observeOperationHistory().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val accessAuditLogs = dao.observeAccessAuditLogs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val listeningEvents = dao.observeListeningEvents().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val faceClusters = dao.observeFaceClusters().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    val lastPlayedMusic = dao.observeLastPlayedMusic().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    val lastViewedPhoto = dao.observeLastViewedPhoto().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    val lastPlayedVideo = dao.observeLastPlayedVideo().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    val totalListeningMs = dao.observeListeningTimeSince(0L).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)
    val totalVideoWatchMs = dao.observeTotalVideoWatchTime().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)

    // --- Playback State (Media3 Controller) ---
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val _currentTrack = MutableStateFlow<AudioTrack?>(null)
    val currentTrack: StateFlow<AudioTrack?> = _currentTrack.asStateFlow()

    private val _queue = MutableStateFlow<List<AudioTrack>>(emptyList())
    val queue: StateFlow<List<AudioTrack>> = _queue.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    private val _playbackDurationMs = MutableStateFlow(0L)
    val playbackDurationMs: StateFlow<Long> = _playbackDurationMs.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatModeState.OFF)
    val repeatMode: StateFlow<RepeatModeState> = _repeatMode.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _sleepTimerSec = MutableStateFlow(0)
    val sleepTimerSec: StateFlow<Int> = _sleepTimerSec.asStateFlow()
    private var sleepTimerJob: Job? = null

    val audioLabState: StateFlow<AudioLabState> = NoirPlaybackService.effectsController.state

    // --- Lyrics State ---
    private val _lyricsLines = MutableStateFlow<List<LyricLine>>(emptyList())
    val lyricsLines: StateFlow<List<LyricLine>> = _lyricsLines.asStateFlow()
    private val _lyricsSource = MutableStateFlow<String?>(null)
    val lyricsSource: StateFlow<String?> = _lyricsSource.asStateFlow()

    // --- Online Discovery State ---
    private val _trendingTracks = MutableStateFlow<List<TrendingTrack>>(emptyList())
    val trendingTracks: StateFlow<List<TrendingTrack>> = _trendingTracks.asStateFlow()
    private val _trendingRegion = MutableStateFlow("Bangladesh")
    val trendingRegion: StateFlow<String> = _trendingRegion.asStateFlow()
    private val _trendingError = MutableStateFlow<String?>(null)
    val trendingError: StateFlow<String?> = _trendingError.asStateFlow()
    private val _trendingLoading = MutableStateFlow(false)
    val trendingLoading: StateFlow<Boolean> = _trendingLoading.asStateFlow()

    private val _onlinePhotos = MutableStateFlow<List<OnlinePhotoItem>>(emptyList())
    val onlinePhotos: StateFlow<List<OnlinePhotoItem>> = _onlinePhotos.asStateFlow()
    private val _onlinePhotosLoading = MutableStateFlow(false)
    val onlinePhotosLoading: StateFlow<Boolean> = _onlinePhotosLoading.asStateFlow()
    private val _onlinePhotosError = MutableStateFlow<String?>(null)
    val onlinePhotosError: StateFlow<String?> = _onlinePhotosError.asStateFlow()

    private val _onlineVideos = MutableStateFlow<List<OnlineVideoItem>>(emptyList())
    val onlineVideos: StateFlow<List<OnlineVideoItem>> = _onlineVideos.asStateFlow()
    private val _onlineVideosLoading = MutableStateFlow(false)
    val onlineVideosLoading: StateFlow<Boolean> = _onlineVideosLoading.asStateFlow()
    private val _onlineVideosError = MutableStateFlow<String?>(null)
    val onlineVideosError: StateFlow<String?> = _onlineVideosError.asStateFlow()

    // --- Files & Tools State ---
    private val _currentDirPath = MutableStateFlow(fileEngine.getPrimaryRootDir().absolutePath)
    val currentDirPath: StateFlow<String> = _currentDirPath.asStateFlow()
    private val _directoryEntries = MutableStateFlow<List<FileNode>>(emptyList())
    val directoryEntries: StateFlow<List<FileNode>> = _directoryEntries.asStateFlow()
    private val _clipboard = MutableStateFlow<List<ClipboardItem>>(emptyList())
    val clipboard: StateFlow<List<ClipboardItem>> = _clipboard.asStateFlow()
    private val _storageBreakdown = MutableStateFlow<StorageBreakdown?>(null)
    val storageBreakdown: StateFlow<StorageBreakdown?> = _storageBreakdown.asStateFlow()
    private val _junkReports = MutableStateFlow<List<JunkCategoryReport>>(emptyList())
    val junkReports: StateFlow<List<JunkCategoryReport>> = _junkReports.asStateFlow()
    private val _duplicateGroups = MutableStateFlow<List<DuplicateGroup>>(emptyList())
    val duplicateGroups: StateFlow<List<DuplicateGroup>> = _duplicateGroups.asStateFlow()
    private val _remoteDavEntries = MutableStateFlow<List<RemoteDavEntry>>(emptyList())
    val remoteDavEntries: StateFlow<List<RemoteDavEntry>> = _remoteDavEntries.asStateFlow()

    // --- AI Assistant & Album Cover Gen State ---
    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _coverGenState = MutableStateFlow<CoverGenUiState>(CoverGenUiState.Idle)
    val coverGenState: StateFlow<CoverGenUiState> = _coverGenState.asStateFlow()

    private val _searchResults = MutableStateFlow<List<UniversalSearchResult>>(emptyList())
    val searchResults: StateFlow<List<UniversalSearchResult>> = _searchResults.asStateFlow()
    private val _parsedIntentInfo = MutableStateFlow<ParsedSearchIntent?>(null)
    val parsedIntentInfo: StateFlow<ParsedSearchIntent?> = _parsedIntentInfo.asStateFlow()

    private val _audioAnalysisReport = MutableStateFlow<AudioAnalysisReport?>(null)
    val audioAnalysisReport: StateFlow<AudioAnalysisReport?> = _audioAnalysisReport.asStateFlow()

    private var activeScanJob: Job? = null
    private val downloadClient = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).build()

    init {
        if (!android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            connectMediaController()
        }
        seedDefaultAutomationRulesIfEmpty()
        refreshDirectory(_currentDirPath.value)
        startProgressTicker()

        NoirMediaWidgetProvider.onPlayPauseAction = { togglePlayPause() }
        NoirMediaWidgetProvider.onNextAction = { skipNext() }
    }

    private fun connectMediaController() {
        try {
            val token = SessionToken(ctx, ComponentName(ctx, NoirPlaybackService::class.java))
            val future = MediaController.Builder(ctx, token).buildAsync()
            controllerFuture = future
            future.addListener({
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _isPlaying.value = isPlaying
                            _currentTrack.value?.let {
                                NoirMediaWidgetProvider.pushState(ctx, it.title, it.artist, isPlaying)
                            }
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            val uri = mediaItem?.mediaId
                            val match = _queue.value.firstOrNull { it.uri == uri }
                            if (match != null) {
                                _currentTrack.value = match
                                _playbackDurationMs.value = match.durationMs
                                NoirMediaWidgetProvider.pushState(ctx, match.title, match.artist, controller.isPlaying)
                                recordTrackPlayStart(match)
                            }
                        }
                    })
                } catch (_: Exception) {
                }
            }, MoreExecutors.directExecutor())
        } catch (_: Exception) {
        }
    }

    private fun startProgressTicker() {
        viewModelScope.launch {
            while (true) {
                delay(500L)
                mediaController?.let { ctrl ->
                    if (ctrl.isPlaying) {
                        _playbackPositionMs.value = ctrl.currentPosition.coerceAtLeast(0L)
                        val dur = ctrl.duration
                        if (dur > 0) _playbackDurationMs.value = dur
                    }
                }
            }
        }
    }

    private fun seedDefaultAutomationRulesIfEmpty() {
        viewModelScope.launch {
            // Seed smart playlists & automation defaults once
            val existingRules = dao.observeAutomationRules()
            var checked = false
            existingRules.collect { list ->
                if (!checked) {
                    checked = true
                    if (list.isEmpty()) {
                        dao.upsertAutomationRule(
                            AutomationRuleEntity(
                                name = "Organize New Screenshots",
                                triggerType = "NEW_SCREENSHOT_ALBUM",
                                conditionValue = "Screenshots",
                                actionDescription = "Suggest grouping new screenshots into dedicated album"
                            )
                        )
                        dao.upsertAutomationRule(
                            AutomationRuleEntity(
                                name = "Low Storage Cleaner Prompt",
                                triggerType = "LOW_STORAGE_ALERT",
                                conditionValue = "< 2 GB free",
                                actionDescription = "Notify and suggest safe cache cleanup"
                            )
                        )
                        dao.upsertAutomationRule(
                            AutomationRuleEntity(
                                name = "Daily Incremental Media Scan",
                                triggerType = "SCHEDULED_SCAN",
                                conditionValue = "Every 24h on charger",
                                actionDescription = "Refresh local audio, photo, and video indexes"
                            )
                        )
                    }
                }
            }
        }
    }

    fun selectTab(tab: PrimaryTab) {
        _activeTab.value = tab
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun scanAllMedia() {
        activeScanJob?.cancel()
        activeScanJob = viewModelScope.launch {
            _isScanning.value = true
            try {
                val excluded = settings.value.excludedFoldersCsv.split("|").filter { it.isNotBlank() }.toSet()
                _rawTracks.value = scanner.scanAudioTracks(excluded)
                _rawPhotos.value = scanner.scanPhotos(excluded)
                _rawVideos.value = scanner.scanVideos(excluded)
                _storageBreakdown.value = fileEngine.analyzeStorage(_rawTracks.value, _rawPhotos.value, _rawVideos.value)
                dao.insertOperationHistory(
                    OperationHistoryEntity(
                        operationType = "MEDIA_SCAN",
                        summary = "Scanned ${_rawTracks.value.size} songs, ${_rawPhotos.value.size} photos, ${_rawVideos.value.size} videos",
                        status = "SUCCESS"
                    )
                )
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun cancelScan() {
        activeScanJob?.cancel()
        _isScanning.value = false
    }

    // --- System Picker Imports (Zero-permission Media Support) ---
    fun importPickedAudio(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val name = queryDisplayName(uri) ?: "Audio_${System.currentTimeMillis()}.mp3"
            val track = AudioTrack(
                id = System.currentTimeMillis(),
                uri = uri.toString(),
                title = name.substringBeforeLast('.'),
                artist = "Imported Audio",
                album = "System Picker",
                genre = "Imported",
                folderName = "Picked",
                filePath = uri.toString(),
                durationMs = 0L,
                sizeBytes = 0L,
                dateAddedSec = System.currentTimeMillis() / 1000L
            )
            _rawTracks.value = listOf(track) + _rawTracks.value.filterNot { it.uri == track.uri }
            withContext(Dispatchers.Main) { playTrack(track, _rawTracks.value) }
        }
    }

    fun importPickedPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val added = uris.mapIndexed { idx, uri ->
                PhotoItem(
                    id = System.currentTimeMillis() + idx,
                    uri = uri.toString(),
                    title = queryDisplayName(uri) ?: "Photo_${idx + 1}",
                    albumName = "Picked Photos",
                    folderPath = "PhotoPicker",
                    mimeType = ctx.contentResolver.getType(uri) ?: "image/jpeg",
                    sizeBytes = 0L,
                    width = 0,
                    height = 0,
                    dateTakenMs = System.currentTimeMillis(),
                    dateModifiedMs = System.currentTimeMillis(),
                    isCustomAlbum = true
                )
            }
            _rawPhotos.value = added + _rawPhotos.value
            showBanner("Imported ${added.size} photo(s) via Android Photo Picker")
        }
    }

    fun importPickedVideo(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val name = queryDisplayName(uri) ?: "Video_${System.currentTimeMillis()}.mp4"
            val vid = VideoItem(
                id = System.currentTimeMillis(),
                uri = uri.toString(),
                title = name.substringBeforeLast('.'),
                folderName = "Picked Videos",
                filePath = uri.toString(),
                mimeType = ctx.contentResolver.getType(uri) ?: "video/mp4",
                durationMs = 0L,
                sizeBytes = 0L,
                width = 0,
                height = 0,
                dateAddedSec = System.currentTimeMillis() / 1000L
            )
            _rawVideos.value = listOf(vid) + _rawVideos.value.filterNot { it.uri == vid.uri }
            showBanner("Imported ${vid.title}")
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            ctx.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    // --- Music Playback Controls ---
    fun playTrack(track: AudioTrack, trackList: List<AudioTrack> = tracks.value) {
        val list = if (trackList.isEmpty()) listOf(track) else trackList
        _queue.value = list
        _currentTrack.value = track
        _playbackDurationMs.value = track.durationMs
        val ctrl = mediaController ?: return
        val items = list.map { t ->
            MediaItem.Builder()
                .setMediaId(t.uri)
                .setUri(t.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(t.title)
                        .setArtist(t.artist)
                        .setAlbumTitle(t.album)
                        .build()
                )
                .build()
        }
        val startIndex = list.indexOfFirst { it.uri == track.uri }.coerceAtLeast(0)
        ctrl.setMediaItems(items, startIndex, 0L)
        ctrl.prepare()
        ctrl.play()
        _isPlaying.value = true
        NoirMediaWidgetProvider.pushState(ctx, track.title, track.artist, true)
        recordTrackPlayStart(track)
        loadLyricsForTrack(track)
    }

    fun playTrendingPreview(item: TrendingTrack) {
        val url = item.previewUrl ?: run {
            showBanner("No preview stream available for ${item.title}")
            return
        }
        val tempTrack = AudioTrack(
            id = item.id.hashCode().toLong(),
            uri = url,
            title = item.title,
            artist = item.artist,
            album = "${item.album} • ${item.region} Preview",
            genre = item.region,
            folderName = "Trending",
            filePath = url,
            durationMs = 30_000L,
            sizeBytes = 0L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            albumArtUri = item.artworkUrl
        )
        playTrack(tempTrack, listOf(tempTrack))
    }

    fun togglePlayPause() {
        val ctrl = mediaController ?: return
        if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
    }

    fun skipNext() {
        mediaController?.let {
            if (it.hasNextMediaItem()) it.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        mediaController?.let {
            if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem() else it.seekTo(0L)
        }
    }

    fun seekTo(ms: Long) {
        mediaController?.seekTo(ms.coerceAtLeast(0L))
        _playbackPositionMs.value = ms.coerceAtLeast(0L)
    }

    fun toggleShuffle() {
        val next = !_shuffleEnabled.value
        _shuffleEnabled.value = next
        mediaController?.shuffleModeEnabled = next
    }

    fun cycleRepeatMode() {
        val next = when (_repeatMode.value) {
            RepeatModeState.OFF -> RepeatModeState.ALL
            RepeatModeState.ALL -> RepeatModeState.ONE
            RepeatModeState.ONE -> RepeatModeState.OFF
        }
        _repeatMode.value = next
        mediaController?.repeatMode = when (next) {
            RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
            RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _playbackSpeed.value = clamped
        mediaController?.playbackParameters = PlaybackParameters(clamped)
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _sleepTimerSec.value = 0
            return
        }
        _sleepTimerSec.value = minutes * 60
        sleepTimerJob = viewModelScope.launch {
            while (_sleepTimerSec.value > 0) {
                delay(1000L)
                _sleepTimerSec.value = _sleepTimerSec.value - 1
            }
            mediaController?.pause()
            showBanner("Sleep timer paused playback")
        }
    }

    private fun recordTrackPlayStart(track: AudioTrack) {
        viewModelScope.launch {
            val s = settings.value
            if (s.privateListeningMode || !s.activityTrackingEnabled) return@launch
            val existing = dao.getMusicStats(track.uri)
            val now = System.currentTimeMillis()
            dao.upsertMusicStats(
                (existing ?: MusicStatsEntity(
                    trackUri = track.uri,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    genre = track.genre
                )).copy(
                    playCount = (existing?.playCount ?: 0) + 1,
                    totalListeningMs = (existing?.totalListeningMs ?: 0L) + track.durationMs.coerceAtMost(180_000L),
                    lastPlayedMs = now
                )
            )
            dao.insertListeningEvent(
                ListeningEventEntity(
                    trackUri = track.uri,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationListenedMs = track.durationMs.coerceAtMost(180_000L),
                    playedAtMs = now
                )
            )
        }
    }

    fun toggleTrackFavourite(track: AudioTrack) {
        viewModelScope.launch {
            val existing = dao.getMusicStats(track.uri)
            val nextFav = !(existing?.isFavourite ?: track.isFavourite)
            dao.upsertMusicStats(
                (existing ?: MusicStatsEntity(
                    trackUri = track.uri,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    genre = track.genre
                )).copy(isFavourite = nextFav)
            )
        }
    }

    fun createPlaylist(name: String, description: String = "", isSmart: Boolean = false, ruleType: String = "MANUAL") {
        if (name.isBlank()) return
        viewModelScope.launch {
            dao.insertPlaylist(
                PlaylistEntity(
                    name = name.trim(),
                    description = description.trim(),
                    isSmart = isSmart,
                    ruleType = ruleType
                )
            )
            showBanner("Playlist '$name' saved")
        }
    }

    fun addTrackToPlaylist(playlistId: Long, track: AudioTrack) {
        viewModelScope.launch {
            dao.insertPlaylistTrack(
                PlaylistTrackEntity(
                    playlistId = playlistId,
                    trackUri = track.uri,
                    trackTitle = track.title,
                    trackArtist = track.artist
                )
            )
            showBanner("Added '${track.title}' to playlist")
        }
    }

    // --- Lyrics ---
    fun loadLyricsForTrack(track: AudioTrack) {
        viewModelScope.launch {
            val key = "${track.artist.lowercase()}|${track.title.lowercase()}"
            val cached = dao.getCachedLyrics(key)
            if (cached != null) {
                _lyricsLines.value = parseLrcOrPlain(cached.syncedLrc ?: cached.plainLyrics)
                _lyricsSource.value = "${cached.source} (Cached Offline)"
                return@launch
            }
            val result = discovery.lookupLyrics(track.title, track.artist)
            result.onSuccess { res ->
                dao.upsertCachedLyrics(
                    CachedLyricsEntity(
                        trackKey = key,
                        title = track.title,
                        artist = track.artist,
                        syncedLrc = res.syncedLrc,
                        plainLyrics = res.plainLyrics,
                        source = res.source
                    )
                )
                _lyricsLines.value = parseLrcOrPlain(res.syncedLrc ?: res.plainLyrics)
                _lyricsSource.value = res.source
            }.onFailure {
                _lyricsLines.value = emptyList()
                _lyricsSource.value = "No lyrics found (${it.message ?: "Offline"})"
            }
        }
    }

    fun saveCustomLyrics(track: AudioTrack, lyricsText: String) {
        viewModelScope.launch {
            val key = "${track.artist.lowercase()}|${track.title.lowercase()}"
            dao.upsertCachedLyrics(
                CachedLyricsEntity(
                    trackKey = key,
                    title = track.title,
                    artist = track.artist,
                    syncedLrc = if (lyricsText.contains("[0")) lyricsText else null,
                    plainLyrics = lyricsText,
                    source = "Local User Import"
                )
            )
            _lyricsLines.value = parseLrcOrPlain(lyricsText)
            _lyricsSource.value = "Local User Import (Cached)"
        }
    }

    private fun parseLrcOrPlain(raw: String): List<LyricLine> {
        val lrcRegex = Regex("""\[(\d+):(\d+)(?:\.(\d+))?](.*)""")
        val lines = raw.lines().mapNotNull { line ->
            val match = lrcRegex.find(line)
            if (match != null) {
                val min = match.groupValues[1].toLongOrNull() ?: 0L
                val sec = match.groupValues[2].toLongOrNull() ?: 0L
                val msPart = match.groupValues[3].padEnd(2, '0').take(2).toLongOrNull() ?: 0L
                val text = match.groupValues[4].trim()
                if (text.isNotEmpty()) LyricLine((min * 60 + sec) * 1000L + msPart * 10L, text) else null
            } else if (line.isNotBlank()) {
                LyricLine(-1L, line.trim())
            } else null
        }
        return lines
    }

    // --- Photos Actions & AI Indexing ---
    fun markPhotoViewed(photo: PhotoItem) {
        viewModelScope.launch {
            if (!settings.value.activityTrackingEnabled) return@launch
            val existing = dao.getPhotoMetadata(photo.uri)
            dao.upsertPhotoMetadata(
                (existing ?: PhotoMetadataEntity(photoUri = photo.uri, title = photo.title)).copy(
                    lastViewedMs = System.currentTimeMillis(),
                    viewCount = (existing?.viewCount ?: 0) + 1
                )
            )
        }
    }

    fun togglePhotoFavourite(photo: PhotoItem) {
        viewModelScope.launch {
            val existing = dao.getPhotoMetadata(photo.uri)
            val next = !(existing?.isFavourite ?: photo.isFavourite)
            dao.upsertPhotoMetadata(
                (existing ?: PhotoMetadataEntity(photoUri = photo.uri, title = photo.title)).copy(isFavourite = next)
            )
        }
    }

    fun togglePhotoHidden(photo: PhotoItem) {
        viewModelScope.launch {
            val existing = dao.getPhotoMetadata(photo.uri)
            val next = !(existing?.isHidden ?: photo.isHidden)
            dao.upsertPhotoMetadata(
                (existing ?: PhotoMetadataEntity(photoUri = photo.uri, title = photo.title)).copy(isHidden = next)
            )
        }
    }

    fun assignPhotoCustomAlbum(photo: PhotoItem, albumName: String) {
        viewModelScope.launch {
            val existing = dao.getPhotoMetadata(photo.uri)
            dao.upsertPhotoMetadata(
                (existing ?: PhotoMetadataEntity(photoUri = photo.uri, title = photo.title)).copy(
                    customAlbum = albumName.trim().takeIf { it.isNotBlank() }
                )
            )
            showBanner("Updated album to $albumName")
        }
    }

    fun runOnDevicePhotoAiIndex(limit: Int = 25) {
        viewModelScope.launch {
            val list = photos.value.take(limit)
            if (list.isEmpty()) {
                showBanner("No photos to index on-device")
                return@launch
            }
            val enableFaces = settings.value.faceRecognitionEnabled
            var processed = 0
            list.forEach { photo ->
                val res = vision.analyzePhotoUri(Uri.parse(photo.uri), enableFaces)
                res.onSuccess { analysis ->
                    val existing = dao.getPhotoMetadata(photo.uri)
                    dao.upsertPhotoMetadata(
                        (existing ?: PhotoMetadataEntity(photoUri = photo.uri, title = photo.title)).copy(
                            aiLabelsCsv = analysis.labels.joinToString(","),
                            ocrText = analysis.ocrText,
                            qualityScore = analysis.qualityScore,
                            qualityNotes = analysis.qualityNotes
                        )
                    )
                    if (enableFaces && analysis.faceCount > 0) {
                        val key = "group_${analysis.faceCount}_faces"
                        dao.insertFaceCluster(
                            FaceClusterEntity(
                                clusterKey = key,
                                clusterLabel = if (analysis.faceCount == 1) "Solo Portraits" else "Group Moments (${analysis.faceCount})",
                                photoUri = photo.uri
                            )
                        )
                    }
                    processed++
                }
            }
            showBanner("On-device ML Kit indexed $processed photo(s)")
        }
    }

    fun buildMemories(): List<MemoryCollection> {
        val all = photos.value.filter { !it.isHidden }
        if (all.isEmpty()) return emptyList()
        val collections = mutableListOf<MemoryCollection>()
        val favs = all.filter { it.isFavourite }
        if (favs.isNotEmpty()) {
            collections += MemoryCollection("mem_fav", "Curated Highlights", "${favs.size} favourite moments", favs.take(12))
        }
        val located = all.filter { !it.locationLabel.isNullOrBlank() }
        if (located.isNotEmpty() && settings.value.locationFeaturesEnabled) {
            collections += MemoryCollection("mem_travel", "Location Chronicles", "${located.size} geo-tagged photos", located.take(12))
        }
        val recent = all.sortedByDescending { it.dateTakenMs }.take(10)
        if (recent.isNotEmpty()) {
            collections += MemoryCollection("mem_recent", "Recent Frames", "Latest captures & imports", recent)
        }
        return collections
    }

    fun buildPeopleClusters(): List<PeopleCluster> {
        val grouped = faceClusters.value.groupBy { it.clusterKey }
        return grouped.map { (key, list) ->
            PeopleCluster(
                clusterId = key,
                label = list.first().clusterLabel,
                coverPhotoUri = list.first().photoUri,
                photoUris = list.map { it.photoUri }.distinct()
            )
        }
    }

    // --- Video Progress & Resume ---
    fun saveVideoProgress(video: VideoItem, positionMs: Long, durationMs: Long, watchedDeltaMs: Long) {
        viewModelScope.launch {
            if (!settings.value.activityTrackingEnabled) return@launch
            val existing = dao.getVideoProgress(video.uri)
            val completed = durationMs > 0 && positionMs >= (durationMs * 0.92).toLong()
            dao.upsertVideoProgress(
                (existing ?: VideoProgressEntity(videoUri = video.uri, title = video.title)).copy(
                    lastPositionMs = if (completed) 0L else positionMs,
                    durationMs = durationMs,
                    totalWatchedMs = (existing?.totalWatchedMs ?: 0L) + watchedDeltaMs,
                    lastWatchedMs = System.currentTimeMillis(),
                    isCompleted = completed
                )
            )
        }
    }

    fun toggleVideoFavourite(video: VideoItem) {
        viewModelScope.launch {
            val existing = dao.getVideoProgress(video.uri)
            dao.upsertVideoProgress(
                (existing ?: VideoProgressEntity(videoUri = video.uri, title = video.title)).copy(
                    isFavourite = !(existing?.isFavourite ?: video.isFavourite)
                )
            )
        }
    }

    // --- Online Discovery & Downloads ---
    fun loadTrendingMusic(region: String) {
        _trendingRegion.value = region
        viewModelScope.launch {
            _trendingLoading.value = true
            _trendingError.value = null
            discovery.fetchTrendingMusic(region)
                .onSuccess { _trendingTracks.value = it }
                .onFailure { _trendingError.value = it.localizedMessage ?: "Failed to load trending catalog" }
            _trendingLoading.value = false
        }
    }

    fun searchOnlinePhotos(query: String, category: String) {
        viewModelScope.launch {
            _onlinePhotosLoading.value = true
            _onlinePhotosError.value = null
            discovery.discoverOnlinePhotos(query, category)
                .onSuccess { _onlinePhotos.value = it }
                .onFailure { _onlinePhotosError.value = it.localizedMessage ?: "Photo discovery unavailable" }
            _onlinePhotosLoading.value = false
        }
    }

    fun searchOnlineVideos(query: String, category: String) {
        viewModelScope.launch {
            _onlineVideosLoading.value = true
            _onlineVideosError.value = null
            discovery.discoverOnlineVideos(query, category)
                .onSuccess { _onlineVideos.value = it }
                .onFailure { _onlineVideosError.value = it.localizedMessage ?: "Video discovery unavailable" }
            _onlineVideosLoading.value = false
        }
    }

    fun startAuthorizedDownload(title: String, url: String, category: String, mimeType: String) {
        viewModelScope.launch {
            val safeName = title.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").take(60)
            val ext = when (category) {
                "MUSIC" -> "m4a"
                "PHOTO" -> "jpg"
                "VIDEO" -> "mp4"
                else -> "bin"
            }
            val destFile = File(fileEngine.getAppWorkspaceDir("Downloads/$category"), "$safeName.$ext")
            val dlId = dao.insertDownload(
                DownloadEntity(
                    title = title,
                    url = url,
                    localPath = destFile.absolutePath,
                    category = category,
                    mimeType = mimeType,
                    status = "DOWNLOADING"
                )
            )
            withContext(Dispatchers.IO) {
                try {
                    val req = Request.Builder().url(url).header("User-Agent", "NoirMediaApp/1.0").get().build()
                    downloadClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                        val body = resp.body ?: throw IllegalStateException("Empty body")
                        val total = body.contentLength().coerceAtLeast(0L)
                        var downloaded = 0L
                        val startNs = System.nanoTime()
                        body.byteStream().use { input ->
                            FileOutputStream(destFile).use { output ->
                                val buf = ByteArray(16384)
                                var read: Int
                                while (input.read(buf).also { read = it } > 0) {
                                    output.write(buf, 0, read)
                                    downloaded += read
                                    val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.1)
                                    val speed = (downloaded / elapsedSec).toLong()
                                    dao.updateDownloadProgress(dlId, downloaded, total, speed, "DOWNLOADING", null)
                                }
                            }
                        }
                        dao.updateDownloadProgress(dlId, downloaded, downloaded, 0L, "COMPLETED", null)
                    }
                    showBanner("Downloaded $title")
                } catch (e: Exception) {
                    dao.updateDownloadProgress(dlId, 0L, 0L, 0L, "FAILED", e.localizedMessage ?: "Download error")
                }
            }
        }
    }

    // --- File Manager, Recycle Bin, Vault ---
    fun refreshDirectory(path: String) {
        _currentDirPath.value = path
        viewModelScope.launch {
            val showHidden = settings.value.filePrefs.showHidden
            _directoryEntries.value = if (path.startsWith("content://")) {
                fileEngine.listSafTree(Uri.parse(path), showHidden)
            } else {
                fileEngine.listDirectory(File(path), showHidden)
            }
        }
    }

    fun copyOrCutToClipboard(items: List<ClipboardItem>) {
        _clipboard.value = items
        showBanner("${items.size} item(s) added to Universal Media Clipboard")
    }

    fun clearClipboard() {
        _clipboard.value = emptyList()
    }

    fun pasteClipboardIntoCurrentDir() {
        val current = File(_currentDirPath.value)
        if (!current.exists() || !current.isDirectory) {
            showBanner("Cannot paste into non-local directory")
            return
        }
        viewModelScope.launch {
            var count = 0
            _clipboard.value.forEach { item ->
                val src = File(item.uriOrPath)
                if (src.exists()) {
                    val res = if (item.isMove) fileEngine.moveFileTo(src, current) else fileEngine.copyFileTo(src, current)
                    if (res.isSuccess) count++
                }
            }
            if (_clipboard.value.any { it.isMove }) _clipboard.value = emptyList()
            refreshDirectory(_currentDirPath.value)
            showBanner("Pasted $count item(s)")
        }
    }

    fun moveToRecycleBin(mediaType: MediaType, title: String, uriOrPath: String, mimeType: String, sizeBytes: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val trashDir = fileEngine.getAppWorkspaceDir(".noir_trash")
                val trashFile = File(trashDir, "${System.currentTimeMillis()}_${title.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")}")
                val srcFile = File(uriOrPath)
                var movedRealFile = false
                if (srcFile.exists() && srcFile.isFile) {
                    if (srcFile.renameTo(trashFile)) {
                        movedRealFile = true
                    } else {
                        srcFile.copyTo(trashFile, overwrite = true)
                        movedRealFile = srcFile.delete()
                    }
                } else if (uriOrPath.startsWith("content://")) {
                    ctx.contentResolver.openInputStream(Uri.parse(uriOrPath))?.use { input ->
                        FileOutputStream(trashFile).use { out -> input.copyTo(out) }
                        movedRealFile = true
                    }
                }
                val retentionMs = settings.value.recycleRetentionDays * 24L * 60L * 60L * 1000L
                dao.insertRecycleBinEntry(
                    RecycleBinEntity(
                        mediaType = mediaType.name,
                        title = title,
                        originalPath = uriOrPath,
                        trashFilePath = if (movedRealFile) trashFile.absolutePath else uriOrPath,
                        mimeType = mimeType,
                        sizeBytes = sizeBytes,
                        expiresAtMs = System.currentTimeMillis() + retentionMs
                    )
                )
            }
            refreshDirectory(_currentDirPath.value)
            showBanner("Moved '$title' to Recycle Bin")
        }
    }

    fun restoreFromRecycleBin(entry: RecycleBinEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val trashFile = File(entry.trashFilePath)
                if (trashFile.exists()) {
                    val dest = if (entry.originalPath.startsWith("/")) {
                        val orig = File(entry.originalPath)
                        if (orig.parentFile?.canWrite() == true) orig else File(fileEngine.getAppWorkspaceDir("Restored"), entry.title)
                    } else {
                        File(fileEngine.getAppWorkspaceDir("Restored"), entry.title)
                    }
                    dest.parentFile?.mkdirs()
                    trashFile.copyTo(dest, overwrite = true)
                    trashFile.delete()
                }
                dao.deleteRecycleBinEntry(entry.id)
            }
            refreshDirectory(_currentDirPath.value)
            showBanner("Restored '${entry.title}'")
        }
    }

    fun deletePermanentlyFromRecycleBin(entry: RecycleBinEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                File(entry.trashFilePath).delete()
                dao.deleteRecycleBinEntry(entry.id)
            }
            showBanner("Permanently deleted '${entry.title}'")
        }
    }

    // --- Secure Vault (Real AES-256-GCM Encryption) ---
    fun setupVaultPin(pin: String) {
        viewModelScope.launch {
            prefs.setVaultPinHash(NoirCryptoManager.hashPin(pin))
            _vaultUnlocked.value = true
            dao.insertAccessAudit(AccessAuditEntity(eventType = "VAULT_PIN_SET", detail = "Vault PIN configured", success = true))
            showBanner("Secure Vault PIN configured")
        }
    }

    fun verifyVaultPin(pin: String): Boolean {
        val ok = NoirCryptoManager.verifyPin(pin, settings.value.vaultPinHash)
        viewModelScope.launch {
            dao.insertAccessAudit(
                AccessAuditEntity(
                    eventType = if (ok) "VAULT_UNLOCK" else "VAULT_FAIL",
                    detail = if (ok) "PIN verified" else "Invalid PIN attempt",
                    success = ok
                )
            )
        }
        if (ok) _vaultUnlocked.value = true
        return ok
    }

    fun unlockVaultBiometric() {
        _vaultUnlocked.value = true
        viewModelScope.launch {
            dao.insertAccessAudit(AccessAuditEntity(eventType = "VAULT_UNLOCK", detail = "Biometric unlock", success = true))
        }
    }

    fun lockVaultNow() {
        _vaultUnlocked.value = false
    }

    fun unlockAppWithPin(pin: String): Boolean {
        val ok = NoirCryptoManager.verifyPin(pin, settings.value.appLockPinHash)
        if (ok) _appUnlocked.value = true
        return ok
    }

    fun unlockAppBiometric() {
        _appUnlocked.value = true
    }

    fun importToSecureVault(uri: Uri, displayName: String, mediaType: MediaType, mimeType: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val bytes = if (uri.scheme == "file" || uri.scheme == null) {
                    File(uri.path ?: uri.toString()).readBytes()
                } else {
                    ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                }
                if (bytes.isEmpty()) return@withContext
                val vaultDir = File(ctx.filesDir, "noir_vault").apply { mkdirs() }
                val encFile = File(vaultDir, "${System.currentTimeMillis()}_${displayName.hashCode()}.noirvault")
                NoirCryptoManager.encryptFileToVault(bytes, encFile)
                dao.insertVaultItem(
                    VaultItemEntity(
                        mediaType = mediaType.name,
                        displayName = displayName,
                        originalPath = uri.toString(),
                        encryptedFilePath = encFile.absolutePath,
                        mimeType = mimeType,
                        originalSizeBytes = bytes.size.toLong()
                    )
                )
            }
            showBanner("Encrypted '$displayName' with AES-256-GCM into Secure Vault")
        }
    }

    fun exportFromVault(item: VaultItemEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val encFile = File(item.encryptedFilePath)
                if (!encFile.exists()) return@withContext
                val decrypted = NoirCryptoManager.decryptFileFromVault(encFile)
                val outDir = fileEngine.getAppWorkspaceDir("VaultExports")
                File(outDir, item.displayName).writeBytes(decrypted)
            }
            showBanner("Decrypted & exported '${item.displayName}' to VaultExports")
        }
    }

    fun deleteVaultItem(item: VaultItemEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                File(item.encryptedFilePath).delete()
                dao.deleteVaultItem(item.id)
            }
            showBanner("Removed '${item.displayName}' from Vault")
        }
    }

    // --- Storage Analyzer, Junk & Duplicates ---
    fun runStorageAndDuplicateScan() {
        viewModelScope.launch {
            _storageBreakdown.value = fileEngine.analyzeStorage(tracks.value, photos.value, videos.value)
            _junkReports.value = fileEngine.scanSafeJunkCategories()
            _duplicateGroups.value = fileEngine.detectDuplicates(tracks.value, photos.value, videos.value)
        }
    }

    fun cleanJunk(report: JunkCategoryReport) {
        viewModelScope.launch {
            fileEngine.cleanJunkCategory(report.path)
                .onSuccess { freed ->
                    showBanner("Cleaned ${freed / 1024} KB safely")
                    runStorageAndDuplicateScan()
                }
                .onFailure { showBanner(it.localizedMessage ?: "Cleanup failed") }
        }
    }

    // --- Universal Search & AI Assistant ---
    fun executeUniversalSearch(query: String, useCloudAi: Boolean) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _searchResults.value = emptyList()
            _parsedIntentInfo.value = null
            return
        }
        viewModelScope.launch {
            dao.insertSearchHistory(SearchHistoryEntity(query = trimmed))
            val intent = if (useCloudAi && settings.value.cloudAiConsent) {
                aiRepo.parseNaturalLanguageQueryCloud(trimmed).getOrElse {
                    aiRepo.parseNaturalLanguageQueryOffline(trimmed)
                }
            } else {
                aiRepo.parseNaturalLanguageQueryOffline(trimmed)
            }
            _parsedIntentInfo.value = intent
            _searchResults.value = runIndexedLocalSearch(trimmed, intent)
        }
    }

    private fun runIndexedLocalSearch(rawQuery: String, intent: ParsedSearchIntent): List<UniversalSearchResult> {
        val terms = (intent.keywords + rawQuery.lowercase().split(" ")).filter { it.length >= 2 }.distinct()
        val results = mutableListOf<UniversalSearchResult>()

        fun scoreMatch(haystack: String): Int {
            val lower = haystack.lowercase()
            var s = 0
            if (lower.contains(rawQuery.lowercase())) s += 40
            terms.forEach { term ->
                if (lower.contains(term)) s += 20
                else if (levenshteinClose(term, lower)) s += 8
            }
            return s
        }

        if (intent.mediaTypeFilter in listOf("ALL", "MUSIC")) {
            tracks.value.forEach { t ->
                val score = scoreMatch("${t.title} ${t.artist} ${t.album} ${t.genre} ${t.folderName}") +
                    if (intent.sortPreference == "MOST_PLAYED") t.playCount * 5 else 0
                if (score > 0 || (terms.isEmpty() && intent.mediaTypeFilter == "MUSIC")) {
                    results += UniversalSearchResult(
                        id = "m_${t.id}",
                        mediaType = MediaType.MUSIC,
                        title = t.title,
                        subtitle = "${t.artist} • ${t.album}",
                        uriOrPath = t.uri,
                        matchReason = "Music match",
                        score = score + 10
                    )
                }
            }
        }

        if (intent.mediaTypeFilter in listOf("ALL", "PHOTO")) {
            photos.value.filter { !it.isHidden }.forEach { p ->
                val hay = "${p.title} ${p.albumName} ${p.aiLabels.joinToString(" ")} ${p.ocrText} ${p.locationLabel.orEmpty()}"
                val score = scoreMatch(hay)
                if (score > 0 || (terms.isEmpty() && intent.mediaTypeFilter == "PHOTO")) {
                    results += UniversalSearchResult(
                        id = "p_${p.id}",
                        mediaType = MediaType.PHOTO,
                        title = p.title,
                        subtitle = "${p.albumName} • ${p.width}×${p.height}",
                        uriOrPath = p.uri,
                        matchReason = if (p.aiLabels.isNotEmpty()) "Labels: ${p.aiLabels.take(2).joinToString()}" else "Photo match",
                        score = score + 10
                    )
                }
            }
        }

        if (intent.mediaTypeFilter in listOf("ALL", "VIDEO")) {
            videos.value.forEach { v ->
                val score = scoreMatch("${v.title} ${v.folderName} ${v.resolutionTier}") +
                    if (intent.sortPreference == "LONGEST") (v.durationMs / 10000).toInt() else 0
                if (score > 0 || (terms.isEmpty() && intent.mediaTypeFilter == "VIDEO")) {
                    results += UniversalSearchResult(
                        id = "v_${v.id}",
                        mediaType = MediaType.VIDEO,
                        title = v.title,
                        subtitle = "${v.resolutionTier} • ${v.durationMs / 1000}s",
                        uriOrPath = v.uri,
                        matchReason = "Video match",
                        score = score + 10
                    )
                }
            }
        }

        if (intent.mediaTypeFilter in listOf("ALL", "FILE")) {
            directoryEntries.value.forEach { f ->
                val score = scoreMatch("${f.name} ${f.extension} ${f.path}")
                if (score > 0 || (terms.isEmpty() && intent.mediaTypeFilter == "FILE")) {
                    results += UniversalSearchResult(
                        id = "f_${f.path}",
                        mediaType = MediaType.FILE,
                        title = f.name,
                        subtitle = f.path,
                        uriOrPath = f.path,
                        matchReason = "File match",
                        score = score + 10
                    )
                }
            }
        }

        return results.sortedByDescending { it.score }.take(40)
    }

    private fun levenshteinClose(token: String, haystack: String): Boolean {
        if (token.length < 4) return false
        return haystack.split(" ", "_", "-", ".").any { word ->
            if (kotlin.math.abs(word.length - token.length) > 1) false
            else {
                var diff = 0
                val minLen = minOf(word.length, token.length)
                for (i in 0 until minLen) if (word[i] != token[i]) diff++
                diff <= 1
            }
        }
    }

    fun askAiAssistant(prompt: String, selectedMediaContext: String? = null) {
        if (!settings.value.cloudAiConsent) {
            // Privacy-first offline deterministic assistant answer
            val intent = aiRepo.parseNaturalLanguageQueryOffline(prompt)
            val matches = runIndexedLocalSearch(prompt, intent)
            val summary = buildString {
                appendLine("Offline NOIR Intelligence (Cloud AI disabled):")
                appendLine("• Intent: ${intent.explanation}")
                appendLine("• Local Matches Found: ${matches.size}")
                matches.take(5).forEach { appendLine("  - [${it.mediaType}] ${it.title} (${it.subtitle})") }
                appendLine("\nEnable Cloud Gemini AI Consent above for natural-language reasoning & multimodal analysis.")
            }
            _aiState.value = AiUiState.Success(summary)
            return
        }

        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            aiRepo.streamAssistantResponse(
                userPrompt = prompt,
                currentModuleContext = _activeTab.value.name,
                selectedMediaSummary = selectedMediaContext
            ).collect { result ->
                result.onSuccess { text ->
                    _aiState.value = AiUiState.Streaming(text)
                }.onFailure { err ->
                    _aiState.value = AiUiState.Error(err.localizedMessage ?: "AI Assistant failed.")
                }
            }
            val current = _aiState.value
            if (current is AiUiState.Streaming) {
                _aiState.value = AiUiState.Success(current.text)
            }
        }
    }

    fun generateSmartAlbumCover(prompt: String) {
        if (!settings.value.cloudAiConsent) {
            _coverGenState.value = CoverGenUiState.Error("Enable Cloud Gemini AI Consent in AI Assistant or Settings to generate artwork with Gemini Nano Banana 2.1.")
            return
        }
        viewModelScope.launch {
            _coverGenState.value = CoverGenUiState.Loading
            aiRepo.generateAlbumCoverBitmap(prompt)
                .onSuccess { bmp -> _coverGenState.value = CoverGenUiState.Success(bmp) }
                .onFailure { err -> _coverGenState.value = CoverGenUiState.Error(err.localizedMessage ?: "Cover generation failed") }
        }
    }

    // --- Audio Analysis & Bookmarks ---
    fun analyzeTrackAudio(track: AudioTrack) {
        viewModelScope.launch {
            editorEngine.analyzeAudioTrack(Uri.parse(track.uri), track.title)
                .onSuccess { _audioAnalysisReport.value = it }
                .onFailure { showBanner(it.localizedMessage ?: "Audio analysis unavailable for this format") }
        }
    }

    fun addBookmark(mediaType: MediaType, title: String, uriOrPath: String, timestampMs: Long = 0L, note: String = "", tag: String = "General") {
        viewModelScope.launch {
            dao.insertBookmark(
                BookmarkEntity(
                    mediaType = mediaType.name,
                    title = title,
                    uriOrPath = uriOrPath,
                    timestampMs = timestampMs,
                    note = note,
                    collectionTag = tag
                )
            )
            showBanner("Bookmarked '$title'")
        }
    }

    // --- WebDAV Network Storage ---
    fun connectAndBrowseWebDav(name: String, url: String, username: String, password: String, saveProfile: Boolean) {
        viewModelScope.launch {
            if (saveProfile && name.isNotBlank()) {
                val encPass = if (password.isNotBlank()) NoirCryptoManager.encryptString(password) else ""
                dao.insertNetworkProfile(
                    NetworkProfileEntity(
                        name = name,
                        protocol = "WEBDAV",
                        hostUrl = url,
                        username = username,
                        encryptedPassword = encPass
                    )
                )
            }
            discovery.listWebDavDirectory(url, username, password)
                .onSuccess {
                    _remoteDavEntries.value = it
                    showBanner("Connected: ${it.size} remote items")
                }
                .onFailure { showBanner(it.localizedMessage ?: "WebDAV connection failed") }
        }
    }

    // --- Backup & Export JSON ---
    fun exportLocalBackupJson(): File {
        val outDir = fileEngine.getAppWorkspaceDir("Backups")
        val file = File(outDir, "noir_backup_${System.currentTimeMillis()}.json")
        val root = JSONObject().apply {
            put("app", "NOIR_PLAYS")
            put("exportedAtMs", System.currentTimeMillis())
            put("playlists", JSONArray().apply {
                playlists.value.forEach { pl ->
                    put(JSONObject().apply {
                        put("name", pl.name)
                        put("description", pl.description)
                        put("isSmart", pl.isSmart)
                        put("ruleType", pl.ruleType)
                    })
                }
            })
            put("bookmarks", JSONArray().apply {
                bookmarks.value.forEach { bm ->
                    put(JSONObject().apply {
                        put("mediaType", bm.mediaType)
                        put("title", bm.title)
                        put("uriOrPath", bm.uriOrPath)
                        put("timestampMs", bm.timestampMs)
                        put("note", bm.note)
                    })
                }
            })
            put("languageCode", settings.value.languageCode)
            put("themeMode", settings.value.themeMode.name)
            put("accentPreset", settings.value.accentPreset.name)
        }
        file.writeText(root.toString(2))
        showBanner("Backup saved to ${file.name}")
        return file
    }

    fun importLocalBackupJson(uri: Uri) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                    val json = JSONObject(text)
                    val plArr = json.optJSONArray("playlists") ?: JSONArray()
                    for (i in 0 until plArr.length()) {
                        val obj = plArr.getJSONObject(i)
                        dao.insertPlaylist(
                            PlaylistEntity(
                                name = obj.optString("name", "Imported Playlist"),
                                description = obj.optString("description", ""),
                                isSmart = obj.optBoolean("isSmart", false),
                                ruleType = obj.optString("ruleType", "MANUAL")
                            )
                        )
                    }
                    val bmArr = json.optJSONArray("bookmarks") ?: JSONArray()
                    for (i in 0 until bmArr.length()) {
                        val obj = bmArr.getJSONObject(i)
                        dao.insertBookmark(
                            BookmarkEntity(
                                mediaType = obj.optString("mediaType", "MUSIC"),
                                title = obj.optString("title", "Bookmark"),
                                uriOrPath = obj.optString("uriOrPath", ""),
                                timestampMs = obj.optLong("timestampMs", 0L),
                                note = obj.optString("note", "")
                            )
                        )
                    }
                    showBanner("Restored playlists & bookmarks from backup")
                } catch (e: Exception) {
                    showBanner("Invalid backup file: ${e.localizedMessage}")
                }
            }
        }
    }

    // --- Cloud Sync Helper ---
    suspend fun pushCloudSyncSnapshot(): Result<String> {
        val s = settings.value
        val prefRes = cloudSync.syncPreferencesToCloud(
            SyncedPreferences(
                languageCode = s.languageCode,
                themeMode = s.themeMode.name,
                accentKey = s.accentPreset.key,
                glassIntensity = s.glassIntensity.toDouble(),
                navIconsOnly = s.navIconsOnly,
                experienceProfile = s.experienceProfile.key
            )
        )
        if (prefRes.isFailure) return Result.failure(prefRes.exceptionOrNull()!!)

        playlists.value.take(20).forEach { pl ->
            cloudSync.syncPlaylistToCloud(
                playlistId = "pl_${pl.id}",
                name = pl.name,
                description = pl.description,
                trackTitles = emptyList(),
                smart = pl.isSmart,
                ruleSummary = pl.ruleType
            )
        }
        bookmarks.value.take(25).forEach { bm ->
            cloudSync.syncBookmarkToCloud(
                bookmarkId = "bm_${bm.id}",
                mediaType = bm.mediaType,
                title = bm.title,
                uriOrPath = bm.uriOrPath,
                timestampMs = bm.timestampMs,
                note = bm.note,
                collectionTag = bm.collectionTag
            )
        }
        prefs.setLastSyncTimestamp(System.currentTimeMillis())
        return Result.success("Synced preferences, ${playlists.value.size.coerceAtMost(20)} playlists & ${bookmarks.value.size.coerceAtMost(25)} bookmarks")
    }

    override fun onCleared() {
        super.onCleared()
        try {
            controllerFuture?.let { MediaController.releaseFuture(it) }
        } catch (_: Exception) {}
    }
}
