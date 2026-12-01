package com.stormgrafx.emulator.data

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.documentfile.provider.DocumentFile
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import com.stormgrafx.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.json.JSONObject
import ru.stormgames.grafx.NativeCore
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

object RomRepository {
    private val ROM_EXTENSIONS = setOf(
        "pce", "sgx", "cue", "chd", "ccd", "iso",
        "p6", "cas", "d88", "t88", "cmt", "fdi", "hdi", "nhd", "d98", "xdf", "nfd", "rom", "bin"
    )
    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z")

    fun getDefaultFallbackRomsDir(context: Context): File {
        val ext = File("/storage/emulated/0/STORM GRAFX/roms")
        if (ext.exists() || ext.parentFile?.canWrite() == true) {
            ext.mkdirs()
            return ext
        }
        return File(context.getExternalFilesDir(null) ?: context.filesDir, "roms").apply { mkdirs() }
    }

    fun hasLocalFallbackRoms(context: Context): Boolean {
        val dir = getDefaultFallbackRomsDir(context)
        if (!dir.isDirectory) return false
        return dir.listFiles()?.any { f ->
            f.isFile && f.extension.lowercase() in (ROM_EXTENSIONS + ARCHIVE_EXTENSIONS)
        } == true
    }

    suspend fun scanFolders(context: Context, forceRescan: Boolean = false): List<RomEntry> = withContext(Dispatchers.IO) {
        val existingByUri = GrafxPrefs.getCachedRoms().associateBy { it.uriString }
        val result = mutableListOf<RomEntry>()
        val folders = GrafxPrefs.getRomFolders()

        for (folderStr in folders) {
            val treeUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            if (treeUri.scheme == "file") {
                val dir = treeUri.path?.let { File(it) } ?: continue
                if (dir.isDirectory) scanLocalDir(context, dir, existingByUri, result, depth = 0, forceRescan = forceRescan)
                continue
            }
            val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: continue
            if (!rootDoc.exists() || !rootDoc.isDirectory) continue
            scanDocumentDir(context, rootDoc, existingByUri, result, depth = 0, forceRescan = forceRescan)
        }

        val fallbackDir = getDefaultFallbackRomsDir(context)
        if (fallbackDir.isDirectory) {
            scanLocalDir(context, fallbackDir, existingByUri, result, depth = 0, forceRescan = forceRescan)
        }

        val deduped = result.distinctBy { it.uriString }
        GrafxPrefs.saveCachedRoms(deduped)
        deduped
    }

