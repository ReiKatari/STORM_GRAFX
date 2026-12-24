package com.stormgrafx.emulator.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.Composable
import androidx.documentfile.provider.DocumentFile
import com.stormgrafx.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import ru.stormgames.grafx.NativeCore
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

object RomRepository {
    val ROM_EXTENSIONS = setOf(
        "pce", "sgx", "hes", "pcfx", "cue", "chd", "ccd", "toc", "m3u", "iso", "img",
        "p6", "p6t", "cas", "wav", "d88", "88d", "t88", "n88", "cmt", "n80",
        "fdi", "hdi", "nhd", "vhd", "d98", "thd", "fdd", "2hd", "xdf", "nfd", "nfdi",
        "rom", "bin"
    )
    private val DISC_OR_LARGE_EXTENSIONS = setOf(
        "cue", "chd", "iso", "img", "ccd", "toc", "m3u", "pcfx",
        "hdi", "nhd", "vhd", "thd", "fdi", "d88", "88d", "t88", "n88", "d98", "fdd", "2hd", "xdf", "nfd", "nfdi", "part"
    )
    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z")

    private val GENERIC_ROM_BASENAMES = setOf(
        "disc", "disk", "cd", "cd1", "cd2", "cd3", "cd4",
        "disc1", "disc2", "disc3", "disc4", "disc 1", "disc 2", "disc 3", "disc 4",
        "disk1", "disk2", "disk3", "disk4", "disk 1", "disk 2", "disk 3", "disk 4",
        "game", "rom", "image", "iso", "cue", "chd", "gdi", "pce", "pcfx", "sgx",
        "track", "track01", "track 01", "track1", "track 1",
        "title", "boot", "eboot", "main", "start", "launch", "default", "data", "content",
    )

    private val GENERIC_PARENT_FOLDERS = setOf(
        "nec turbografx-16", "nec pc engine", "nec turbografx-cd", "nec pc engine cd",
        "nec supergrafx", "nec turboexpress", "nec pc-fx",
        "nec pc-6001", "nec pc-6601", "nec pc-8001", "nec pc-8801", "nec pc-9801", "nec pc-9821",
        "turbografx-16", "turbografx 16", "pc engine", "turbografx-cd", "turbografx cd",
        "pc engine cd", "pce cd", "pce-cd", "supergrafx", "turboexpress", "pc-fx", "pcfx",
        "pc-6001", "pc-6601", "pc-8001", "pc-8801", "pc-9801", "pc-9821",
        "roms", "games", "consoles", "personal computers", "computers", "handhelds", "arcades",
        "downloads", "download", "primary", "sdcard", "storage", "emulated", "0", "storm grafx",
        "cue", "chd", "iso", "ccd", "toc", "code", "content", "meta", "data",
    )

    fun isGenericRomTitle(raw: String?): Boolean {
        val t = raw?.trim().orEmpty()
        if (t.isEmpty()) return true
        val clean = t.substringAfterLast('/').substringAfterLast('\\')
            .lowercase(Locale.ROOT)
            .replace(Regex("""\.(?:pce|sgx|hes|pcfx|cue|chd|ccd|toc|m3u|iso|hdi|nhd|vhd|fdi|d88|88d|t88|n88|d98|thd|fdd|2hd|xdf|nfd|nfdi|p6|p6t|cas|wav|cmt|n80|rom|bin|zip|7z)$"""), "")
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (clean.isEmpty() || clean in GENERIC_ROM_BASENAMES) return true
        return Regex("""^(?:disc|disk|cd|track)\s*0*\d*$""").matches(clean)
    }

    private fun isGenericParentFolder(folder: String?): Boolean {
        val rawLow = folder?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val clean = rawLow.replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        return clean.isEmpty() || clean in GENERIC_PARENT_FOLDERS || rawLow in GENERIC_PARENT_FOLDERS
    }

