package com.example.noir.core.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.example.noir.core.model.AudioTrack
import com.example.noir.core.model.DuplicateCandidate
import com.example.noir.core.model.DuplicateGroup
import com.example.noir.core.model.FileNode
import com.example.noir.core.model.MediaType
import com.example.noir.core.model.PhotoItem
import com.example.noir.core.model.StorageBreakdown
import com.example.noir.core.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ArchiveEntryInfo(
    val name: String,
    val sizeBytes: Long,
    val compressedBytes: Long,
    val isDirectory: Boolean
)

data class JunkCategoryReport(
    val label: String,
    val path: String,
    val sizeBytes: Long,
    val fileCount: Int
)

class NoirFileEngine(private val context: Context) {

    fun getPrimaryRootDir(): File {
        @Suppress("DEPRECATION")
        val ext = Environment.getExternalStorageDirectory()
        return if (ext != null && ext.exists() && ext.canRead()) ext else context.filesDir
    }

    fun getAppWorkspaceDir(subFolder: String): File {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, subFolder)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun listDirectory(dir: File, showHidden: Boolean): List<FileNode> =
        withContext(Dispatchers.IO) {
            if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
            val files = dir.listFiles() ?: return@withContext emptyList()
            files.filter { showHidden || !it.name.startsWith(".") }
                .map { file ->
                    val ext = if (file.isDirectory) "" else file.extension.lowercase()
                    val mime = if (file.isDirectory) "inode/directory"
                    else MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
                    FileNode(
                        path = file.absolutePath,
                        name = file.name,
                        isDirectory = file.isDirectory,
                        sizeBytes = if (file.isDirectory) 0L else file.length(),
                        lastModifiedMs = file.lastModified(),
                        extension = ext,
                        mimeType = mime,
                        isHidden = file.name.startsWith("."),
                        childCount = if (file.isDirectory) (file.list()?.size ?: 0) else 0
                    )
                }
                .sortedWith(compareByDescending<FileNode> { it.isDirectory }.thenBy { it.name.lowercase() })
        }

    suspend fun listSafTree(treeUri: Uri, showHidden: Boolean): List<FileNode> =
        withContext(Dispatchers.IO) {
            val doc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
            doc.listFiles().mapNotNull { child ->
                val name = child.name ?: return@mapNotNull null
                if (!showHidden && name.startsWith(".")) return@mapNotNull null
                FileNode(
                    path = child.uri.toString(),
                    name = name,
                    isDirectory = child.isDirectory,
                    sizeBytes = child.length(),
                    lastModifiedMs = child.lastModified(),
                    extension = if (child.isDirectory) "" else name.substringAfterLast('.', "").lowercase(),
                    mimeType = child.type ?: "application/octet-stream",
                    isHidden = name.startsWith("."),
                    isSafUri = true
                )
            }
        }