    private fun isCompanionBinaryForCue(dirFiles: Set<String>, fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext != "bin" && ext != "img" && ext != "iso") return false
        val base = fileName.substringBeforeLast('.').lowercase()
        return dirFiles.any { f ->
            val fl = f.lowercase()
            fl.endsWith(".cue") && base.startsWith(fl.removeSuffix(".cue"))
        }
    }

    private fun scanLocalDir(
        context: Context,
        dir: File,
        existingByUri: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ) {
        if (depth > 8) return
        val children = dir.listFiles() ?: return
        val fileNames = children.filter { it.isFile }.map { it.name }.toSet()
        for (child in children) {
            if (child.isDirectory) {
                scanLocalDir(context, child, existingByUri, out, depth + 1, forceRescan)
                continue
            }
            val name = child.name
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            if (isCompanionBinaryForCue(fileNames, name)) continue
            val uri = Uri.fromFile(child)
            val uriStr = uri.toString()
            val prev = existingByUri[uriStr]
            val childSize = child.length()
            if (!forceRescan && prev != null && prev.md5.isNotBlank() && (ext in ARCHIVE_EXTENSIONS || childSize <= 0L || prev.romSize == childSize)) {
                out.add(prev)
                continue
            }
            val inspected = inspectUri(context, uri, name, child.absolutePath)?.let { fresh ->
                if (prev != null) {
                    fresh.copy(
                        isFavorite = prev.isFavorite,
                        coreOverride = prev.coreOverride,
                        softPatchUri = prev.softPatchUri,
                        customName = prev.customName,
                        lastPlayedEpochMs = prev.lastPlayedEpochMs,
                        totalPlaySeconds = prev.totalPlaySeconds,
                    )
                } else fresh
            }
            if (inspected != null) out.add(inspected)
        }
    }

    private fun scanDocumentDir(
        context: Context,
        dir: DocumentFile,
        existingByUri: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ) {
        if (depth > 8) return
        val children = dir.listFiles()
        val fileNames = children.mapNotNull { if (it.isFile) it.name else null }.toSet()
        for (child in children) {
            if (child.isDirectory) {
                scanDocumentDir(context, child, existingByUri, out, depth + 1, forceRescan)
                continue
            }
            val name = child.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            if (isCompanionBinaryForCue(fileNames, name)) continue

            val uriStr = child.uri.toString()
            val prev = existingByUri[uriStr]
            val childSize = child.length()
            if (!forceRescan && prev != null && prev.md5.isNotBlank() && (ext in ARCHIVE_EXTENSIONS || childSize <= 0L || prev.romSize == childSize)) {
                out.add(prev)
                continue
            }
            val inspected = inspectUri(context, child.uri, name, null)?.let { fresh ->
                if (prev != null) {
                    fresh.copy(
                        isFavorite = prev.isFavorite,
                        coreOverride = prev.coreOverride,
                        softPatchUri = prev.softPatchUri,
                        customName = prev.customName,
                        lastPlayedEpochMs = prev.lastPlayedEpochMs,
                        totalPlaySeconds = prev.totalPlaySeconds,
                    )
                } else fresh
            }
            if (inspected != null) out.add(inspected)
        }
    }

    fun inspectUri(context: Context, uri: Uri, fileNameHint: String? = null, directFilePath: String? = null): RomEntry? {
        val name = fileNameHint ?: resolveFileName(context, uri)
        val ext = name.substringAfterLast('.', "").lowercase()
        val hint = inferPlatformHintFromPath(directFilePath ?: name)
        val rawJson = if (!directFilePath.isNullOrBlank() && ext !in ARCHIVE_EXTENSIONS) {
            NativeCore.nativeInspectRomFile(directFilePath, hint)
        } else if (ext in setOf("cue", "chd", "iso", "ccd", "hdi", "nhd")) {
            val filePath = if (uri.scheme == "file") uri.path else null
            if (!filePath.isNullOrBlank()) {
                NativeCore.nativeInspectRomFile(filePath, hint)
            } else {
                val head = readHeadBytes(context, uri, 65536) ?: return null
                NativeCore.nativeInspectRomBuffer(head, name, hint)
            }
        } else {
            val pair = runCatching { extractRomBytes(context, uri, name, ext) }.getOrNull() ?: return null
            NativeCore.nativeInspectRomBuffer(pair.first, pair.second, hint)
        } ?: return null

        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val platform = obj.optInt("platform", NativeCore.PLATFORM_AUTO)
        if (platform <= 0) return null
        val sizeBytes = obj.optLong("size", 0L).coerceAtLeast(if (directFilePath != null) File(directFilePath).length() else 0L)

        return RomEntry(
            uriString = uri.toString(),
            fileName = name,
            internalTitle = obj.optString("title", "").ifBlank { name.substringBeforeLast('.') },
            platform = platform,
            gameCode = obj.optString("game_code", ""),
            region = obj.optString("region", "").ifBlank { detectRegionFallback(name) },
            crc32 = obj.optLong("crc32", 0L),
            md5 = obj.optString("md5", "").ifBlank { sha1Hex(uri.toString()).take(32) },
            romSize = sizeBytes,
            hwFlags = 0,
        )
    }

    private fun inferPlatformHintFromPath(path: String): Int {
        val l = path.lowercase()
        return when {
            "pc-fx" in l || "pcfx" in l -> NativeCore.PLATFORM_PCFX
            "pc-9821" in l || "pc9821" in l -> NativeCore.PLATFORM_PC9821
            "pc-98" in l || "pc98" in l || l.endsWith(".hdi") || l.endsWith(".nhd") || l.endsWith(".fdi") || l.endsWith(".d98") || l.endsWith(".xdf") || l.endsWith(".nfd") -> NativeCore.PLATFORM_PC9801
            "pc-88" in l || "pc88" in l || l.endsWith(".t88") -> NativeCore.PLATFORM_PC8801
            "pc-80" in l || "pc80" in l -> NativeCore.PLATFORM_PC8001
            "pc-66" in l || "pc66" in l -> NativeCore.PLATFORM_PC6601
            "pc-60" in l || "pc60" in l || l.endsWith(".p6") || l.endsWith(".cas") -> NativeCore.PLATFORM_PC6001
            "turboexpress" in l || "pc engine gt" in l -> NativeCore.PLATFORM_TURBOEXPRESS
            "supergrafx" in l || l.endsWith(".sgx") -> NativeCore.PLATFORM_SGFX
            "turbografx-cd" in l || "cd-rom" in l || l.endsWith(".cue") || l.endsWith(".chd") || l.endsWith(".ccd") || l.endsWith(".iso") -> NativeCore.PLATFORM_TGCD
            else -> NativeCore.PLATFORM_AUTO
        }
    }

    private fun readHeadBytes(context: Context, uri: Uri, maxBytes: Int): ByteArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(maxBytes)
            val n = input.read(buf)
            if (n > 0) buf.copyOf(n) else ByteArray(0)
        }
    }.getOrNull()

    fun resolveFileName(context: Context, uri: Uri): String {
        DocumentFile.fromSingleUri(context, uri)?.name?.let { return it }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "game.pce"
    }

    suspend fun materializeRomToCache(context: Context, rom: RomEntry): File? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(rom.uriString)
        if (uri.scheme == "file") {
            val f = uri.path?.let { File(it) }
            if (f != null && f.isFile) return@withContext f
        }
        val ext = rom.fileName.substringAfterLast('.', "").lowercase()
        val pair = runCatching { extractRomBytes(context, uri, rom.fileName, ext) }.getOrNull() ?: return@withContext null
        val (bytes, innerName) = pair
        val cacheDir = File(context.cacheDir, "active_roms").apply { mkdirs() }
        val safeName = innerName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = File(cacheDir, safeName)
        FileOutputStream(outFile).use { it.write(bytes) }
        outFile
    }

    suspend fun materializeUriToCache(context: Context, uri: Uri, prefix: String): File? = withContext(Dispatchers.IO) {
        val name = resolveFileName(context, uri).replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dir = File(context.cacheDir, prefix).apply { mkdirs() }
        val outFile = File(dir, name)
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            } ?: return@withContext null
            outFile
        }.getOrNull()
    }

    private fun extractRomBytes(context: Context, uri: Uri, name: String, ext: String): Pair<ByteArray, String>? {
        if (ext == "zip") {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val eExt = entry.name.substringAfterLast('.', "").lowercase()
                        if (eExt in ROM_EXTENSIONS) {
                            return zis.readBytes() to entry.name.substringAfterLast('/')
                        }
                    }
                }
            }
            return null
        }
        if (ext == "7z") {
            val tmpArchive = File.createTempFile("storm_grafx_", ".7z", context.cacheDir)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmpArchive).use { output -> input.copyTo(output) }
                } ?: return null
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val eExt = entry.name.substringAfterLast('.', "").lowercase()
                        if (eExt in ROM_EXTENSIONS) {
                            val bytes = ByteArray(entry.size.toInt())
                            var offset = 0
                            while (offset < bytes.size) {
                                val rd = sz.read(bytes, offset, bytes.size - offset)
                                if (rd <= 0) break
                                offset += rd
                            }
                            return bytes to entry.name.substringAfterLast('/')
                        }
                    }
                }
            } finally {
                tmpArchive.delete()
            }
            return null
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        return bytes to name
    }

    private fun sha1Hex(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    fun getRomStorageKey(rom: RomEntry): String {
        val seed = if (rom.md5.isNotBlank()) rom.md5 else rom.uriString
        return sha1Hex(seed).take(24)
    }

    fun getSaveDir(context: Context): File {
        val ext = File("/storage/emulated/0/STORM GRAFX/saves")
        if (ext.exists() || ext.parentFile?.canWrite() == true) {
            ext.mkdirs()
            return ext
        }
        return File(context.getExternalFilesDir(null) ?: context.filesDir, "saves").apply { mkdirs() }
    }

    fun getStateDir(context: Context): File {
        val ext = File("/storage/emulated/0/STORM GRAFX/states")
        if (ext.exists() || ext.parentFile?.canWrite() == true) {
            ext.mkdirs()
            return ext
        }
        return File(context.getExternalFilesDir(null) ?: context.filesDir, "states").apply { mkdirs() }
    }

    fun getSramFile(context: Context, rom: RomEntry): File =
        File(getSaveDir(context), "${getRomStorageKey(rom)}.sav")

    fun getStateFile(context: Context, rom: RomEntry, slot: Int): File =
        File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.ss")

    fun getStateThumbFile(context: Context, rom: RomEntry, slot: Int): File =
        File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.png")

    fun updateRomInCache(uriString: String, transform: (RomEntry) -> RomEntry): List<RomEntry> {
        val current = GrafxPrefs.getCachedRoms()
        val updated = current.map { entry ->
            if (entry.uriString == uriString) transform(entry) else entry
        }
        GrafxPrefs.saveCachedRoms(updated)
        return updated
    }

    @StringRes
    fun regionRes(rawRegion: String): Int? = when (rawRegion.trim().lowercase()) {
        "usa", "us", "u" -> R.string.region_usa
        "europe", "eur", "eu", "e" -> R.string.region_europe
        "japan", "jpn", "jp", "j" -> R.string.region_japan
        "russia", "rus", "ru" -> R.string.region_russia
        "world", "ww", "w" -> R.string.region_world
        else -> null
    }

    fun localizeRegion(rawRegion: String): String {
        val resId = regionRes(rawRegion) ?: return rawRegion
        return StormGrafxApplication.appString(resId)
    }

    @Composable
    fun localizedRegion(rawRegion: String): String {
        val resId = regionRes(rawRegion) ?: return rawRegion
        return stringResource(resId)
    }

    private fun detectRegionFallback(fileName: String): String {
        val u = fileName.uppercase()
        return when {
            "(USA" in u || "(U)" in u || "[U]" in u || "[US]" in u -> "USA"
            "(EUR" in u || "(E)" in u || "[E]" in u || "[EU]" in u -> "Europe"
            "(JPN" in u || "(JAPAN" in u || "(J)" in u || "[J]" in u || "[JP]" in u -> "Japan"
            "(RUS" in u || "(RUSSIA" in u || "[RU]" in u || "[RUS]" in u -> "Russia"
            else -> "World"
        }
    }
}
