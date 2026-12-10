package com.example.noir.ui.feature.videos

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Rational
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.noir.core.database.CreativeProjectEntity
import com.example.noir.core.model.MediaType
import com.example.noir.core.model.SubtitleCue
import com.example.noir.core.model.VideoItem
import com.example.noir.ui.NoirEcosystemViewModel
import com.example.noir.ui.components.LiquidGlassCard
import com.example.noir.ui.feature.music.formatDurationMs
import com.example.noir.ui.theme.LocalNoirGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerFullScreen(
    video: VideoItem,
    startInStudio: Boolean,
    viewModel: NoirEcosystemViewModel,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val glass = LocalNoirGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsState()

    var showStudio by remember { mutableStateOf(startInStudio) }
    if (showStudio) {
        VideoStudioEditorModal(
            video = video,
            viewModel = viewModel,
            onDismiss = {
                if (startInStudio) onDismiss() else showStudio = false
            }
        )
        return
    }

    val player = remember(video.uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(video.uri))
            prepare()
            if (settings.resumeVideoPlayback && video.lastPositionMs > 1500L) {
                seekTo(video.lastPositionMs)
            }
            playWhenReady = true
        }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var totalDurMs by remember { mutableLongStateOf(video.durationMs.coerceAtLeast(1L)) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var abStartMs by remember { mutableStateOf<Long?>(null) }
    var abEndMs by remember { mutableStateOf<Long?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var gestureBanner by remember { mutableStateOf<String?>(null) }
    var showInfoDialog by remember { mutableStateOf(false) }

    // Subtitle State
    var subtitleCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var subtitleOffsetMs by remember { mutableLongStateOf(0L) }
    var showSubtitleDialog by remember { mutableStateOf(false) }

    val srtPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val parsed = parseSrtOrVtt(raw)
                withContext(Dispatchers.Main) {
                    subtitleCues = parsed
                    viewModel.showBanner("Loaded ${parsed.size} subtitle cue(s)")
                }
            }
        }
    }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    DisposableEffect(player) {
        onDispose {
            viewModel.saveVideoProgress(video, player.currentPosition, player.duration.coerceAtLeast(1L), 1000L)
            player.release()
        }
    }

    LaunchedEffect(player) {
        while (true) {
            delay(400L)
            isPlaying = player.isPlaying
            currentPosMs = player.currentPosition.coerceAtLeast(0L)
            if (player.duration > 0L) totalDurMs = player.duration
            val a = abStartMs
            val b = abEndMs
            if (a != null && b != null && b > a && currentPosMs >= b) {
                player.seekTo(a)
            }
            if (player.isPlaying && currentPosMs % 4000L < 450L) {
                viewModel.saveVideoProgress(video, currentPosMs, totalDurMs, 400L)
            }
        }
    }

    val activeSubtitle = remember(subtitleCues, currentPosMs, subtitleOffsetMs) {
        val adj = currentPosMs + subtitleOffsetMs
        subtitleCues.firstOrNull { adj in it.startMs..it.endMs }?.text
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    this.player = player
                    this.resizeMode = resizeMode
                }
            },
            update = { view ->
                view.player = player
                view.resizeMode = resizeMode
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(video.uri) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = {
                            if (player.isPlaying) player.pause() else player.play()
                        },
                        onLongPress = {
                            speed = 2.0f
                            player.playbackParameters = PlaybackParameters(2.0f)
                            gestureBanner = "2.0x Boost"
                        }
                    )
                }
                .pointerInput(video.uri) {
                    var dragX = 0f
                    var dragY = 0f
                    var startX = 0f
                    detectDragGestures(
                        onDragStart = { offset ->
                            startX = offset.x
                            dragX = 0f; dragY = 0f
                        },
                        onDragEnd = {
                            if (kotlin.math.abs(dragX) > kotlin.math.abs(dragY) && kotlin.math.abs(dragX) > 60f) {
                                val deltaMs = (dragX * 45f).toLong()
                                val target = (player.currentPosition + deltaMs).coerceIn(0L, totalDurMs)
                                player.seekTo(target)
                                gestureBanner = "Seek ${formatDurationMs(target)}"
                            } else if (kotlin.math.abs(dragY) > 60f) {
                                if (startX < size.width / 2f) {
                                    // Brightness adjust on Activity window
                                    val act = context as? Activity
                                    act?.window?.let { win ->
                                        val lp = win.attributes
                                        val cur = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                                        val next = (cur - dragY / 1000f).coerceIn(0.05f, 1.0f)
                                        lp.screenBrightness = next
                                        win.attributes = lp
                                        gestureBanner = "Brightness ${(next * 100).toInt()}%"
                                    }
                                } else {
                                    val dir = if (dragY < 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                                    audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
                                    gestureBanner = if (dragY < 0) "Volume +" else "Volume -"
                                }
                            }
                        },
                        onDrag = { _, dragAmount ->
                            dragX += dragAmount.x
                            dragY += dragAmount.y
                        }
                    )
                }
        )

        // Subtitles Overlay
        if (!activeSubtitle.isNullOrBlank()) {
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (controlsVisible) 185.dp else 36.dp, start = 24.dp, end = 24.dp)
            ) {
                Text(
                    text = activeSubtitle,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Gesture Feedback Chip
        gestureBanner?.let { msg ->
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = CircleShape,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(msg, color = glass.accentPrimary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }

        if (controlsVisible) {
            // Top Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Close, contentDescription = "Close Video", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(video.title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
                    Text("${video.resolutionTier} • ${video.codecInfo}", style = MaterialTheme.typography.labelSmall, color = glass.accentPrimary)
                }
                Row {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        IconButton(onClick = {
                            val act = context as? Activity
                            if (act != null) {
                                val params = PictureInPictureParams.Builder()
                                    .setAspectRatio(Rational(16, 9))
                                    .build()
                                act.enterPictureInPictureMode(params)
                            }
                        }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White)
                        }
                    }
                    IconButton(onClick = { showSubtitleDialog = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.ClosedCaption, contentDescription = "Subtitles", tint = Color.White)
                    }
                    IconButton(onClick = { showStudio = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.ContentCut, contentDescription = "Open Video Studio", tint = glass.accentPrimary)
                    }
                    IconButton(onClick = { showInfoDialog = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.Info, contentDescription = "Video Codec Info", tint = Color.White)
                    }
                }
            }

            // Bottom Liquid Glass Transport & Pro Tools
            LiquidGlassCard(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
                padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Slider(
                    value = currentPosMs.coerceIn(0L, totalDurMs).toFloat(),
                    onValueChange = { player.seekTo(it.toLong()) },
                    valueRange = 0f..totalDurMs.toFloat()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatDurationMs(currentPosMs), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                    if (abStartMs != null) {
                        Text(
                            "A-B: ${formatDurationMs(abStartMs!!)} → ${abEndMs?.let { formatDurationMs(it) } ?: "Set B"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentPrimary
                        )
                    }
                    Text(formatDurationMs(totalDurMs), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { player.seekTo((currentPosMs - 10_000L).coerceAtLeast(0L)) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.Replay10, contentDescription = "-10s", tint = glass.textPrimary)
                    }
                    IconButton(onClick = { player.seekTo((currentPosMs - 33L).coerceAtLeast(0L)); player.pause() }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous Frame", tint = glass.textPrimary)
                    }
                    Surface(
                        shape = CircleShape,
                        color = glass.accentPrimary,
                        modifier = Modifier.size(52.dp).clickable { if (player.isPlaying) player.pause() else player.play() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play/Pause", tint = Color(0xFF061018))
                        }
                    }
                    IconButton(onClick = { player.seekTo((currentPosMs + 33L).coerceAtMost(totalDurMs)); player.pause() }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next Frame", tint = glass.textPrimary)
                    }
                    IconButton(onClick = { player.seekTo((currentPosMs + 10_000L).coerceAtMost(totalDurMs)) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.Forward10, contentDescription = "+10s", tint = glass.textPrimary)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        val next = when {
                            speed < 0.9f -> 1.0f
                            speed < 1.2f -> 1.25f
                            speed < 1.45f -> 1.5f
                            speed < 1.9f -> 2.0f
                            else -> 0.5f
                        }
                        speed = next
                        player.playbackParameters = PlaybackParameters(next)
                    }) {
                        Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${speed}x")
                    }
                    TextButton(onClick = {
                        resizeMode = when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    }) {
                        Icon(Icons.Default.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            when (resizeMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Fill"
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"
                                else -> "Fit"
                            }
                        )
                    }
                    TextButton(onClick = {
                        when {
                            abStartMs == null -> abStartMs = currentPosMs
                            abEndMs == null -> abEndMs = currentPosMs.coerceAtLeast(abStartMs!! + 500L)
                            else -> { abStartMs = null; abEndMs = null }
                        }
                    }) {
                        Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (abStartMs == null) "A-B" else if (abEndMs == null) "Set B" else "Clear A-B")
                    }
                    TextButton(onClick = {
                        scope.launch(Dispatchers.IO) {
                            val ret = MediaMetadataRetriever()
                            try {
                                ret.setDataSource(context, Uri.parse(video.uri))
                                val bmp = ret.getFrameAtTime(currentPosMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                                if (bmp != null) {
                                    val dir = viewModel.fileEngine.getAppWorkspaceDir("VideoCaptures")
                                    viewModel.editorEngine.saveBitmapExport(bmp, dir, "frame_${video.title}_${currentPosMs}")
                                    viewModel.showBanner("Captured screenshot to VideoCaptures")
                                }
                            } catch (e: Exception) {
                                viewModel.showBanner("Capture failed: ${e.localizedMessage}")
                            } finally {
                                try { ret.release() } catch (_: Exception) {}
                            }
                        }
                    }) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Snap")
                    }
                    TextButton(onClick = {
                        viewModel.addBookmark(MediaType.VIDEO, video.title, video.uri, currentPosMs, "Video timestamp bookmark")
                    }) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Bookmark")
                    }
                    TextButton(onClick = {
                        scope.launch {
                            val dir = viewModel.fileEngine.getAppWorkspaceDir("AudioExtracts")
                            val outFile = File(dir, "${video.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}_audio.m4a")
                            viewModel.editorEngine.trimOrExtractAudio(Uri.parse(video.uri), outFile, 0L, totalDurMs, audioOnly = true)
                                .onSuccess { viewModel.showBanner("Extracted audio to AudioExtracts/${it.name}") }
                                .onFailure { viewModel.showBanner("Extraction failed: ${it.localizedMessage}") }
                        }
                    }) {
                        Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("To Audio")
                    }
                }
            }
        }
    }

    if (showSubtitleDialog) {
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            title = { Text("Subtitles (.SRT / .VTT)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { srtPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Load Subtitle File")
                    }
                    Text("Sync Offset: ${subtitleOffsetMs} ms", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = subtitleOffsetMs.toFloat(),
                        onValueChange = { subtitleOffsetMs = it.toLong() },
                        valueRange = -3000f..3000f
                    )
                    Text("Loaded cues: ${subtitleCues.size}", style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { TextButton(onClick = { showSubtitleDialog = false }) { Text("Done") } }
        )
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("Video Stream & Hardware Info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Title: ${video.title}")
                    Text("Resolution: ${video.width} × ${video.height} (${video.resolutionTier})")
                    Text("Duration: ${formatDurationMs(totalDurMs)}")
                    Text("Size: ${video.sizeBytes / (1024 * 1024)} MB")
                    Text("MIME: ${video.mimeType}")
                    Text("Hardware Decoder Note: ExoPlayer delegates to device MediaCodec hardware decoders (up to 4K/8K depending on SoC support).")
                }
            },
            confirmButton = { TextButton(onClick = { showInfoDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
fun VideoStudioEditorModal(
    video: VideoItem,
    viewModel: NoirEcosystemViewModel,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val glass = LocalNoirGlass.current
    val scope = rememberCoroutineScope()

    val maxSec = (video.durationMs / 1000f).coerceAtLeast(5f)
    var trimStartSec by remember { mutableFloatStateOf(0f) }
    var trimEndSec by remember { mutableFloatStateOf(maxSec) }
    var overlayTitle by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Standard") }
    var storyboard by remember { mutableStateOf<List<Pair<Long, Bitmap>>>(emptyList()) }
    var loadingStoryboard by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }

    LaunchedEffect(video.uri) {
        loadingStoryboard = true
        viewModel.editorEngine.generateVideoStoryboard(Uri.parse(video.uri), 8)
            .onSuccess { storyboard = it }
        loadingStoryboard = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(glass.backgroundTop)
            .statusBarsPadding()
            .padding(14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Default.Close, contentDescription = "Close Video Studio", tint = glass.textPrimary)
            }
            Text("NOIR Video Studio & Storyboard", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
            Spacer(Modifier.width(48.dp))
        }

        LiquidGlassCard {
            Text("Video Storyboard Frame Timeline", style = MaterialTheme.typography.titleMedium, color = glass.accentPrimary)
            Spacer(Modifier.height(6.dp))
            if (loadingStoryboard) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            } else if (storyboard.isEmpty()) {
                Text("Storyboard frames unavailable for remote/unsupported stream.", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(storyboard) { (tsMs, bmp) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                trimStartSec = (tsMs / 1000f).coerceAtMost(trimEndSec - 0.5f)
                                viewModel.showBanner("Set trim start to ${formatDurationMs(tsMs)}")
                            }
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Frame ${formatDurationMs(tsMs)}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(width = 120.dp, height = 68.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Text(formatDurationMs(tsMs), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                        }
                    }
                }
            }
        }

        LiquidGlassCard {
            Text("Timeline Trim & Non-Destructive Muxer Export", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text("Trim Range: ${trimStartSec.toInt()}s → ${trimEndSec.toInt()}s (of ${maxSec.toInt()}s)", style = MaterialTheme.typography.labelMedium, color = glass.accentPrimary)
            Slider(value = trimStartSec, onValueChange = { trimStartSec = it.coerceAtMost(trimEndSec - 1f) }, valueRange = 0f..maxSec)
            Slider(value = trimEndSec, onValueChange = { trimEndSec = it.coerceAtLeast(trimStartSec + 1f) }, valueRange = 0f..maxSec)

            OutlinedTextField(value = overlayTitle, onValueChange = { overlayTitle = it }, label = { Text("Project Title / Note Overlay") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Standard", "Obsidian Contrast", "Cinema Warm", "Noir Mono").forEach { f ->
                    FilterChip(selected = selectedFilter == f, onClick = { selectedFilter = f }, label = { Text(f) })
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !exporting,
                    onClick = {
                        exporting = true
                        scope.launch {
                            val dir = viewModel.fileEngine.getAppWorkspaceDir("VideoExports")
                            val outFile = File(dir, "trim_${video.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}.mp4")
                            val res = viewModel.editorEngine.trimOrExtractAudio(
                                sourceUri = Uri.parse(video.uri),
                                outputFile = outFile,
                                startMs = (trimStartSec * 1000).toLong(),
                                endMs = (trimEndSec * 1000).toLong(),
                                audioOnly = false
                            )
                            exporting = false
                            res.onSuccess { viewModel.showBanner("Exported MP4 clip to VideoExports/${it.name}") }
                                .onFailure { viewModel.showBanner("Export failed: ${it.localizedMessage}") }
                        }
                    },
                    modifier = Modifier.testTag("export_trimmed_video_btn")
                ) {
                    if (exporting) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("Export Trimmed MP4")
                }
                OutlinedButton(
                    enabled = !exporting,
                    onClick = {
                        exporting = true
                        scope.launch {
                            val dir = viewModel.fileEngine.getAppWorkspaceDir("AudioExtracts")
                            val outFile = File(dir, "${video.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}.m4a")
                            val res = viewModel.editorEngine.trimOrExtractAudio(
                                sourceUri = Uri.parse(video.uri),
                                outputFile = outFile,
                                startMs = (trimStartSec * 1000).toLong(),
                                endMs = (trimEndSec * 1000).toLong(),
                                audioOnly = true
                            )
                            exporting = false
                            res.onSuccess { viewModel.showBanner("Extracted M4A audio to AudioExtracts/${it.name}") }
                                .onFailure { viewModel.showBanner("Extract failed: ${it.localizedMessage}") }
                        }
                    }
                ) { Text("Extract Audio") }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = {
                scope.launch {
                    viewModel.dao.upsertCreativeProject(
                        CreativeProjectEntity(
                            projectType = "VIDEO",
                            title = overlayTitle.ifBlank { "${video.title} Edit" },
                            sourceUri = video.uri,
                            notes = "Filter: $selectedFilter | Trim: ${trimStartSec.toInt()}s-${trimEndSec.toInt()}s"
                        )
                    )
                    viewModel.showBanner("Saved project draft to Creative Workspace")
                }
            }) { Text("Save Project Draft") }
        }
    }
}

private fun parseSrtOrVtt(raw: String): List<SubtitleCue> {
    val cues = mutableListOf<SubtitleCue>()
    val blocks = raw.replace("\r\n", "\n").split(Regex("\n\n+"))
    val timeRegex = Regex("""(\d{2}:)?(\d{2}):(\d{2})[.,](\d{3})\s*-->\s*(\d{2}:)?(\d{2}):(\d{2})[.,](\d{3})""")
    blocks.forEachIndexed { idx, block ->
        val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val timeLineIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
        if (timeLineIdx >= 0) {
            val match = timeRegex.find(lines[timeLineIdx])!!
            fun toMs(hStr: String, mStr: String, sStr: String, msStr: String): Long {
                val h = hStr.removeSuffix(":").toLongOrNull() ?: 0L
                val m = mStr.toLongOrNull() ?: 0L
                val s = sStr.toLongOrNull() ?: 0L
                val ms = msStr.toLongOrNull() ?: 0L
                return ((h * 3600 + m * 60 + s) * 1000L) + ms
            }
            val start = toMs(match.groupValues[1], match.groupValues[2], match.groupValues[3], match.groupValues[4])
            val end = toMs(match.groupValues[5], match.groupValues[6], match.groupValues[7], match.groupValues[8])
            val text = lines.drop(timeLineIdx + 1).joinToString("\n")
            if (text.isNotBlank()) cues += SubtitleCue(idx + 1, start, end, text)
        }
    }
    return cues
}
