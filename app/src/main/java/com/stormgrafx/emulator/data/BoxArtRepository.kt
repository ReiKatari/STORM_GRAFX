package com.stormgrafx.emulator.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.sgw.SgwApiClient
import com.stormgrafx.emulator.sgw.SgwCatalogRepository
import com.stormgrafx.emulator.sgw.SgwGameEntry
import com.stormgrafx.emulator.sgw.SgwPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Dual-source boxart repository (STORM DS parity):
 * 1. Libretro Thumbnails via bundled 9,132-title offline index (GB / GBC / GBA)
 *    with raw.githubusercontent.com primary + cdn.jsdelivr.net mirror fallback.
 * 2. RetroAchievements official boxart / title art via independent toggle.
 * 3. Custom user-selected cover image.
 *
 * All automatic cover sources default to OFF in GrafxCoreConfig (matching STORM DS).
 */
object BoxArtRepository : BoxArtRepositoryBase() {

    suspend fun resolveCoverUrlForSgw(
        context: Context,
        title: String,
        platform: ConsoleSystem,
        regions: List<String>,
        explicitCoverUrl: String? = null,
    ): String? = withContext(Dispatchers.IO) {
        val rawExplicit = explicitCoverUrl?.trim()?.takeIf { it.isNotBlank() }
        val coverConflicts = rawExplicit != null && SgwApiClient.isCoverConflictingWithRegions(rawExplicit, regions)
        if (rawExplicit != null && !coverConflicts) {
            return@withContext rawExplicit
        }

        val normalizedRegions = mapRegionsToLibretro(regions)
        val cacheKey = "${platform.name}_${normalizedRegions.joinToString("-")}_${normalize(title)}"
        sgwCoverUrlCache[cacheKey]?.takeIf { it.isNotBlank() }?.let { return@withContext it }
        val candidates = buildSgwTitleVariants(title, normalizedRegions)
        if (candidates.isNotEmpty()) {
            for (sys in systemsWithFallback(platform)) {
                val entries = ensureIndex(context, sys, forceRefresh = false)
                if (entries.isEmpty()) continue
                val match = findBestMatch(candidates, sys, entries, normalizedRegions)
                if (match != null) {
                    val url = buildImageUrls(sys, match.fileName, "Named_Boxarts").first()
                    sgwCoverUrlCache[cacheKey] = url
                    return@withContext url
                }
            }
        }
        rawExplicit
    }

    suspend fun resolveCoverFileForSgw(
        context: Context,
        title: String,
        platform: ConsoleSystem,
        regions: List<String>,
        explicitCoverUrl: String? = null,
    ): File? = withContext(Dispatchers.IO) {
        val normalizedRegions = mapRegionsToLibretro(regions)
        val normTitle = normalize(title)
        val rawCacheKey = "${platform.name}_${normalizedRegions.joinToString("-")}_$normTitle"
        val hash = sha1Hex24(rawCacheKey)
        val outFile = File(sgwCoverCacheDir(context), "$hash.img")
        if (outFile.isFile && outFile.length() > 128L) {
            return@withContext outFile
        }

        val rawExplicit = explicitCoverUrl?.trim()?.takeIf { it.isNotBlank() }
        val coverConflicts = rawExplicit != null && SgwApiClient.isCoverConflictingWithRegions(rawExplicit, regions)
        if (rawExplicit != null && !coverConflicts) {
            if (downloadImageToFile(rawExplicit, outFile, httpClientOverride = SgwApiClient.imageHttpClient) != null) {
                return@withContext outFile
            }
        }

        val candidates = buildSgwTitleVariants(title, normalizedRegions)
        if (candidates.isNotEmpty()) {
            for (sys in systemsWithFallback(platform)) {
                val entries = ensureIndex(context, sys, forceRefresh = false)
                if (entries.isEmpty()) continue
                val match = findBestMatch(candidates, sys, entries, normalizedRegions)
                if (match != null) {
                    for (folder in listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")) {
                        for (url in buildImageUrls(sys, match.fileName, folder)) {
                            if (downloadImageToFile(url, outFile) != null) {
                                return@withContext outFile
                            }
                        }
                    }
                }
            }
        }

        if (coverConflicts && rawExplicit != null) {
            if (downloadImageToFile(rawExplicit, outFile, httpClientOverride = SgwApiClient.imageHttpClient) != null) {
                return@withContext outFile
            }
        }
        null
    }

