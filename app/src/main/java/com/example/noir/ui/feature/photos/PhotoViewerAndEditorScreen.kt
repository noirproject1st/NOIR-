package com.example.noir.ui.feature.photos

import android.app.WallpaperManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.NavigateBefore
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.noir.core.model.MediaType
import com.example.noir.core.model.PhotoItem
import com.example.noir.core.storage.PhotoEditParams
import com.example.noir.ui.NoirEcosystemViewModel
import com.example.noir.ui.components.LiquidGlassCard
import com.example.noir.ui.theme.LocalNoirGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PhotoViewerScreen(
    initialPhoto: PhotoItem,
    photoList: List<PhotoItem>,
    viewModel: NoirEcosystemViewModel,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val glass = LocalNoirGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentIndex by remember {
        mutableIntStateOf(photoList.indexOfFirst { it.uri == initialPhoto.uri }.coerceAtLeast(0))
    }
    val photo = photoList.getOrElse(currentIndex) { initialPhoto }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var slideshowActive by remember { mutableStateOf(false) }
    var showExifDialog by remember { mutableStateOf(false) }
    var showStudioEditor by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(photo.uri) {
        viewModel.markPhotoViewed(photo)
        zoomScale = 1f; offsetX = 0f; offsetY = 0f
    }

    LaunchedEffect(slideshowActive, currentIndex) {
        if (slideshowActive && photoList.size > 1) {
            delay(3200L)
            currentIndex = (currentIndex + 1) % photoList.size
        }
    }

    if (showStudioEditor) {
        PhotoStudioEditorModal(
            photo = photo,
            viewModel = viewModel,
            onDismiss = { showStudioEditor = false }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070B))
            .statusBarsPadding()
    ) {
        // Interactive Zoom & Pan Canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(photo.uri) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (zoomScale > 1.2f) {
                                zoomScale = 1f; offsetX = 0f; offsetY = 0f
                            } else {
                                zoomScale = 2.4f
                            }
                        }
                    )
                }
                .pointerInput(photo.uri) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        zoomScale = (zoomScale * zoom).coerceIn(1f, 4.5f)
                        if (zoomScale > 1f) {
                            offsetX += pan.x
                            offsetY += pan.y
                        } else {
                            offsetX = 0f; offsetY = 0f
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = photo.uri,
                contentDescription = photo.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = zoomScale,
                        scaleY = zoomScale,
                        translationX = offsetX,
                        translationY = offsetY
                    )
            )
        }

        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize().testTag("photo_viewer_close")) {
                Icon(Icons.Default.Close, contentDescription = "Close Viewer", tint = Color.White)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(photo.title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
                if (photo.isMotionPhoto) {
                    Surface(color = glass.accentPrimary.copy(alpha = 0.25f), shape = CircleShape) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MotionPhotosOn, contentDescription = null, tint = glass.accentPrimary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Motion Photo", style = MaterialTheme.typography.labelSmall, color = glass.accentPrimary)
                        }
                    }
                }
            }
            Row {
                IconButton(onClick = { slideshowActive = !slideshowActive }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Toggle Slideshow", tint = if (slideshowActive) glass.accentPrimary else Color.White)
                }
                IconButton(onClick = { showExifDialog = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Info, contentDescription = "Photo EXIF Info", tint = Color.White)
                }
            }
        }

        // Prev/Next Navigation Arrows
        if (photoList.size > 1) {
            IconButton(
                onClick = { currentIndex = if (currentIndex == 0) photoList.lastIndex else currentIndex - 1 },
                modifier = Modifier.align(Alignment.CenterStart).padding(8.dp).minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.NavigateBefore, contentDescription = "Previous Photo", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(36.dp))
            }
            IconButton(
                onClick = { currentIndex = (currentIndex + 1) % photoList.size },
                modifier = Modifier.align(Alignment.CenterEnd).padding(8.dp).minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.NavigateNext, contentDescription = "Next Photo", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(36.dp))
            }
        }

        // Bottom Liquid Glass Action Bar
        LiquidGlassCard(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(14.dp),
            padding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                IconButton(onClick = { viewModel.togglePhotoFavourite(photo) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        if (photo.isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favourite",
                        tint = if (photo.isFavourite) glass.accentSecondary else glass.textPrimary
                    )
                }
                IconButton(onClick = { showStudioEditor = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("open_photo_studio_btn")) {
                    Icon(Icons.Default.Edit, contentDescription = "Open Photo Studio", tint = glass.accentPrimary)
                }
                IconButton(onClick = {
                    viewModel.fileEngine.shareUris(listOf(Uri.parse(photo.uri)), photo.mimeType)
                }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Share, contentDescription = "Share Photo", tint = glass.textPrimary)
                }
                IconButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val bmp = viewModel.vision.decodeSampledBitmap(Uri.parse(photo.uri), 2048)
                            if (bmp != null) {
                                WallpaperManager.getInstance(context).setBitmap(bmp)
                            }
                        }
                        viewModel.showBanner("Updated device wallpaper")
                    }
                }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Wallpaper, contentDescription = "Set as Wallpaper", tint = glass.textPrimary)
                }
                IconButton(onClick = {
                    viewModel.importToSecureVault(Uri.parse(photo.uri), photo.title, MediaType.PHOTO, photo.mimeType)
                }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Lock, contentDescription = "Lock to Vault", tint = glass.textPrimary)
                }
                IconButton(onClick = {
                    viewModel.addBookmark(MediaType.PHOTO, photo.title, photo.uri, 0L, "Gallery bookmark")
                }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Bookmark", tint = glass.textPrimary)
                }
                IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Delete, contentDescription = "Move to Recycle Bin", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showExifDialog) {
        var customAlbumInput by remember { mutableStateOf(photo.albumName) }
        AlertDialog(
            onDismissRequest = { showExifDialog = false },
            title = { Text("EXIF & Metadata") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Title: ${photo.title}")
                    Text("Dimensions: ${photo.width} × ${photo.height} px")
                    Text("Type: ${photo.mimeType} • ${photo.sizeBytes / 1024} KB")
                    Text("Album: ${photo.albumName}")
                    photo.locationLabel?.let { Text("Location: $it") }
                    if (photo.aiLabels.isNotEmpty()) Text("AI Labels: ${photo.aiLabels.joinToString()}")
                    if (photo.ocrText.isNotBlank()) Text("OCR Text: ${photo.ocrText}")
                    if (photo.qualityScore > 0) Text("Quality Score: ${photo.qualityScore}/100 (${photo.qualityNotes})")
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = customAlbumInput,
                        onValueChange = { customAlbumInput = it },
                        label = { Text("Assign Custom Album") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.assignPhotoCustomAlbum(photo, customAlbumInput)
                    showExifDialog = false
                }) { Text("Save Album") }
            },
            dismissButton = { TextButton(onClick = { showExifDialog = false }) { Text("Close") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Move Photo to Recycle Bin?") },
            text = { Text("'${photo.title}' will be archived in NOIR Recycle Bin.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.moveToRecycleBin(MediaType.PHOTO, photo.title, photo.folderPath, photo.mimeType, photo.sizeBytes)
                    showDeleteConfirm = false
                    onDismiss()
                }) { Text("Move to Bin") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun PhotoStudioEditorModal(
    photo: PhotoItem,
    viewModel: NoirEcosystemViewModel,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val glass = LocalNoirGlass.current
    val scope = rememberCoroutineScope()

    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var editedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showOriginalBefore by remember { mutableStateOf(false) }

    val history = remember { mutableStateListOf(PhotoEditParams()) }
    var historyCursor by remember { mutableIntStateOf(0) }
    val currentParams = history.getOrElse(historyCursor) { PhotoEditParams() }

    fun pushParams(next: PhotoEditParams) {
        while (history.size - 1 > historyCursor) history.removeAt(history.lastIndex)
        history.add(next)
        historyCursor = history.lastIndex
    }

    LaunchedEffect(photo.uri) {
        baseBitmap = withContext(Dispatchers.IO) {
            viewModel.vision.decodeSampledBitmap(Uri.parse(photo.uri), 1080)
        }
    }

    LaunchedEffect(baseBitmap, currentParams) {
        val src = baseBitmap ?: return@LaunchedEffect
        editedBitmap = withContext(Dispatchers.Default) {
            viewModel.editorEngine.renderEditedBitmap(src, currentParams)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(glass.backgroundTop)
            .statusBarsPadding()
            .padding(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Default.Close, contentDescription = "Close Photo Studio", tint = glass.textPrimary)
            }
            Text("NOIR Photo Studio", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
            Row {
                IconButton(
                    onClick = { if (historyCursor > 0) historyCursor-- },
                    enabled = historyCursor > 0,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = glass.textPrimary)
                }
                IconButton(
                    onClick = { if (historyCursor < history.lastIndex) historyCursor++ },
                    enabled = historyCursor < history.lastIndex,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = glass.textPrimary)
                }
                IconButton(onClick = {
                    val bmp = editedBitmap ?: return@IconButton
                    scope.launch {
                        val outDir = viewModel.fileEngine.getAppWorkspaceDir("EditedPhotos")
                        viewModel.editorEngine.saveBitmapExport(bmp, outDir, "noir_${photo.title}", Bitmap.CompressFormat.JPEG, 94)
                            .onSuccess { viewModel.showBanner("Saved edited copy to EditedPhotos/${it.name}") }
                            .onFailure { viewModel.showBanner("Save failed: ${it.localizedMessage}") }
                    }
                }, modifier = Modifier.minimumInteractiveComponentSize().testTag("save_edited_photo_btn")) {
                    Icon(Icons.Default.Save, contentDescription = "Save Copy", tint = glass.accentPrimary)
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            val shown = if (showOriginalBefore) baseBitmap else editedBitmap
            if (shown != null) {
                Image(bitmap = shown.asImageBitmap(), contentDescription = photo.title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            } else {
                Text("Loading canvas...", color = Color.White)
            }
            Surface(
                color = glass.backgroundTop.copy(alpha = 0.72f),
                shape = CircleShape,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
            ) {
                TextButton(onClick = { showOriginalBefore = !showOriginalBefore }) {
                    Text(if (showOriginalBefore) "Original" else "Edited (Tap Compare)")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Quick Actions: AI Enhance, BG Remove PNG, Rotate, Reset
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = {
                val src = baseBitmap ?: return@OutlinedButton
                scope.launch(Dispatchers.Default) {
                    val enhanced = viewModel.editorEngine.enhancePhotoLocally(src)
                    withContext(Dispatchers.Main) { editedBitmap = enhanced }
                }
            }) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("AI Enhance")
            }
            OutlinedButton(onClick = {
                val src = editedBitmap ?: baseBitmap ?: return@OutlinedButton
                scope.launch {
                    val out = withContext(Dispatchers.Default) { viewModel.editorEngine.removeBackgroundLocally(src, null) }
                    editedBitmap = out
                    val outDir = viewModel.fileEngine.getAppWorkspaceDir("EditedPhotos")
                    viewModel.editorEngine.saveBitmapExport(out, outDir, "nobg_${photo.title}", Bitmap.CompressFormat.PNG, 100)
                        .onSuccess { viewModel.showBanner("Transparent PNG saved to EditedPhotos/${it.name}") }
                }
            }) {
                Icon(Icons.Default.LayersClear, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Remove BG (PNG)")
            }
            OutlinedButton(onClick = {
                pushParams(currentParams.copy(rotationDegrees = (currentParams.rotationDegrees + 90f) % 360f))
            }) {
                Icon(Icons.Default.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Rotate 90°")
            }
            OutlinedButton(onClick = { pushParams(PhotoEditParams()) }) { Text("Reset") }
        }

        Spacer(Modifier.height(8.dp))

        // Presets
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Original", "Obsidian Vivid", "Warm Film", "Noir Mono").forEach { preset ->
                FilterChip(
                    selected = currentParams.filterPreset == preset,
                    onClick = { pushParams(currentParams.copy(filterPreset = preset)) },
                    label = { Text(preset) }
                )
            }
        }

        // Sliders
        Column(modifier = Modifier.height(175.dp).verticalScroll(rememberScrollState())) {
            EditorSlider("Exposure", currentParams.exposure, -1f..1f) { pushParams(currentParams.copy(exposure = it)) }
            EditorSlider("Contrast", currentParams.contrast, 0.5f..2f) { pushParams(currentParams.copy(contrast = it)) }
            EditorSlider("Saturation", currentParams.saturation, 0f..2f) { pushParams(currentParams.copy(saturation = it)) }
            EditorSlider("Temperature", currentParams.temperature, -50f..50f) { pushParams(currentParams.copy(temperature = it)) }
            EditorSlider("Vignette", currentParams.vignette, 0f..1f) { pushParams(currentParams.copy(vignette = it)) }
            EditorSlider("Straighten", currentParams.straightenDegrees, -25f..25f) { pushParams(currentParams.copy(straightenDegrees = it)) }
        }
    }
}

@Composable
private fun EditorSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onFinished: (Float) -> Unit) {
    val glass = LocalNoirGlass.current
    var live by remember(value) { mutableFloatStateOf(value) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = glass.textSecondary, modifier = Modifier.width(88.dp))
        Slider(
            value = live,
            onValueChange = { live = it },
            onValueChangeFinished = { onFinished(live) },
            valueRange = range,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun PhotoComparisonStudioDialog(
    first: PhotoItem,
    second: PhotoItem,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val glass = LocalNoirGlass.current
    var splitRatio by remember { mutableFloatStateOf(0.5f) }
    var sideBySide by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(glass.backgroundTop)
            .statusBarsPadding()
            .padding(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Default.Close, contentDescription = "Close Comparison", tint = glass.textPrimary)
            }
            Text("Photo Comparison Studio", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
            FilterChip(selected = sideBySide, onClick = { sideBySide = !sideBySide }, label = { Text(if (sideBySide) "Side-by-Side" else "Overlay") })
        }

        Spacer(Modifier.height(10.dp))

        if (sideBySide) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    AsyncImage(model = first.uri, contentDescription = first.title, contentScale = ContentScale.Fit, modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(14.dp)))
                    Text("${first.title}\n${first.width}×${first.height} • ${first.sizeBytes / 1024}KB", style = MaterialTheme.typography.labelSmall, color = glass.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    AsyncImage(model = second.uri, contentDescription = second.title, contentScale = ContentScale.Fit, modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(14.dp)))
                    Text("${second.title}\n${second.width}×${second.height} • ${second.sizeBytes / 1024}KB", style = MaterialTheme.typography.labelSmall, color = glass.textPrimary)
                }
            }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp))) {
                AsyncImage(model = first.uri, contentDescription = first.title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                AsyncImage(
                    model = second.uri,
                    contentDescription = second.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().graphicsLayer(alpha = splitRatio)
                )
            }
            Text("Blend Ratio: ${(splitRatio * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = glass.accentPrimary)
            Slider(value = splitRatio, onValueChange = { splitRatio = it }, valueRange = 0f..1f)
        }
    }
}
