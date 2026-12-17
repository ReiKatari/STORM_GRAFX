package com.stormgrafx.emulator.sgw

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.RomEntry
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale

abstract class RomFileReplacementManagerBase {

    protected val TAG = "RomFileReplacement"

    protected val MIN_VALID_ROM_BYTES = 512L

    protected val romExtensions = RomRepository.ROM_EXTENSIONS

    protected fun saveInstalledMetaForEntry(rom: RomEntry, fileName: String, entry: SgwGameEntry) {
        val baseVer = SgwVersionMatcher.stripVersionPrefix(entry.version)
        val transVer = entry.translationVersion
            ?.let(SgwVersionMatcher::stripVersionPrefix)
            ?.takeIf { it.isNotBlank() }
        val crcHex = if (rom.crc32 != 0L) {
            rom.crc32.toString(16).lowercase(Locale.ROOT).padStart(8, '0')
        } else {
            entry.crc?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        }
        val isTranslated = SgwVersionMatcher.isTranslatedCatalogEntry(entry)
        GrafxPrefs.saveSgwInstalledMeta(
            SgwInstalledMeta(
                uriString = rom.uriString,
                gameId = entry.id,
                releaseId = entry.translationReleaseId ?: 0,
                platform = entry.platform,
                version = baseVer,
                translationVersion = transVer,
                internalBuild = 0,
                md5 = rom.md5.ifBlank { entry.md5.orEmpty() }.takeIf { it.isNotBlank() },
                crc32 = crcHex,
                isRussian = isTranslated,
                isTranslated = isTranslated,
                isStormTeam = entry.isStormTeam,
                translatorTeam = entry.translatorTeam?.takeIf { it.isNotBlank() },
                fileName = fileName,
                regions = entry.regions,
                installedAtEpochMs = System.currentTimeMillis(),
            )
        )
    }

    protected fun defaultExtFor(platform: SgwPlatform): String = when (platform) {
        SgwPlatform.TG16, SgwPlatform.PC_ENGINE, SgwPlatform.TURBOEXPRESS -> "pce"
        SgwPlatform.SGFX -> "sgx"
        SgwPlatform.TGCD, SgwPlatform.PC_ENGINE_CD, SgwPlatform.PCFX -> "chd"
        SgwPlatform.PC6001, SgwPlatform.PC6601 -> "p6"
        SgwPlatform.PC8001, SgwPlatform.PC8801 -> "d88"
        SgwPlatform.PC9801, SgwPlatform.PC9821 -> "hdi"
    }

    protected fun sanitizeArchiveRomEntryName(rawEntryName: String): String? {
        val normalized = rawEntryName.replace('\\', '/')
        val segments = normalized.split('/').filter { it.isNotBlank() }
        if (segments.isEmpty() || segments.any { it == ".." || it == "." }) {
            return null
        }
        val base = segments.last().replace(Regex("""[\\/:*?"<>|]"""), "_").trim()
        if (base.isBlank()) return null
        val ext = base.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return if (ext in romExtensions) base else null
    }

