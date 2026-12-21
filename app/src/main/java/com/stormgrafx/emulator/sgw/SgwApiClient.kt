package com.stormgrafx.emulator.sgw

import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

object SgwApiClient : SgwApiClientBase() {

    const val BASE_URL = "https://stormgamesworld.ru"

    val downloadClient: OkHttpClient by lazy { SgwSmartDns.createHttpClient() }

    val imageHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(SgwSmartDns)
            .protocols(listOf(Protocol.HTTP_1_1))
            .retryOnConnectionFailure(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /**
     * Resolves NEC platform IDs dynamically from /api/platforms?all=1 with immediate
     * fallback to the static SgwPlatform.platformId mapping on slow/offline networks.
     */
    suspend fun resolvePlatformIds(): Map<Int, SgwPlatform> = withContext(Dispatchers.IO) {
        val fallback = SgwPlatform.entries.associateBy { it.platformId }
        val resolved = runCatching {
            val body = executeGetString("$BASE_URL/api/platforms?all=1", client = platformResolveClient)
            if (body.isBlank()) return@runCatching null
            val arr = extractArray(body, "platforms", "data")
            val matched = LinkedHashMap<Int, SgwPlatform>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optInt("id", 0)
                val name = obj.optCleanString("name")
                if (id <= 0 || name.isBlank()) continue
                matchNecPlatformByNameOrId(id, name)?.let { matched[id] = it }
            }
            if (matched.isEmpty()) null else matched
        }.getOrNull()

        val finalMap = when {
            resolved == null -> fallback
            resolved.size >= SgwPlatform.entries.size -> resolved
            else -> fallback + resolved
        }
        resolvedIdToPlatformRef.set(finalMap)
        finalMap
    }

    internal fun matchNecPlatformByNameOrId(id: Int, name: String): SgwPlatform? {
        SgwPlatform.fromPlatformId(id)?.let { return it }
        val n = name.trim().lowercase(Locale.ROOT)
        return when {
            n.contains("supergrafx") -> SgwPlatform.SGFX
            n.contains("turbografx-cd") || n.contains("pc engine cd") || n.contains("cd-rom2") -> SgwPlatform.TGCD
            n.contains("turboexpress") || n.contains("pc engine gt") -> SgwPlatform.TURBOEXPRESS
            n.contains("turbografx") || n.contains("pc engine") -> SgwPlatform.TG16
            n.contains("pc-fx") || n.contains("pcfx") -> SgwPlatform.PCFX
            n.contains("pc-6601") || n.contains("pc6601") -> SgwPlatform.PC6601
            n.contains("pc-6001") || n.contains("pc6001") -> SgwPlatform.PC6001
            n.contains("pc-8001") || n.contains("pc8001") -> SgwPlatform.PC8001
            n.contains("pc-8801") || n.contains("pc8801") -> SgwPlatform.PC8801
            n.contains("pc-9821") || n.contains("pc9821") -> SgwPlatform.PC9821
            n.contains("pc-9801") || n.contains("pc9801") || n.contains("pc-98") -> SgwPlatform.PC9801
            else -> null
        }
    }

    fun resolvePlatformFromId(id: Int): SgwPlatform? =
        resolvedIdToPlatformRef.get()[id] ?: SgwPlatform.fromPlatformId(id)

    fun resolvePlatformId(platform: SgwPlatform): Int =
        resolvedIdToPlatformRef.get().entries.firstOrNull { it.value == platform }?.key ?: platform.platformId

