package com.stormgrafx.emulator.sgw

import android.content.Context
import android.net.Uri
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream

object SgwDirectPlayManager {
    const val STREAM_CACHE_DIR = "sgw_stream_cache"
    const val MAX_STREAM_CACHE_BYTES = 1024L * 1024L * 1024L // 1 GB for GRAFX disc/card systems

    fun buildCloudUri(entry: SgwGameEntry): String =
        "sgw://${entry.platform.name.lowercase(Locale.ROOT)}/${entry.id}/${entry.translationReleaseId ?: 0}"

    fun mergeCloudCatalogIntoLibrary(
        localRoms: List<RomEntry>,
        snapshot: SgwCatalogSnapshot,
        installedMetaByUri: Map<String, SgwInstalledMeta>,
        favoriteUris: Set<String> = emptySet(),
    ): List<RomEntry> {
        val candidates = (snapshot.allMainGames + snapshot.translations)
            .filter { it.downloadUrl.isNotBlank() || it.fallbackDownloadUrls.isNotEmpty() }
        if (candidates.isEmpty()) return localRoms

        val merged = ArrayList<RomEntry>(localRoms.size + candidates.size)
        merged.addAll(localRoms)

        val seenCloudKeys = HashSet<String>()
        for (entry in candidates) {
            val dedupKey = "${entry.platform.linkedGroup}|${entry.id}|${entry.translationReleaseId ?: 0}"
            if (!seenCloudKeys.add(dedupKey)) continue

            val alreadyLocal = SgwVersionMatcher.findInstalledRomForEntry(
                entry = entry,
                localRoms = localRoms,
                installedMetaByUri = installedMetaByUri,
            ) != null
            if (alreadyLocal) continue

            val cloudUri = buildCloudUri(entry)
            val fallbackExt = defaultExtensionFor(entry.platform)
            val fileName = entry.fileName?.trim()?.takeIf { it.isNotBlank() }
                ?: "${entry.title.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "game_${entry.id}" }}.$fallbackExt"
            val region = entry.regions.firstOrNull()?.takeIf { it.isNotBlank() } ?: "World"
            val crcVal = entry.crc?.trim()?.removePrefix("0x")?.toLongOrNull(16) ?: 0L
            val isTrans = SgwVersionMatcher.isTranslatedCatalogEntry(entry)
            val verLabel = SgwVersionMatcher.effectiveVersion(entry)

            merged += RomEntry(
                uriString = cloudUri,
                fileName = fileName,
                internalTitle = entry.title,
                platform = entry.platform.toConsoleSystem().platformId,
                gameCode = entry.codeName ?: entry.serialId.orEmpty(),
                region = region,
                crc32 = crcVal,
                md5 = entry.md5?.trim().orEmpty(),
                romSize = entry.fileSizeBytes,
                hwFlags = 0,
                isFavorite = cloudUri in favoriteUris,
                isCloudSgw = true,
                sgwGameId = entry.id,
                sgwReleaseId = entry.translationReleaseId ?: 0,
                sgwDownloadUrl = entry.downloadUrl,
                sgwFallbackUrls = (listOfNotNull(entry.fallbackDownloadUrl) + entry.fallbackDownloadUrls).distinct(),
                sgwCoverUrl = entry.coverUrl,
                sgwFileName = fileName,
                sgwIsStormTeam = entry.isStormTeam,
                sgwTranslator = entry.translatorTeam.orEmpty(),
                sgwVersion = verLabel,
                sgwFileSizeBytes = entry.fileSizeBytes,
                sgwHasTranslation = isTrans,
            )
        }
        return merged
    }

    fun getStreamCacheRoot(context: Context): File =
        File(context.cacheDir, STREAM_CACHE_DIR).apply { mkdirs() }

    fun gameCacheDir(context: Context, rom: RomEntry): File {
        val platSlug = rom.consoleSystem.name.lowercase(Locale.ROOT)
        return File(getStreamCacheRoot(context), "${platSlug}_${rom.sgwGameId}_${rom.sgwReleaseId}")
    }

    fun findCachedPlayableFile(context: Context, rom: RomEntry): File? {
        if (rom.stagedLocalPath.isNotBlank()) {
            val staged = File(rom.stagedLocalPath)
            if (staged.isFile && staged.length() > 0L) {
                touchTree(staged.parentFile, staged)
                return staged
            }
        }
        val dir = gameCacheDir(context, rom)
        if (!dir.isDirectory) return null
        val candidate = findBestPlayableInDir(dir)
        if (candidate != null) {
            touchTree(dir, candidate)
        }
        return candidate
    }

