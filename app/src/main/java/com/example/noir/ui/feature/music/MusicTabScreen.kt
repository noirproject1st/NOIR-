package com.example.noir.ui.feature.music

import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.noir.core.database.PlaylistEntity
import com.example.noir.core.model.AudioTrack
import com.example.noir.core.model.LocalNoirStrings
import com.example.noir.core.model.MediaType
import com.example.noir.core.model.SortField
import com.example.noir.core.model.SortOrder
import com.example.noir.core.model.TrendingTrack
import com.example.noir.core.model.ViewMode
import com.example.noir.ui.NoirEcosystemViewModel
import com.example.noir.ui.components.LiquidGlassCard
import com.example.noir.ui.theme.LocalNoirGlass
import kotlinx.coroutines.launch

enum class MusicSection(val labelKey: String) {
    ALL_SONGS("All Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres"),
    FOLDERS("Folders"),
    PLAYLISTS("Playlists"),
    RECENTLY_PLAYED("Recently Played"),
    MOST_PLAYED("Most Played"),
    FAVOURITES("Favourites"),
    RECENTLY_ADDED("Recently Added"),
    DOWNLOADED("Downloaded"),
    LARGE_FILES("Large (>10MB)"),
    TRENDING("Trending"),
    AUDIO_LAB("Audio Lab"),
    AUDIO_STUDIO("Audio Studio")
}