    /**
     * Returns the best available cached cover respecting user toggles:
     * Custom cover (if set) -> Libretro cover (if enabled) -> RA cover (if enabled).
     */
    fun getCachedBoxArtPath(
        context: Context,
        rom: RomEntry,
        allowLibretro: Boolean = true,
        allowRa: Boolean = false,
    ): String? {
        val key = coverKey(rom)
        val custom = File(customDir(context), "$key.png")
        if (custom.isFile && custom.length() > 128L) return custom.absolutePath

        if (allowLibretro) {
            val cached = File(libretroCacheDir(context), "$key.png")
            if (cached.isFile && cached.length() > 128L) return cached.absolutePath
        }
        if (allowRa) {
            val raCached = File(raCacheDir(context), "$key.png")
            if (raCached.isFile && raCached.length() > 128L) return raCached.absolutePath
            val fallbackCached = File(libretroCacheDir(context), "$key.png")
            if (fallbackCached.isFile && fallbackCached.length() > 128L) return fallbackCached.absolutePath
        }
        return null
    }

    fun getCustomCoverFile(context: Context, rom: RomEntry): File =
        File(customDir(context), "${coverKey(rom)}.png")

    fun hasCustomCover(context: Context, rom: RomEntry): Boolean {
        val custom = getCustomCoverFile(context, rom)
        return custom.isFile && custom.length() > 128L
    }

    fun getCustomCoverPath(context: Context, rom: RomEntry): String? {
        val custom = getCustomCoverFile(context, rom)
        return if (custom.isFile && custom.length() > 128L) custom.absolutePath else null
    }

    fun clearCustomCover(context: Context, rom: RomEntry): Boolean {
        val custom = getCustomCoverFile(context, rom)
        return custom.exists() && custom.delete()
    }

