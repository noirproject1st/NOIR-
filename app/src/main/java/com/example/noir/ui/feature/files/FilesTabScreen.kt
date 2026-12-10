package com.example.noir.ui.feature.files

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.noir.core.model.FileCategory
import com.example.noir.core.model.FileNode
import com.example.noir.core.model.LocalNoirStrings
import com.example.noir.core.model.MediaType
import com.example.noir.core.model.ViewMode
import com.example.noir.core.security.NoirCryptoManager
import com.example.noir.core.storage.ArchiveEntryInfo
import com.example.noir.ui.ClipboardItem
import com.example.noir.ui.NoirEcosystemViewModel
import com.example.noir.ui.components.LiquidGlassCard
import com.example.noir.ui.theme.LocalNoirGlass
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FileSection(val label: String) {
    BROWSE("Browse"),
    CATEGORIES("Categories"),
    ANALYZER("Analyzer"),
    JUNK_CLEANER("Junk Cleaner"),
    DUPLICATES("Duplicates"),
    NETWORK("Network"),
    QR_SHARE("QR Share"),
    PRO_TOOLS("Pro Tools")
}

@Composable
fun FilesTabScreen(
    viewModel: NoirEcosystemViewModel,
    modifier: Modifier = Modifier
) {
    val strings = LocalNoirStrings.current
    val glass = LocalNoirGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val currentDirPath by viewModel.currentDirPath.collectAsState()
    val entries by viewModel.directoryEntries.collectAsState()
    val clipboard by viewModel.clipboard.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val storageBreakdown by viewModel.storageBreakdown.collectAsState()
    val junkReports by viewModel.junkReports.collectAsState()
    val duplicateGroups by viewModel.duplicateGroups.collectAsState()
    val networkProfiles by viewModel.networkProfiles.collectAsState()
    val remoteDavEntries by viewModel.remoteDavEntries.collectAsState()
    val tracks by viewModel.tracks.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val videos by viewModel.videos.collectAsState()

    var activeSection by remember { mutableStateOf(FileSection.BROWSE) }
    var selectedCategory by remember { mutableStateOf(FileCategory.ALL) }
    val selectedPaths = remember { mutableStateListOf<String>() }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileNode?>(null) }
    var detailsTarget by remember { mutableStateOf<FileNode?>(null) }
    var archiveEntriesDialog by remember { mutableStateOf<Pair<FileNode, List<ArchiveEntryInfo>>?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<FileNode?>(null) }

    val safFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {}
            scope.launch { viewModel.prefs.addSafTreeUri(treeUri.toString()) }
            viewModel.refreshDirectory(treeUri.toString())
        }
    }

    LaunchedEffect(activeSection) {
        if (activeSection in listOf(FileSection.ANALYZER, FileSection.JUNK_CLEANER, FileSection.DUPLICATES)) {
            viewModel.runStorageAndDuplicateScan()
        }
    }

    val filePrefs = settings.filePrefs

    Column(modifier = modifier.fillMaxSize()) {
        // Section Rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FileSection.entries.forEach { sec ->
                val label = when (sec) {
                    FileSection.BROWSE -> strings.storageOverview
                    FileSection.CATEGORIES -> strings.categories
                    FileSection.ANALYZER -> strings.analyzer
                    FileSection.JUNK_CLEANER -> strings.junkCleaner
                    FileSection.DUPLICATES -> strings.duplicates
                    FileSection.NETWORK -> strings.networkStorage
                    FileSection.QR_SHARE -> strings.qrShare
                    FileSection.PRO_TOOLS -> strings.batchTools
                }
                FilterChip(
                    selected = activeSection == sec,
                    onClick = { activeSection = sec },
                    label = { Text(label) },
                    modifier = Modifier.testTag("file_section_${sec.name.lowercase()}")
                )
            }
        }

        when (activeSection) {
            FileSection.BROWSE -> {
                // Storage roots + SAF Mount + Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = {
                        selectedPaths.clear()
                        viewModel.refreshDirectory(viewModel.fileEngine.getPrimaryRootDir().absolutePath)
                    }) {
                        Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Internal")
                    }
                    OutlinedButton(onClick = {
                        selectedPaths.clear()
                        viewModel.refreshDirectory(viewModel.fileEngine.getAppWorkspaceDir("").absolutePath)
                    }) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("NOIR Workspace")
                    }
                    OutlinedButton(onClick = { safFolderPicker.launch(null) }, modifier = Modifier.testTag("mount_saf_btn")) {
                        Text("+ Mount Folder / SD (SAF)")
                    }
                    val mountedSaf = remember(settings.safMountedTreeUrisCsv) {
                        settings.safMountedTreeUrisCsv.split("|").filter { it.isNotBlank() }
                    }
                    mountedSaf.forEachIndexed { idx, uri ->
                        FilterChip(
                            selected = currentDirPath == uri,
                            onClick = { viewModel.refreshDirectory(uri) },
                            label = { Text("SAF #${idx + 1}") }
                        )
                    }
                }

                // Breadcrumb & Toolbar
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (!currentDirPath.startsWith("content://")) {
                            File(currentDirPath).parentFile?.let { parent ->
                                if (parent.canRead()) viewModel.refreshDirectory(parent.absolutePath)
                            }
                        }
                    }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Parent Folder", tint = glass.textPrimary)
                    }
                    Text(
                        text = currentDirPath,
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.accentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showNewFolderDialog = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = "Create Folder", tint = glass.textPrimary)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            viewModel.prefs.updateModulePrefs("file", filePrefs.copy(showHidden = !filePrefs.showHidden))
                            viewModel.refreshDirectory(currentDirPath)
                        }
                    }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            if (filePrefs.showHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Toggle Hidden Files",
                            tint = glass.textPrimary
                        )
                    }
                }

                // Multi-select or Clipboard Bar
                if (selectedPaths.isNotEmpty() || clipboard.isNotEmpty()) {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                        padding = PaddingValues(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedPaths.isNotEmpty()) {
                                Text("${selectedPaths.size} selected", style = MaterialTheme.typography.labelMedium, color = glass.accentPrimary)
                                OutlinedButton(onClick = {
                                    val nodes = entries.filter { it.path in selectedPaths }
                                    viewModel.copyOrCutToClipboard(nodes.map { ClipboardItem(MediaType.FILE, it.name, it.path, isMove = false) })
                                    selectedPaths.clear()
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy")
                                }
                                OutlinedButton(onClick = {
                                    val nodes = entries.filter { it.path in selectedPaths }
                                    viewModel.copyOrCutToClipboard(nodes.map { ClipboardItem(MediaType.FILE, it.name, it.path, isMove = true) })
                                    selectedPaths.clear()
                                }) {
                                    Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Cut")
                                }
                                OutlinedButton(onClick = {
                                    val files = selectedPaths.map { File(it) }.filter { it.exists() && it.isFile }
                                    if (files.isNotEmpty()) {
                                        scope.launch {
                                            val outZip = File(viewModel.fileEngine.getAppWorkspaceDir("Archives"), "noir_bundle_${System.currentTimeMillis()}.zip")
                                            viewModel.fileEngine.createZipArchive(files, outZip)
                                                .onSuccess {
                                                    selectedPaths.clear()
                                                    viewModel.showBanner("Created ZIP: ${it.name}")
                                                }
                                                .onFailure { viewModel.showBanner("ZIP failed: ${it.localizedMessage}") }
                                        }
                                    }
                                }) {
                                    Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Zip")
                                }
                                TextButton(onClick = { selectedPaths.clear() }) { Text("Clear") }
                            }
                            if (clipboard.isNotEmpty()) {
                                Button(onClick = { viewModel.pasteClipboardIntoCurrentDir() }) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Paste (${clipboard.size})")
                                }
                                TextButton(onClick = { viewModel.clearClipboard() }) { Text("Clear Clip") }
                            }
                        }
                    }
                }

                if (entries.isEmpty()) {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(strings.emptyFiles, style = MaterialTheme.typography.bodyLarge, color = glass.textSecondary)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { safFolderPicker.launch(null) }) { Text("Mount Folder via SAF") }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(entries, key = { it.path }) { node ->
                            val selected = node.path in selectedPaths
                            FileNodeRow(
                                node = node,
                                selected = selected,
                                showExtension = filePrefs.showExtensions,
                                onToggleSelect = {
                                    if (selected) selectedPaths.remove(node.path) else selectedPaths.add(node.path)
                                },
                                onOpen = {
                                    if (node.isDirectory) {
                                        selectedPaths.clear()
                                        viewModel.refreshDirectory(node.path)
                                    } else if (node.extension.equals("zip", true) && !node.isSafUri) {
                                        scope.launch {
                                            viewModel.fileEngine.inspectZipArchive(File(node.path))
                                                .onSuccess { list -> archiveEntriesDialog = node to list }
                                                .onFailure { viewModel.showBanner("Cannot inspect ZIP: ${it.localizedMessage}") }
                                        }
                                    } else {
                                        detailsTarget = node
                                    }
                                },
                                onCopy = {
                                    viewModel.copyOrCutToClipboard(listOf(ClipboardItem(MediaType.FILE, node.name, node.path, false)))
                                },
                                onCut = {
                                    viewModel.copyOrCutToClipboard(listOf(ClipboardItem(MediaType.FILE, node.name, node.path, true)))
                                },
                                onRename = { renameTarget = node },
                                onDetails = { detailsTarget = node },
                                onLockToVault = {
                                    val uri = if (node.path.startsWith("content://")) Uri.parse(node.path) else Uri.fromFile(File(node.path))
                                    viewModel.importToSecureVault(uri, node.name, MediaType.FILE, node.mimeType)
                                },
                                onShare = {
                                    val uri = if (node.path.startsWith("content://")) Uri.parse(node.path) else Uri.fromFile(File(node.path))
                                    viewModel.fileEngine.shareUris(listOf(uri), node.mimeType)
                                },
                                onDeleteToBin = { deleteConfirmTarget = node }
                            )
                        }
                    }
                }
            }

            FileSection.CATEGORIES -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FileCategory.entries.forEach { cat ->
                        FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat.name.replace("_", " ")) })
                    }
                }
                val catItems by remember(selectedCategory, tracks, photos, videos, entries) {
                    derivedStateOf {
                        when (selectedCategory) {
                            FileCategory.IMAGES -> photos.map { FileNode(it.folderPath, it.title, false, it.sizeBytes, it.dateModifiedMs, "img", it.mimeType, it.isHidden) }
                            FileCategory.VIDEOS -> videos.map { FileNode(it.filePath, it.title, false, it.sizeBytes, it.dateAddedSec * 1000L, "mp4", it.mimeType, false) }
                            FileCategory.AUDIO -> tracks.map { FileNode(it.filePath, it.title, false, it.sizeBytes, it.dateAddedSec * 1000L, "audio", "audio/*", false) }
                            FileCategory.DOCUMENTS -> entries.filter { it.extension in listOf("pdf", "txt", "doc", "docx", "md", "json", "csv") }
                            FileCategory.APK -> entries.filter { it.extension == "apk" }
                            FileCategory.ARCHIVES -> entries.filter { it.extension in listOf("zip", "rar", "7z", "tar") }
                            FileCategory.LARGE_FILES -> {
                                val largeVids = videos.filter { it.sizeBytes > 50L * 1024 * 1024 }.map { FileNode(it.filePath, it.title, false, it.sizeBytes, it.dateAddedSec * 1000L, "mp4", it.mimeType, false) }
                                val largeDirs = entries.filter { it.sizeBytes > 20L * 1024 * 1024 }
                                largeVids + largeDirs
                            }
                            else -> entries
                        }
                    }
                }
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (catItems.isEmpty()) {
                        item {
                            LiquidGlassCard { Text("No files matched category ${selectedCategory.name}.", color = glass.textSecondary) }
                        }
                    }
                    items(catItems, key = { "${it.path}_${it.name}" }) { node ->
                        LiquidGlassCard(onClick = { detailsTarget = node }, padding = PaddingValues(12.dp)) {
                            Text(node.name, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${formatSize(node.sizeBytes)} • ${node.path}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            FileSection.ANALYZER -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val bd = storageBreakdown
                    if (bd != null) {
                        val usedFrac = (bd.usedBytes.toFloat() / bd.totalBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                        LiquidGlassCard {
                            Text("Internal Storage Breakdown", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                            Spacer(Modifier.height(6.dp))
                            Text("${formatSize(bd.usedBytes)} used of ${formatSize(bd.totalBytes)} (${formatSize(bd.availableBytes)} free)", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(progress = { usedFrac }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape), color = glass.accentPrimary)
                            Spacer(Modifier.height(12.dp))
                            // Proportional Segmented Bar
                            val mediaSum = (bd.audioBytes + bd.photoBytes + bd.videoBytes + bd.cacheJunkBytes).coerceAtLeast(1L)
                            Canvas(modifier = Modifier.fillMaxWidth().height(18.dp).clip(CircleShape)) {
                                val aW = size.width * (bd.audioBytes.toFloat() / mediaSum)
                                val pW = size.width * (bd.photoBytes.toFloat() / mediaSum)
                                val vW = size.width * (bd.videoBytes.toFloat() / mediaSum)
                                val cW = size.width - aW - pW - vW
                                drawRect(Color(0xFF5CE1E6), Offset.Zero, Size(aW, size.height))
                                drawRect(Color(0xFF9B7BFF), Offset(aW, 0f), Size(pW, size.height))
                                drawRect(Color(0xFF34D399), Offset(aW + pW, 0f), Size(vW, size.height))
                                drawRect(Color(0xFFF59E0B), Offset(aW + pW + vW, 0f), Size(cW.coerceAtLeast(0f), size.height))
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("• Music Audio: ${formatSize(bd.audioBytes)}", color = glass.textPrimary)
                            Text("• Photos Gallery: ${formatSize(bd.photoBytes)}", color = glass.textPrimary)
                            Text("• Videos Library: ${formatSize(bd.videoBytes)}", color = glass.textPrimary)
                            Text("• Safe Cleanable App Cache: ${formatSize(bd.cacheJunkBytes)}", color = glass.accentPrimary)
                        }
                    }
                    Spacer(Modifier.height(160.dp))
                }
            }

            FileSection.JUNK_CLEANER -> {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        LiquidGlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CleaningServices, contentDescription = null, tint = glass.accentPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text("Safe Storage Cleaner", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("Only inspects app caches & temporary editor exports. User photos, songs, and videos are never touched automatically.", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                        }
                    }
                    if (junkReports.isEmpty()) {
                        item {
                            LiquidGlassCard { Text("Your app caches are clean — 0 KB temporary junk found.", color = glass.accentPrimary) }
                        }
                    }
                    items(junkReports, key = { it.path }) { rep ->
                        LiquidGlassCard(padding = PaddingValues(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rep.label, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                                    Text("${rep.fileCount} files • ${formatSize(rep.sizeBytes)}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                                }
                                Button(onClick = { viewModel.cleanJunk(rep) }) { Text("Clean") }
                            }
                        }
                    }
                }
            }

            FileSection.DUPLICATES -> {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        LiquidGlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.FileCopy, contentDescription = null, tint = glass.accentPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text("Duplicate Media Intelligence", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                            }
                            Text("Review exact duplicate matches below. Items are only moved to Recycle Bin when you explicitly choose.", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                        }
                    }
                    if (duplicateGroups.isEmpty()) {
                        item {
                            LiquidGlassCard { Text("No duplicate media files detected across your scanned library.", color = glass.accentPrimary) }
                        }
                    }
                    items(duplicateGroups, key = { it.groupId }) { grp ->
                        LiquidGlassCard {
                            Text("${grp.mediaType.name} • ${grp.matchReason}", style = MaterialTheme.typography.titleMedium, color = glass.accentPrimary)
                            Text("Reclaimable: ${formatSize(grp.totalReclaimableBytes)}", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
                            Spacer(Modifier.height(6.dp))
                            grp.items.forEach { cand ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cand.title, style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${formatSize(cand.sizeBytes)} • ${cand.resolutionOrDuration}${if (cand.recommendedKeep) " • Keep Recommended" else ""}", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                                    }
                                    if (!cand.recommendedKeep) {
                                        OutlinedButton(onClick = {
                                            viewModel.moveToRecycleBin(grp.mediaType, cand.title, cand.uriOrPath, "*/*", cand.sizeBytes)
                                        }) { Text("Move to Bin") }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            FileSection.NETWORK -> {
                NetworkWebDavPanel(viewModel = viewModel, profiles = networkProfiles, remoteEntries = remoteDavEntries)
            }

            FileSection.QR_SHARE -> {
                QrShareAndScanPanel(viewModel = viewModel, workspaceFiles = entries.filter { !it.isDirectory })
            }

            FileSection.PRO_TOOLS -> {
                ProBatchToolsPanel(viewModel = viewModel, entries = entries)
            }
        }
    }

    // Create Folder Dialog
    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create Folder") },
            text = { OutlinedTextField(value = folderName, onValueChange = { folderName = it }, label = { Text("Folder Name") }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        viewModel.fileEngine.createFolder(File(currentDirPath), folderName)
                            .onSuccess { viewModel.refreshDirectory(currentDirPath); viewModel.showBanner("Created '${it.name}'") }
                            .onFailure { viewModel.showBanner(it.localizedMessage ?: "Failed to create folder") }
                    }
                    showNewFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text(strings.cancel) } }
        )
    }

    // Rename Dialog
    renameTarget?.let { node ->
        var nextName by remember { mutableStateOf(node.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename File") },
            text = { OutlinedTextField(value = nextName, onValueChange = { nextName = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        viewModel.fileEngine.renameFile(File(node.path), nextName)
                            .onSuccess { viewModel.refreshDirectory(currentDirPath); viewModel.showBanner("Renamed to ${it.name}") }
                            .onFailure { viewModel.showBanner(it.localizedMessage ?: "Rename denied") }
                    }
                    renameTarget = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(strings.cancel) } }
        )
    }

    // Details + Checksum Dialog
    detailsTarget?.let { node ->
        var sha256 by remember { mutableStateOf<String?>(null) }
        var md5 by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(node.path) {
            if (!node.isDirectory) {
                viewModel.fileEngine.computeChecksum(node.path, "SHA-256").onSuccess { sha256 = it }
                viewModel.fileEngine.computeChecksum(node.path, "MD5").onSuccess { md5 = it }
            }
        }
        val dateStr = remember(node.lastModifiedMs) {
            SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(Date(node.lastModifiedMs))
        }
        AlertDialog(
            onDismissRequest = { detailsTarget = null },
            title = { Text(node.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Path: ${node.path}")
                    Text("Size: ${formatSize(node.sizeBytes)} (${node.sizeBytes} bytes)")
                    Text("Modified: $dateStr")
                    Text("MIME: ${node.mimeType}")
                    sha256?.let { Text("SHA-256: $it", style = MaterialTheme.typography.labelSmall) }
                    md5?.let { Text("MD5: $it", style = MaterialTheme.typography.labelSmall) }
                }
            },
            confirmButton = { TextButton(onClick = { detailsTarget = null }) { Text("Close") } }
        )
    }

    // ZIP Archive Inspector & Extractor
    archiveEntriesDialog?.let { (node, items) ->
        AlertDialog(
            onDismissRequest = { archiveEntriesDialog = null },
            title = { Text("Archive: ${node.name}") },
            text = {
                Column(modifier = Modifier.height(260.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items.forEach { entry ->
                        Text("• ${entry.name} (${formatSize(entry.sizeBytes)})", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val dest = File(viewModel.fileEngine.getAppWorkspaceDir("Extracted"), node.name.substringBeforeLast('.'))
                        viewModel.fileEngine.extractZipArchive(File(node.path), dest)
                            .onSuccess { count ->
                                viewModel.showBanner("Extracted $count file(s) to Extracted/${dest.name}")
                                viewModel.refreshDirectory(currentDirPath)
                            }
                            .onFailure { viewModel.showBanner("Extraction failed: ${it.localizedMessage}") }
                    }
                    archiveEntriesDialog = null
                }) { Text("Extract Safely") }
            },
            dismissButton = { TextButton(onClick = { archiveEntriesDialog = null }) { Text("Close") } }
        )
    }

    deleteConfirmTarget?.let { node ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text(strings.confirmDeleteTitle) },
            text = { Text("Move '${node.name}' to NOIR Recycle Bin?") },
            confirmButton = {
                Button(onClick = {
                    viewModel.moveToRecycleBin(MediaType.FILE, node.name, node.path, node.mimeType, node.sizeBytes)
                    deleteConfirmTarget = null
                }) { Text(strings.moveToRecycleBin) }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmTarget = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun FileNodeRow(
    node: FileNode,
    selected: Boolean,
    showExtension: Boolean,
    onToggleSelect: () -> Unit,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onLockToVault: () -> Unit,
    onShare: () -> Unit,
    onDeleteToBin: () -> Unit
) {
    val glass = LocalNoirGlass.current
    var menu by remember { mutableStateOf(false) }
    val displayName = if (showExtension || node.isDirectory) node.name else node.name.substringBeforeLast('.')

    LiquidGlassCard(
        modifier = if (selected) Modifier.border(BorderStroke(1.5.dp, glass.accentPrimary), RoundedCornerShape(16.dp)) else Modifier,
        cornerRadius = 16.dp,
        onClick = onOpen,
        padding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })
            Icon(
                imageVector = if (node.isDirectory) Icons.Default.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                contentDescription = null,
                tint = if (node.isDirectory) glass.accentPrimary else glass.textSecondary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(displayName, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val info = if (node.isDirectory) "${node.childCount} items" else "${formatSize(node.sizeBytes)} • ${node.extension.uppercase()}"
                Text(info, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.MoreVert, contentDescription = "File Options", tint = glass.textSecondary)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Details & Checksum") }, onClick = { menu = false; onDetails() })
                    if (!node.isDirectory) {
                        DropdownMenuItem(text = { Text("Copy") }, onClick = { menu = false; onCopy() })
                        DropdownMenuItem(text = { Text("Cut") }, onClick = { menu = false; onCut() })
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename() })
                        DropdownMenuItem(text = { Text("Lock to Vault") }, onClick = { menu = false; onLockToVault() })
                        DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; onShare() })
                        DropdownMenuItem(text = { Text("Move to Recycle Bin") }, onClick = { menu = false; onDeleteToBin() })
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkWebDavPanel(
    viewModel: NoirEcosystemViewModel,
    profiles: List<com.example.noir.core.database.NetworkProfileEntity>,
    remoteEntries: List<com.example.noir.core.network.RemoteDavEntry>
) {
    val glass = LocalNoirGlass.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var hostUrl by remember { mutableStateOf("https://") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 165.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LiquidGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CloudQueue, contentDescription = null, tint = glass.accentPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("WebDAV Network Storage", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                }
                Text("Connect via HTTP/HTTPS WebDAV PROPFIND with Keystore-encrypted saved credentials. (SMB servers require a WebDAV gateway).", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Server Profile Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = hostUrl, onValueChange = { hostUrl = it }, label = { Text("WebDAV URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(onClick = { viewModel.connectAndBrowseWebDav(name, hostUrl, username, password, saveProfile = true) }) {
                    Text("Connect & Save Profile")
                }
            }
        }
        items(profiles, key = { it.id }) { prof ->
            LiquidGlassCard(onClick = {
                val pass = if (prof.encryptedPassword.isNotBlank()) runCatching { NoirCryptoManager.decryptString(prof.encryptedPassword) }.getOrDefault("") else ""
                viewModel.connectAndBrowseWebDav(prof.name, prof.hostUrl, prof.username, pass, saveProfile = false)
            }, padding = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prof.name, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text("${prof.protocol} • ${prof.hostUrl}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    }
                    IconButton(onClick = { scope.launch { viewModel.dao.deleteNetworkProfile(prof.id) } }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Profile")
                    }
                }
            }
        }
        items(remoteEntries, key = { it.href }) { entry ->
            LiquidGlassCard(padding = PaddingValues(12.dp)) {
                Text("${if (entry.isDirectory) "📁" else "📄"} ${entry.name}", style = MaterialTheme.typography.titleMedium, color = glass.accentPrimary)
                Text(entry.href, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
            }
        }
    }
}

@Composable
private fun QrShareAndScanPanel(
    viewModel: NoirEcosystemViewModel,
    workspaceFiles: List<FileNode>
) {
    val glass = LocalNoirGlass.current
    val scope = rememberCoroutineScope()
    var selectedFile by remember { mutableStateOf(workspaceFiles.firstOrNull()) }
    var sharePin by remember { mutableStateOf("") }
    var shareUrl by remember { mutableStateOf<String?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var stopServer by remember { mutableStateOf<(() -> Unit)?>(null) }
    var scannedQrResult by remember { mutableStateOf<String?>(null) }

    val qrImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.vision.scanQrFromUri(uri)
                    .onSuccess { scannedQrResult = it }
                    .onFailure { scannedQrResult = "Scan error: ${it.localizedMessage}" }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopServer?.invoke() }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiquidGlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = glass.accentPrimary)
                Spacer(Modifier.width(8.dp))
                Text("QR Local Network Share", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            }
            Text("Serve a file over your local Wi-Fi HTTP server and share a scannable QR code.", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                workspaceFiles.take(8).forEach { f ->
                    FilterChip(selected = selectedFile?.path == f.path, onClick = { selectedFile = f }, label = { Text(f.name, maxLines = 1) })
                }
            }
            OutlinedTextField(value = sharePin, onValueChange = { sharePin = it }, label = { Text("Optional Access PIN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = selectedFile != null,
                    onClick = {
                        stopServer?.invoke()
                        val f = selectedFile ?: return@Button
                        val uri = if (f.path.startsWith("content://")) Uri.parse(f.path) else Uri.fromFile(File(f.path))
                        val (url, stopper) = viewModel.editorEngine.startTemporaryLanShareServer(uri, f.name, sharePin.takeIf { it.isNotBlank() })
                        shareUrl = url
                        stopServer = stopper
                        qrBitmap = viewModel.editorEngine.generateQrCodeBitmap(url)
                    }
                ) { Text("Start QR Share") }
                if (stopServer != null) {
                    OutlinedButton(onClick = {
                        stopServer?.invoke(); stopServer = null; shareUrl = null; qrBitmap = null
                    }) { Text("Stop Server") }
                }
            }
            qrBitmap?.let { bmp ->
                Spacer(Modifier.height(10.dp))
                Image(bitmap = bmp.asImageBitmap(), contentDescription = "Share QR Code", modifier = Modifier.size(210.dp).align(Alignment.CenterHorizontally).clip(RoundedCornerShape(14.dp)))
                Text(shareUrl.orEmpty(), style = MaterialTheme.typography.labelSmall, color = glass.accentPrimary)
            }
        }

        LiquidGlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = glass.accentSecondary)
                Spacer(Modifier.width(8.dp))
                Text("Scan QR from Image", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { qrImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text("Pick QR Code Image")
            }
            scannedQrResult?.let {
                Spacer(Modifier.height(6.dp))
                Text("Decoded: $it", style = MaterialTheme.typography.bodyMedium, color = glass.accentPrimary)
            }
        }
        Spacer(Modifier.height(160.dp))
    }
}

@Composable
private fun ProBatchToolsPanel(
    viewModel: NoirEcosystemViewModel,
    entries: List<FileNode>
) {
    val glass = LocalNoirGlass.current
    val scope = rememberCoroutineScope()
    var prefix by remember { mutableStateOf("NOIR_") }
    val localFiles = entries.filter { !it.isDirectory && !it.isSafUri }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiquidGlassCard {
            Text("Batch Rename Studio", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Text("Applies prefix + sequential numbering to writable files in the current directory.", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("Batch Prefix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(
                enabled = localFiles.isNotEmpty() && prefix.isNotBlank(),
                onClick = {
                    scope.launch {
                        var renamed = 0
                        localFiles.take(20).forEachIndexed { idx, node ->
                            val ext = if (node.extension.isNotEmpty()) ".${node.extension}" else ""
                            val targetName = "${prefix}${idx + 1}$ext"
                            if (viewModel.fileEngine.renameFile(File(node.path), targetName).isSuccess) renamed++
                        }
                        viewModel.refreshDirectory(viewModel.currentDirPath.value)
                        viewModel.showBanner("Batch renamed $renamed file(s)")
                    }
                }
            ) { Text("Batch Rename (${localFiles.size.coerceAtMost(20)} files)") }
        }

        LiquidGlassCard {
            Text("NOIR Workspace Quick Folders", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("EditedPhotos", "AudioExports", "VideoExports", "AudioExtracts", "Archives", "Backups", "Downloads").forEach { sub ->
                    OutlinedButton(onClick = {
                        viewModel.refreshDirectory(viewModel.fileEngine.getAppWorkspaceDir(sub).absolutePath)
                        viewModel.showBanner("Opened $sub workspace")
                    }) { Text(sub) }
                }
            }
        }
        Spacer(Modifier.height(160.dp))
    }
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${"%.1f".format(kb)} KB"
    val mb = kb / 1024.0
    if (mb < 1024) return "${"%.1f".format(mb)} MB"
    return "${"%.2f".format(mb / 1024.0)} GB"
}