@Composable
fun MusicTabScreen(
    viewModel: NoirEcosystemViewModel,
    hasMediaPermission: Boolean,
    onRequestMediaPermission: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenCarMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalNoirStrings.current
    val glass = LocalNoirGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val tracks by viewModel.tracks.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val lastPlayedMusic by viewModel.lastPlayedMusic.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()

    val trendingTracks by viewModel.trendingTracks.collectAsState()
    val trendingRegion by viewModel.trendingRegion.collectAsState()
    val trendingLoading by viewModel.trendingLoading.collectAsState()
    val trendingError by viewModel.trendingError.collectAsState()

    var activeSection by remember { mutableStateOf(MusicSection.ALL_SONGS) }
    var searchFilter by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var selectedPlaylistForTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var selectedGroupFilter by remember { mutableStateOf<Pair<String, String>?>(null) } // ("Album"|"Artist"|"Genre"|"Folder", value)
    var selectedPlaylistDetail by remember { mutableStateOf<PlaylistEntity?>(null) }
    var confirmDeleteTrack by remember { mutableStateOf<AudioTrack?>(null) }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            viewModel.importPickedAudio(uri)
        }
    }

    LaunchedEffect(activeSection) {
        if (activeSection == MusicSection.TRENDING && trendingTracks.isEmpty() && !trendingLoading) {
            viewModel.loadTrendingMusic(trendingRegion)
        }
    }

    val musicPrefs = settings.musicPrefs

    val filteredSortedTracks by remember(tracks, activeSection, searchFilter, musicPrefs, selectedGroupFilter) {
        derivedStateOf {
            var base = when (activeSection) {
                MusicSection.RECENTLY_PLAYED -> tracks.filter { it.lastPlayedMs > 0 }.sortedByDescending { it.lastPlayedMs }
                MusicSection.MOST_PLAYED -> tracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }
                MusicSection.FAVOURITES -> tracks.filter { it.isFavourite }
                MusicSection.RECENTLY_ADDED -> tracks.sortedByDescending { it.dateAddedSec }
                MusicSection.DOWNLOADED -> tracks.filter { it.isDownloaded || it.folderName.contains("download", true) }
                MusicSection.LARGE_FILES -> tracks.filter { it.sizeBytes >= 10L * 1024L * 1024L }
                else -> tracks
            }
            selectedGroupFilter?.let { (kind, value) ->
                base = when (kind) {
                    "Album" -> base.filter { it.album == value }
                    "Artist" -> base.filter { it.artist == value }
                    "Genre" -> base.filter { it.genre == value }
                    "Folder" -> base.filter { it.folderName == value }
                    else -> base
                }
            }
            if (searchFilter.isNotBlank()) {
                val q = searchFilter.lowercase()
                base = base.filter {
                    it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
                }
            }
            val comparator: Comparator<AudioTrack> = when (musicPrefs.sortField) {
                SortField.NAME -> compareBy { it.title.lowercase() }
                SortField.SIZE -> compareBy { it.sizeBytes }
                SortField.PLAY_COUNT -> compareBy { it.playCount }
                SortField.TYPE -> compareBy { it.genre.lowercase() }
                else -> compareBy { it.dateAddedSec }
            }
            if (musicPrefs.sortOrder == SortOrder.DESC) base.sortedWith(comparator.reversed()) else base.sortedWith(comparator)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Section Chip Rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MusicSection.entries.forEach { sec ->
                val label = when (sec) {
                    MusicSection.ALL_SONGS -> strings.allSongs
                    MusicSection.ALBUMS -> strings.albums
                    MusicSection.ARTISTS -> strings.artists
                    MusicSection.GENRES -> strings.genres
                    MusicSection.FOLDERS -> strings.folders
                    MusicSection.PLAYLISTS -> strings.playlists
                    MusicSection.TRENDING -> strings.trending
                    MusicSection.AUDIO_LAB -> strings.audioLab
                    MusicSection.AUDIO_STUDIO -> strings.audioStudio
                    else -> sec.labelKey
                }
                FilterChip(
                    selected = activeSection == sec,
                    onClick = {
                        activeSection = sec
                        selectedGroupFilter = null
                        selectedPlaylistDetail = null
                    },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("music_section_${sec.name.lowercase()}")
                )
            }
        }

        // Action Bar (Quick Search, Sort, View Mode, Car Mode, Picker, Rescan)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchFilter,
                onValueChange = { searchFilter = it },
                placeholder = { Text("Filter songs or artists...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("music_inline_filter"),
                shape = RoundedCornerShape(16.dp)
            )
            Box {
                IconButton(
                    onClick = { showSortMenu = true },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("music_sort_btn")
                ) {
                    Icon(Icons.Default.Sort, contentDescription = "Sort Music", tint = glass.textPrimary)
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    listOf(
                        SortField.DATE to "Date Added",
                        SortField.NAME to "Title",
                        SortField.SIZE to "File Size",
                        SortField.PLAY_COUNT to "Play Count",
                        SortField.TYPE to "Genre"
                    ).forEach { (field, title) ->
                        DropdownMenuItem(
                            text = {
                                val active = musicPrefs.sortField == field
                                val arrow = if (active) (if (musicPrefs.sortOrder == SortOrder.DESC) " ↓" else " ↑") else ""
                                Text("$title$arrow")
                            },
                            onClick = {
                                val nextOrder = if (musicPrefs.sortField == field && musicPrefs.sortOrder == SortOrder.DESC) {
                                    SortOrder.ASC
                                } else SortOrder.DESC
                                scope.launch {
                                    viewModel.prefs.updateModulePrefs(
                                        "music",
                                        musicPrefs.copy(sortField = field, sortOrder = nextOrder)
                                    )
                                }
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
            IconButton(
                onClick = {
                    val nextView = when (musicPrefs.viewMode) {
                        ViewMode.LIST -> ViewMode.GRID
                        ViewMode.GRID -> ViewMode.COMPACT
                        ViewMode.COMPACT -> ViewMode.LARGE_THUMBNAIL
                        ViewMode.LARGE_THUMBNAIL -> ViewMode.LIST
                    }
                    scope.launch { viewModel.prefs.updateModulePrefs("music", musicPrefs.copy(viewMode = nextView)) }
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("music_view_mode_btn")
            ) {
                Icon(Icons.Default.ViewModule, contentDescription = "Toggle Music View Mode", tint = glass.textPrimary)
            }
            IconButton(
                onClick = onOpenCarMode,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("music_car_mode_btn")
            ) {
                Icon(Icons.Default.DirectionsCar, contentDescription = strings.carMode, tint = glass.accentPrimary)
            }
        }

        // Permission banner if local scan permission not yet granted
        AnimatedVisibility(visible = !hasMediaPermission && activeSection !in listOf(MusicSection.TRENDING, MusicSection.AUDIO_LAB, MusicSection.AUDIO_STUDIO)) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(strings.permissionTitle, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(strings.permissionRationale, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRequestMediaPermission, modifier = Modifier.testTag("music_grant_perm_btn")) {
                        Text(strings.grantAccess)
                    }
                    OutlinedButton(
                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        modifier = Modifier.testTag("music_picker_btn")
                    ) {
                        Text(strings.useSystemPicker)
                    }
                }
            }
        }

        // Active group drill-down chip
        selectedGroupFilter?.let { (kind, value) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = true,
                    onClick = { selectedGroupFilter = null },
                    label = { Text("$kind: $value") },
                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Clear filter", modifier = Modifier.size(16.dp)) }
                )
            }
        }

        // Main Section Content
        when {
            activeSection == MusicSection.TRENDING -> {
                TrendingMusicSection(
                    region = trendingRegion,
                    tracks = trendingTracks,
                    loading = trendingLoading,
                    error = trendingError,
                    onSelectRegion = { viewModel.loadTrendingMusic(it) },
                    onPlayPreview = { viewModel.playTrendingPreview(it) },
                    onDownloadPreview = { item ->
                        val url = item.previewUrl
                        if (url != null) {
                            viewModel.startAuthorizedDownload(
                                title = "${item.title} - ${item.artist}",
                                url = url,
                                category = "MUSIC",
                                mimeType = "audio/mp4"
                            )
                        } else {
                            viewModel.showBanner("No downloadable preview URL available")
                        }
                    }
                )
            }

            activeSection == MusicSection.AUDIO_LAB -> {
                AudioLabPanel(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)
                )
            }

            activeSection == MusicSection.AUDIO_STUDIO -> {
                AudioStudioPanel(
                    viewModel = viewModel,
                    tracks = tracks,
                    currentTrack = currentTrack,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)
                )
            }

            activeSection == MusicSection.PLAYLISTS && selectedPlaylistDetail == null -> {
                PlaylistsDashboard(
                    playlists = playlists,
                    tracks = tracks,
                    onCreatePlaylist = { showCreatePlaylistDialog = true },
                    onOpenPlaylist = { selectedPlaylistDetail = it },
                    onPlaySmartPlaylist = { pl ->
                        val resolved = resolveSmartPlaylistTracks(pl, tracks)
                        if (resolved.isNotEmpty()) {
                            viewModel.playTrack(resolved.first(), resolved)
                            onOpenNowPlaying()
                        } else {
                            viewModel.showBanner("No tracks match '${pl.name}' yet")
                        }
                    },
                    onDeletePlaylist = { pl ->
                        scope.launch { viewModel.dao.deletePlaylist(pl.id) }
                    }
                )
            }

            activeSection == MusicSection.PLAYLISTS && selectedPlaylistDetail != null -> {
                val pl = selectedPlaylistDetail!!
                val plTracks by viewModel.dao.observePlaylistTracks(pl.id).collectAsState(initial = emptyList())
                val resolvedTracks = remember(pl, plTracks, tracks) {
                    if (pl.isSmart) resolveSmartPlaylistTracks(pl, tracks)
                    else {
                        val uris = plTracks.map { it.trackUri }.toSet()
                        tracks.filter { it.uri in uris }
                    }
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(pl.name, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                        Row {
                            if (resolvedTracks.isNotEmpty()) {
                                Button(onClick = {
                                    viewModel.playTrack(resolvedTracks.first(), resolvedTracks)
                                    onOpenNowPlaying()
                                }) {
                                    Text("Play All")
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            OutlinedButton(onClick = { selectedPlaylistDetail = null }) {
                                Text("Back")
                            }
                        }
                    }
                    TrackCollectionList(
                        tracks = resolvedTracks,
                        viewMode = musicPrefs.viewMode,
                        currentTrackUri = currentTrack?.uri,
                        lastPlayedUri = lastPlayedMusic?.trackUri,
                        onPlay = { track ->
                            viewModel.playTrack(track, resolvedTracks)
                            onOpenNowPlaying()
                        },
                        onToggleFav = { viewModel.toggleTrackFavourite(it) },
                        onAddToPlaylist = { selectedPlaylistForTrack = it },
                        onAnalyze = {
                            viewModel.analyzeTrackAudio(it)
                            activeSection = MusicSection.AUDIO_STUDIO
                        },
                        onDeleteToBin = { confirmDeleteTrack = it }
                    )
                }
            }

            activeSection in listOf(MusicSection.ALBUMS, MusicSection.ARTISTS, MusicSection.GENRES, MusicSection.FOLDERS) && selectedGroupFilter == null -> {
                val groups = remember(tracks, activeSection) {
                    when (activeSection) {
                        MusicSection.ALBUMS -> tracks.groupBy { it.album }.map { Triple("Album", it.key, it.value) }
                        MusicSection.ARTISTS -> tracks.groupBy { it.artist }.map { Triple("Artist", it.key, it.value) }
                        MusicSection.GENRES -> tracks.groupBy { it.genre }.map { Triple("Genre", it.key, it.value) }
                        MusicSection.FOLDERS -> tracks.groupBy { it.folderName }.map { Triple("Folder", it.key, it.value) }
                        else -> emptyList()
                    }.sortedBy { it.second.lowercase() }
                }
                if (groups.isEmpty()) {
                    EmptyMusicCard(
                        message = strings.emptyMusic,
                        isScanning = isScanning,
                        onRescan = { viewModel.scanAllMedia() },
                        onPick = { audioPicker.launch(arrayOf("audio/*")) }
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 160.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(groups, key = { "${it.first}_${it.second}" }) { (kind, name, list) ->
                            LiquidGlassCard(
                                onClick = { selectedGroupFilter = kind to name },
                                padding = PaddingValues(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(glass.accentPrimary.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val art = list.firstNotNullOfOrNull { it.albumArtUri }
                                        if (art != null) {
                                            AsyncImage(model = art, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        } else {
                                            val icon = when (kind) {
                                                "Album" -> Icons.Default.Album
                                                "Artist" -> Icons.Default.Person
                                                "Folder" -> Icons.Default.Folder
                                                else -> Icons.Default.LibraryMusic
                                            }
                                            Icon(icon, contentDescription = null, tint = glass.accentPrimary)
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(name, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${list.size} tracks", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                if (filteredSortedTracks.isEmpty()) {
                    EmptyMusicCard(
                        message = strings.emptyMusic,
                        isScanning = isScanning,
                        onRescan = { viewModel.scanAllMedia() },
                        onPick = { audioPicker.launch(arrayOf("audio/*")) }
                    )
                } else {
                    TrackCollectionList(
                        tracks = filteredSortedTracks,
                        viewMode = musicPrefs.viewMode,
                        currentTrackUri = currentTrack?.uri,
                        lastPlayedUri = lastPlayedMusic?.trackUri,
                        onPlay = { track ->
                            viewModel.playTrack(track, filteredSortedTracks)
                            onOpenNowPlaying()
                        },
                        onToggleFav = { viewModel.toggleTrackFavourite(it) },
                        onAddToPlaylist = { selectedPlaylistForTrack = it },
                        onAnalyze = {
                            viewModel.analyzeTrackAudio(it)
                            activeSection = MusicSection.AUDIO_STUDIO
                        },
                        onDeleteToBin = { confirmDeleteTrack = it }
                    )
                }
            }
        }
    }

    // Create Playlist / Smart Playlist Dialog
    if (showCreatePlaylistDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var isSmart by remember { mutableStateOf(false) }
        var smartRule by remember { mutableStateOf("MOST_PLAYED") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("Create Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Playlist Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !isSmart, onClick = { isSmart = false }, label = { Text("Manual") })
                        FilterChip(selected = isSmart, onClick = { isSmart = true }, label = { Text("Smart Rule") })
                    }
                    if (isSmart) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("RECENTLY_PLAYED", "MOST_PLAYED", "FAVOURITES", "RECENTLY_ADDED", "SKIPPED").forEach { r ->
                                FilterChip(selected = smartRule == r, onClick = { smartRule = r }, label = { Text(r.replace("_", " ")) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createPlaylist(name, desc, isSmart, if (isSmart) smartRule else "MANUAL")
                    showCreatePlaylistDialog = false
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showCreatePlaylistDialog = false }) { Text(strings.cancel) } }
        )
    }

    // Add to Playlist Dialog
    selectedPlaylistForTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { selectedPlaylistForTrack = null },
            title = { Text("Add '${track.title}' to Playlist") },
            text = {
                val manualPlaylists = playlists.filter { !it.isSmart }
                if (manualPlaylists.isEmpty()) {
                    Text("No manual playlists created yet. Create one in Playlists first.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        manualPlaylists.forEach { pl ->
                            LiquidGlassCard(
                                onClick = {
                                    viewModel.addTrackToPlaylist(pl.id, track)
                                    selectedPlaylistForTrack = null
                                },
                                padding = PaddingValues(12.dp)
                            ) {
                                Text(pl.name, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedPlaylistForTrack = null
                    showCreatePlaylistDialog = true
                }) { Text("New Playlist") }
            },
            dismissButton = {
                TextButton(onClick = { selectedPlaylistForTrack = null }) { Text(strings.cancel) }
            }
        )
    }

    // Confirm Delete to Recycle Bin Dialog
    confirmDeleteTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { confirmDeleteTrack = null },
            title = { Text(strings.confirmDeleteTitle) },
            text = { Text("${strings.confirmDeleteMessage}\n\n${track.title}") },
            confirmButton = {
                Button(onClick = {
                    viewModel.moveToRecycleBin(MediaType.MUSIC, track.title, track.filePath, "audio/*", track.sizeBytes)
                    confirmDeleteTrack = null
                }) { Text(strings.moveToRecycleBin) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteTrack = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun EmptyMusicCard(
    message: String,
    isScanning: Boolean,
    onRescan: () -> Unit,
    onPick: () -> Unit
) {
    val glass = LocalNoirGlass.current
    LiquidGlassCard(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Icon(Icons.Default.MusicNote, contentDescription = null, tint = glass.accentPrimary, modifier = Modifier.size(36.dp))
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
            OutlinedButton(onClick = onPick) {
                Text("Pick Audio File")
            }
        }
    }
}

@Composable
private fun TrackCollectionList(
    tracks: List<AudioTrack>,
    viewMode: ViewMode,
    currentTrackUri: String?,
    lastPlayedUri: String?,
    onPlay: (AudioTrack) -> Unit,
    onToggleFav: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onAnalyze: (AudioTrack) -> Unit,
    onDeleteToBin: (AudioTrack) -> Unit
) {
    if (viewMode == ViewMode.GRID || viewMode == ViewMode.LARGE_THUMBNAIL) {
        val cols = if (viewMode == ViewMode.LARGE_THUMBNAIL) 1 else 2
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(tracks, key = { it.uri }) { track ->
                TrackCardItem(
                    track = track,
                    isGrid = true,
                    isCompact = false,
                    isCurrent = track.uri == currentTrackUri,
                    isLastPlayed = track.uri == lastPlayedUri,
                    onPlay = { onPlay(track) },
                    onToggleFav = { onToggleFav(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    onAnalyze = { onAnalyze(track) },
                    onDeleteToBin = { onDeleteToBin(track) }
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
            verticalArrangement = Arrangement.spacedBy(if (viewMode == ViewMode.COMPACT) 6.dp else 10.dp)
        ) {
            items(tracks, key = { it.uri }) { track ->
                TrackCardItem(
                    track = track,
                    isGrid = false,
                    isCompact = viewMode == ViewMode.COMPACT,
                    isCurrent = track.uri == currentTrackUri,
                    isLastPlayed = track.uri == lastPlayedUri,
                    onPlay = { onPlay(track) },
                    onToggleFav = { onToggleFav(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    onAnalyze = { onAnalyze(track) },
                    onDeleteToBin = { onDeleteToBin(track) }
                )
            }
        }
    }
}

@Composable
private fun TrackCardItem(
    track: AudioTrack,
    isGrid: Boolean,
    isCompact: Boolean,
    isCurrent: Boolean,
    isLastPlayed: Boolean,
    onPlay: () -> Unit,
    onToggleFav: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAnalyze: () -> Unit,
    onDeleteToBin: () -> Unit
) {
    val glass = LocalNoirGlass.current
    var menuExpanded by remember { mutableStateOf(false) }

    val borderMod = if (isCurrent || isLastPlayed) {
        Modifier.border(
            BorderStroke(1.5.dp, if (isCurrent) glass.accentPrimary else glass.accentSecondary.copy(alpha = 0.65f)),
            RoundedCornerShape(18.dp)
        )
    } else Modifier

    LiquidGlassCard(
        modifier = borderMod.testTag("track_card_${track.id}"),
        cornerRadius = 18.dp,
        onClick = onPlay,
        padding = PaddingValues(if (isCompact) 10.dp else 12.dp)
    ) {
        if (isGrid) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.3f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.accentPrimary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (!track.albumArtUri.isNullOrBlank()) {
                    AsyncImage(model = track.albumArtUri, contentDescription = track.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = glass.accentPrimary, modifier = Modifier.size(36.dp))
                }
                if (isCurrent || isLastPlayed) {
                    Surface(
                        color = glass.backgroundTop.copy(alpha = 0.78f),
                        shape = CircleShape,
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    ) {
                        Text(
                            text = if (isCurrent) "Playing" else "Last Played",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(track.title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(if (isCompact) 38.dp else 50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(glass.accentPrimary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!track.albumArtUri.isNullOrBlank()) {
                        AsyncImage(model = track.albumArtUri, contentDescription = track.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(if (isCurrent) Icons.Default.GraphicEq else Icons.Default.MusicNote, contentDescription = null, tint = glass.accentPrimary)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isCurrent) glass.accentPrimary else glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isLastPlayed && !isCurrent) {
                            Surface(
                                shape = CircleShape,
                                color = glass.accentSecondary.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    "Last Played",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        "${track.artist} • ${track.album} • ${formatDurationMs(track.durationMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFav, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = if (track.isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Toggle Favourite",
                        tint = if (track.isFavourite) glass.accentSecondary else glass.textSecondary
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Track Options", tint = glass.textSecondary)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Add to Playlist") }, onClick = { menuExpanded = false; onAddToPlaylist() })
                        DropdownMenuItem(text = { Text("Audio Analysis") }, onClick = { menuExpanded = false; onAnalyze() })
                        DropdownMenuItem(text = { Text("Move to Recycle Bin") }, onClick = { menuExpanded = false; onDeleteToBin() })
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendingMusicSection(
    region: String,
    tracks: List<TrendingTrack>,
    loading: Boolean,
    error: String?,
    onSelectRegion: (String) -> Unit,
    onPlayPreview: (TrendingTrack) -> Unit,
    onDownloadPreview: (TrendingTrack) -> Unit
) {
    val glass = LocalNoirGlass.current
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Bangladesh", "India", "Global Trends").forEach { reg ->
                FilterChip(
                    selected = region == reg,
                    onClick = { onSelectRegion(reg) },
                    label = { Text(reg) },
                    leadingIcon = { Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }
        Text(
            "Regional chart & preview streams attributed to Apple iTunes Public Catalog.",
            style = MaterialTheme.typography.labelMedium,
            color = glass.textSecondary
        )
        Spacer(Modifier.height(8.dp))

        when {
            loading -> {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = glass.accentPrimary)
                }
            }
            error != null -> {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Unable to load $region charts: $error", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { onSelectRegion(region) }) { Text("Retry") }
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 165.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(tracks, key = { it.id }) { item ->
                        LiquidGlassCard(onClick = { onPlayPreview(item) }, padding = PaddingValues(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "#${item.rank}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = glass.accentPrimary,
                                    modifier = Modifier.width(34.dp)
                                )
                                Box(
                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                                ) {
                                    AsyncImage(
                                        model = item.artworkUrl,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${item.artist} • ${item.album}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${item.sourceAttribution}${item.releaseDate?.let { " • $it" } ?: ""}", style = MaterialTheme.typography.labelSmall, color = glass.accentSecondary)
                                }
                                IconButton(onClick = { onPlayPreview(item) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Play Preview", tint = glass.accentPrimary)
                                }
                                IconButton(onClick = { onDownloadPreview(item) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Default.Download, contentDescription = "Download Preview", tint = glass.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistsDashboard(
    playlists: List<PlaylistEntity>,
    tracks: List<AudioTrack>,
    onCreatePlaylist: () -> Unit,
    onOpenPlaylist: (PlaylistEntity) -> Unit,
    onPlaySmartPlaylist: (PlaylistEntity) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit
) {
    val glass = LocalNoirGlass.current
    val autoSmart = listOf(
        PlaylistEntity(id = -1, name = "Smart: Recently Played", description = "Auto-ordered by your latest listens", isSmart = true, ruleType = "RECENTLY_PLAYED"),
        PlaylistEntity(id = -2, name = "Smart: Most Played", description = "Your top rotated tracks", isSmart = true, ruleType = "MOST_PLAYED"),
        PlaylistEntity(id = -3, name = "Smart: Favourites Mix", description = "Hearted songs across albums", isSmart = true, ruleType = "FAVOURITES"),
        PlaylistEntity(id = -4, name = "Smart: Fresh Imports", description = "Recently added audio files", isSmart = true, ruleType = "RECENTLY_ADDED")
    )

    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Smart & Custom Playlists", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                Button(onClick = onCreatePlaylist, modifier = Modifier.testTag("create_playlist_btn")) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Playlist")
                }
            }
        }
        items(autoSmart + playlists, key = { "${it.id}_${it.name}" }) { pl ->
            val count = if (pl.isSmart) resolveSmartPlaylistTracks(pl, tracks).size else 0
            LiquidGlassCard(
                onClick = { onOpenPlaylist(pl) },
                padding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (pl.isSmart) Icons.Default.AutoAwesome else Icons.Default.QueueMusic,
                        contentDescription = null,
                        tint = if (pl.isSmart) glass.accentPrimary else glass.accentSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.name, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        val subtitle = if (pl.isSmart) "${pl.description} ($count tracks)" else pl.description.ifBlank { "Custom Playlist" }
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    }
                    if (pl.isSmart) {
                        IconButton(onClick = { onPlaySmartPlaylist(pl) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Play Smart Playlist", tint = glass.accentPrimary)
                        }
                    } else {
                        IconButton(onClick = { onDeletePlaylist(pl) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.Close, contentDescription = "Delete Playlist", tint = glass.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

fun resolveSmartPlaylistTracks(playlist: PlaylistEntity, allTracks: List<AudioTrack>): List<AudioTrack> {
    return when (playlist.ruleType) {
        "RECENTLY_PLAYED" -> allTracks.filter { it.lastPlayedMs > 0 }.sortedByDescending { it.lastPlayedMs }
        "MOST_PLAYED" -> allTracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }
        "FAVOURITES" -> allTracks.filter { it.isFavourite }
        "RECENTLY_ADDED" -> allTracks.sortedByDescending { it.dateAddedSec }
        "SKIPPED" -> allTracks.filter { it.skipCount > 0 }.sortedByDescending { it.skipCount }
        else -> allTracks
    }
}

fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