    private fun extractParentFolderFromUri(uri: Uri, fileName: String): String? {
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            var dir: File? = File(uri.path!!).parentFile
            var steps = 0
            while (dir != null && steps < 3) {
                val n = dir.name.trim()
                if (n.isNotBlank() && !isGenericParentFolder(n)) return n
                dir = dir.parentFile
                steps++
            }
            return File(uri.path!!).parentFile?.name
        }
        val decoded = runCatching { Uri.decode(uri.lastPathSegment ?: uri.toString()) }.getOrNull().orEmpty()
        val normalized = decoded.substringAfterLast(':').replace('\\', '/')
        val parts = normalized.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) return null
        val startIdx = if (parts.last().equals(fileName, ignoreCase = true)) parts.size - 2 else parts.size - 1
        var checked = 0
        for (idx in startIdx downTo 0) {
            if (checked >= 3) break
            val seg = parts[idx].trim()
            if (seg.isNotBlank() && !isGenericParentFolder(seg)) return seg
            checked++
        }
        return if (startIdx >= 0) parts[startIdx].takeIf { it.isNotBlank() } else null
    }

    fun resolveGenericRomTitle(
        uri: Uri,
        fileName: String,
        candidateTitle: String?,
        parentFolderHint: String? = null,
    ): String {
        val trimmedCandidate = candidateTitle?.trim().orEmpty()
        if (!isGenericRomTitle(trimmedCandidate) && !isGenericRomTitle(fileName)) {
            return trimmedCandidate
        }
        val fromHint = parentFolderHint?.trim()?.takeIf { !isGenericParentFolder(it) }
        if (fromHint != null) return fromHint
        val fromUri = extractParentFolderFromUri(uri, fileName)?.trim()?.takeIf { !isGenericParentFolder(it) }
        if (fromUri != null) return fromUri
        if (!isGenericRomTitle(trimmedCandidate)) return trimmedCandidate
        return fileName.substringBeforeLast('.').replace('_', ' ').replace(Regex("""\s+"""), " ").trim().ifBlank { fileName }
    }

    private const val AUTO_DISCOVERED_GAMES_ROOT = "/storage/emulated/0/GAMES"
    val AUTO_DISCOVERED_PLATFORM_FOLDERS = listOf(
        "CONSOLES/NEC TurboGrafx-16",
        "CONSOLES/NEC PC Engine",
        "CONSOLES/NEC TurboGrafx-CD",
        "CONSOLES/NEC PC Engine CD",
        "CONSOLES/NEC SuperGrafx",
        "CONSOLES/NEC TurboExpress",
        "CONSOLES/NEC PC-FX",
        "PERSONAL COMPUTERS/NEC PC-6001",
        "PERSONAL COMPUTERS/NEC PC-6601",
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
            if (f.isFile && f.extension.lowercase(Locale.ROOT) in (ROM_EXTENSIONS + ARCHIVE_EXTENSIONS)) return true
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
        return StormUserStorage.resolveSubdir(context, "roms")
    }

    fun hasLocalFallbackRoms(context: Context): Boolean {
        if (dirHasRomFiles(getDefaultFallbackRomsDir(context))) return true
        return getAutoDiscoveredPlatformDirs().any { dirHasRomFiles(it) }
    }

    suspend fun scanFolders(context: Context, forceRescan: Boolean = false): List<RomEntry> = withContext(Dispatchers.IO) {
        val cachedRoms = GrafxPrefs.getCachedRoms()
        val existingByUri = cachedRoms.associateBy { it.uriString }
        val existingByCanon = cachedRoms.associateBy { RomDiscCompanionHelper.canonicalPathKey(it.uriString) }
        val result = mutableListOf<RomEntry>()
        val folders = GrafxPrefs.getRomFolders()
        val coveredLocalRoots = HashSet<String>()
        val unreachableFolders = RemovableStorageHelper.findUnreachableFolderPrefixes(context, folders)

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
            scanLocalDir(context, dir, existingByUri, existingByCanon, result, depth = 0, forceRescan = forceRescan)
        }

        for (folderStr in folders) {
            val treeUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            if (treeUri.scheme == "file") {
                val dir = treeUri.path?.let { File(it) } ?: continue
                scanLocalIfUncovered(dir)
                continue
            }
            val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull() ?: continue
            if (!runCatching { rootDoc.exists() && rootDoc.isDirectory }.getOrDefault(false)) continue
            val mappedPrimary = resolvePrimaryStorageDir(treeUri)
            if (mappedPrimary != null && mappedPrimary.isDirectory && mappedPrimary.canRead()) {
                scanLocalIfUncovered(mappedPrimary)
                continue
            }
            mappedPrimary?.let { mapped ->
                val key = runCatching { mapped.canonicalPath }.getOrElse { mapped.absolutePath }
                coveredLocalRoots.add(key)
            }
            scanDocumentDir(
                context = context,
                dir = rootDoc,
                existingByUri = existingByUri,
                existingByCanon = existingByCanon,
                out = result,
                depth = 0,
                forceRescan = forceRescan,
                folderPath = runCatching { rootDoc.name }.getOrNull() ?: "",
            )
        }

        for (platformDir in getAutoDiscoveredPlatformDirs()) {
            scanLocalIfUncovered(platformDir)
        }
        scanLocalIfUncovered(getDefaultFallbackRomsDir(context))

        if (unreachableFolders.isNotEmpty()) {
            for (prev in cachedRoms) {
                if (RemovableStorageHelper.isUriUnderUnreachableFolder(prev.uriString, unreachableFolders)) {
                    result.add(prev)
                }
            }
        }

        // Canonical deduplication across file:// and SAF primary: URIs (GRAFX-014)
        val deduped = result.distinctBy { RomDiscCompanionHelper.canonicalPathKey(it.uriString) }
        GrafxPrefs.saveCachedRoms(deduped)
        deduped
    }

    private fun mergeUserMeta(fresh: RomEntry, prev: RomEntry?): RomEntry =
        if (prev != null) {
            fresh.copy(
                isFavorite = prev.isFavorite,
                coreOverride = prev.coreOverride,
                softPatchUri = prev.softPatchUri,
                customName = prev.customName,
                lastPlayedEpochMs = prev.lastPlayedEpochMs,
                totalPlaySeconds = prev.totalPlaySeconds,
            )
        } else {
            fresh
        }

    private fun scanLocalDir(
        context: Context,
        dir: File,
        existingByUri: Map<String, RomEntry>,
        existingByCanon: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
        inheritedHiddenPaths: Set<String> = emptySet(),
    ) {
        if (depth > 8) return
        val children = dir.listFiles() ?: return
        val hiddenSet = inheritedHiddenPaths + RomDiscCompanionHelper.collectHiddenCompanionPathsLocal(dir)
        for (child in children) {
            if (child.isDirectory) {
                scanLocalDir(context, child, existingByUri, existingByCanon, out, depth + 1, forceRescan, hiddenSet)
                continue
            }
            val name = child.name
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            val canonChild = runCatching { child.canonicalPath }.getOrElse { child.absolutePath }.lowercase(Locale.ROOT)
            if (canonChild in hiddenSet || name.lowercase(Locale.ROOT) in hiddenSet) continue

            val uri = Uri.fromFile(child)
            val uriStr = uri.toString()
            val prev = existingByUri[uriStr] ?: existingByCanon[RomDiscCompanionHelper.canonicalPathKey(uriStr)]
            val childSize = child.length()
            if (!forceRescan && prev != null && (prev.md5.isNotBlank() || ext in DISC_OR_LARGE_EXTENSIONS) &&
                (prev.crc32 != 0L || ext in DISC_OR_LARGE_EXTENSIONS) &&
                !isGenericRomTitle(prev.internalTitle) &&
                (ext in ARCHIVE_EXTENSIONS || childSize <= 0L || prev.romSize == childSize)
            ) {
                out.add(if (prev.uriString == uriStr) prev else prev.copy(uriString = uriStr))
                continue
            }
            val inspected = inspectUri(context, uri, name, child.absolutePath, parentFolderHint = dir.name)?.let { mergeUserMeta(it, prev) }
            if (inspected != null) out.add(inspected)
        }
    }

    private fun scanDocumentDir(
        context: Context,
        dir: DocumentFile,
        existingByUri: Map<String, RomEntry>,
        existingByCanon: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
        folderPath: String = "",
        inheritedHiddenNames: Set<String> = emptySet(),
    ) {
        if (depth > 8) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        val hiddenNames = inheritedHiddenNames + RomDiscCompanionHelper.collectHiddenCompanionNamesSaf(context, children)
        for (child in children) {
            if (child.isDirectory) {
                val subPath = if (folderPath.isBlank()) (child.name ?: "") else "$folderPath/${child.name ?: ""}"
                scanDocumentDir(context, child, existingByUri, existingByCanon, out, depth + 1, forceRescan, subPath, hiddenNames)
                continue
            }
            val name = child.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            if (name.lowercase(Locale.ROOT) in hiddenNames) continue

            val uriStr = child.uri.toString()
            val prev = existingByUri[uriStr] ?: existingByCanon[RomDiscCompanionHelper.canonicalPathKey(uriStr)]
            val childSize = child.length()
            if (!forceRescan && prev != null && (prev.md5.isNotBlank() || ext in DISC_OR_LARGE_EXTENSIONS) &&
                (prev.crc32 != 0L || ext in DISC_OR_LARGE_EXTENSIONS) &&
                !isGenericRomTitle(prev.internalTitle) &&
                (ext in ARCHIVE_EXTENSIONS || childSize <= 0L || prev.romSize == childSize)
            ) {
                out.add(if (prev.uriString == uriStr) prev else prev.copy(uriString = uriStr))
                continue
            }
            val directFile = RomDiscCompanionHelper.resolveDirectReadableFile(child.uri)
            val pathHint = if (folderPath.isBlank()) name else "$folderPath/$name"
            val inspected = inspectUri(context, child.uri, name, directFile?.absolutePath, pathHint = pathHint, parentFolderHint = dir.name)
                ?.let { mergeUserMeta(it, prev) }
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
        parentFolderHint: String? = null,
    ): RomEntry? {
        val name = fileNameHint ?: resolveFileName(context, uri)
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val resolvedDirectPath = directFilePath ?: RomDiscCompanionHelper.resolveDirectReadableFile(uri)?.absolutePath
        val hint = if (platformHintOverride != NativeCore.PLATFORM_AUTO) {
            platformHintOverride
        } else {
            inferPlatformHintFromPath(resolvedDirectPath ?: pathHint ?: name)
        }
        var isPartialRead = false
        val rawInfo = if (!resolvedDirectPath.isNullOrBlank() && ext !in ARCHIVE_EXTENSIONS) {
            NativeCore.nativeInspectRomFile(resolvedDirectPath, hint)
        } else if (ext in DISC_OR_LARGE_EXTENSIONS) {
            isPartialRead = true
            val head = readHeadBytes(context, uri, 65536) ?: return null
            NativeCore.nativeInspectRomBuffer(head, name, hint)
        } else {
            val pair = runCatching { extractRomBytes(context, uri, name, ext) }.getOrNull() ?: return null
            NativeCore.nativeInspectRomBuffer(pair.first, pair.second, hint)
        } ?: return null

        val info = NativeCore.parseRomInfo(rawInfo) ?: return null
        if (info.platform <= 0) return null
        val fileLen = if (!resolvedDirectPath.isNullOrBlank()) {
            File(resolvedDirectPath).length()
        } else if (uri.scheme == "file") {
            uri.path?.let { File(it).length() } ?: 0L
        } else {
            runCatching { DocumentFile.fromSingleUri(context, uri)?.length() ?: 0L }.getOrDefault(0L)
        }
        val sizeBytes = info.romSize.coerceAtLeast(fileLen)

        // Skip bogus 64 KB MD5 / CRC32 on partial CD/disc buffer reads (GRAFX-013)
        val verifiedCrc = if (isPartialRead) 0L else info.crc32
        val verifiedMd5 = if (isPartialRead) "" else info.md5

        val resolvedTitle = resolveGenericRomTitle(
            uri = uri,
            fileName = name,
            candidateTitle = info.title,
            parentFolderHint = parentFolderHint,
        )

        return RomEntry(
            uriString = uri.toString(),
            fileName = name,
            internalTitle = resolvedTitle,
            platform = info.platform,
            gameCode = info.gameCode,
            region = info.region.ifBlank { detectRegionFallback(name) },
            crc32 = verifiedCrc,
            md5 = verifiedMd5,
            romSize = sizeBytes,
            hwFlags = info.hwFlags,
        )
    }

    private fun inferPlatformHintFromPath(path: String): Int {
        val l = path.lowercase(Locale.ROOT).replace('_', ' ')
        val norm = l.replace("-", "").replace(" ", "")
        return when {
            "pc-fx" in l || "pcfx" in norm -> NativeCore.PLATFORM_PCFX
            "pc-9821" in l || "pc9821" in norm || "9821" in l -> NativeCore.PLATFORM_PC9821
            "pc-98" in l || "pc98" in norm -> NativeCore.PLATFORM_PC9801
            "pc-88" in l || "pc88" in norm -> NativeCore.PLATFORM_PC8801
            "pc-80" in l || "pc80" in norm -> NativeCore.PLATFORM_PC8001
            "pc-66" in l || "pc66" in norm || "6601" in l -> NativeCore.PLATFORM_PC6601
            "pc-60" in l || "pc60" in norm -> NativeCore.PLATFORM_PC6001
            "turboexpress" in norm || "pc engine gt" in l -> NativeCore.PLATFORM_TURBOEXPRESS
            "supergrafx" in l -> NativeCore.PLATFORM_SGFX
            "pc engine cd" in l || "pce cd" in l || "pce-cd" in l -> NativeCore.PLATFORM_PC_ENGINE_CD
            "turbografx-cd" in l || "turbografx cd" in l || "cd-rom" in l -> NativeCore.PLATFORM_TGCD
            "pc engine" in l -> NativeCore.PLATFORM_PC_ENGINE
            "turbografx-16" in l || "turbografx 16" in l -> NativeCore.PLATFORM_TG16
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

    private fun archiveEntryPriority(ext: String): Int = when (ext.lowercase(Locale.ROOT)) {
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

    suspend fun materializeRomToCache(context: Context, rom: RomEntry): File? = withContext(Dispatchers.IO) {
        if (rom.isCloudSgw) {
            return@withContext com.stormgrafx.emulator.sgw.SgwDirectPlayManager.findCachedPlayableFile(context, rom)
        }
        val uri = Uri.parse(rom.uriString)
        val ext = rom.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        // Direct filesystem fast-path for file:// and readable primary: SAF URIs (GRAFX-010)
        if (ext !in ARCHIVE_EXTENSIONS) {
            RomDiscCompanionHelper.resolveDirectReadableFile(uri)?.let { direct ->
                return@withContext direct
            }
        } else if (uri.scheme == "file") {
            val f = uri.path?.let { File(it) }
            if (f != null && f.isFile && f.canRead()) return@withContext f
        }

        val cacheDir = File(context.cacheDir, "active_roms").apply { mkdirs() }
        val safeBaseName = rom.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "game.pce" }
        val subDirSeed = rom.md5.ifBlank { sha1Hex(RomDiscCompanionHelper.canonicalPathKey(rom.uriString)).take(16) }
        val archiveSubDirName = subDirSeed.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "rom" }
        val extractableExts = ROM_EXTENSIONS + setOf("img", "sub", "ogg", "flac")

        val materialized: File? = when {
            ext == "zip" -> materializeZip(context, uri, File(cacheDir, archiveSubDirName), extractableExts)
            ext == "7z" -> materialize7z(context, uri, File(cacheDir, archiveSubDirName), extractableExts)
            ext in RomDiscCompanionHelper.DESCRIPTOR_EXTENSIONS -> {
                val discDir = File(cacheDir, archiveSubDirName)
                val parentDoc = RomDiscCompanionHelper.findParentDocumentForFile(context, rom.uriString, rom.fileName)
                runCatching {
                    RomDiscCompanionHelper.copyDescriptorWithCompanionsSaf(
                        context = context,
                        uri = uri,
                        fileName = rom.fileName,
                        destDir = discDir,
                        parentDoc = parentDoc,
                    )
                }.getOrNull()
            }
            else -> {
                val outFile = File(cacheDir, safeBaseName)
                runCatching {
                    val expectedLen = DocumentFile.fromSingleUri(context, uri)?.length() ?: -1L
                    if (!outFile.isFile || outFile.length() == 0L || (expectedLen > 0L && outFile.length() != expectedLen)) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(outFile).use { output -> input.copyTo(output, 65536) }
                        } ?: return@runCatching null
                    }
                    outFile
                }.getOrNull()
            }
        }

        if (materialized != null) {
            RomDiscCompanionHelper.touchEntry(materialized)
            val protectDir = if (materialized.parentFile == cacheDir) materialized.absolutePath else materialized.parentFile?.absolutePath
            RomDiscCompanionHelper.enforceLruQuota(cacheDir, protectedPath = protectDir)
        }
        materialized
    }

    private fun materializeZip(context: Context, uri: Uri, archiveDir: File, extractableExts: Set<String>): File? =
        runCatching {
            archiveDir.mkdirs()
            var mainOut: File? = null
            var bestPriority = -1
            context.contentResolver.openInputStream(uri)?.buffered()?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    val buf = ByteArray(65536)
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val rel = RomDiscCompanionHelper.normalizeRelativeRef(entry.name) ?: continue
                        val eExt = rel.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (eExt in extractableExts) {
                            val target = File(archiveDir, rel)
                            target.parentFile?.mkdirs()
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

    private fun materialize7z(context: Context, uri: Uri, archiveDir: File, extractableExts: Set<String>): File? {
        val tmpArchive = File.createTempFile("storm_grafx_", ".7z", context.cacheDir)
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmpArchive).use { output -> input.copyTo(output, 65536) }
            } ?: return null
            archiveDir.mkdirs()
            var mainOut: File? = null
            var bestPriority = -1
            val buf = ByteArray(65536)
            SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                while (true) {
                    val entry = sz.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val rel = RomDiscCompanionHelper.normalizeRelativeRef(entry.name) ?: continue
                    val eExt = rel.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (eExt in extractableExts) {
                        val target = File(archiveDir, rel)
                        target.parentFile?.mkdirs()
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

    suspend fun materializeUriToCache(context: Context, uri: Uri, prefix: String): File? = withContext(Dispatchers.IO) {
        RomDiscCompanionHelper.resolveDirectReadableFile(uri)?.let { return@withContext it }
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
                        val eExt = entry.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (eExt in ROM_EXTENSIONS) {
                            val outBuf = java.io.ByteArrayOutputStream()
                            val chunk = ByteArray(65536)
                            val maxBytes = 8 * 1024 * 1024
                            var total = 0
                            while (total < maxBytes) {
                                val rd = zis.read(chunk, 0, minOf(chunk.size, maxBytes - total))
                                if (rd <= 0) break
                                outBuf.write(chunk, 0, rd)
                                total += rd
                            }
                            return outBuf.toByteArray() to entry.name.substringAfterLast('/')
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
                        val eExt = entry.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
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
        val outBuf = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(65536)
        val maxBytes = 8 * 1024 * 1024
        context.contentResolver.openInputStream(uri)?.use { input ->
            var total = 0
            while (total < maxBytes) {
                val rd = input.read(chunk, 0, minOf(chunk.size, maxBytes - total))
                if (rd <= 0) break
                outBuf.write(chunk, 0, rd)
                total += rd
            }
        } ?: return null
        val bytes = outBuf.toByteArray()
        if (bytes.isEmpty()) return null
        return bytes to name
    }

    private fun sha1Hex(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    fun getRomStorageKey(rom: RomEntry): String {
        val seed = if (rom.md5.isNotBlank()) rom.md5 else RomDiscCompanionHelper.canonicalPathKey(rom.uriString)
        return sha1Hex(seed).take(24)
    }

    fun getSaveDir(context: Context): File {
        val ext = File("/storage/emulated/0/STORM GRAFX/saves")
        if (ext.exists() || ext.parentFile?.canWrite() == true) {
            ext.mkdirs()
            return ext
        }
        return StormUserStorage.resolveSubdir(context, "saves")
    }

    fun getStateDir(context: Context): File {
        val ext = File("/storage/emulated/0/STORM GRAFX/states")
        if (ext.exists() || ext.parentFile?.canWrite() == true) {
            ext.mkdirs()
            return ext
        }
        return StormUserStorage.resolveSubdir(context, "states")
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

    fun canonicalRegionCode(rawRegion: String): String = when (rawRegion.trim().lowercase(Locale.ROOT)) {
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
            val trimmed = rawRegion.trim().uppercase(Locale.ROOT)
            if (trimmed.isBlank()) "WW" else trimmed
        }
    }

    fun localizeRegion(rawRegion: String): String = canonicalRegionCode(rawRegion)

    @Composable
    fun localizedRegion(rawRegion: String): String = canonicalRegionCode(rawRegion)

    private fun detectRegionFallback(fileName: String): String {
        val u = fileName.uppercase(Locale.ROOT)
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