    protected fun hasChdMagic(file: File): Boolean {
        if (!file.isFile || file.length() < 76L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val sig = ByteArray(8)
                fis.read(sig) == 8 && String(sig, Charsets.US_ASCII) == "MComprHD"
            }
        }.getOrDefault(false)
    }

    internal fun verifyRomPayload(payload: File, targetFileName: String) {
        if (!payload.isFile || payload.length() < MIN_VALID_ROM_BYTES) {
            throw IllegalStateException(StormGrafxApplication.appString(R.string.err_rom_too_small_fmt, MIN_VALID_ROM_BYTES))
        }
        if (isZipFile(payload) || isSevenZFile(payload) || isRarFile(payload)) {
            throw IllegalStateException(StormGrafxApplication.appString(R.string.err_rom_still_archive))
        }
        if (targetFileName.endsWith(".chd", ignoreCase = true) && !hasChdMagic(payload)) {
            throw IllegalStateException(StormGrafxApplication.appString(R.string.err_invalid_rom))
        }
        val head = ByteArray(128)
        val read = FileInputStream(payload).use { it.read(head) }
        if (read > 0) {
            val headText = String(head, 0, read, Charsets.UTF_8).trimStart().lowercase(Locale.ROOT)
            if (
                headText.startsWith("<html") ||
                headText.startsWith("<!doc") ||
                headText.startsWith("<?xml") ||
                headText.startsWith("<head") ||
                headText.startsWith("<body") ||
                headText.startsWith("<script") ||
                headText.startsWith("{\"") ||
                headText.startsWith("[{")
            ) {
                throw IllegalStateException(StormGrafxApplication.appString(R.string.err_html_instead_of_rom))
            }
        }
    }

    protected fun isZipFile(file: File): Boolean {
        if (!file.isFile || file.length() < 4L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val sig = ByteArray(4)
                fis.read(sig) == 4 && sig[0] == 0x50.toByte() && sig[1] == 0x4B.toByte()
            }
        }.getOrDefault(false)
    }

    protected fun isSevenZFile(file: File): Boolean {
        if (!file.isFile || file.length() < 6L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val sig = ByteArray(6)
                fis.read(sig) == 6 &&
                    sig[0] == 0x37.toByte() &&
                    sig[1] == 0x7A.toByte() &&
                    sig[2] == 0xBC.toByte() &&
                    sig[3] == 0xAF.toByte() &&
                    sig[4] == 0x27.toByte() &&
                    sig[5] == 0x1C.toByte()
            }
        }.getOrDefault(false)
    }

    protected fun isRarFile(file: File): Boolean {
        if (!file.isFile || file.length() < 6L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val sig = ByteArray(6)
                fis.read(sig) == 6 &&
                    sig[0] == 0x52.toByte() &&
                    sig[1] == 0x61.toByte() &&
                    sig[2] == 0x72.toByte() &&
                    sig[3] == 0x21.toByte() &&
                    sig[4] == 0x1A.toByte() &&
                    sig[5] == 0x07.toByte()
            }
        }.getOrDefault(false)
    }

    protected fun normalizeRomFilename(rawName: String, fallbackExt: String): String {
        val clean = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("..", "_")
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .trim()
        val ext = clean.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val base = clean.substringBeforeLast('.').trim()
        return if (ext in romExtensions && base.isNotBlank()) clean else "${base.ifBlank { "game" }}.$fallbackExt"
    }

    protected fun deleteMatchingFilesIgnoreCase(context: Context, dirDoc: DocumentFile, fileName: String) {
        val dirPath = dirDoc.uri.path
        if (dirDoc.uri.scheme == "file" && !dirPath.isNullOrBlank()) {
            val dir = File(dirPath)
            dir.listFiles()
                ?.filter { !it.isDirectory && it.name.equals(fileName, ignoreCase = true) }
                ?.forEach { file ->
                    if (!file.delete()) {
                        Log.w(TAG, "Failed to delete pre-existing local file: ${file.absolutePath}")
                    }
                }
            return
        }
        runCatching {
            dirDoc.listFiles()
                .filter { !it.isDirectory && it.name?.equals(fileName, ignoreCase = true) == true }
                .forEach { existing ->
                    if (!existing.delete()) {
                        deleteDocumentSafely(context, existing.uri)
                    }
                }
        }
    }

    protected fun writeVerifiedFileDirectly(
        context: Context,
        dirDoc: DocumentFile,
        source: File,
        fileName: String,
    ): DocumentFile? {
        val expectedLength = source.length()
        if (expectedLength < MIN_VALID_ROM_BYTES) return null

        val destDirPath = dirDoc.uri.path
        if (dirDoc.uri.scheme == "file" && !destDirPath.isNullOrBlank()) {
            val dest = File(destDirPath, fileName)
            source.inputStream().use { input ->
                FileOutputStream(dest, false).use { output ->
                    val copied = input.copyTo(output)
                    output.flush()
                    if (copied != expectedLength) {
                        runCatching { dest.delete() }
                        return null
                    }
                }
            }
            if (!dest.isFile || dest.length() != expectedLength) {
                runCatching { dest.delete() }
                return null
            }
            return DocumentFile.fromFile(dest)
        }

        val created = dirDoc.createFile("application/octet-stream", fileName) ?: return null
        val outStream = runCatching { context.contentResolver.openOutputStream(created.uri, "wt") }.getOrNull()
            ?: runCatching { context.contentResolver.openOutputStream(created.uri, "w") }.getOrNull()
            ?: runCatching { context.contentResolver.openOutputStream(created.uri, "rwt") }.getOrNull()

        if (outStream == null) {
            runCatching { created.delete() }
            return null
        }

        val writtenBytes = outStream.use { out ->
            source.inputStream().use { input ->
                val copied = input.copyTo(out)
                out.flush()
                copied
            }
        }
        if (writtenBytes != expectedLength) {
            runCatching { created.delete() }
            return null
        }

        val reportedLength = created.length().takeIf { it > 0L }
            ?: runCatching {
                context.contentResolver.openAssetFileDescriptor(created.uri, "r")?.use { it.length }
            }.getOrNull()?.takeIf { it > 0L }
        if (reportedLength != null && reportedLength != expectedLength) {
            runCatching { created.delete() }
            return null
        }
        return created
    }

    protected fun resolveInstallDirectoryDoc(context: Context): DocumentFile? {
        for (folderStr in GrafxPrefs.getRomFoldersList()) {
            val dirUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            val doc = resolveDirectoryDocumentAccurately(context, dirUri)
            if (doc != null && doc.exists() && doc.canWrite()) return doc
        }
        val fallbackDir = RomRepository.getDefaultFallbackRomsDir(context)
        if (fallbackDir.isDirectory && fallbackDir.canWrite()) {
            return DocumentFile.fromFile(fallbackDir)
        }
        val internalFallback = File(context.filesDir, "roms").apply { mkdirs() }
        return if (internalFallback.isDirectory && internalFallback.canWrite()) {
            DocumentFile.fromFile(internalFallback)
        } else {
            null
        }
    }

    protected fun resolveParentDirectoryForRom(context: Context, oldUri: Uri?): DocumentFile? {
        if (oldUri != null) {
            if (oldUri.scheme == "file") {
                val parent = oldUri.path?.let(::File)?.parentFile
                if (parent != null && parent.isDirectory && parent.canWrite()) {
                    return DocumentFile.fromFile(parent)
                }
            } else if (oldUri.scheme == "content") {
                val safParent = findSafParentDirectory(context, oldUri)
                if (safParent != null && safParent.exists() && safParent.canWrite()) {
                    return safParent
                }
            }
        }
        return resolveInstallDirectoryDoc(context)
    }

    protected fun resolveDirectoryDocumentAccurately(context: Context, uri: Uri): DocumentFile? {
        if (uri.scheme == "file" || uri.scheme == null) {
            val dir = uri.path?.let(::File)
            return if (dir != null && dir.isDirectory) DocumentFile.fromFile(dir) else null
        }
        val treeRoot = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        val docId = if (DocumentsContract.isDocumentUri(context, uri)) {
            runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        } else {
            null
        }
        if (treeRoot != null && treeDocId != null && docId != null && docId != treeDocId && docId.startsWith(treeDocId)) {
            val rel = docId.removePrefix(treeDocId).trimStart('/', ':')
            var current: DocumentFile? = treeRoot
            for (segment in rel.split('/').filter { it.isNotEmpty() }) {
                current = current?.findFile(segment)?.takeIf { it.isDirectory }
                if (current == null) break
            }
            if (current != null && current.exists()) {
                return current
            }
        }
        return treeRoot
    }

    protected fun findSafParentDirectory(context: Context, childUri: Uri): DocumentFile? {
        val childId = runCatching { DocumentsContract.getDocumentId(childUri) }.getOrNull()
        for (folderStr in GrafxPrefs.getRomFoldersList()) {
            val treeUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            if (treeUri.scheme == "file") continue
            val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull() ?: continue
            if (!rootDoc.exists() || !rootDoc.isDirectory) continue
            val found = findParentInTree(rootDoc, childUri, childId, depth = 0)
            if (found != null) return found
        }
        return null
    }

    protected fun findParentInTree(
        dir: DocumentFile,
        targetUri: Uri,
        targetDocId: String?,
        depth: Int,
    ): DocumentFile? {
        if (depth > 8) return null
        for (child in dir.listFiles()) {
            if (child.isDirectory) {
                findParentInTree(child, targetUri, targetDocId, depth + 1)?.let { return it }
            } else {
                if (child.uri == targetUri) return dir
                if (targetDocId != null) {
                    val cId = runCatching { DocumentsContract.getDocumentId(child.uri) }.getOrNull()
                    if (cId == targetDocId) return dir
                }
            }
        }
        return null
    }

    protected fun tryResolveDirectFile(uri: Uri): File? {
        if (uri.scheme == "file") return uri.path?.let(::File)
        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
        if (docId.startsWith("primary:", ignoreCase = true)) {
            val rel = docId.substringAfter(':').trimStart('/')
            return if (rel.isEmpty()) File("/storage/emulated/0") else File("/storage/emulated/0", rel)
        }
        return null
    }

    protected fun deleteDocumentSafely(context: Context, uri: Uri): Boolean {
        return runCatching {
            if (uri.scheme == "file") {
                val f = uri.path?.let(::File) ?: return false
                return !f.exists() || f.delete()
            }
            val singleDoc = DocumentFile.fromSingleUri(context, uri)
            if (singleDoc?.delete() == true) return true
            if (runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)) {
                return true
            }
            val parent = findSafParentDirectory(context, uri)
            val targetId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            val matchedChild = parent?.listFiles()?.firstOrNull { c ->
                c.uri == uri || (targetId != null && runCatching { DocumentsContract.getDocumentId(c.uri) }.getOrNull() == targetId)
            }
            if (matchedChild?.delete() == true) return true
            DocumentFile.fromSingleUri(context, uri)?.exists() != true
        }.getOrDefault(false)
    }
}
