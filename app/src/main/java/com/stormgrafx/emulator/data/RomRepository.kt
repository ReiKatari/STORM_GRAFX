package com.stormgrafx.emulator.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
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
    val ROM_EXTENSIONS = setOf(
        "pce", "sgx", "hes", "pcfx", "cue", "chd", "ccd", "toc", "m3u", "iso",
        "p6", "p6t", "cas", "wav", "d88", "88d", "t88", "n88", "cmt", "n80",
        "fdi", "hdi", "nhd", "vhd", "d98", "thd", "fdd", "2hd", "xdf", "nfd", "nfdi",
        "rom", "bin"
    )
    private val DISC_OR_LARGE_EXTENSIONS = setOf(
        "cue", "chd", "iso", "ccd", "toc", "m3u", "pcfx",
        "hdi", "nhd", "vhd", "thd", "fdi", "d88", "88d", "t88", "n88", "d98", "fdd", "2hd", "xdf", "nfd", "nfdi", "part"
    )
    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z")

    private const val AUTO_DISCOVERED_GAMES_ROOT = "/storage/emulated/0/GAMES"
    val AUTO_DISCOVERED_PLATFORM_FOLDERS = listOf(
        "CONSOLES/NEC TurboGrafx-16",
        "CONSOLES/NEC TurboGrafx-CD",
        "CONSOLES/NEC SuperGrafx",
        "CONSOLES/NEC PC-FX",
        "PERSONAL COMPUTERS/NEC PC-6001",
        "PERSONAL COMPUTERS/NEC PC-8001",
        "PERSONAL COMPUTERS/NEC PC-8801",
        "PERSONAL COMPUTERS/NEC PC-9801",
        "PERSONAL COMPUTERS/NEC PC-9821",
    )

    fun getAutoDiscoveredPlatformDirs(): List<File> =
        AUTO_DISCOVERED_PLATFORM_FOLDERS
            .map { File(AUTO_DISCOVERED_GAMES_ROOT, it) }
            .filter { it.isDirectory && it.canRead() }

    private fun resolvePrimaryStorageDir(treeUri: Uri): File? {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
        if (!docId.startsWith("primary:", ignoreCase = true)) return null
        val rel = docId.substringAfter(':').trimStart('/')
        return if (rel.isEmpty()) File("/storage/emulated/0") else File("/storage/emulated/0", rel)
    }

    private fun dirHasRomFiles(dir: File, depth: Int = 0): Boolean {
        if (depth > 4 || !dir.isDirectory || !dir.canRead()) return false
        val children = dir.listFiles() ?: return false
        for (f in children) {
            if (f.isFile && f.extension.lowercase() in (ROM_EXTENSIONS + ARCHIVE_EXTENSIONS)) return true
            if (f.isDirectory && dirHasRomFiles(f, depth + 1)) return true
        }
        return false
    }

    fun getDefaultFallbackRomsDir(context: Context): File {
        val ext = File("/storage/emulated/0/STORM GRAFX/roms")
        if (ext.exists() || ext.parentFile?.canWrite() == true) {
            ext.mkdirs()
            return ext
        }
        return File(context.getExternalFilesDir(null) ?: context.filesDir, "roms").apply { mkdirs() }
    }

    fun hasLocalFallbackRoms(context: Context): Boolean {
        if (dirHasRomFiles(getDefaultFallbackRomsDir(context))) return true
        return getAutoDiscoveredPlatformDirs().any { dirHasRomFiles(it) }
    }

    suspend fun scanFolders(context: Context, forceRescan: Boolean = false): List<RomEntry> = withContext(Dispatchers.IO) {
        val existingByUri = GrafxPrefs.getCachedRoms().associateBy { it.uriString }
        val result = mutableListOf<RomEntry>()
        val folders = GrafxPrefs.getRomFolders()
        val coveredLocalRoots = HashSet<String>()

        fun isAlreadyCoveredLocalDir(dir: File): Boolean {
            val key = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
            if (key in coveredLocalRoots) return true
            return coveredLocalRoots.any { root ->
                key.startsWith("$root/") || key.startsWith("$root\\")
            }
        }

        fun scanLocalIfUncovered(dir: File) {
            if (!dir.isDirectory || !dir.canRead() || isAlreadyCoveredLocalDir(dir)) return
            val key = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
            coveredLocalRoots.add(key)
            scanLocalDir(context, dir, existingByUri, result, depth = 0, forceRescan = forceRescan)
        }

        for (folderStr in folders) {
            val treeUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            if (treeUri.scheme == "file") {
                val dir = treeUri.path?.let { File(it) } ?: continue
                scanLocalIfUncovered(dir)
                continue
            }
            val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: continue
            if (!rootDoc.exists() || !rootDoc.isDirectory) continue
            resolvePrimaryStorageDir(treeUri)?.let { mapped ->
                val key = runCatching { mapped.canonicalPath }.getOrElse { mapped.absolutePath }
                coveredLocalRoots.add(key)
            }
            scanDocumentDir(context, rootDoc, existingByUri, result, depth = 0, forceRescan = forceRescan, folderPath = rootDoc.name ?: "")
        }

        for (platformDir in getAutoDiscoveredPlatformDirs()) {
            scanLocalIfUncovered(platformDir)
        }

        scanLocalIfUncovered(getDefaultFallbackRomsDir(context))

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
            if (!forceRescan && prev != null && prev.md5.isNotBlank() && (prev.crc32 != 0L || ext in DISC_OR_LARGE_EXTENSIONS) && (ext in ARCHIVE_EXTENSIONS || childSize <= 0L || prev.romSize == childSize)) {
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
        folderPath: String = "",
    ) {
        if (depth > 8) return
        val children = dir.listFiles()
        val fileNames = children.mapNotNull { if (it.isFile) it.name else null }.toSet()
        for (child in children) {
            if (child.isDirectory) {
                val subPath = if (folderPath.isBlank()) (child.name ?: "") else "$folderPath/${child.name ?: ""}"
                scanDocumentDir(context, child, existingByUri, out, depth + 1, forceRescan, subPath)
                continue
            }
            val name = child.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            if (isCompanionBinaryForCue(fileNames, name)) continue

            val uriStr = child.uri.toString()
            val prev = existingByUri[uriStr]
            val childSize = child.length()
            if (!forceRescan && prev != null && prev.md5.isNotBlank() && (prev.crc32 != 0L || ext in DISC_OR_LARGE_EXTENSIONS) && (ext in ARCHIVE_EXTENSIONS || childSize <= 0L || prev.romSize == childSize)) {
                out.add(prev)
                continue
            }
            val pathHint = if (folderPath.isBlank()) name else "$folderPath/$name"
            val inspected = inspectUri(context, child.uri, name, null, pathHint = pathHint)?.let { fresh ->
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

    fun inspectUri(
        context: Context,
        uri: Uri,
        fileNameHint: String? = null,
        directFilePath: String? = null,
        platformHintOverride: Int = NativeCore.PLATFORM_AUTO,
        pathHint: String? = null,
    ): RomEntry? {
        val name = fileNameHint ?: resolveFileName(context, uri)
        val ext = name.substringAfterLast('.', "").lowercase()
        val hint = if (platformHintOverride != NativeCore.PLATFORM_AUTO) {
            platformHintOverride
        } else {
            inferPlatformHintFromPath(directFilePath ?: pathHint ?: name)
        }
        val rawInfo = if (!directFilePath.isNullOrBlank() && ext !in ARCHIVE_EXTENSIONS) {
            NativeCore.nativeInspectRomFile(directFilePath, hint)
        } else if (ext in DISC_OR_LARGE_EXTENSIONS) {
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

        val info = NativeCore.parseRomInfo(rawInfo) ?: return null
        if (info.platform <= 0) return null
        val fileLen = if (!directFilePath.isNullOrBlank()) {
            File(directFilePath).length()
        } else if (uri.scheme == "file") {
            uri.path?.let { File(it).length() } ?: 0L
        } else {
            runCatching { DocumentFile.fromSingleUri(context, uri)?.length() ?: 0L }.getOrDefault(0L)
        }
        val sizeBytes = info.romSize.coerceAtLeast(fileLen)

        return RomEntry(
            uriString = uri.toString(),
            fileName = name,
            internalTitle = info.title.ifBlank { name.substringBeforeLast('.') },
            platform = info.platform,
            gameCode = info.gameCode,
            region = info.region.ifBlank { detectRegionFallback(name) },
            crc32 = info.crc32,
            md5 = info.md5.ifBlank { sha1Hex(uri.toString()).take(32) },
            romSize = sizeBytes,
            hwFlags = info.hwFlags,
        )
    }

    private fun inferPlatformHintFromPath(path: String): Int {
        val l = path.lowercase().replace('_', ' ')
        val norm = l.replace("-", "").replace(" ", "")
        return when {
            "pc-fx" in l || "pcfx" in norm -> NativeCore.PLATFORM_PCFX
            "pc-9821" in l || "pc9821" in norm || "9821" in l -> NativeCore.PLATFORM_PC9821
            "pc-98" in l || "pc98" in norm -> NativeCore.PLATFORM_PC9801
            "pc-88" in l || "pc88" in norm -> NativeCore.PLATFORM_PC8801
            "pc-80" in l || "pc80" in norm -> NativeCore.PLATFORM_PC8001
            "pc-66" in l || "pc66" in norm || "6601" in l -> NativeCore.PLATFORM_PC6601
            "pc-60" in l || "pc60" in norm -> NativeCore.PLATFORM_PC6001
            "turboexpress" in norm || "pc engine gt" in l -> NativeCore.PLATFORM_TG16
            "supergrafx" in l -> NativeCore.PLATFORM_SGFX
            "turbografx-cd" in l || "pc engine cd" in l || "cd-rom" in l -> NativeCore.PLATFORM_TGCD
            "turbografx-16" in l || "pc engine" in l -> NativeCore.PLATFORM_TG16
            l.endsWith(".hdi") || l.endsWith(".nhd") || l.endsWith(".fdi") || l.endsWith(".d98") || l.endsWith(".xdf") || l.endsWith(".nfd") -> NativeCore.PLATFORM_PC9801
            l.endsWith(".t88") || l.endsWith(".88d") || l.endsWith(".d88") -> NativeCore.PLATFORM_PC8801
            l.endsWith(".p6") || l.endsWith(".p6t") || l.endsWith(".cas") -> NativeCore.PLATFORM_PC6001
            l.endsWith(".sgx") -> NativeCore.PLATFORM_SGFX
            l.endsWith(".iso") -> NativeCore.PLATFORM_PC9821
            l.endsWith(".cue") || l.endsWith(".chd") || l.endsWith(".ccd") -> NativeCore.PLATFORM_TGCD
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

    private fun archiveEntryPriority(ext: String): Int = when (ext.lowercase()) {
        "cue" -> 5
        "m3u" -> 4
        "chd" -> 3
        "pce", "sgx", "d88", "fdi", "hdi", "nhd", "p6", "cas",
        "ccd", "toc", "hes", "p6t", "n80", "n88", "88d", "t88",
        "cmt", "pcfx", "vhd", "d98", "thd", "fdd", "2hd", "xdf",
        "nfd", "nfdi", "rom" -> 2
        "bin", "iso", "img" -> 1
        else -> 0
    }

    private fun extractCueReferencedFiles(cueFile: File): Set<String> {
        val refs = hashSetOf<String>()
        runCatching {
            val regex = Regex("""^\s*FILE\s+(?:"([^"]+)"|(\S+))""", RegexOption.IGNORE_CASE)
            cueFile.forEachLine { line ->
                val m = regex.find(line) ?: return@forEachLine
                val raw = m.groupValues[1].ifBlank { m.groupValues[2] }.trim()
                if (raw.isNotEmpty()) {
                    refs.add(File(raw.replace('\\', '/')).name.lowercase())
                }
            }
        }
        return refs
    }

    suspend fun materializeRomToCache(context: Context, rom: RomEntry): File? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(rom.uriString)
        if (uri.scheme == "file") {
            val f = uri.path?.let { File(it) }
            if (f != null && f.isFile) return@withContext f
        }
        val cacheDir = File(context.cacheDir, "active_roms").apply { mkdirs() }
        val safeBaseName = rom.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "game.pce" }
        val ext = rom.fileName.substringAfterLast('.', "").lowercase()
        val archiveSubDirName = (rom.md5.ifBlank { safeBaseName.substringBeforeLast('.') }).replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "rom" }
        val extractableExts = ROM_EXTENSIONS + setOf("img", "sub", "ogg", "flac")
        if (ext == "zip") {
            return@withContext runCatching {
                val archiveDir = File(cacheDir, archiveSubDirName).apply { mkdirs() }
                var mainOut: File? = null
                var bestPriority = -1
                context.contentResolver.openInputStream(uri)?.buffered()?.use { stream ->
                    ZipInputStream(stream).use { zis ->
                        val buf = ByteArray(65536)
                        while (true) {
                            val entry = zis.nextEntry ?: break
                            if (entry.isDirectory) continue
                            val rawName = File(entry.name.replace('\\', '/')).name
                            if (rawName.isBlank() || rawName == "." || rawName == ".." || rawName.contains('/') || rawName.contains('\\')) continue
                            val eExt = rawName.substringAfterLast('.', "").lowercase()
                            if (eExt in extractableExts) {
                                val target = File(archiveDir, rawName)
                                FileOutputStream(target).use { out ->
                                    while (true) {
                                        val rd = zis.read(buf)
                                        if (rd <= 0) break
                                        out.write(buf, 0, rd)
                                    }
                                }
                                if (eExt in ROM_EXTENSIONS) {
                                    val prio = archiveEntryPriority(eExt)
                                    if (mainOut == null || prio > bestPriority) {
                                        mainOut = target
                                        bestPriority = prio
                                    }
                                }
                            }
                        }
                    }
                }
                mainOut
            }.getOrNull()
        }
        if (ext == "7z") {
            val tmpArchive = File.createTempFile("storm_grafx_", ".7z", context.cacheDir)
            return@withContext try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmpArchive).use { output -> input.copyTo(output, 65536) }
                } ?: return@withContext null
                val archiveDir = File(cacheDir, archiveSubDirName).apply { mkdirs() }
                var mainOut: File? = null
                var bestPriority = -1
                val buf = ByteArray(65536)
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val rawName = File(entry.name.replace('\\', '/')).name
                        if (rawName.isBlank() || rawName == "." || rawName == ".." || rawName.contains('/') || rawName.contains('\\')) continue
                        val eExt = rawName.substringAfterLast('.', "").lowercase()
                        if (eExt in extractableExts) {
                            val target = File(archiveDir, rawName)
                            FileOutputStream(target).use { out ->
                                while (true) {
                                    val rd = sz.read(buf)
                                    if (rd <= 0) break
                                    out.write(buf, 0, rd)
                                }
                            }
                            if (eExt in ROM_EXTENSIONS) {
                                val prio = archiveEntryPriority(eExt)
                                if (mainOut == null || prio > bestPriority) {
                                    mainOut = target
                                    bestPriority = prio
                                }
                            }
                        }
                    }
                }
                mainOut
            } catch (_: Throwable) {
                null
            } finally {
                tmpArchive.delete()
            }
        }
        if (ext == "cue") {
            val cueDir = File(cacheDir, archiveSubDirName).apply { mkdirs() }
            val origCueName = File(rom.fileName.replace('\\', '/')).name.ifBlank { "disc.cue" }
            val outFile = File(cueDir, origCueName)
            return@withContext runCatching {
                val expectedLen = DocumentFile.fromSingleUri(context, uri)?.length() ?: -1L
                if (!outFile.isFile || outFile.length() == 0L || (expectedLen > 0L && outFile.length() != expectedLen)) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(outFile).use { output -> input.copyTo(output, 65536) }
                    } ?: return@withContext null
                }
                val referencedNames = extractCueReferencedFiles(outFile)
                val stem = rom.fileName.substringBeforeLast('.').lowercase()
                val parentDoc = runCatching {
                    val docUriStr = rom.uriString
                    GrafxPrefs.romFoldersState.value.asSequence()
                        .mapNotNull { DocumentFile.fromTreeUri(context, Uri.parse(it)) }
                        .firstOrNull { folder ->
                            folder.listFiles().any { it.uri.toString() == docUriStr || it.name.equals(origCueName, ignoreCase = true) }
                        }
                }.getOrNull()
                val foldersToScan = if (parentDoc != null) {
                    listOf(parentDoc)
                } else {
                    GrafxPrefs.romFoldersState.value.mapNotNull { DocumentFile.fromTreeUri(context, Uri.parse(it)) }
                }
                val trackExts = setOf("bin", "img", "iso", "wav", "ogg", "flac", "sub")
                foldersToScan.forEach { tree ->
                    tree.listFiles().forEach { sib ->
                        val sName = sib.name ?: return@forEach
                        val sLower = sName.lowercase()
                        val sExt = sLower.substringAfterLast('.', "")
                        val matched = sLower in referencedNames ||
                            (sExt in trackExts && sLower.substringBeforeLast('.').startsWith(stem))
                        if (matched && sExt in trackExts) {
                            val sibOut = File(cueDir, sName)
                            val sibLen = sib.length()
                            if (!sibOut.isFile || (sibLen > 0L && sibOut.length() != sibLen)) {
                                context.contentResolver.openInputStream(sib.uri)?.use { sin ->
                                    FileOutputStream(sibOut).use { sout -> sin.copyTo(sout, 65536) }
                                }
                            }
                        }
                    }
                }
                outFile
            }.getOrNull()
        }
        val outFile = File(cacheDir, safeBaseName)
        runCatching {
            val expectedLen = DocumentFile.fromSingleUri(context, uri)?.length() ?: -1L
            if (!outFile.isFile || outFile.length() == 0L || (expectedLen > 0L && outFile.length() != expectedLen)) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output, 65536) }
                } ?: return@withContext null
            }
            outFile
        }.getOrNull()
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

    fun canonicalRegionCode(rawRegion: String): String = when (rawRegion.trim().lowercase()) {
        "usa", "us", "u", "united states" -> "USA"
        "europe", "eur", "eu", "e", "pal" -> "EUR"
        "japan", "jpn", "jp", "j" -> "JPN"
        "russia", "rus", "ru" -> "RUS"
        "world", "ww", "w", "wld" -> "WW"
        "korea", "kor", "kr", "k", "south korea" -> "KOR"
        "china", "chn", "cn", "zh" -> "CHN"
        "australia", "aus", "au" -> "AUS"
        "brazil", "bra", "br" -> "BRA"
        "canada", "can", "ca" -> "CAN"
        "uk", "gb", "united kingdom", "england" -> "UK"
        "france", "fra", "fr" -> "FRA"
        "germany", "deu", "ger", "de" -> "GER"
        "spain", "esp", "spa", "es" -> "SPA"
        "italy", "ita", "it" -> "ITA"
        "asia", "as" -> "ASA"
        "taiwan", "twn", "tw" -> "TWN"
        "hong kong", "hkg", "hk" -> "HKG"
        else -> {
            val trimmed = rawRegion.trim().uppercase()
            if (trimmed.isBlank()) "WW" else trimmed
        }
    }

    fun localizeRegion(rawRegion: String): String = canonicalRegionCode(rawRegion)

    @Composable
    fun localizedRegion(rawRegion: String): String = canonicalRegionCode(rawRegion)

    private fun detectRegionFallback(fileName: String): String {
        val u = fileName.uppercase()
        return when {
            "(USA" in u || "(U)" in u || "[U]" in u || "[US]" in u -> "USA"
            "(EUR" in u || "(E)" in u || "[E]" in u || "[EU]" in u -> "EUR"
            "(JPN" in u || "(JAPAN" in u || "(J)" in u || "[J]" in u || "[JP]" in u -> "JPN"
            "(RUS" in u || "(RUSSIA" in u || "[RU]" in u || "[RUS]" in u -> "RUS"
            "(KOR" in u || "(KOREA" in u || "[KR]" in u -> "KOR"
            "(CHN" in u || "(CHINA" in u || "[CN]" in u -> "CHN"
            "(BRA" in u || "(BRAZIL" in u || "[BR]" in u -> "BRA"
            "(FRA" in u || "(FRANCE" in u || "[FR]" in u -> "FRA"
            "(GER" in u || "(GERMANY" in u || "[DE]" in u -> "GER"
            "(SPA" in u || "(SPAIN" in u || "[ES]" in u -> "SPA"
            "(ITA" in u || "(ITALY" in u || "[IT]" in u -> "ITA"
            "(AUS" in u || "(AUSTRALIA" in u || "[AU]" in u -> "AUS"
            "(TWN" in u || "(TAIWAN" in u || "[TW]" in u -> "TWN"
            else -> "WW"
        }
    }
}