    suspend fun fetchGames(
        platform: SgwPlatform,
        platformId: Int = resolvePlatformId(platform),
    ): Result<List<SgwGameEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val collected = ArrayList<SgwGameEntry>()
            var cursor: String? = null
            val seenCursors = HashSet<String>()
            for (page in 0 until 25) {
                val url = buildString {
                    append("$BASE_URL/api/games?platformId=$platformId")
                    if (!cursor.isNullOrBlank()) {
                        append("&cursor=")
                        append(URLEncoder.encode(cursor, "UTF-8"))
                    }
                }
                val body = executeGetString(url)
                val (pageEntries, nextCursor) = parseGamesPageResponse(body, platform, SgwSourceKind.MAIN_CATALOG)
                collected.addAll(pageEntries)
                if (nextCursor.isNullOrBlank() || !seenCursors.add(nextCursor)) {
                    break
                }
                cursor = nextCursor
            }
            collected
        }
    }

    suspend fun fetchTranslatedGames(
        platform: SgwPlatform,
        platformId: Int = resolvePlatformId(platform),
    ): Result<List<SgwGameEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$BASE_URL/api/translations?mode=games&platformId=$platformId&onlyTranslated=true"
            val body = executeGetString(url)
            val arr = extractArray(body, "games", "items", "data")
            parseTranslatedArray(arr, forcedPlatform = platform)
        }
    }

    suspend fun fetchTranslationsOverview(): Result<List<SgwGameEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$BASE_URL/api/translations?mode=overview"
            val body = executeGetString(url)
            val arr = extractArray(body, "translatedGames", "games", "items", "data")
            parseTranslatedArray(arr, forcedPlatform = null)
        }
    }

    private fun parseTranslatedArray(arr: JSONArray, forcedPlatform: SgwPlatform?): List<SgwGameEntry> {
        val out = ArrayList<SgwGameEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val platform = forcedPlatform ?: resolvePlatformFromId(o.optInt("platformId", 0)) ?: continue
            val baseGame = parseGameObject(o, platform, SgwSourceKind.TRANSLATION) ?: continue
            val relArr = o.optJSONArray("translationReleases")
            val fingerprints = collectReleaseFingerprints(relArr)
            val best = pickBestTranslationRelease(relArr, baseGame.id)
            val resolvedEntry = if (best != null) {
                val orderedUrls = listOfNotNull(
                    best.id.takeIf { it > 0 }?.let { "$BASE_URL/dl/$it" },
                    best.fileUrl.takeIf { it.isNotBlank() }?.let(::resolveUrl),
                    "$BASE_URL/dl/game/${baseGame.id}",
                    "$BASE_URL/api/games/${baseGame.id}/download",
                ).distinct()
                val primaryDl = orderedUrls.first()
                val combinedFallbacks = (orderedUrls.drop(1) + baseGame.fallbackDownloadUrls)
                    .filter { it.isNotBlank() && it != primaryDl }
                    .distinct()
                val bestVersion = stripVersionPrefix(best.version)
                val resolvedTranslator = best.translatorTeam.ifBlank { baseGame.translatorTeam.orEmpty() }
                    .takeIf { it.isNotBlank() }
                val preservedGameVersion = baseGame.gameVersion?.takeIf { it.isNotBlank() }
                    ?: baseGame.version.takeIf { it.isNotBlank() }
                baseGame.copy(
                    version = preservedGameVersion ?: baseGame.version,
                    gameVersion = preservedGameVersion,
                    fileSizeBytes = if (best.fileSizeBytes > 0L) best.fileSizeBytes else baseGame.fileSizeBytes,
                    downloadUrl = primaryDl,
                    fallbackDownloadUrl = combinedFallbacks.firstOrNull(),
                    fallbackDownloadUrls = combinedFallbacks,
                    hasTranslation = true,
                    translatorTeam = resolvedTranslator,
                    translationReleaseId = best.id.takeIf { it > 0 } ?: baseGame.translationReleaseId,
                    isStormTeam = (resolvedTranslator?.contains("STORM", ignoreCase = true) == true) || baseGame.isStormTeam,
                    translationVersion = bestVersion.ifBlank { baseGame.translationVersion.orEmpty() }
                        .takeIf { it.isNotBlank() },
                    translationType = best.translationType?.takeIf { it.isNotBlank() } ?: baseGame.translationType,
                    translationProgress = best.progress ?: baseGame.translationProgress,
                    translationNotes = best.notes.takeIf { it.isNotBlank() } ?: baseGame.translationNotes,
                    fileName = best.fileName?.takeIf { it.isNotBlank() } ?: baseGame.fileName,
                    md5 = best.md5?.takeIf { it.isNotBlank() } ?: baseGame.md5,
                    crc = best.crc?.takeIf { it.isNotBlank() } ?: baseGame.crc,
                    chdSha1 = best.chdSha1?.takeIf { it.isNotBlank() } ?: baseGame.chdSha1,
                    releaseFingerprints = fingerprints.ifEmpty { baseGame.releaseFingerprints },
                )
            } else if (fingerprints.isNotEmpty()) {
                baseGame.copy(releaseFingerprints = fingerprints)
            } else {
                baseGame
            }
            out.add(resolvedEntry)
        }
        return out
    }

    private fun collectReleaseFingerprints(arr: JSONArray?): List<SgwReleaseFingerprint> {
        if (arr == null || arr.length() == 0) return emptyList()
        val out = ArrayList<SgwReleaseFingerprint>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optBoolean("isDeleted", false) || o.optCleanString("deletedAt").isNotBlank()) continue
            val id = o.optInt("id", 0)
            val ver = stripVersionPrefix(o.optCleanString("version"))
            val sz = o.optLong("fileSizeBytes", 0L).takeIf { it > 0L }
                ?: o.optLong("fileSize", 0L).takeIf { it > 0L }
                ?: o.optLong("sizeBytes", 0L)
            val md5 = o.optCleanString("md5").takeIf { it.isNotBlank() }
            val crc = o.optCleanString("crc").takeIf { it.isNotBlank() }
            val chdSha1 = o.optCleanString("chdSha1").ifBlank { o.optCleanString("chd_sha1") }.takeIf { it.isNotBlank() }
            if (id > 0 || !md5.isNullOrBlank() || !crc.isNullOrBlank() || !chdSha1.isNullOrBlank()) {
                out.add(SgwReleaseFingerprint(id, ver, sz, md5, crc, chdSha1))
            }
        }
        return out
    }

    private fun pickBestTranslationRelease(arr: JSONArray?, gameId: Int): SgwTranslationRelease? {
        if (arr == null || arr.length() == 0) return null
        val candidates = ArrayList<ParsedTranslationRelease>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optBoolean("isDeleted", false) || o.optCleanString("deletedAt").isNotBlank()) {
                continue
            }
            val id = o.optInt("id", 0)
            val fileUrl = o.optCleanString("fileUrl").ifBlank { o.optCleanString("url") }
            if (fileUrl.isBlank() && id <= 0) continue

            val version = stripVersionPrefix(o.optCleanString("version"))
            val author = o.optCleanString("author")
                .ifBlank { o.optCleanString("translator") }
                .ifBlank { o.optCleanString("team") }
            val translationType = o.optCleanString("translationType")
                .ifBlank { o.optCleanString("type") }
                .takeIf { it.isNotBlank() }
            val progress = parseProgressPercent(o)
            val fileName = o.optCleanString("fileName")
                .ifBlank { o.optCleanString("filename") }
                .takeIf { it.isNotBlank() }

            val changelog = stripHtmlTagsAndEntities(o.optCleanString("changelog"))
            val fixes = stripHtmlTagsAndEntities(o.optCleanString("fixes"))
            val combinedChangelogAndFixes = listOf(changelog, fixes)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("\n")
            val notes = combinedChangelogAndFixes.ifBlank {
                listOf(
                    stripHtmlTagsAndEntities(o.optCleanString("notes")),
                    stripHtmlTagsAndEntities(o.optCleanString("description")),
                ).firstOrNull { it.isNotBlank() }.orEmpty()
            }

            val sizeBytes = o.optLong("fileSizeBytes", 0L).takeIf { it > 0L }
                ?: o.optLong("fileSize", 0L).takeIf { it > 0L }
                ?: o.optLong("sizeBytes", 0L).takeIf { it > 0L }
                ?: parseHumanSizeToBytes(o.optCleanString("size")).takeIf { it > 0L }
                ?: parseHumanSizeToBytes(o.optCleanString("size"))
            val updatedAt = o.optCleanString("updatedAt").ifBlank { o.optCleanString("createdAt") }
            val isCurrent = o.optBoolean("isCurrent", false)
            val internalBuild = o.optInt("internalBuild", 0)
            val relMd5 = o.optCleanString("md5").takeIf { it.isNotBlank() }
            val relCrc = o.optCleanString("crc").takeIf { it.isNotBlank() }
            val relChdSha1 = o.optCleanString("chdSha1").ifBlank { o.optCleanString("chd_sha1") }.takeIf { it.isNotBlank() }

            candidates.add(
                ParsedTranslationRelease(
                    release = SgwTranslationRelease(
                        id = id,
                        gameId = o.optInt("gameId", gameId),
                        version = version,
                        translatorTeam = author,
                        notes = notes,
                        fileUrl = fileUrl,
                        fileSizeBytes = sizeBytes,
                        updatedAt = updatedAt,
                        translationType = translationType,
                        progress = progress,
                        fileName = fileName,
                        md5 = relMd5,
                        crc = relCrc,
                        chdSha1 = relChdSha1,
                    ),
                    isCurrent = isCurrent,
                    internalBuild = internalBuild,
                )
            )
        }
        return candidates.maxWithOrNull { a, b ->
            val currentCmp = a.isCurrent.compareTo(b.isCurrent)
            if (currentCmp != 0) return@maxWithOrNull currentCmp
            val verCmp = SgwVersionMatcher.compareVersions(a.release.version, b.release.version)
            if (verCmp != 0) return@maxWithOrNull verCmp
            val buildCmp = a.internalBuild.compareTo(b.internalBuild)
            if (buildCmp != 0) return@maxWithOrNull buildCmp
            a.release.id.compareTo(b.release.id)
        }?.release
    }

    data class DownloadOutcome(
        val success: Boolean,
        val file: File? = null,
        val suggestedFileName: String? = null,
        val httpStatusCode: Int? = null,
        val errorMessage: String? = null,
    )

    suspend fun downloadWithResume(
        entry: SgwGameEntry,
        partFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        val urls = (
            listOf(entry.downloadUrl) +
                entry.fallbackDownloadUrls +
                listOfNotNull(entry.fallbackDownloadUrl)
            )
            .filter { it.isNotBlank() }
            .distinct()
        if (urls.isEmpty()) {
            return@withContext DownloadOutcome(
                success = false,
                errorMessage = StormGrafxApplication.appString(R.string.err_url_missing),
            )
        }

        val metaFile = File(partFile.parentFile, partFile.name + ".sgwmeta")
        val expectedPartStamp = "${entry.id}:${entry.translationReleaseId ?: 0}:${entry.translationVersion.orEmpty()}:${entry.version}:${entry.fileSizeBytes}"
        val prevStamp = runCatching { if (metaFile.exists()) metaFile.readText() else null }.getOrNull()
        if (partFile.exists() && prevStamp != expectedPartStamp) {
            partFile.delete()
        }
        runCatching {
            partFile.parentFile?.mkdirs()
            metaFile.writeText(expectedPartStamp)
        }

        // STORM DS 9.0.1 parallel 4-chunk Range acceleration + mirror ranking
        var rankedUrls = urls
        val probeMap = runCatching {
            val (ranked, probes) = ParallelRangeDownloader.rankMirrorsBySpeed(
                client = downloadClient,
                urls = urls,
                userAgent = USER_AGENT,
            )
            rankedUrls = ranked
            probes
        }.getOrDefault(emptyMap())

        val topProbe = rankedUrls.firstOrNull()?.let { probeMap[it] }
        if (topProbe != null &&
            topProbe.ok &&
            topProbe.supportsRange &&
            topProbe.totalBytes >= ParallelRangeDownloader.DEFAULT_PARALLEL_THRESHOLD_BYTES
        ) {
            val parallelOk = runCatching {
                ParallelRangeDownloader.downloadParallelToFile(
                    client = downloadClient,
                    url = topProbe.url,
                    targetFile = partFile,
                    totalBytes = topProbe.totalBytes,
                    maxChunks = ParallelRangeDownloader.DEFAULT_MAX_CHUNKS,
                    userAgent = USER_AGENT,
                    onProgress = onProgress,
                    isCancelled = isCancelled,
                )
            }.getOrDefault(false)
            val sizeMatchesExpected = entry.fileSizeBytes <= 0L || partFile.length() == entry.fileSizeBytes
            if (parallelOk && partFile.exists() && partFile.length() == topProbe.totalBytes && sizeMatchesExpected) {
                runCatching { metaFile.delete() }
                return@withContext DownloadOutcome(
                    success = true,
                    file = partFile,
                    suggestedFileName = topProbe.suggestedFileName,
                    httpStatusCode = topProbe.httpCode,
                )
            }
            partFile.delete()
        }

        var lastError = StormGrafxApplication.appString(R.string.err_download_failed)
        var lastStatus: Int? = null
        var all404 = true
        val activeCall = AtomicReference<Call?>(null)
        val completionHandle = currentCoroutineContext()[Job]?.invokeOnCompletion {
            activeCall.get()?.cancel()
        }

        try {
            for ((urlIndex, targetUrl) in rankedUrls.withIndex()) {
                if (urlIndex > 0) {
                    partFile.delete()
                }
                var useRange = true
                for (attempt in 0..1) {
                    if (isCancelled() || !currentCoroutineContext().isActive) {
                        activeCall.get()?.cancel()
                        return@withContext DownloadOutcome(
                            success = false,
                            errorMessage = StormGrafxApplication.appString(R.string.err_cancelled),
                        )
                    }

                    var existingBytes = if (useRange && partFile.exists()) partFile.length() else 0L
                    val reqBuilder = Request.Builder()
                        .url(targetUrl)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "*/*")
                        .header("Accept-Encoding", "identity")
                    if (existingBytes > 0L) {
                        reqBuilder.header("Range", "bytes=$existingBytes-")
                    }

                    val call = downloadClient.newCall(reqBuilder.build())
                    activeCall.set(call)
                    if (isCancelled() || !currentCoroutineContext().isActive) {
                        call.cancel()
                        return@withContext DownloadOutcome(
                            success = false,
                            errorMessage = StormGrafxApplication.appString(R.string.err_cancelled),
                        )
                    }

                    var retryWithoutRange = false
                    try {
                        call.execute().use { response ->
                            lastStatus = response.code
                            if (response.code != 404) {
                                all404 = false
                            }
                            if (response.code == 416) {
                                partFile.delete()
                                existingBytes = 0L
                                if (useRange) {
                                    useRange = false
                                    retryWithoutRange = true
                                    return@use
                                }
                                lastError = StormGrafxApplication.appString(R.string.err_http_fmt, 416)
                                return@use
                            }
                            if (!response.isSuccessful && response.code != 206) {
                                lastError = StormGrafxApplication.appString(R.string.err_http_fmt, response.code)
                                return@use
                            }

                            val body = response.body ?: run {
                                lastError = StormGrafxApplication.appString(R.string.err_empty_body)
                                return@use
                            }

                            val contentType = (response.header("Content-Type") ?: body.contentType()?.toString())
                                .orEmpty()
                                .lowercase()
                            if (contentType.contains("text/html") || contentType.contains("application/json")) {
                                partFile.delete()
                                lastError = StormGrafxApplication.appString(R.string.err_unexpected_content_type_fmt, contentType)
                                return@use
                            }

                            val appendMode = response.code == 206 && existingBytes > 0L
                            if (!appendMode && existingBytes > 0L) {
                                partFile.delete()
                                existingBytes = 0L
                            }

                            val contentLength = body.contentLength()
                            val totalBytes = if (contentLength > 0L) existingBytes + contentLength else entry.fileSizeBytes
                            val dispName = parseFileNameFromHeaders(
                                response.header("X-Filename"),
                                response.header("Content-Disposition"),
                            ) ?: inferFilenameFromUrl(response.request.url.toString(), entry)

                            partFile.parentFile?.mkdirs()
                            body.byteStream().use { input ->
                                FileOutputStream(partFile, appendMode).use { output ->
                                    val buf = ByteArray(64 * 1024)
                                    var copied = existingBytes
                                    onProgress(copied, totalBytes)
                                    while (true) {
                                        if (isCancelled() || !currentCoroutineContext().isActive) {
                                            call.cancel()
                                            throw CancellationException(StormGrafxApplication.appString(R.string.err_cancelled))
                                        }
                                        val read = input.read(buf)
                                        if (read < 0) break
                                        output.write(buf, 0, read)
                                        copied += read
                                        onProgress(copied, totalBytes)
                                    }
                                    output.flush()
                                }
                            }

                            if (partFile.length() <= 0L) {
                                lastError = StormGrafxApplication.appString(R.string.err_empty_download)
                                return@use
                            }
                            if (entry.fileSizeBytes > 0L && partFile.length() != entry.fileSizeBytes) {
                                partFile.delete()
                                lastError = StormGrafxApplication.appString(R.string.err_download_failed)
                                return@use
                            }
                            runCatching { metaFile.delete() }

                            return@withContext DownloadOutcome(
                                success = true,
                                file = partFile,
                                suggestedFileName = dispName,
                                httpStatusCode = response.code,
                            )
                        }
                    } catch (_: CancellationException) {
                        call.cancel()
                        return@withContext DownloadOutcome(
                            success = false,
                            errorMessage = StormGrafxApplication.appString(R.string.err_cancelled),
                        )
                    } catch (t: Throwable) {
                        all404 = false
                        lastError = t.message ?: t::class.java.simpleName
                        if (isCancelled() || !currentCoroutineContext().isActive) {
                            call.cancel()
                            return@withContext DownloadOutcome(
                                success = false,
                                errorMessage = StormGrafxApplication.appString(R.string.err_cancelled),
                            )
                        }
                    } finally {
                        activeCall.compareAndSet(call, null)
                    }

                    if (!retryWithoutRange) {
                        break
                    }
                }
            }
        } finally {
            completionHandle?.dispose()
        }

        if (all404) {
            return@withContext DownloadOutcome(
                success = false,
                httpStatusCode = 404,
                errorMessage = StormGrafxApplication.appString(R.string.err_file_404),
            )
        }

        DownloadOutcome(
            success = false,
            httpStatusCode = lastStatus,
            errorMessage = lastError,
        )
    }
}