    suspend fun createFolder(parentDir: File, name: String): Result<File> = withContext(Dispatchers.IO) {
        try {
            val target = File(parentDir, name.trim())
            if (target.exists()) return@withContext Result.failure(IllegalStateException("Folder already exists"))
            if (target.mkdirs()) Result.success(target)
            else Result.failure(SecurityException("Cannot create folder in ${parentDir.absolutePath} (use SAF Picker for external storage)"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renameFile(file: File, newName: String): Result<File> = withContext(Dispatchers.IO) {
        try {
            val trimmed = newName.trim()
            if (trimmed.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Name cannot be empty"))
            val parent = file.parentFile ?: return@withContext Result.failure(IllegalStateException("No parent"))
            val dest = File(parent, trimmed)
            if (dest.absolutePath == file.absolutePath) return@withContext Result.success(file)
            val sameCaseInsensitive = dest.canonicalPath.equals(file.canonicalPath, ignoreCase = true)
            if (dest.exists() && !sameCaseInsensitive) {
                return@withContext Result.failure(IllegalStateException("Target name already exists"))
            }
            if (sameCaseInsensitive && dest.exists()) {
                val temp = uniqueFile(parent, ".noir_tmp_${System.currentTimeMillis()}_$trimmed")
                if (file.renameTo(temp) && temp.renameTo(dest)) {
                    return@withContext Result.success(dest)
                }
                if (temp.exists() && !file.exists()) temp.renameTo(file)
                return@withContext Result.failure(SecurityException("Rename denied by Android Scoped Storage"))
            }
            if (file.renameTo(dest)) Result.success(dest)
            else Result.failure(SecurityException("Rename denied by Android Scoped Storage"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun copyFileTo(source: File, destDir: File): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (!destDir.exists()) destDir.mkdirs()
            val target = uniqueFile(destDir, source.name)
            source.copyTo(target, overwrite = false)
            Result.success(target)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun moveFileTo(source: File, destDir: File): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (!destDir.exists()) destDir.mkdirs()
            val target = uniqueFile(destDir, source.name)
            if (source.renameTo(target)) {
                Result.success(target)
            } else {
                source.copyTo(target, overwrite = false)
                if (source.delete()) Result.success(target)
                else Result.failure(SecurityException("Copied file, but could not remove source"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun computeChecksum(fileOrUri: String, algorithm: String = "SHA-256"): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val digest = MessageDigest.getInstance(algorithm)
                val stream = if (fileOrUri.startsWith("content://")) {
                    context.contentResolver.openInputStream(Uri.parse(fileOrUri))
                } else {
                    FileInputStream(File(fileOrUri))
                }
                stream?.use { input ->
                    val buf = ByteArray(8192)
                    var read: Int
                    while (input.read(buf).also { read = it } > 0) {
                        digest.update(buf, 0, read)
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Cannot open input stream"))
                val hex = digest.digest().joinToString("") { "%02x".format(it) }
                Result.success(hex)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun inspectZipArchive(zipFile: File): Result<List<ArchiveEntryInfo>> =
        withContext(Dispatchers.IO) {
            try {
                val list = mutableListOf<ArchiveEntryInfo>()
                ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        list += ArchiveEntryInfo(
                            name = entry.name,
                            sizeBytes = entry.size.coerceAtLeast(0L),
                            compressedBytes = entry.compressedSize.coerceAtLeast(0L),
                            isDirectory = entry.isDirectory
                        )
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                Result.success(list)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun extractZipArchive(zipFile: File, destDir: File): Result<Int> =
        withContext(Dispatchers.IO) {
            try {
                if (!destDir.exists()) destDir.mkdirs()
                val canonicalDest = destDir.canonicalPath.let {
                    if (it.endsWith(File.separator)) it else it + File.separator
                }
                var count = 0
                ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        val outFile = File(destDir, entry.name)
                        // Zip-slip path traversal guard
                        val canonicalOut = outFile.canonicalPath
                        if (canonicalOut != destDir.canonicalPath && !canonicalOut.startsWith(canonicalDest)) {
                            throw SecurityException("Blocked unsafe zip entry path: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            val safeTarget = uniqueFile(outFile.parentFile!!, outFile.name)
                            BufferedOutputStream(FileOutputStream(safeTarget)).use { out ->
                                zis.copyTo(out)
                            }
                            count++
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                Result.success(count)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun createZipArchive(sourceFiles: List<File>, outputZip: File): Result<File> =
        withContext(Dispatchers.IO) {
            try {
                val parent = outputZip.parentFile ?: getAppWorkspaceDir("Archives")
                if (!parent.exists()) parent.mkdirs()
                val targetZip = if (outputZip.exists()) uniqueFile(parent, outputZip.name) else outputZip
                val usedEntryNames = mutableSetOf<String>()
                ZipOutputStream(BufferedOutputStream(FileOutputStream(targetZip))).use { zos ->
                    sourceFiles.filter { it.exists() }.forEach { file ->
                        if (file.isFile) {
                            var entryName = file.name
                            if (!usedEntryNames.add(entryName)) {
                                val base = file.nameWithoutExtension
                                val ext = file.extension
                                var idx = 1
                                while (!usedEntryNames.add(entryName)) {
                                    entryName = if (ext.isNotEmpty()) "${base}_$idx.$ext" else "${base}_$idx"
                                    idx++
                                }
                            }
                            zos.putNextEntry(ZipEntry(entryName))
                            FileInputStream(file).use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                }
                Result.success(targetZip)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun analyzeStorage(
        tracks: List<AudioTrack>,
        photos: List<PhotoItem>,
        videos: List<VideoItem>
    ): StorageBreakdown = withContext(Dispatchers.IO) {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes
        val avail = stat.availableBytes
        val used = (total - avail).coerceAtLeast(0L)
        val cacheJunk = dirSize(context.cacheDir) + dirSize(context.externalCacheDir)

        StorageBreakdown(
            totalBytes = total,
            availableBytes = avail,
            usedBytes = used,
            audioBytes = tracks.sumOf { it.sizeBytes },
            photoBytes = photos.sumOf { it.sizeBytes },
            videoBytes = videos.sumOf { it.sizeBytes },
            documentsBytes = 0L,
            archivesAndApkBytes = 0L,
            cacheJunkBytes = cacheJunk
        )
    }

    suspend fun scanSafeJunkCategories(): List<JunkCategoryReport> = withContext(Dispatchers.IO) {
        val reports = mutableListOf<JunkCategoryReport>()
        val cacheSize = dirSize(context.cacheDir)
        if (cacheSize > 0) {
            reports += JunkCategoryReport(
                label = "App Image & Media Cache",
                path = context.cacheDir.absolutePath,
                sizeBytes = cacheSize,
                fileCount = context.cacheDir.walkTopDown().count { it.isFile }
            )
        }
        val tempExports = File(getAppWorkspaceDir("temp_exports").absolutePath)
        val tempSize = dirSize(tempExports)
        if (tempSize > 0) {
            reports += JunkCategoryReport(
                label = "Temporary Editor Exports",
                path = tempExports.absolutePath,
                sizeBytes = tempSize,
                fileCount = tempExports.walkTopDown().count { it.isFile }
            )
        }
        reports
    }

    suspend fun cleanJunkCategory(path: String): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val dir = File(path)
            if (!dir.exists()) return@withContext Result.success(0L)
            var freed = 0L
            dir.listFiles()?.forEach { child ->
                val size = dirSize(child)
                if (child.deleteRecursively()) freed += size
            }
            Result.success(freed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun detectDuplicates(
        tracks: List<AudioTrack>,
        photos: List<PhotoItem>,
        videos: List<VideoItem>
    ): List<DuplicateGroup> = withContext(Dispatchers.Default) {
        val groups = mutableListOf<DuplicateGroup>()

        // Exact metadata + size duplicate grouping for Audio
        tracks.groupBy { "${it.title.lowercase().trim()}|${it.sizeBytes}" }
            .filter { it.value.size > 1 && it.key.isNotBlank() }
            .forEach { (key, list) ->
                val candidates = list.mapIndexed { idx, t ->
                    DuplicateCandidate(
                        uriOrPath = t.uri,
                        title = "${t.title} — ${t.artist}",
                        sizeBytes = t.sizeBytes,
                        resolutionOrDuration = "${t.durationMs / 1000}s • ${t.bitrateKbps}kbps",
                        recommendedKeep = idx == 0
                    )
                }
                groups += DuplicateGroup(
                    groupId = "aud_$key",
                    mediaType = MediaType.MUSIC,
                    matchReason = "Identical title & byte size",
                    totalReclaimableBytes = list.drop(1).sumOf { it.sizeBytes },
                    items = candidates
                )
            }

        // Exact size + dimension duplicate grouping for Photos
        photos.groupBy { "${it.sizeBytes}|${it.width}x${it.height}" }
            .filter { it.value.size > 1 && it.value.first().sizeBytes > 0L }
            .forEach { (key, list) ->
                val candidates = list.mapIndexed { idx, p ->
                    DuplicateCandidate(
                        uriOrPath = p.uri,
                        title = p.title,
                        sizeBytes = p.sizeBytes,
                        resolutionOrDuration = "${p.width}×${p.height}",
                        recommendedKeep = idx == 0
                    )
                }
                groups += DuplicateGroup(
                    groupId = "pho_$key",
                    mediaType = MediaType.PHOTO,
                    matchReason = "Identical byte size & resolution",
                    totalReclaimableBytes = list.drop(1).sumOf { it.sizeBytes },
                    items = candidates
                )
            }

        // Exact size + duration duplicate grouping for Videos
        videos.groupBy { "${it.sizeBytes}|${it.durationMs / 1000}" }
            .filter { it.value.size > 1 && it.value.first().sizeBytes > 0L }
            .forEach { (key, list) ->
                val candidates = list.mapIndexed { idx, v ->
                    DuplicateCandidate(
                        uriOrPath = v.uri,
                        title = v.title,
                        sizeBytes = v.sizeBytes,
                        resolutionOrDuration = "${v.resolutionTier} • ${v.durationMs / 1000}s",
                        recommendedKeep = idx == 0
                    )
                }
                groups += DuplicateGroup(
                    groupId = "vid_$key",
                    mediaType = MediaType.VIDEO,
                    matchReason = "Identical duration & byte size",
                    totalReclaimableBytes = list.drop(1).sumOf { it.sizeBytes },
                    items = candidates
                )
            }

        groups
    }

    fun shareUris(uris: List<Uri>, mimeType: String = "*/*", chooserTitle: String = "Share via NOIR") {
        if (uris.isEmpty()) return
        val shareUris = ArrayList(uris.map { uri ->
            if (uri.scheme == "file") {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(uri.path!!))
            } else uri
        })
        val intent = if (shareUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, shareUris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, shareUris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareFile(file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        shareUris(listOf(uri), mimeType)
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var idx = 1
        while (candidate.exists()) {
            val newName = if (ext.isNotEmpty()) "${base}_$idx.$ext" else "${base}_$idx"
            candidate = File(dir, newName)
            idx++
        }
        return candidate
    }

    private fun dirSize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}