    suspend fun saveCustomCover(context: Context, rom: RomEntry, uri: Uri): String? = withContext(Dispatchers.IO) {
        val key = coverKey(rom)
        val outFile = File(customDir(context), "$key.png")
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            }
            if (outFile.length() > 128L) outFile.absolutePath else null
        }.getOrNull()
    }

    fun clearAllCachedCovers(context: Context): Int {
        failedLibretro.clear()
        failedRa.clear()
        var removed = 0
        libretroCacheDir(context).listFiles()?.forEach { f ->
            if (f.name.endsWith(".png") && f.delete()) removed++
        }
        raCacheDir(context).listFiles()?.forEach { f ->
            if (f.name.endsWith(".png") && f.delete()) removed++
        }
        sgwCoverCacheDir(context).listFiles()?.forEach { f ->
            if (f.delete()) removed++
        }
        return removed
    }

    /**
     * Fetches cover art according to enabled sources (Libretro BoxArt and/or RetroAchievements BoxArt).
     */
    suspend fun fetchOrGetBoxArt(
        context: Context,
        rom: RomEntry,
        useLibretro: Boolean = true,
        useRa: Boolean = false,
        forceRefresh: Boolean = false,
    ): String? = withContext(Dispatchers.IO) {
        val key = coverKey(rom)
        getCustomCoverPath(context, rom)?.let { return@withContext it }

        if (!useLibretro && !useRa) return@withContext null

        if (!forceRefresh) {
            getCachedBoxArtPath(context, rom, allowLibretro = useLibretro, allowRa = useRa)?.let {
                return@withContext it
            }
        } else {
            failedLibretro.remove(key)
            failedRa.remove(key)
        }

        if (useLibretro) {
            fetchLibretroBoxArt(context, rom, key, forceRefresh)?.let { return@withContext it }
        }
        if (useRa) {
            fetchRaBoxArt(context, rom, key, forceRefresh)?.let { return@withContext it }
            fetchLibretroBoxArt(context, rom, key, forceRefresh)?.let { return@withContext it }
        }
        fetchSgwCoverFallback(context, rom, key, useLibretro)?.let { return@withContext it }
        null
    }

    private fun fetchSgwCoverFallback(
        context: Context,
        rom: RomEntry,
        key: String,
        preferLibretroDir: Boolean,
    ): String? {
        val snapshot = SgwCatalogRepository.snapshot.value
        val pool = snapshot.allMainGames.ifEmpty { snapshot.translations }
        if (pool.isEmpty()) return null

        val installedMeta = GrafxPrefs.getSgwInstalledMeta()[rom.uriString]
        val romPlatform = SgwPlatform.fromConsoleSystem(rom.consoleSystem)
        val platformMatches = pool.filter { romPlatform.matchesPlatform(it.platform) }
        val searchPool = platformMatches.ifEmpty { pool }

        var matched: SgwGameEntry? = null
        if (installedMeta != null && installedMeta.gameId > 0) {
            matched = searchPool.firstOrNull {
                it.id == installedMeta.gameId && !(it.coverUrl ?: it.rawCoverUrl).isNullOrBlank()
            }
        }
        if (matched == null && rom.md5.isNotBlank()) {
            matched = searchPool.firstOrNull {
                it.md5.equals(rom.md5, ignoreCase = true) && !(it.coverUrl ?: it.rawCoverUrl).isNullOrBlank()
            }
        }
        if (matched == null && rom.crc32 != 0L) {
            val crcHex = rom.crc32.toString(16)
            val crcPadded = crcHex.padStart(8, '0')
            matched = searchPool.firstOrNull {
                (it.crc.equals(crcHex, ignoreCase = true) || it.crc.equals(crcPadded, ignoreCase = true)) &&
                    !(it.coverUrl ?: it.rawCoverUrl).isNullOrBlank()
            }
        }
        if (matched == null) {
            val romNorms = buildCandidates(rom, extractPreferredRegionsForRom(rom))
                .map { normalize(it) }
                .filter { it.length >= 2 }
                .distinct()
            matched = searchPool.firstOrNull { entry ->
                val url = entry.coverUrl ?: entry.rawCoverUrl
                if (url.isNullOrBlank()) return@firstOrNull false
                val entryNorm = normalize(entry.title)
                entryNorm.isNotEmpty() && romNorms.any { it == entryNorm }
            }
        }
        val coverUrl = matched?.let { it.coverUrl ?: it.rawCoverUrl }?.trim()?.takeIf { it.isNotBlank() }
            ?: return null
        val destDir = if (preferLibretroDir) libretroCacheDir(context) else raCacheDir(context)
        val outFile = File(destDir, "$key.png")
        return downloadImageToFile(coverUrl, outFile, httpClientOverride = SgwApiClient.imageHttpClient)
    }

    private suspend fun fetchLibretroBoxArt(
        context: Context,
        rom: RomEntry,
        key: String,
        forceRefresh: Boolean,
    ): String? {
        if (!forceRefresh) {
            val lastFail = failedLibretro[key]
            if (lastFail != null && (System.currentTimeMillis() - lastFail) < 2L * 60 * 1000) {
                return null
            }
        }

        val systemsToTry = systemsWithFallback(rom.consoleSystem)
        val preferredRegions = extractPreferredRegionsForRom(rom)
        val candidates = buildCandidates(rom, preferredRegions)
        val outFile = File(libretroCacheDir(context), "$key.png")

        for (sys in systemsToTry) {
            val entries = ensureIndex(context, sys, forceRefresh)
            if (entries.isNotEmpty()) {
                val match = findBestMatch(candidates, sys, entries, preferredRegions)
                if (match != null) {
                    for (folder in listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")) {
                        for (url in buildImageUrls(sys, match.fileName, folder)) {
                            val saved = downloadImageToFile(url, outFile)
                            if (saved != null) return saved
                        }
                    }
                }
            }
        }

        for (name in directProbeNames(rom, preferredRegions)) {
            val sanitized = sanitizeLibretroFileName(name)
            for (folder in listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")) {
                for (url in buildImageUrls(rom.consoleSystem, "$sanitized.png", folder)) {
                    val saved = downloadImageToFile(url, outFile)
                    if (saved != null) return saved
                }
            }
        }

        failedLibretro[key] = System.currentTimeMillis()
        return null
    }

    private suspend fun ensureIndex(
        context: Context,
        system: ConsoleSystem,
        forceRefresh: Boolean,
    ): List<IndexEntry> {
        if (!forceRefresh) {
            indexCache[system]?.let { if (it.isNotEmpty()) return it }
        }
        val mutex = indexMutexes[system] ?: return emptyList()
        return mutex.withLock {
            if (!forceRefresh) {
                indexCache[system]?.let { if (it.isNotEmpty()) return@withLock it }
            }

            val liveFile = downloadedIndexFile(context, system)
            if (forceRefresh) {
                fetchGithubTreeIndex(system)?.let { txt ->
                    runCatching { liveFile.writeText(txt) }
                    return@withLock parseIndex(system, txt)
                }
            }

            if (liveFile.isFile && liveFile.length() > 1024L) {
                runCatching { liveFile.readText() }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
                    return@withLock parseIndex(system, it)
                }
            }

            val assetText = runCatching {
                context.assets.open(assetNameFor(system)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.onFailure { Log.w(TAG, "Bundled index missing for $system: ${it.message}") }.getOrNull()

            if (!assetText.isNullOrBlank()) {
                return@withLock parseIndex(system, assetText)
            }

            fetchGithubTreeIndex(system)?.let { txt ->
                runCatching { liveFile.writeText(txt) }
                return@withLock parseIndex(system, txt)
            }

            emptyList()
        }
    }

    private fun fetchGithubTreeIndex(system: ConsoleSystem): String? {
        val repo = repoNameFor(system)
        val branch = branchForRepo(repo)
        val thumbnailsRepo = repo.replace("_", "%20")
        val folders = listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")

        // 1. Try jsDelivr package tree API (no GitHub 60/hr IP rate limit)
        runCatching {
            val jsdUrl = "https://data.jsdelivr.com/v1/packages/gh/libretro-thumbnails/$repo@$branch?structure=flat"
            val req = Request.Builder()
                .url(jsdUrl)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string()
                    val arr = body?.let { JSONObject(it).optJSONArray("files") }
                    if (arr != null) {
                        val names = LinkedHashSet<String>(arr.length() / 2)
                        for (folder in folders) {
                            val prefix = "/$folder/"
                            for (i in 0 until arr.length()) {
                                val p = arr.optJSONObject(i)?.optString("name").orEmpty()
                                if (p.startsWith(prefix) && p.endsWith(".png", ignoreCase = true)) {
                                    names.add(p.removePrefix(prefix))
                                }
                            }
                        }
                        if (names.isNotEmpty()) return names.sorted().joinToString("\n")
                    }
                }
            }
        }.onFailure { Log.d(TAG, "jsDelivr index fetch failed for $system: ${it.message}") }

        // 2. Try thumbnails.libretro.com directory listing mirror
        runCatching {
            val names = LinkedHashSet<String>()
            val hrefRegex = Regex("""href="([^"]+\.png)"""", RegexOption.IGNORE_CASE)
            val listUrl = "https://thumbnails.libretro.com/$thumbnailsRepo/Named_Boxarts/"
            val req = Request.Builder().url(listUrl).header("User-Agent", USER_AGENT).build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val html = resp.body?.string().orEmpty()
                    for (m in hrefRegex.findAll(html)) {
                        val rawHref = m.groupValues[1].substringAfterLast('/').substringBefore('?')
                        val decoded = runCatching { java.net.URLDecoder.decode(rawHref, "UTF-8") }.getOrDefault(rawHref)
                        if (decoded.endsWith(".png", ignoreCase = true)) names.add(decoded)
                    }
                }
            }
            if (names.isNotEmpty()) return names.sorted().joinToString("\n")
        }.onFailure { Log.d(TAG, "Libretro directory index fetch failed for $system: ${it.message}") }

        // 3. GitHub API tree fallback
        val url = "https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/$branch?recursive=1"
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val arr = JSONObject(body).optJSONArray("tree") ?: return@use null
                val names = LinkedHashSet<String>(arr.length() / 2)
                for (folder in folders) {
                    val prefix = "$folder/"
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val p = obj.optString("path")
                        if (p.startsWith(prefix) && p.endsWith(".png")) {
                            names.add(p.removePrefix(prefix))
                        }
                    }
                }
                if (names.isEmpty()) null else names.sorted().joinToString("\n")
            }
        }.onFailure { Log.w(TAG, "GitHub tree fetch failed for $system: ${it.message}") }.getOrNull()
    }

    private fun findBestMatch(
        candidates: List<String>,
        system: ConsoleSystem,
        entries: List<IndexEntry>,
        preferredRegions: List<String> = emptyList(),
    ): IndexEntry? {
        val exactMap = exactIndexMultiMap[system] ?: emptyMap()

        // Pass 1: O(1) exact normalized title lookup ranking strictly by regionMatchRank first, then regionScore
        for (c in candidates) {
            val norm = normalize(c)
            if (norm.isEmpty()) continue
            val variants = exactMap[norm]
            if (!variants.isNullOrEmpty()) {
                return variants.maxWithOrNull { a, b -> compareEntriesByRegion(a, b, preferredRegions) }
            }
        }

        // Pass 2: Token Jaccard + containment fuzzy scoring (threshold >= 0.58)
        var best: IndexEntry? = null
        var bestComposite = 0.0
        var bestTitleScore = 0.0
        for (c in candidates) {
            val norm = normalize(c)
            if (norm.length < 2) continue
            val tokens = norm.split(' ').filter { it.isNotEmpty() }.toSet()
            if (tokens.isEmpty()) continue
            for (e in entries) {
                if (e.tokens.isEmpty()) continue
                val inter = tokens.intersect(e.tokens).size.toDouble()
                if (inter == 0.0) continue
                val union = tokens.union(e.tokens).size.toDouble()
                val jaccard = inter / union
                val contain = inter / minOf(tokens.size, e.tokens.size).toDouble()
                var titleScore = jaccard * 0.72 + contain * 0.28
                if (e.normalized.startsWith(norm) || norm.startsWith(e.normalized)) {
                    titleScore += 0.08
                }
                val regRank = regionMatchRank(e, preferredRegions)
                val composite = titleScore +
                    regRank * 0.05 +
                    (if (!e.isSecondaryRelease) 0.01 else 0.0) +
                    e.regionScore * 0.002

                if (composite > bestComposite) {
                    bestComposite = composite
                    bestTitleScore = titleScore
                    best = e
                }
            }
        }
        return if (bestTitleScore >= FUZZY_MATCH_THRESHOLD) best else null
    }
}
