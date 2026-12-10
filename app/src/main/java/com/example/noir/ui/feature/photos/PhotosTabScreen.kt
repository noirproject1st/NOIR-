package com.example.noir.ui.feature.photos

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.noir.core.model.LocalNoirStrings
import com.example.noir.core.model.OnlinePhotoItem
import com.example.noir.core.model.PeopleCluster
import com.example.noir.core.model.PhotoFilterCategory
import com.example.noir.core.model.PhotoItem
import com.example.noir.core.model.SortField
import com.example.noir.core.model.SortOrder
import com.example.noir.core.model.ViewMode
import com.example.noir.ui.NoirEcosystemViewModel
import com.example.noir.ui.components.LiquidGlassCard
import com.example.noir.ui.theme.LocalNoirGlass
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PhotoSection(val label: String) {
    ALL("All Photos"),
    ALBUMS("Albums"),
    TIMELINE("Timeline"),
    MEMORIES("Memories"),
    PEOPLE_AI("People & AI"),
    DISCOVER("Discover")
}

@Composable
fun PhotosTabScreen(
    viewModel: NoirEcosystemViewModel,
    hasMediaPermission: Boolean,
    onRequestMediaPermission: () -> Unit,
    onOpenPhotoViewer: (PhotoItem, List<PhotoItem>) -> Unit,
    onOpenPhotoCompare: (PhotoItem, PhotoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalNoirStrings.current
    val glass = LocalNoirGlass.current
    val scope = rememberCoroutineScope()

    val photos by viewModel.photos.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val lastViewedPhoto by viewModel.lastViewedPhoto.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val faceClusters by viewModel.faceClusters.collectAsState()

    val onlinePhotos by viewModel.onlinePhotos.collectAsState()
    val onlineLoading by viewModel.onlinePhotosLoading.collectAsState()
    val onlineError by viewModel.onlinePhotosError.collectAsState()

    var activeSection by remember { mutableStateOf(PhotoSection.ALL) }
    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    var timelineGranularity by remember { mutableStateOf("Month") }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var discoverQuery by remember { mutableStateOf("") }
    var discoverCategory by remember { mutableStateOf("Architecture") }
    var renameClusterTarget by remember { mutableStateOf<PeopleCluster?>(null) }
    var compareFirstPhoto by remember { mutableStateOf<PhotoItem?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        viewModel.importPickedPhotos(uris)
    }

    LaunchedEffect(activeSection) {
        if (activeSection == PhotoSection.DISCOVER && onlinePhotos.isEmpty() && !onlineLoading) {
            viewModel.searchOnlinePhotos(discoverQuery, discoverCategory)
        }
    }

    val photoPrefs = settings.photoPrefs
    val filterCategory = settings.photoFilterCategory

    val filteredSortedPhotos by remember(photos, filterCategory, settings.hideCustomPhotoAlbums, selectedAlbum, searchQuery, photoPrefs) {
        derivedStateOf {
            var base = photos.filter { !it.isHidden }
            if (settings.hideCustomPhotoAlbums || filterCategory == PhotoFilterCategory.HIDE_CUSTOM_ALBUMS) {
                base = base.filter { !it.isCustomAlbum }
            }
            base = when (filterCategory) {
                PhotoFilterCategory.PHOTO -> base.filter { !it.isVideoEntry }
                PhotoFilterCategory.VIDEOS -> base.filter { it.isVideoEntry }
                PhotoFilterCategory.MOTION_PHOTO -> base.filter { it.isMotionPhoto }
                PhotoFilterCategory.SCREENSHOTS_RECORDINGS -> base.filter { it.isScreenshot }
                PhotoFilterCategory.FAVOURITES -> base.filter { it.isFavourite }
                PhotoFilterCategory.ALL, PhotoFilterCategory.HIDE_CUSTOM_ALBUMS -> base
            }
            if (!selectedAlbum.isNullOrBlank()) {
                base = base.filter { it.albumName == selectedAlbum }
            }
            if (searchQuery.isNotBlank()) {
                val q = searchQuery.lowercase()
                base = base.filter {
                    it.title.lowercase().contains(q) ||
                        it.albumName.lowercase().contains(q) ||
                        it.ocrText.lowercase().contains(q) ||
                        it.aiLabels.any { lbl -> lbl.lowercase().contains(q) }
                }
            }
            val comparator: Comparator<PhotoItem> = when (photoPrefs.sortField) {
                SortField.NAME -> compareBy { it.title.lowercase() }
                SortField.SIZE -> compareBy { it.sizeBytes }
                SortField.TYPE -> compareBy { it.mimeType.lowercase() }
                SortField.RESOLUTION -> compareBy { it.width.toLong() * it.height.toLong() }
                SortField.MODIFIED_TIME -> compareBy { it.dateModifiedMs }
                SortField.CREATION_TIME, SortField.DATE, SortField.PLAY_COUNT -> compareBy { it.dateTakenMs }
            }
            if (photoPrefs.sortOrder == SortOrder.DESC) base.sortedWith(comparator.reversed()) else base.sortedWith(comparator)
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
            PhotoSection.entries.forEach { sec ->
                val lbl = when (sec) {
                    PhotoSection.ALL -> strings.allPhotos
                    PhotoSection.TIMELINE -> strings.timeline
                    PhotoSection.MEMORIES -> strings.memories
                    PhotoSection.PEOPLE_AI -> strings.people
                    PhotoSection.DISCOVER -> strings.discover
                    PhotoSection.ALBUMS -> strings.albums
                }
                FilterChip(
                    selected = activeSection == sec,
                    onClick = {
                        activeSection = sec
                        selectedAlbum = null
                    },
                    label = { Text(lbl) },
                    modifier = Modifier.testTag("photo_section_${sec.name.lowercase()}")
                )
            }
        }

        // Exact Sorting, Filter Menu, View Mode, Picker & Comparison Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search photos, OCR, AI tags...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("photos_inline_search"),
                shape = RoundedCornerShape(16.dp)
            )

            // Exact Filter Category Menu
            Box {
                IconButton(
                    onClick = { showFilterMenu = true },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("photos_filter_menu_btn")
                ) {
                    Icon(
                        Icons.Default.FilterList,
                        contentDescription = "Filter Photos",
                        tint = if (filterCategory != PhotoFilterCategory.ALL) glass.accentPrimary else glass.textPrimary
                    )
                }
                DropdownMenu(expanded = showFilterMenu, onDismissRequest = { showFilterMenu = false }) {
                    listOf(
                        PhotoFilterCategory.ALL to "All",
                        PhotoFilterCategory.PHOTO to "Photo",
                        PhotoFilterCategory.VIDEOS to "Videos",
                        PhotoFilterCategory.MOTION_PHOTO to "Motion Photo",
                        PhotoFilterCategory.SCREENSHOTS_RECORDINGS to "Screenshots & Screen Recordings",
                        PhotoFilterCategory.FAVOURITES to "Favourites",
                        PhotoFilterCategory.HIDE_CUSTOM_ALBUMS to "Hide Custom Albums"
                    ).forEach { (cat, label) ->
                        DropdownMenuItem(
                            text = { Text((if (filterCategory == cat) "✓ " else "") + label) },
                            onClick = {
                                scope.launch { viewModel.prefs.setPhotoFilterCategory(cat) }
                                showFilterMenu = false
                            }
                        )
                    }
                }
            }

            // Exact Sort Menu
            Box {
                IconButton(
                    onClick = { showSortMenu = true },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("photos_sort_menu_btn")
                ) {
                    Icon(Icons.Default.Sort, contentDescription = "Sort Photos", tint = glass.textPrimary)
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    listOf(
                        SortField.DATE to "Date",
                        SortField.NAME to "Name",
                        SortField.SIZE to "File Size",
                        SortField.TYPE to "File Type",
                        SortField.RESOLUTION to "Resolution",
                        SortField.CREATION_TIME to "Creation Time",
                        SortField.MODIFIED_TIME to "Modified Time"
                    ).forEach { (field, title) ->
                        DropdownMenuItem(
                            text = {
                                val active = photoPrefs.sortField == field
                                val arrow = if (active) (if (photoPrefs.sortOrder == SortOrder.DESC) " ↓" else " ↑") else ""
                                Text("$title$arrow")
                            },
                            onClick = {
                                val nextOrder = if (photoPrefs.sortField == field && photoPrefs.sortOrder == SortOrder.DESC) {
                                    SortOrder.ASC
                                } else SortOrder.DESC
                                scope.launch {
                                    viewModel.prefs.updateModulePrefs(
                                        "photo",
                                        photoPrefs.copy(sortField = field, sortOrder = nextOrder)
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
                    val nextView = when (photoPrefs.viewMode) {
                        ViewMode.GRID -> ViewMode.LARGE_THUMBNAIL
                        ViewMode.LARGE_THUMBNAIL -> ViewMode.LIST
                        ViewMode.LIST -> ViewMode.COMPACT
                        ViewMode.COMPACT -> ViewMode.GRID
                    }
                    scope.launch { viewModel.prefs.updateModulePrefs("photo", photoPrefs.copy(viewMode = nextView)) }
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("photos_view_mode_btn")
            ) {
                Icon(Icons.Default.ViewModule, contentDescription = "Toggle Photo View Mode", tint = glass.textPrimary)
            }
        }

        // Permission Prompt Banner + Zero-Permission Photo Picker
        AnimatedVisibility(visible = !hasMediaPermission && activeSection != PhotoSection.DISCOVER) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                Text(strings.permissionTitle, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(strings.permissionRationale, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRequestMediaPermission) { Text(strings.grantAccess) }
                    OutlinedButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    }, modifier = Modifier.testTag("photo_picker_btn")) {
                        Text(strings.useSystemPicker)
                    }
                }
            }
        }

        // Comparison selection banner
        compareFirstPhoto?.let { first ->
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                padding = PaddingValues(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Compare active: Tap a 2nd photo to compare with '${first.title}'", style = MaterialTheme.typography.bodyMedium, color = glass.accentPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = { compareFirstPhoto = null }) { Text("Cancel") }
                }
            }
        }

        when {
            activeSection == PhotoSection.DISCOVER -> {
                OnlinePhotoDiscoverPanel(
                    query = discoverQuery,
                    category = discoverCategory,
                    items = onlinePhotos,
                    loading = onlineLoading,
                    error = onlineError,
                    onQueryChange = { discoverQuery = it },
                    onSearch = { q, cat -> discoverCategory = cat; viewModel.searchOnlinePhotos(q, cat) },
                    onDownload = { item ->
                        viewModel.startAuthorizedDownload(item.title, item.fullUrl, "PHOTO", "image/jpeg")
                    },
                    onShareUrl = { item ->
                        viewModel.showBanner("Wikimedia Commons • ${item.license} • ${item.fullUrl}")
                    }
                )
            }

            activeSection == PhotoSection.PEOPLE_AI -> {
                val clusters = remember(faceClusters) { viewModel.buildPeopleClusters() }
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("On-Device ML Kit Vision & Quality Index", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                                Text(
                                    "Offline face clustering, object labeling, OCR text extraction, and blur/exposure scoring.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary
                                )
                            }
                            Button(onClick = { viewModel.runOnDevicePhotoAiIndex() }, modifier = Modifier.testTag("run_photo_ai_index")) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Index")
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 165.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(clusters, key = { it.clusterId }) { cluster ->
                            LiquidGlassCard(
                                onClick = {
                                    val subset = photos.filter { it.uri in cluster.photoUris }
                                    subset.firstOrNull()?.let { onOpenPhotoViewer(it, subset) }
                                },
                                padding = PaddingValues(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(54.dp).clip(CircleShape).background(glass.accentPrimary.copy(alpha = 0.16f))
                                    ) {
                                        AsyncImage(model = cluster.coverPhotoUri, contentDescription = cluster.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cluster.label, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                                        Text("${cluster.photoUris.size} photo(s)", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                                    }
                                    OutlinedButton(onClick = { renameClusterTarget = cluster }) { Text("Rename") }
                                }
                            }
                        }
                        items(filteredSortedPhotos.filter { it.qualityScore > 0 }, key = { "q_${it.uri}" }) { p ->
                            LiquidGlassCard(
                                onClick = { onOpenPhotoViewer(p, filteredSortedPhotos) },
                                padding = PaddingValues(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(
                                        model = p.uri,
                                        contentDescription = p.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${p.title} • Quality ${p.qualityScore}/100", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(p.qualityNotes.ifBlank { p.aiLabels.joinToString() }, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary, maxLines = 2)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            activeSection == PhotoSection.MEMORIES -> {
                val memories = remember(photos, settings.locationFeaturesEnabled) { viewModel.buildMemories() }
                if (memories.isEmpty()) {
                    EmptyPhotosCard(strings.emptyPhotos, isScanning, { viewModel.scanAllMedia() }) {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(memories, key = { it.id }) { mem ->
                            LiquidGlassCard(
                                onClick = { mem.photos.firstOrNull()?.let { onOpenPhotoViewer(it, mem.photos) } },
                                padding = PaddingValues(14.dp)
                            ) {
                                Text(mem.title, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                                Text(mem.subtitle, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    mem.photos.take(4).forEach { p ->
                                        AsyncImage(
                                            model = p.uri,
                                            contentDescription = p.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            activeSection == PhotoSection.ALBUMS && selectedAlbum == null -> {
                val albumGroups = remember(filteredSortedPhotos) {
                    filteredSortedPhotos.groupBy { it.albumName }.toList().sortedBy { it.first.lowercase() }
                }
                if (albumGroups.isEmpty()) {
                    EmptyPhotosCard(strings.emptyPhotos, isScanning, { viewModel.scanAllMedia() }) {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(albumGroups, key = { it.first }) { (album, list) ->
                            LiquidGlassCard(onClick = { selectedAlbum = album }, padding = PaddingValues(10.dp)) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1.25f).clip(RoundedCornerShape(14.dp))
                                ) {
                                    AsyncImage(model = list.first().uri, contentDescription = album, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(album, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${list.size} items", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                            }
                        }
                    }
                }
            }

            activeSection == PhotoSection.TIMELINE -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Year", "Month", "Week", "Day").forEach { gran ->
                            FilterChip(selected = timelineGranularity == gran, onClick = { timelineGranularity = gran }, label = { Text(gran) })
                        }
                    }
                    val pattern = when (timelineGranularity) {
                        "Year" -> "yyyy"
                        "Week" -> "yyyy 'W'ww"
                        "Day" -> "EEE, MMM d, yyyy"
                        else -> "MMMM yyyy"
                    }
                    val fmt = remember(pattern) { SimpleDateFormat(pattern, Locale.getDefault()) }
                    val grouped = remember(filteredSortedPhotos, pattern) {
                        filteredSortedPhotos.groupBy { fmt.format(Date(it.dateTakenMs.coerceAtLeast(1L))) }
                    }
                    if (grouped.isEmpty()) {
                        EmptyPhotosCard(strings.emptyPhotos, isScanning, { viewModel.scanAllMedia() }) {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            grouped.forEach { (bucket, itemsInBucket) ->
                                item(key = "hdr_$bucket") {
                                    Text("$bucket (${itemsInBucket.size})", style = MaterialTheme.typography.titleMedium, color = glass.accentPrimary)
                                }
                                item(key = "row_$bucket") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        itemsInBucket.take(15).forEach { p ->
                                            PhotoTile(
                                                photo = p,
                                                isLastViewed = lastViewedPhoto?.photoUri == p.uri,
                                                onClick = { onOpenPhotoViewer(p, filteredSortedPhotos) },
                                                modifier = Modifier.size(110.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                if (selectedAlbum != null) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Album: $selectedAlbum", style = MaterialTheme.typography.titleMedium, color = glass.accentPrimary)
                        OutlinedButton(onClick = { selectedAlbum = null }) { Text("All Albums") }
                    }
                }
                if (filteredSortedPhotos.isEmpty()) {
                    EmptyPhotosCard(strings.emptyPhotos, isScanning, { viewModel.scanAllMedia() }) {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    }
                } else if (photoPrefs.viewMode == ViewMode.LIST || photoPrefs.viewMode == ViewMode.COMPACT) {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredSortedPhotos, key = { it.uri }) { p ->
                            LiquidGlassCard(
                                onClick = {
                                    val first = compareFirstPhoto
                                    if (first != null && first.uri != p.uri) {
                                        compareFirstPhoto = null
                                        onOpenPhotoCompare(first, p)
                                    } else {
                                        onOpenPhotoViewer(p, filteredSortedPhotos)
                                    }
                                },
                                padding = PaddingValues(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PhotoTile(
                                        photo = p,
                                        isLastViewed = lastViewedPhoto?.photoUri == p.uri,
                                        onClick = { onOpenPhotoViewer(p, filteredSortedPhotos) },
                                        modifier = Modifier.size(62.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${p.albumName} • ${p.width}×${p.height}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                                    }
                                    IconButton(onClick = { compareFirstPhoto = p }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                        Icon(Icons.Default.Compare, contentDescription = "Compare Photo", tint = glass.accentPrimary)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val cols = if (photoPrefs.viewMode == ViewMode.LARGE_THUMBNAIL) 2 else photoPrefs.gridColumns.coerceIn(2, 4)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredSortedPhotos, key = { it.uri }) { p ->
                            PhotoTile(
                                photo = p,
                                isLastViewed = lastViewedPhoto?.photoUri == p.uri,
                                onClick = {
                                    val first = compareFirstPhoto
                                    if (first != null && first.uri != p.uri) {
                                        compareFirstPhoto = null
                                        onOpenPhotoCompare(first, p)
                                    } else {
                                        onOpenPhotoViewer(p, filteredSortedPhotos)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    renameClusterTarget?.let { cluster ->
        var newLabel by remember { mutableStateOf(cluster.label) }
        AlertDialog(
            onDismissRequest = { renameClusterTarget = null },
            title = { Text("Rename Person / Cluster") },
            text = { OutlinedTextField(value = newLabel, onValueChange = { newLabel = it }, label = { Text("Name") }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        if (newLabel.isNotBlank()) viewModel.dao.renameFaceCluster(cluster.clusterId, newLabel.trim())
                    }
                    renameClusterTarget = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { renameClusterTarget = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun PhotoTile(
    photo: PhotoItem,
    isLastViewed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNoirGlass.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (isLastViewed) Modifier.border(BorderStroke(2.dp, glass.accentPrimary), RoundedCornerShape(14.dp))
                else Modifier.border(BorderStroke(0.5.dp, glass.glassBorder), RoundedCornerShape(14.dp))
            )
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = photo.uri,
            contentDescription = photo.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (photo.isMotionPhoto) {
            Icon(
                Icons.Default.MotionPhotosOn,
                contentDescription = "Motion Photo",
                tint = glass.accentPrimary,
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp).size(18.dp)
            )
        }
        if (photo.isVideoEntry) {
            Icon(
                Icons.Default.PlayCircle,
                contentDescription = "Video Entry",
                tint = glass.textPrimary,
                modifier = Modifier.align(Alignment.Center).size(28.dp)
            )
        }
        if (photo.isFavourite) {
            Icon(
                Icons.Default.Favorite,
                contentDescription = "Favourite",
                tint = glass.accentSecondary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(16.dp)
            )
        }
        if (isLastViewed) {
            Surface(
                color = glass.backgroundTop.copy(alpha = 0.78f),
                shape = CircleShape,
                modifier = Modifier.align(Alignment.BottomStart).padding(5.dp)
            ) {
                Text("Last Viewed", style = MaterialTheme.typography.labelSmall, color = glass.accentPrimary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }
    }
}

@Composable
private fun EmptyPhotosCard(
    message: String,
    isScanning: Boolean,
    onRescan: () -> Unit,
    onPick: () -> Unit
) {
    val glass = LocalNoirGlass.current
    LiquidGlassCard(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = glass.accentPrimary, modifier = Modifier.size(36.dp))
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
            OutlinedButton(onClick = onPick) { Text("Photo Picker") }
        }
    }
}

@Composable
private fun OnlinePhotoDiscoverPanel(
    query: String,
    category: String,
    items: List<OnlinePhotoItem>,
    loading: Boolean,
    error: String?,
    onQueryChange: (String) -> Unit,
    onSearch: (String, String) -> Unit,
    onDownload: (OnlinePhotoItem) -> Unit,
    onShareUrl: (OnlinePhotoItem) -> Unit
) {
    val glass = LocalNoirGlass.current
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search Wikimedia Commons photography...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { onSearch(query, category) }) {
                Icon(Icons.Default.Search, contentDescription = "Search")
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Architecture", "Nature", "Astrophotography", "Street", "Minimalism").forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { onSearch(query, cat) },
                    label = { Text(cat) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        when {
            loading -> Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> LiquidGlassCard {
                Text("Discovery error: $error", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(6.dp))
                Button(onClick = { onSearch(query, category) }) { Text("Retry") }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(bottom = 165.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        LiquidGlassCard(padding = PaddingValues(10.dp)) {
                            AsyncImage(
                                model = item.thumbnailUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().aspectRatio(1.2f).clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(item.title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${item.creator} • ${item.license}", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { onShareUrl(item) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Default.Share, contentDescription = "Attribution Info", tint = glass.textSecondary)
                                }
                                IconButton(onClick = { onDownload(item) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Default.Download, contentDescription = "Download Photo", tint = glass.accentPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
