package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import com.example.noir.core.model.LocalNoirStrings
import com.example.noir.core.model.MediaType
import com.example.noir.core.model.PhotoItem
import com.example.noir.core.model.PrimaryTab
import com.example.noir.core.model.VideoItem
import com.example.noir.core.model.noirStringsFor
import com.example.noir.core.security.configureAppCheck
import com.example.noir.ui.NoirEcosystemViewModel
import com.example.noir.ui.components.LiquidGlassFloatingNavBar
import com.example.noir.ui.components.NoirAmbientCanvas
import com.example.noir.ui.components.NoirNowBar
import com.example.noir.ui.components.NoirTopHeader
import com.example.noir.ui.feature.files.FilesTabScreen
import com.example.noir.ui.feature.hub.AiAssistantScreen
import com.example.noir.ui.feature.hub.AppLockGateScreen
import com.example.noir.ui.feature.hub.AutomationAndProjectsScreen
import com.example.noir.ui.feature.hub.BackupAndCloudSyncScreen
import com.example.noir.ui.feature.hub.BookmarksScreen
import com.example.noir.ui.feature.hub.CarModeScreen
import com.example.noir.ui.feature.hub.DiagnosticsAndSettingsScreen
import com.example.noir.ui.feature.hub.DownloadsManagerScreen
import com.example.noir.ui.feature.hub.EcosystemHubScreen
import com.example.noir.ui.feature.hub.HubDestination
import com.example.noir.ui.feature.hub.MediaIntelligenceDashboardScreen
import com.example.noir.ui.feature.hub.OnboardingWizardScreen
import com.example.noir.ui.feature.hub.PersonalizationStudioScreen
import com.example.noir.ui.feature.hub.PrivacyGuardianScreen
import com.example.noir.ui.feature.hub.QuickControlCenterScreen
import com.example.noir.ui.feature.hub.RecycleBinScreen
import com.example.noir.ui.feature.hub.SecureVaultScreen
import com.example.noir.ui.feature.hub.UniversalSearchScreen
import com.example.noir.ui.feature.music.MusicTabScreen
import com.example.noir.ui.feature.music.NowPlayingFullScreen
import com.example.noir.ui.feature.photos.PhotoComparisonStudioDialog
import com.example.noir.ui.feature.photos.PhotoViewerScreen
import com.example.noir.ui.feature.photos.PhotosTabScreen
import com.example.noir.ui.feature.videos.VideoPlayerFullScreen
import com.example.noir.ui.feature.videos.VideosTabScreen
import com.example.noir.ui.theme.NoirTheme
import java.io.File

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize App Check synchronously before any Firebase AI or Firestore call.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val imageLoader = ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
        Coil.setImageLoader(imageLoader)

        setContent {
            val viewModel: NoirEcosystemViewModel = viewModel()
            val settings by viewModel.settings.collectAsState()

            LaunchedEffect(settings.screenshotProtection) {
                if (settings.screenshotProtection) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            NoirTheme(settings = settings) {
                CompositionLocalProvider(
                    LocalNoirStrings provides noirStringsFor(settings.languageCode)
                ) {
                    NoirMediaEcosystemRoot(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun NoirMediaEcosystemRoot(viewModel: NoirEcosystemViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val activeTab by viewModel.activeTab.collectAsState()
    val appUnlocked by viewModel.appUnlocked.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val posMs by viewModel.playbackPositionMs.collectAsState()
    val durMs by viewModel.playbackDurationMs.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    val tracks by viewModel.tracks.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val videos by viewModel.videos.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun checkMediaGranted(): Boolean = requiredPermissions.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    var hasMediaPermission by remember { mutableStateOf(checkMediaGranted()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasMediaPermission = results.values.any { it } || checkMediaGranted()
        if (hasMediaPermission) {
            viewModel.scanAllMedia()
        }
    }

    LaunchedEffect(hasMediaPermission) {
        if (hasMediaPermission) {
            viewModel.scanAllMedia()
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // Modal & Sub-screen Navigation State
    var showNowPlaying by remember { mutableStateOf(false) }
    var activePhotoViewer by remember { mutableStateOf<Pair<PhotoItem, List<PhotoItem>>?>(null) }
    var activePhotoCompare by remember { mutableStateOf<Pair<PhotoItem, PhotoItem>?>(null) }
    var activeVideoPlayer by remember { mutableStateOf<Pair<VideoItem, Boolean>?>(null) }
    val hubStack = remember { mutableStateListOf<HubDestination>() }

    fun pushHub(dest: HubDestination) {
        if (hubStack.lastOrNull() != dest) hubStack.add(dest)
    }

    fun popHub() {
        if (hubStack.isNotEmpty()) hubStack.removeAt(hubStack.lastIndex)
    }

    NoirAmbientCanvas {
        when {
            settings.appLockEnabled && !appUnlocked -> {
                AppLockGateScreen(viewModel = viewModel)
            }

            !settings.onboardingCompleted -> {
                OnboardingWizardScreen(
                    viewModel = viewModel,
                    onRequestMediaPermission = { permissionLauncher.launch(requiredPermissions) },
                    onFinish = { }
                )
            }

            activeVideoPlayer != null -> {
                val (vid, openStudio) = activeVideoPlayer!!
                VideoPlayerFullScreen(
                    video = vid,
                    startInStudio = openStudio,
                    viewModel = viewModel,
                    onDismiss = { activeVideoPlayer = null }
                )
            }

            activePhotoCompare != null -> {
                val (p1, p2) = activePhotoCompare!!
                PhotoComparisonStudioDialog(
                    first = p1,
                    second = p2,
                    onDismiss = { activePhotoCompare = null }
                )
            }

            activePhotoViewer != null -> {
                val (photo, list) = activePhotoViewer!!
                PhotoViewerScreen(
                    initialPhoto = photo,
                    photoList = list,
                    viewModel = viewModel,
                    onDismiss = { activePhotoViewer = null }
                )
            }

            showNowPlaying -> {
                NowPlayingFullScreen(
                    viewModel = viewModel,
                    onDismiss = { showNowPlaying = false },
                    onOpenCarMode = {
                        showNowPlaying = false
                        pushHub(HubDestination.CAR_MODE)
                    }
                )
            }

            hubStack.isNotEmpty() -> {
                BackHandler { popHub() }
                val currentDest = hubStack.last()
                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { _ ->
                    when (currentDest) {
                        HubDestination.HUB_HOME -> EcosystemHubScreen(
                            viewModel = viewModel,
                            onNavigate = { pushHub(it) },
                            onBack = { popHub() }
                        )
                        HubDestination.UNIVERSAL_SEARCH -> UniversalSearchScreen(
                            viewModel = viewModel,
                            onResultClick = { res ->
                                hubStack.clear()
                                when (res.mediaType) {
                                    MediaType.MUSIC -> {
                                        val match = tracks.firstOrNull { it.uri == res.uriOrPath }
                                        if (match != null) {
                                            viewModel.playTrack(match, tracks)
                                            showNowPlaying = true
                                        }
                                    }
                                    MediaType.PHOTO -> {
                                        val match = photos.firstOrNull { it.uri == res.uriOrPath }
                                        if (match != null) activePhotoViewer = match to photos
                                    }
                                    MediaType.VIDEO -> {
                                        val match = videos.firstOrNull { it.uri == res.uriOrPath }
                                        if (match != null) activeVideoPlayer = match to false
                                    }
                                    MediaType.FILE -> {
                                        viewModel.selectTab(PrimaryTab.FILES)
                                        val parent = File(res.uriOrPath).parentFile
                                        if (parent != null && parent.canRead()) {
                                            viewModel.refreshDirectory(parent.absolutePath)
                                        }
                                    }
                                }
                            },
                            onBack = { popHub() }
                        )
                        HubDestination.AI_ASSISTANT -> AiAssistantScreen(viewModel = viewModel, onBack = { popHub() })
                        HubDestination.DASHBOARD -> MediaIntelligenceDashboardScreen(viewModel = viewModel, onBack = { popHub() })
                        HubDestination.VAULT -> SecureVaultScreen(viewModel = viewModel, onBack = { popHub() })
                        HubDestination.RECYCLE_BIN -> RecycleBinScreen(viewModel = viewModel, onBack = { popHub() })
                        HubDestination.DOWNLOADS -> DownloadsManagerScreen(viewModel = viewModel, onBack = { popHub() })
                        HubDestination.BOOKMARKS -> BookmarksScreen(viewModel = viewModel, onBack = { popHub() })
                        HubDestination.AUTOMATION_AND_PROJECTS -> AutomationAndProjectsScreen(viewModel = viewModel, onBack = { popHub() })
                        HubDestination.QUICK_CONTROLS -> QuickControlCenterScreen(
                            viewModel = viewModel,
                            onNavigate = { pushHub(it) },
                            onBack = { popHub() }
                        )
                        HubDestination.CAR_MODE -> CarModeScreen(viewModel = viewModel, onBack = { popHub() })
                        HubDestination.PERSONALIZATION -> PersonalizationStudioScreen(viewModel = viewModel, onBack = { popHub() })
                        HubDestination.PRIVACY_GUARDIAN -> PrivacyGuardianScreen(viewModel = viewModel, onBack = { popHub() })
                        HubDestination.BACKUP_AND_SYNC -> BackupAndCloudSyncScreen(viewModel = viewModel, onBack = { popHub() })
                        HubDestination.SETTINGS_DIAGNOSTICS -> DiagnosticsAndSettingsScreen(
                            viewModel = viewModel,
                            onNavigate = { pushHub(it) },
                            onBack = { popHub() }
                        )
                    }
                }
            }

            else -> {
                // Main 4-Tab Liquid Glass Shell (Music, Photos, Videos, Files)
                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(bottom = 120.dp)
                        )
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = innerPadding.calculateBottomPadding())
                        ) {
                            NoirTopHeader(
                                activeTab = activeTab,
                                isPrivateMode = settings.privateListeningMode,
                                onOpenSearch = { pushHub(HubDestination.UNIVERSAL_SEARCH) },
                                onOpenAiAssistant = { pushHub(HubDestination.AI_ASSISTANT) },
                                onOpenQuickControls = { pushHub(HubDestination.QUICK_CONTROLS) },
                                onOpenHub = { pushHub(HubDestination.HUB_HOME) },
                                onOpenSettings = { pushHub(HubDestination.SETTINGS_DIAGNOSTICS) }
                            )

                            Crossfade(
                                targetState = activeTab,
                                modifier = Modifier.weight(1f),
                                label = "primary_tab_crossfade"
                            ) { tab ->
                                when (tab) {
                                    PrimaryTab.MUSIC -> MusicTabScreen(
                                        viewModel = viewModel,
                                        hasMediaPermission = hasMediaPermission,
                                        onRequestMediaPermission = { permissionLauncher.launch(requiredPermissions) },
                                        onOpenNowPlaying = { showNowPlaying = true },
                                        onOpenCarMode = { pushHub(HubDestination.CAR_MODE) }
                                    )
                                    PrimaryTab.PHOTOS -> PhotosTabScreen(
                                        viewModel = viewModel,
                                        hasMediaPermission = hasMediaPermission,
                                        onRequestMediaPermission = { permissionLauncher.launch(requiredPermissions) },
                                        onOpenPhotoViewer = { photo, list -> activePhotoViewer = photo to list },
                                        onOpenPhotoCompare = { p1, p2 -> activePhotoCompare = p1 to p2 }
                                    )
                                    PrimaryTab.VIDEOS -> VideosTabScreen(
                                        viewModel = viewModel,
                                        hasMediaPermission = hasMediaPermission,
                                        onRequestMediaPermission = { permissionLauncher.launch(requiredPermissions) },
                                        onOpenVideoPlayer = { video, studio -> activeVideoPlayer = video to studio },
                                        onStreamOnlineVideo = { online ->
                                            val streamVideo = VideoItem(
                                                id = online.id.hashCode().toLong(),
                                                uri = online.streamUrl,
                                                title = online.title,
                                                folderName = online.sourceAttribution,
                                                filePath = online.streamUrl,
                                                mimeType = "video/mp4",
                                                durationMs = 0L,
                                                sizeBytes = 0L,
                                                width = 1280,
                                                height = 720,
                                                dateAddedSec = System.currentTimeMillis() / 1000L,
                                                isDownloaded = false
                                            )
                                            activeVideoPlayer = streamVideo to false
                                        }
                                    )
                                    PrimaryTab.FILES -> FilesTabScreen(viewModel = viewModel)
                                }
                            }
                        }

                        // Floating Now Bar + 4-Tab Liquid Glass Bottom Navigation
                        Column(
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            val progress = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()) else 0f
                            NoirNowBar(
                                track = currentTrack,
                                isPlaying = isPlaying,
                                progressFraction = progress,
                                onTogglePlay = { viewModel.togglePlayPause() },
                                onNext = { viewModel.skipNext() },
                                onOpenNowPlaying = { showNowPlaying = true }
                            )
                            if (currentTrack != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            LiquidGlassFloatingNavBar(
                                activeTab = activeTab,
                                settings = settings,
                                onSelectTab = { viewModel.selectTab(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}
