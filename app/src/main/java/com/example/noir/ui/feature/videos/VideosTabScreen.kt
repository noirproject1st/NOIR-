package com.example.noir.ui.feature.videos

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.noir.core.model.LocalNoirStrings
import com.example.noir.core.model.OnlineVideoItem
import com.example.noir.core.model.SortField
import com.example.noir.core.model.SortOrder
import com.example.noir.core.model.VideoItem
import com.example.noir.core.model.ViewMode
import com.example.noir.ui.NoirEcosystemViewModel
import com.example.noir.ui.components.LiquidGlassCard
import com.example.noir.ui.feature.music.formatDurationMs
import com.example.noir.ui.theme.LocalNoirGlass
import kotlinx.coroutines.launch

enum class VideoSection(val label: String) {
    ALL("All Videos"),
    FOLDERS("Folders"),
    RECENTLY_PLAYED("Recently Played"),
    RECENTLY_ADDED("Recently Added"),
    FAVOURITES("Favourites"),
    DOWNLOADED("Downloaded"),
    LARGE("Large (>50MB)"),
    SCREEN_RECORDINGS("Screen Recordings"),
    STREAM("Online Stream")
}

@Composable
fun VideosTabScreen(
    viewModel: NoirEcosystemViewModel,
    hasMediaPermission: Boolean,
    onRequestMediaPermission: () -> Unit,
    onOpenVideoPlayer: (VideoItem, Boolean) -> Unit, // second arg = openStudioImmediately
    onStreamOnlineVideo: (OnlineVideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalNoirStrings.current
    val glass = LocalNoirGlass.current
    val scope = rememberCoroutineScope()

    val videos by viewModel.videos.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val lastPlayedVideo by viewModel.lastPlayedVideo.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()

    val onlineVideos by viewModel.onlineVideos.collectAsState()
    val onlineLoading by viewModel.onlineVideosLoading.collectAsState()
    val onlineError by viewModel.onlineVideosError.collectAsState()

    var activeSection by remember { mutableStateOf(VideoSection.ALL) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var filterQuery by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var streamQuery by remember { mutableStateOf("") }
    var streamCategory by remember { mutableStateOf("Cinema") }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.importPickedVideo(uri)
    }

    LaunchedEffect(activeSection) {
        if (activeSection == VideoSection.STREAM && onlineVideos.isEmpty() && !onlineLoading) {
            viewModel.searchOnlineVideos(streamQuery, streamCategory)
        }
    }

    val videoPrefs = settings.videoPrefs

    val filteredVideos by remember(videos, activeSection, selectedFolder, filterQuery, videoPrefs) {
        derivedStateOf {
            var base = when (activeSection) {
                VideoSection.RECENTLY_PLAYED -> videos.filter { it.lastWatchedMs > 0 }.sortedByDescending { it.lastWatchedMs }
                VideoSection.RECENTLY_ADDED -> videos.sortedByDescending { it.dateAddedSec }
                VideoSection.FAVOURITES -> videos.filter { it.isFavourite }
                VideoSection.DOWNLOADED -> videos.filter { it.isDownloaded || it.folderName.contains("download", true) }
                VideoSection.LARGE -> videos.filter { it.sizeBytes >= 50L * 1024L * 1024L }
                VideoSection.SCREEN_RECORDINGS -> videos.filter { it.isScreenRecording }
                else -> videos
            }
            if (!selectedFolder.isNullOrBlank()) {
                base = base.filter { it.folderName == selectedFolder }
            }
            if (filterQuery.isNotBlank()) {
                val q = filterQuery.lowercase()
                base = base.filter {
                    it.title.lowercase().contains(q) || it.folderName.lowercase().contains(q) || it.resolutionTier.lowercase().contains(q)
                }
            }
            val comp: Comparator<VideoItem> = when (videoPrefs.sortField) {
                SortField.NAME -> compareBy { it.title.lowercase() }
                SortField.SIZE -> compareBy { it.sizeBytes }
                SortField.RESOLUTION -> compareBy { it.width.toLong() * it.height.toLong() }
                else -> compareBy { it.dateAddedSec }
            }
            if (videoPrefs.sortOrder == SortOrder.DESC) base.sortedWith(comp.reversed()) else base.sortedWith(comp)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Section Rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VideoSection.entries.forEach { sec ->
                val lbl = when (sec) {
                    VideoSection.ALL -> strings.allVideos
                    VideoSection.FOLDERS -> strings.folders
                    VideoSection.STREAM -> strings.onlineVideos
                    else -> sec.label
                }
                FilterChip(
                    selected = activeSection == sec,
                    onClick = {
                        activeSection = sec
                        selectedFolder = null
                    },
                    label = { Text(lbl) },
                    modifier = Modifier.testTag("video_section_${sec.name.lowercase()}")
                )
            }
        }

        // Inline Filter, Sort, View Mode
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text("Search videos or 4K/1080p...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("videos_inline_search"),
                shape = RoundedCornerShape(16.dp)
            )
            Box {
                IconButton(onClick = { showSortMenu = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Sort, contentDescription = "Sort Videos", tint = glass.textPrimary)
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    listOf(
                        SortField.DATE to "Date Added",
                        SortField.NAME to "Title",
                        SortField.SIZE to "Size",
                        SortField.RESOLUTION to "Resolution"
                    ).forEach { (field, title) ->
                        DropdownMenuItem(
                            text = {
                                val active = videoPrefs.sortField == field
                                val arrow = if (active) (if (videoPrefs.sortOrder == SortOrder.DESC) " ↓" else " ↑") else ""
                                Text("$title$arrow")
                            },
                            onClick = {
                                val nextOrder = if (videoPrefs.sortField == field && videoPrefs.sortOrder == SortOrder.DESC) SortOrder.ASC else SortOrder.DESC
                                scope.launch { viewModel.prefs.updateModulePrefs("video", videoPrefs.copy(sortField = field, sortOrder = nextOrder)) }
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
            IconButton(
                onClick = {
                    val nextView = when (videoPrefs.viewMode) {
                        ViewMode.GRID -> ViewMode.LIST
                        ViewMode.LIST -> ViewMode.COMPACT
                        ViewMode.COMPACT -> ViewMode.LARGE_THUMBNAIL
                        ViewMode.LARGE_THUMBNAIL -> ViewMode.GRID
                    }
                    scope.launch { viewModel.prefs.updateModulePrefs("video", videoPrefs.copy(viewMode = nextView)) }
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.ViewModule, contentDescription = "Toggle Video View Mode", tint = glass.textPrimary)
            }
        }

        AnimatedVisibility(visible = !hasMediaPermission && activeSection != VideoSection.STREAM) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                Text(strings.permissionTitle, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(strings.permissionRationale, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRequestMediaPermission) { Text(strings.grantAccess) }
                    OutlinedButton(onClick = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }, modifier = Modifier.testTag("video_picker_btn")) {
                        Text(strings.useSystemPicker)
                    }
                }
            }
        }

        selectedFolder?.let { folder ->
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                FilterChip(
                    selected = true,
                    onClick = { selectedFolder = null },
                    label = { Text("Folder: $folder") },
                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp)) }
                )
            }
        }

        when {
            activeSection == VideoSection.STREAM -> {
                OnlineVideoStreamPanel(
                    query = streamQuery,
                    category = streamCategory,
                    items = onlineVideos,
                    loading = onlineLoading,
                    error = onlineError,
                    onQueryChange = { streamQuery = it },
                    onSearch = { q, cat -> streamCategory = cat; viewModel.searchOnlineVideos(q, cat) },
                    onStream = onStreamOnlineVideo,
                    onDownload = { item ->
                        viewModel.startAuthorizedDownload(item.title, item.streamUrl, "VIDEO", "video/mp4")
                    }
                )
            }

            activeSection == VideoSection.FOLDERS && selectedFolder == null -> {
                val folders = remember(videos) { videos.groupBy { it.folderName }.toList().sortedBy { it.first.lowercase() } }
                if (folders.isEmpty()) {
                    EmptyVideosCard(strings.emptyVideos, isScanning, { viewModel.scanAllMedia() }) {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(folders, key = { it.first }) { (folder, list) ->
                            LiquidGlassCard(onClick = { selectedFolder = folder }, padding = PaddingValues(12.dp)) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = glass.accentPrimary, modifier = Modifier.size(32.dp))
                                Spacer(Modifier.height(6.dp))
                                Text(folder, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${list.size} video(s)", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                            }
                        }
                    }
                }
            }

            filteredVideos.isEmpty() -> {
                EmptyVideosCard(strings.emptyVideos, isScanning, { viewModel.scanAllMedia() }) {
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                }
            }

            videoPrefs.viewMode == ViewMode.LIST || videoPrefs.viewMode == ViewMode.COMPACT -> {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredVideos, key = { it.uri }) { video ->
                        VideoCardItem(
                            video = video,
                            isGrid = false,
                            isLastPlayed = lastPlayedVideo?.videoUri == video.uri,
                            onPlay = { onOpenVideoPlayer(video, false) },
                            onOpenStudio = { onOpenVideoPlayer(video, true) },
                            onToggleFav = { viewModel.toggleVideoFavourite(video) }
                        )
                    }
                }
            }

            else -> {
                val cols = if (videoPrefs.viewMode == ViewMode.LARGE_THUMBNAIL) 1 else 2
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cols),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredVideos, key = { it.uri }) { video ->
                        VideoCardItem(
                            video = video,
                            isGrid = true,
                            isLastPlayed = lastPlayedVideo?.videoUri == video.uri,
                            onPlay = { onOpenVideoPlayer(video, false) },
                            onOpenStudio = { onOpenVideoPlayer(video, true) },
                            onToggleFav = { viewModel.toggleVideoFavourite(video) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoCardItem(
    video: VideoItem,
    isGrid: Boolean,
    isLastPlayed: Boolean,
    onPlay: () -> Unit,
    onOpenStudio: () -> Unit,
    onToggleFav: () -> Unit
) {
    val glass = LocalNoirGlass.current
    val resumeFrac = if (video.durationMs > 0L && video.lastPositionMs > 0L) {
        (video.lastPositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val borderMod = if (isLastPlayed) {
        Modifier.border(BorderStroke(1.5.dp, glass.accentPrimary), RoundedCornerShape(18.dp))
    } else Modifier

    LiquidGlassCard(
        modifier = borderMod,
        cornerRadius = 18.dp,
        onClick = onPlay,
        padding = PaddingValues(10.dp)
    ) {
        if (isGrid) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
            ) {
                AsyncImage(
                    model = video.uri,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                ) {
                    Text(video.resolutionTier, style = MaterialTheme.typography.labelSmall, color = glass.accentPrimary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                ) {
                    Text(formatDurationMs(video.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
                if (isLastPlayed) {
                    Surface(
                        color = glass.accentPrimary.copy(alpha = 0.85f),
                        shape = CircleShape,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    ) {
                        Text("Last Played", style = MaterialTheme.typography.labelSmall, color = Color(0xFF061018), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
            if (resumeFrac > 0.02f) {
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(progress = { resumeFrac }, modifier = Modifier.fillMaxWidth().height(3.dp), color = glass.accentPrimary)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(video.title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${video.folderName} • ${video.sizeBytes / (1024 * 1024)} MB", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary, maxLines = 1)
                }
                IconButton(onClick = onOpenStudio, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.ContentCut, contentDescription = "Open Video Studio", tint = glass.accentPrimary)
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.width(120.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Color.Black)
                ) {
                    AsyncImage(model = video.uri, contentDescription = video.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Surface(color = Color.Black.copy(alpha = 0.7f), shape = CircleShape, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)) {
                        Text(formatDurationMs(video.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(video.title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${video.resolutionTier} • ${video.width}×${video.height} • ${video.folderName}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary, maxLines = 1)
                    if (isLastPlayed) Text("Last Played", style = MaterialTheme.typography.labelSmall, color = glass.accentPrimary)
                    if (resumeFrac > 0.02f) {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(progress = { resumeFrac }, modifier = Modifier.fillMaxWidth().height(2.5.dp), color = glass.accentPrimary)
                    }
                }
                IconButton(onClick = onToggleFav, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(if (video.isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Favourite", tint = if (video.isFavourite) glass.accentSecondary else glass.textSecondary)
                }
                IconButton(onClick = onOpenStudio, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.ContentCut, contentDescription = "Video Studio", tint = glass.accentPrimary)
                }
            }
        }
    }
}

@Composable
private fun EmptyVideosCard(
    message: String,
    isScanning: Boolean,
    onRescan: () -> Unit,
    onPick: () -> Unit
) {
    val glass = LocalNoirGlass.current
    LiquidGlassCard(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = glass.accentPrimary, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, color = glass.textSecondary)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRescan, enabled = !isScanning) {
                if (isScanning) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Rescan")
            }
            OutlinedButton(onClick = onPick) { Text("Pick Video") }
        }
    }
}

@Composable
private fun OnlineVideoStreamPanel(
    query: String,
    category: String,
    items: List<OnlineVideoItem>,
    loading: Boolean,
    error: String?,
    onQueryChange: (String) -> Unit,
    onSearch: (String, String) -> Unit,
    onStream: (OnlineVideoItem) -> Unit,
    onDownload: (OnlineVideoItem) -> Unit
) {
    val glass = LocalNoirGlass.current
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search Internet Archive open cinema...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { onSearch(query, category) }) { Icon(Icons.Default.Search, contentDescription = "Search Videos") }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Cinema", "Nature", "Animation", "Science", "Music").forEach { cat ->
                FilterChip(selected = category == cat, onClick = { onSearch(query, cat) }, label = { Text(cat) })
            }
        }
        Spacer(Modifier.height(6.dp))
        when {
            loading -> Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> LiquidGlassCard {
                Text("Stream lookup failed: $error", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(6.dp))
                Button(onClick = { onSearch(query, category) }) { Text("Retry") }
            }
            else -> {
                LazyColumn(contentPadding = PaddingValues(bottom = 165.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(items, key = { it.id }) { item ->
                        LiquidGlassCard(onClick = { onStream(item) }, padding = PaddingValues(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.width(110.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Color.Black)) {
                                    AsyncImage(model = item.thumbnailUrl, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${item.creator} • ${item.durationLabel}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary, maxLines = 1)
                                    Text(item.sourceAttribution, style = MaterialTheme.typography.labelSmall, color = glass.accentPrimary)
                                }
                                IconButton(onClick = { onStream(item) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Stream Video", tint = glass.accentPrimary)
                                }
                                IconButton(onClick = { onDownload(item) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Default.Download, contentDescription = "Download Video", tint = glass.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
