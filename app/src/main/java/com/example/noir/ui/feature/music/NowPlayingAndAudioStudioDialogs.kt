package com.example.noir.ui.feature.music

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.audiofx.PresetReverb
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.noir.core.database.MusicStatsEntity
import com.example.noir.core.media.NoirPlaybackService
import com.example.noir.core.model.AudioTrack
import com.example.noir.core.model.MediaType
import com.example.noir.core.model.RepeatModeState
import com.example.noir.core.model.VisualizerStyle
import com.example.noir.ui.CoverGenUiState
import com.example.noir.ui.NoirEcosystemViewModel
import com.example.noir.ui.components.LiquidGlassCard
import com.example.noir.ui.theme.LocalNoirGlass
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NowPlayingFullScreen(
    viewModel: NoirEcosystemViewModel,
    onDismiss: () -> Unit,
    onOpenCarMode: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val glass = LocalNoirGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val track by viewModel.currentTrack.collectAsState()
    val queue by viewModel.queue.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val positionMs by viewModel.playbackPositionMs.collectAsState()
    val durationMs by viewModel.playbackDurationMs.collectAsState()
    val shuffle by viewModel.shuffleEnabled.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val speed by viewModel.playbackSpeed.collectAsState()
    val sleepTimerSec by viewModel.sleepTimerSec.collectAsState()
    val lyrics by viewModel.lyricsLines.collectAsState()
    val lyricsSource by viewModel.lyricsSource.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var visualizerStyle by remember { mutableStateOf(VisualizerStyle.SPECTRUM_BARS) }
    var showLyricsPane by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showEqDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showLyricsImportDialog by remember { mutableStateOf(false) }
    var lyricFontScale by remember { mutableFloatStateOf(1.0f) }

    val activeTrack = track
    if (activeTrack == null) {
        onDismiss()
        return
    }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var gestureHint by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        glass.backgroundTop,
                        glass.accentPrimary.copy(alpha = 0.14f),
                        glass.backgroundBottom
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_close")) {
                    Icon(Icons.Default.Close, contentDescription = "Close Now Playing", tint = glass.textPrimary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("NOW PLAYING", style = MaterialTheme.typography.labelMedium, color = glass.accentPrimary)
                    if (sleepTimerSec > 0) {
                        Text("Sleep in ${sleepTimerSec / 60}m ${sleepTimerSec % 60}s", style = MaterialTheme.typography.labelSmall, color = glass.accentSecondary)
                    }
                }
                Row {
                    IconButton(onClick = {
                        viewModel.addBookmark(MediaType.MUSIC, activeTrack.title, activeTrack.uri, positionMs, "Track moment")
                    }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = "Bookmark Moment", tint = glass.textPrimary)
                    }
                    IconButton(onClick = onOpenCarMode, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.DirectionsCar, contentDescription = "Car Mode", tint = glass.accentPrimary)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            if (showLyricsPane) {
                // Karaoke & Lyrics View
                LiquidGlassCard(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(lyricsSource ?: "Lyrics", style = MaterialTheme.typography.labelMedium, color = glass.accentPrimary)
                        Row {
                            TextButton(onClick = { lyricFontScale = if (lyricFontScale > 1.25f) 0.9f else lyricFontScale + 0.15f }) {
                                Text("Aa")
                            }
                            TextButton(onClick = { showLyricsImportDialog = true }) {
                                Text("Import/Edit")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (lyrics.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("No synced lyrics available offline or online.", color = glass.textSecondary, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = { showLyricsImportDialog = true }) { Text("Paste / Import .LRC Lyrics") }
                            }
                        }
                    } else {
                        val activeIdx = remember(lyrics, positionMs) {
                            lyrics.indexOfLast { it.timeMs in 0..positionMs }
                        }
                        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(lyrics) { idx, line ->
                                val isCurrent = idx == activeIdx
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = MaterialTheme.typography.titleMedium.fontSize * lyricFontScale,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isCurrent) glass.accentPrimary else glass.textSecondary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = line.timeMs >= 0L) { viewModel.seekTo(line.timeMs) }
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Gesture-Enabled Artwork + Live Music Visualizer
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(settings.musicGesture) {
                            detectTapGestures(
                                onDoubleTap = {
                                    viewModel.togglePlayPause()
                                    gestureHint = if (isPlaying) "Paused" else "Playing"
                                },
                                onLongPress = { showEqDialog = true }
                            )
                        }
                        .pointerInput(settings.musicGesture) {
                            var dragX = 0f
                            var dragY = 0f
                            detectDragGestures(
                                onDragEnd = {
                                    if (kotlin.math.abs(dragX) > kotlin.math.abs(dragY) && kotlin.math.abs(dragX) > 70f) {
                                        if (dragX < 0) {
                                            viewModel.skipNext()
                                            gestureHint = "Next Track"
                                        } else {
                                            viewModel.skipPrevious()
                                            gestureHint = "Previous Track"
                                        }
                                    } else if (kotlin.math.abs(dragY) > 70f) {
                                        val dir = if (dragY < 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                                        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
                                        gestureHint = if (dragY < 0) "Volume +" else "Volume -"
                                    }
                                    dragX = 0f; dragY = 0f
                                },
                                onDrag = { _, dragAmount ->
                                    dragX += dragAmount.x
                                    dragY += dragAmount.y
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(28.dp))
                                .background(glass.glassElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!activeTrack.albumArtUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = activeTrack.albumArtUri,
                                    contentDescription = activeTrack.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = glass.accentPrimary, modifier = Modifier.size(84.dp))
                            }
                            gestureHint?.let { hint ->
                                Surface(color = glass.backgroundTop.copy(alpha = 0.78f), shape = CircleShape) {
                                    Text(hint, color = glass.accentPrimary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        // Visualizer Style Switcher & Canvas
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            VisualizerStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = visualizerStyle == st,
                                    onClick = { visualizerStyle = st },
                                    label = { Text(st.name.lowercase().replace("_", " ").replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        NoirLiveMusicVisualizer(
                            style = visualizerStyle,
                            isPlaying = isPlaying && !settings.reducedMotion,
                            accentPrimary = glass.accentPrimary,
                            accentSecondary = glass.accentSecondary,
                            modifier = Modifier.fillMaxWidth().height(54.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Track Metadata & Favourite
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(activeTrack.title, style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${activeTrack.artist} • ${activeTrack.album}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { viewModel.toggleTrackFavourite(activeTrack) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        if (activeTrack.isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favourite",
                        tint = if (activeTrack.isFavourite) glass.accentSecondary else glass.textSecondary
                    )
                }
            }

            // Seek Slider
            val safeDuration = durationMs.coerceAtLeast(1L).toFloat()
            Slider(
                value = positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat(),
                onValueChange = { viewModel.seekTo(it.toLong()) },
                valueRange = 0f..safeDuration
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDurationMs(positionMs), style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
                Text(formatDurationMs(durationMs), style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
            }

            // Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.toggleShuffle() }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Shuffle, contentDescription = "Shuffle", tint = if (shuffle) glass.accentPrimary else glass.textSecondary)
                }
                IconButton(onClick = { viewModel.skipPrevious() }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = glass.textPrimary, modifier = Modifier.size(34.dp))
                }
                Surface(
                    shape = CircleShape,
                    color = glass.accentPrimary,
                    modifier = Modifier.size(64.dp).clickable { viewModel.togglePlayPause() }.testTag("now_playing_play_pause")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = Color(0xFF061018),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                IconButton(onClick = { viewModel.skipNext() }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = glass.textPrimary, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { viewModel.cycleRepeatMode() }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        if (repeatMode == RepeatModeState.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (repeatMode != RepeatModeState.OFF) glass.accentPrimary else glass.textSecondary
                    )
                }
            }

            // Secondary Action Strip: Speed, Lyrics, Equalizer, Sleep Timer, Queue
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(onClick = {
                    val next = when {
                        speed < 0.9f -> 1.0f
                        speed < 1.2f -> 1.25f
                        speed < 1.45f -> 1.5f
                        speed < 1.9f -> 2.0f
                        else -> 0.75f
                    }
                    viewModel.setPlaybackSpeed(next)
                }) {
                    Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${speed}x")
                }
                TextButton(onClick = { showLyricsPane = !showLyricsPane }) {
                    Icon(Icons.Default.Lyrics, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Lyrics")
                }
                TextButton(onClick = { showEqDialog = true }) {
                    Icon(Icons.Default.Equalizer, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("EQ Lab")
                }
                TextButton(onClick = { showSleepDialog = true }) {
                    Icon(Icons.Default.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sleep")
                }
                TextButton(onClick = { showQueueSheet = true }) {
                    Icon(Icons.Default.QueueMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Queue (${queue.size})")
                }
            }
        }
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Sleep Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Turn Off", 10 to "10 Minutes", 15 to "15 Minutes", 30 to "30 Minutes", 60 to "60 Minutes").forEach { (mins, label) ->
                        OutlinedButton(onClick = {
                            viewModel.startSleepTimer(mins)
                            showSleepDialog = false
                        }, modifier = Modifier.fillMaxWidth()) { Text(label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepDialog = false }) { Text("Close") } }
        )
    }

    if (showQueueSheet) {
        AlertDialog(
            onDismissRequest = { showQueueSheet = false },
            title = { Text("Up Next Queue (${queue.size})") },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(queue) { idx, qTrack ->
                        LiquidGlassCard(
                            onClick = {
                                viewModel.playTrack(qTrack, queue)
                                showQueueSheet = false
                            },
                            padding = PaddingValues(10.dp)
                        ) {
                            Text("${idx + 1}. ${qTrack.title}", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(qTrack.artist, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary, maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showQueueSheet = false }) { Text("Done") } }
        )
    }

    if (showEqDialog) {
        AlertDialog(
            onDismissRequest = { showEqDialog = false },
            title = { Text("Audio Effects & Equalizer") },
            text = {
                Box(modifier = Modifier.height(380.dp).verticalScroll(rememberScrollState())) {
                    AudioLabPanel(viewModel = viewModel)
                }
            },
            confirmButton = { Button(onClick = { showEqDialog = false }) { Text("Done") } }
        )
    }

    if (showLyricsImportDialog) {
        var text by remember { mutableStateOf(lyrics.joinToString("\n") { if (it.timeMs >= 0) "[${formatDurationMs(it.timeMs)}.00]${it.text}" else it.text }) }
        AlertDialog(
            onDismissRequest = { showLyricsImportDialog = false },
            title = { Text("Import / Edit Lyrics (.LRC or Plain)") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    placeholder = { Text("[00:12.00]Paste LRC or lyrics...") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveCustomLyrics(activeTrack, text)
                    showLyricsImportDialog = false
                }) { Text("Save Offline") }
            },
            dismissButton = { TextButton(onClick = { showLyricsImportDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun NoirLiveMusicVisualizer(
    style: VisualizerStyle,
    isPlaying: Boolean,
    accentPrimary: Color,
    accentSecondary: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "visualizer")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "viz_phase"
    )
    val effectivePhase = if (isPlaying) phase else 0.4f

    Canvas(modifier = modifier) {
        when (style) {
            VisualizerStyle.SPECTRUM_BARS -> {
                val barCount = 24
                val gap = 4.dp.toPx()
                val barWidth = (size.width - gap * (barCount - 1)) / barCount
                for (i in 0 until barCount) {
                    val amp = if (isPlaying) (0.25f + 0.72f * kotlin.math.abs(sin(effectivePhase + i * 0.45f))) else 0.16f
                    val h = size.height * amp
                    drawRect(
                        brush = Brush.verticalGradient(listOf(accentPrimary, accentSecondary)),
                        topLeft = Offset(i * (barWidth + gap), size.height - h),
                        size = Size(barWidth, h)
                    )
                }
            }
            VisualizerStyle.WAVEFORM -> {
                val path = Path()
                val steps = 64
                val stepX = size.width / steps
                path.moveTo(0f, size.height / 2f)
                for (i in 0..steps) {
                    val y = size.height / 2f + sin(effectivePhase * 2f + i * 0.35f) * (size.height * (if (isPlaying) 0.42f else 0.08f))
                    path.lineTo(i * stepX, y)
                }
                drawPath(path, color = accentPrimary, style = Stroke(width = 3.dp.toPx()))
            }
            VisualizerStyle.CIRCULAR -> {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseR = size.height * 0.28f
                val spokes = 28
                for (i in 0 until spokes) {
                    val angle = (i.toFloat() / spokes) * 6.28318f
                    val len = baseR + (if (isPlaying) 14f * kotlin.math.abs(sin(effectivePhase + i * 0.6f)) else 3f)
                    drawLine(
                        color = if (i % 2 == 0) accentPrimary else accentSecondary,
                        start = Offset(center.x + cos(angle) * baseR * 0.6f, center.y + sin(angle) * baseR * 0.6f),
                        end = Offset(center.x + cos(angle) * len, center.y + sin(angle) * len),
                        strokeWidth = 3f
                    )
                }
            }
            VisualizerStyle.PARTICLES -> {
                val count = 26
                for (i in 0 until count) {
                    val x = (i.toFloat() / count) * size.width + 8f
                    val y = size.height / 2f + cos(effectivePhase + i * 0.7f) * (size.height * 0.36f)
                    val r = if (isPlaying) 3.dp.toPx() + 2.dp.toPx() * kotlin.math.abs(sin(effectivePhase + i)) else 2.dp.toPx()
                    drawCircle(color = if (i % 2 == 0) accentPrimary else accentSecondary, radius = r, center = Offset(x, y))
                }
            }
        }
    }
}

@Composable
fun AudioLabPanel(
    viewModel: NoirEcosystemViewModel,
    modifier: Modifier = Modifier
) {
    val glass = LocalNoirGlass.current
    val labState by viewModel.audioLabState.collectAsState()
    val fx = NoirPlaybackService.effectsController

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiquidGlassCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hardware Equalizer", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text(
                        if (labState.attachedSessionId == 0) "Start playing a track to attach audio session"
                        else if (labState.equalizerSupported) "Active on Session #${labState.attachedSessionId}"
                        else "Device hardware EQ unavailable on this stream",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }
                Switch(
                    checked = labState.equalizerEnabled,
                    onCheckedChange = { fx.setEqualizerEnabled(it) },
                    modifier = Modifier.testTag("eq_master_switch")
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                labState.presets.forEachIndexed { idx, name ->
                    FilterChip(
                        selected = labState.selectedPresetIndex == idx,
                        onClick = { fx.selectPreset(idx) },
                        label = { Text(name) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            labState.bandFrequenciesHz.forEachIndexed { idx, freq ->
                val level = labState.bandLevelsMb.getOrElse(idx) { 0 }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${freq}Hz", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary, modifier = Modifier.width(62.dp))
                    Slider(
                        value = level.toFloat(),
                        onValueChange = { fx.setBandLevel(idx, it.toInt()) },
                        valueRange = labState.bandMinLevelMb.toFloat()..labState.bandMaxLevelMb.toFloat(),
                        modifier = Modifier.weight(1f)
                    )
                    Text("${level / 100}dB", style = MaterialTheme.typography.labelSmall, color = glass.accentPrimary, modifier = Modifier.width(42.dp))
                }
            }
        }

        LiquidGlassCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Bass Boost (${labState.bassStrength / 10}%)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Switch(checked = labState.bassBoostEnabled, onCheckedChange = { fx.setBassBoost(it, labState.bassStrength) })
            }
            Slider(
                value = labState.bassStrength.toFloat(),
                onValueChange = { fx.setBassBoost(labState.bassBoostEnabled, it.toInt()) },
                valueRange = 0f..1000f
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("3D Virtualizer & Surround (${labState.virtualizerStrength / 10}%)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Switch(checked = labState.virtualizerEnabled, onCheckedChange = { fx.setVirtualizer(it, labState.virtualizerStrength) })
            }
            Slider(
                value = labState.virtualizerStrength.toFloat(),
                onValueChange = { fx.setVirtualizer(labState.virtualizerEnabled, it.toInt()) },
                valueRange = 0f..1000f
            )
        }

        LiquidGlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Headphones, contentDescription = null, tint = glass.accentPrimary)
                Spacer(Modifier.width(8.dp))
                Text("Headphone & Acoustic Stage", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Studio Reference", "IEM Clarity", "Bass Headphone", "3D Spatial Stage").forEach { prof ->
                    FilterChip(
                        selected = labState.headphoneProfile == prof,
                        onClick = { fx.setHeadphoneProfile(prof) },
                        label = { Text(prof) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    PresetReverb.PRESET_NONE.toInt() to "No Reverb",
                    PresetReverb.PRESET_SMALLROOM.toInt() to "Studio Room",
                    PresetReverb.PRESET_MEDIUMHALL.toInt() to "Concert Hall",
                    PresetReverb.PRESET_LARGEHALL.toInt() to "Arena"
                ).forEach { (preset, label) ->
                    FilterChip(
                        selected = labState.reverbEnabled && labState.reverbPreset == preset,
                        onClick = { fx.setReverb(preset != PresetReverb.PRESET_NONE.toInt(), preset) },
                        label = { Text(label) }
                    )
                }
            }
        }
        Spacer(Modifier.height(160.dp))
    }
}

@Composable
fun AudioStudioPanel(
    viewModel: NoirEcosystemViewModel,
    tracks: List<AudioTrack>,
    currentTrack: AudioTrack?,
    modifier: Modifier = Modifier
) {
    val glass = LocalNoirGlass.current
    val scope = rememberCoroutineScope()
    val analysis by viewModel.audioAnalysisReport.collectAsState()
    val coverState by viewModel.coverGenState.collectAsState()

    val targetTrack = currentTrack ?: tracks.firstOrNull()
    var trimStartSec by remember(targetTrack?.uri) { mutableFloatStateOf(0f) }
    val maxSec = ((targetTrack?.durationMs ?: 60_000L) / 1000f).coerceAtLeast(10f)
    var trimEndSec by remember(targetTrack?.uri) { mutableFloatStateOf(maxSec.coerceAtMost(30f)) }
    var exportName by remember(targetTrack?.uri) { mutableStateOf("${targetTrack?.title ?: "noir_mix"}_cut") }
    var outputFormat by remember { mutableStateOf("M4A (AAC)") }
    var isExporting by remember { mutableStateOf(false) }

    var coverPrompt by remember { mutableStateOf("Dark obsidian neon cybernetic vinyl cover art, atmospheric mist, ultra detailed") }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Non-Destructive Audio Trim / Cut & Export Studio
        LiquidGlassCard {
            Text("Audio Editing Studio (Non-Destructive)", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                targetTrack?.let { "Target: ${it.title} (${formatDurationMs(it.durationMs)})" } ?: "Select or play a local audio track to edit",
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )
            if (targetTrack != null) {
                Spacer(Modifier.height(10.dp))
                Text("Trim Start: ${trimStartSec.toInt()}s  •  Trim End: ${trimEndSec.toInt()}s", style = MaterialTheme.typography.labelMedium, color = glass.accentPrimary)
                Slider(value = trimStartSec, onValueChange = { trimStartSec = it.coerceAtMost(trimEndSec - 1f) }, valueRange = 0f..maxSec)
                Slider(value = trimEndSec, onValueChange = { trimEndSec = it.coerceAtLeast(trimStartSec + 1f) }, valueRange = 0f..maxSec)
                OutlinedTextField(value = exportName, onValueChange = { exportName = it }, label = { Text("Export File Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("M4A (AAC)", "Ringtone Clip").forEach { fmt ->
                        FilterChip(selected = outputFormat == fmt, onClick = { outputFormat = fmt }, label = { Text(fmt) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !isExporting,
                        onClick = {
                            isExporting = true
                            scope.launch {
                                val outDir = viewModel.fileEngine.getAppWorkspaceDir("AudioExports")
                                val outFile = File(outDir, "${exportName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}.m4a")
                                val res = viewModel.editorEngine.trimOrExtractAudio(
                                    sourceUri = Uri.parse(targetTrack.uri),
                                    outputFile = outFile,
                                    startMs = (trimStartSec * 1000).toLong(),
                                    endMs = (trimEndSec * 1000).toLong(),
                                    audioOnly = true
                                )
                                isExporting = false
                                res.onSuccess { viewModel.showBanner("Exported trimmed clip to AudioExports/${it.name}") }
                                    .onFailure { viewModel.showBanner("Trim failed: ${it.localizedMessage}") }
                            }
                        }
                    ) {
                        if (isExporting) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Text("Export Trimmed Audio")
                    }
                    OutlinedButton(onClick = { viewModel.analyzeTrackAudio(targetTrack) }) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Analyze dBFS")
                    }
                }
            }
        }

        // Real Waveform & Spectrum Analysis Report
        analysis?.let { rep ->
            LiquidGlassCard {
                Text("Audio Waveform & Spectrum Analyzer", style = MaterialTheme.typography.titleMedium, color = glass.accentPrimary)
                Spacer(Modifier.height(6.dp))
                Text("${rep.title} • ${rep.sampleRateHz}Hz • ${rep.channels}ch • ${rep.bitrateKbps}kbps", style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
                Text(
                    "Peak: ${"%.1f".format(rep.peakDb)} dBFS  |  RMS: ${"%.1f".format(rep.rmsDb)} dBFS  |  Clip: ${rep.clippingSamples}  |  Silence frames: ${rep.silenceSegments}",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    val count = rep.waveformSamples.size.coerceAtLeast(1)
                    val w = size.width / count
                    rep.waveformSamples.forEachIndexed { idx, amp ->
                        val h = (size.height * amp).coerceAtLeast(4f)
                        drawRect(
                            color = glass.accentPrimary,
                            topLeft = Offset(idx * w, (size.height - h) / 2f),
                            size = Size((w * 0.7f).coerceAtLeast(2f), h)
                        )
                    }
                }
            }
        }

        // Smart Album Cover Generator (Gemini Nano Banana 2.1 — Explicit Error, No Procedural Fallback)
        LiquidGlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = glass.accentPrimary)
                Spacer(Modifier.width(8.dp))
                Text("Smart Album Cover Generator", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = coverPrompt,
                onValueChange = { coverPrompt = it },
                label = { Text("Cover Art Prompt") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { viewModel.generateSmartAlbumCover(coverPrompt) },
                enabled = coverState !is CoverGenUiState.Loading,
                modifier = Modifier.testTag("generate_cover_btn")
            ) {
                Text(if (coverState is CoverGenUiState.Loading) "Generating via Gemini..." else "Generate Artwork")
            }

            when (val st = coverState) {
                is CoverGenUiState.Loading -> {
                    Spacer(Modifier.height(10.dp))
                    CircularProgressIndicator(color = glass.accentPrimary)
                }
                is CoverGenUiState.Error -> {
                    Spacer(Modifier.height(8.dp))
                    Text(st.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                is CoverGenUiState.Success -> {
                    Spacer(Modifier.height(10.dp))
                    Image(
                        bitmap = st.bitmap.asImageBitmap(),
                        contentDescription = "Generated Album Cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp))
                    )
                    if (targetTrack != null) {
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            scope.launch {
                                val dir = viewModel.fileEngine.getAppWorkspaceDir("AlbumCovers")
                                val file = File(dir, "cover_${System.currentTimeMillis()}.jpg")
                                FileOutputStream(file).use { out ->
                                    st.bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                                }
                                val existing = viewModel.dao.getMusicStats(targetTrack.uri)
                                viewModel.dao.upsertMusicStats(
                                    (existing ?: MusicStatsEntity(
                                        trackUri = targetTrack.uri,
                                        title = targetTrack.title,
                                        artist = targetTrack.artist,
                                        album = targetTrack.album,
                                        genre = targetTrack.genre
                                    )).copy(customArtPath = Uri.fromFile(file).toString())
                                )
                                viewModel.showBanner("Assigned generated cover to '${targetTrack.title}'")
                            }
                        }) {
                            Text("Save & Apply to '${targetTrack.title}'")
                        }
                    }
                }
                CoverGenUiState.Idle -> {}
            }
        }
        Spacer(Modifier.height(165.dp))
    }
}