    fun enforceLruQuota(
        cacheRoot: File,
        maxBytes: Long = MAX_STREAM_CACHE_BYTES,
        protectedDir: File? = null,
    ) {
        if (!cacheRoot.isDirectory) return
        val entries = cacheRoot.listFiles()?.filter { it.isDirectory } ?: return
        var total = entries.sumOf { dirSizeBytes(it) }
        if (total <= maxBytes) return

        val ordered = entries.sortedBy { dirLastTouchedMs(it) }
        for (dir in ordered) {
            if (total <= maxBytes) break
            if (protectedDir != null && dir.absolutePath.equals(protectedDir.absolutePath, ignoreCase = true)) {
                continue
            }
            val size = dirSizeBytes(dir)
            if (dir.deleteRecursively()) {
                total -= size
            }
        }
    }

    suspend fun streamAndPrepareRom(
        context: Context,
        rom: RomEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): Result<File> = withContext(Dispatchers.IO) {
        findCachedPlayableFile(context, rom)?.let { cached ->
            return@withContext Result.success(cached)
        }

        val cacheRoot = getStreamCacheRoot(context)
        val gameDir = gameCacheDir(context, rom).apply { mkdirs() }
        val estimatedNeed = rom.sgwFileSizeBytes.coerceAtLeast(8L * 1024L * 1024L)
        enforceLruQuota(
            cacheRoot = cacheRoot,
            maxBytes = (MAX_STREAM_CACHE_BYTES - estimatedNeed).coerceAtLeast(64L * 1024L * 1024L),
            protectedDir = gameDir,
        )

        val sgwEntry = toSgwEntry(rom)
        val partFile = File(gameDir, "stream_${rom.sgwGameId}_${rom.sgwReleaseId}.part")
        try {
            val outcome = SgwApiClient.downloadWithResume(sgwEntry, partFile, onProgress, isCancelled)
            if (!outcome.success) {
                return@withContext Result.failure(
                    IllegalStateException(outcome.errorMessage ?: "Download failed"),
                )
            }
            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext Result.failure(IllegalStateException("Cancelled"))
            }

            val playable = extractOrMovePlayable(partFile, outcome.suggestedFileName, sgwEntry, gameDir)
            if (playable == null || !playable.isFile || playable.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Invalid streamed ROM"))
            }
            partFile.delete()
            touchTree(gameDir, playable)
            enforceLruQuota(cacheRoot, MAX_STREAM_CACHE_BYTES, protectedDir = gameDir)
            Result.success(playable)
        } catch (t: Throwable) {
            partFile.delete()
            Result.failure(t)
        }
    }

    suspend fun resolveOrFetchCloudCover(context: Context, rom: RomEntry): String? = withContext(Dispatchers.IO) {
        val url = rom.sgwCoverUrl?.takeIf { it.isNotBlank() } ?: return@withContext null
        val coversDir = File(context.cacheDir, "sgw_covers").apply { mkdirs() }
        val key = "${rom.consoleSystem.name.lowercase(Locale.ROOT)}_${rom.sgwGameId}_${rom.sgwReleaseId}"
        val dest = File(coversDir, "$key.img")
        if (dest.isFile && dest.length() > 256L) return@withContext dest.absolutePath

        val ok = runCatching {
            val req = Request.Builder().url(url).get().build()
            SgwApiClient.imageHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val bytes = resp.body?.bytes() ?: return@use false
                if (bytes.size < 128) return@use false
                dest.writeBytes(bytes)
                true
            }
        }.getOrDefault(false)
        if (ok && dest.isFile) dest.absolutePath else null
    }

    private fun extractOrMovePlayable(
        partFile: File,
        suggestedName: String?,
        entry: SgwGameEntry,
        destDir: File,
    ): File? {
        val lowerSuggest = suggestedName.orEmpty().lowercase(Locale.ROOT)
        if (isZipSignature(partFile) || lowerSuggest.endsWith(".zip")) {
            extractZipAllPlayable(partFile, destDir)
            return findBestPlayableInDir(destDir)
        }
        if (isSevenZSignature(partFile) || lowerSuggest.endsWith(".7z")) {
            extract7zAllPlayable(partFile, destDir)
            return findBestPlayableInDir(destDir)
        }
        val (payload, cleanName) = RomFileReplacementManager.prepareRomPayload(partFile, suggestedName, entry)
        RomFileReplacementManager.verifyRomPayload(payload, cleanName)
        val finalFile = File(destDir, cleanName)
        if (payload.absolutePath != finalFile.absolutePath) {
            payload.copyTo(finalFile, overwrite = true)
            if (payload.absolutePath != partFile.absolutePath) payload.delete()
        }
        return finalFile
    }

    private fun extractZipAllPlayable(zipFile: File, destDir: File) {
        val allowed = RomRepository.ROM_EXTENSIONS + setOf("img", "sub", "wav", "ogg", "flac")
        ZipInputStream(FileInputStream(zipFile).buffered()).use { zis ->
            var ze = zis.nextEntry
            while (ze != null) {
                if (!ze.isDirectory) {
                    val rel = ze.name.replace('\\', '/').trimStart('/')
                    if (!rel.contains("..")) {
                        val ext = rel.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (ext in allowed) {
                            val out = File(destDir, rel)
                            out.parentFile?.mkdirs()
                            FileOutputStream(out).use { zis.copyTo(it) }
                        }
                    }
                }
                ze = zis.nextEntry
            }
        }
    }

    private fun extract7zAllPlayable(archiveFile: File, destDir: File) {
        val allowed = RomRepository.ROM_EXTENSIONS + setOf("img", "sub", "wav", "ogg", "flac")
        SevenZFile.builder().setFile(archiveFile).get().use { sz ->
            var entry = sz.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val rel = entry.name.replace('\\', '/').trimStart('/')
                    if (!rel.contains("..")) {
                        val ext = rel.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (ext in allowed) {
                            val out = File(destDir, rel)
                            out.parentFile?.mkdirs()
                            sz.getInputStream(entry).use { inp ->
                                FileOutputStream(out).use { inp.copyTo(it) }
                            }
                        }
                    }
                }
                entry = sz.nextEntry
            }
        }
    }

    private fun findBestPlayableInDir(dir: File): File? {
        val files = dir.walkTopDown()
            .filter { it.isFile && !it.name.endsWith(".part", ignoreCase = true) }
            .toList()
        if (files.isEmpty()) return null
        val priority = listOf("cue", "m3u", "chd", "pce", "sgx", "pcfx", "d88", "hdi", "nhd", "fdi", "p6", "cas", "iso", "rom", "bin")
        for (ext in priority) {
            files.firstOrNull { it.extension.equals(ext, ignoreCase = true) }?.let { return it }
        }
        return files.firstOrNull { it.extension.lowercase(Locale.ROOT) in RomRepository.ROM_EXTENSIONS }
    }

    private fun toSgwEntry(rom: RomEntry): SgwGameEntry {
        val plat = SgwPlatform.fromConsoleSystem(rom.consoleSystem)
        return SgwGameEntry(
            id = rom.sgwGameId,
            title = rom.internalTitle.ifBlank { rom.displayTitle },
            normalizedTitle = SgwVersionMatcher.normalizeTitle(rom.internalTitle.ifBlank { rom.displayTitle }),
            platform = plat,
            version = rom.sgwVersion,
            releaseYear = null,
            fileSizeBytes = rom.sgwFileSizeBytes,
            coverUrl = rom.sgwCoverUrl,
            downloadUrl = rom.sgwDownloadUrl,
            fallbackDownloadUrl = rom.sgwFallbackUrls.firstOrNull(),
            sourceKind = if (rom.sgwHasTranslation) SgwSourceKind.TRANSLATION else SgwSourceKind.MAIN_CATALOG,
            hasTranslation = rom.sgwHasTranslation,
            translatorTeam = rom.sgwTranslator.takeIf { it.isNotBlank() },
            translationReleaseId = rom.sgwReleaseId.takeIf { it > 0 },
            isStormTeam = rom.sgwIsStormTeam,
            regions = listOf(rom.region),
            fallbackDownloadUrls = rom.sgwFallbackUrls,
            md5 = rom.md5.takeIf { it.isNotBlank() },
            fileName = rom.sgwFileName.ifBlank { rom.fileName },
        )
    }

    private fun defaultExtensionFor(platform: SgwPlatform): String = when (platform) {
        SgwPlatform.TG16, SgwPlatform.PC_ENGINE, SgwPlatform.TURBOEXPRESS -> "pce"
        SgwPlatform.SGFX -> "sgx"
        SgwPlatform.TGCD, SgwPlatform.PC_ENGINE_CD, SgwPlatform.PCFX -> "chd"
        SgwPlatform.PC6001, SgwPlatform.PC6601 -> "p6"
        SgwPlatform.PC8001, SgwPlatform.PC8801 -> "d88"
        SgwPlatform.PC9801, SgwPlatform.PC9821 -> "hdi"
    }

    private fun dirSizeBytes(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun dirLastTouchedMs(dir: File): Long =
        dir.walkTopDown().maxOfOrNull { it.lastModified() } ?: dir.lastModified()

    private fun touchTree(dir: File?, file: File?) {
        val now = System.currentTimeMillis()
        runCatching { file?.setLastModified(now) }
        runCatching { dir?.setLastModified(now) }
    }

    private fun isZipSignature(f: File): Boolean = runCatching {
        FileInputStream(f).use { fis ->
            val b = ByteArray(2)
            fis.read(b) == 2 && b[0] == 0x50.toByte() && b[1] == 0x4B.toByte()
        }
    }.getOrDefault(false)

    private fun isSevenZSignature(f: File): Boolean = runCatching {
        FileInputStream(f).use { fis ->
            val b = ByteArray(2)
            fis.read(b) == 2 && b[0] == 0x37.toByte() && b[1] == 0x7A.toByte()
        }
    }.getOrDefault(false)
}
