package com.stormgrafx.emulator.sgw

import android.content.Context
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

object SgwCatalogRepository {
    private val _snapshot = MutableStateFlow(SgwCatalogSnapshot())
    val snapshot: StateFlow<SgwCatalogSnapshot> = _snapshot.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val refreshMutex = Mutex()

    suspend fun refreshCatalog(localRoms: List<RomEntry>, forceRefresh: Boolean = false): SgwCatalogSnapshot {
        return refreshMutex.withLock {
            val current = _snapshot.value
            val now = System.currentTimeMillis()
            val hasCachedCatalog = current.allMainGames.isNotEmpty() || current.translations.isNotEmpty()
            if (!forceRefresh && current.fetchedAtEpochMs > 0L && hasCachedCatalog && now - current.fetchedAtEpochMs < 15 * 60_000L) {
                val installedMeta = GrafxPrefs.getSgwInstalledMeta()
                val updates = withContext(Dispatchers.Default) {
                    SgwVersionMatcher.findUpdates(
                        localRoms = localRoms,
                        mainEntries = current.allMainGames,
                        translationEntries = current.translations,
                        installedMetaByUri = installedMeta,
                    )
                }
                val updated = current.copy(updates = updates)
                _snapshot.value = updated
                return@withLock updated
            }

            _isLoading.value = true
            try {
                val fetched = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val idToPlatform = SgwApiClient.resolvePlatformIds()
                        val mainJobs = idToPlatform.entries.map { (platId, p) -> p to async { SgwApiClient.fetchGames(p, platId) } }
                        val transJobs = idToPlatform.entries.map { (platId, p) -> p to async { SgwApiClient.fetchTranslatedGames(p, platId) } }
                        val overviewJob = async { SgwApiClient.fetchTranslationsOverview() }

                        val mainResults = mainJobs.map { (p, job) -> p to job.await() }
                        val transResults = transJobs.map { (p, job) -> p to job.await() }
                        val overviewRes = overviewJob.await()

                        val rawByPlatformMutable = LinkedHashMap<SgwPlatform, MutableList<SgwGameEntry>>()
                        for (p in SgwPlatform.entries) {
                            rawByPlatformMutable[p] = ArrayList()
                        }
                        for ((p, res) in mainResults) {
                            rawByPlatformMutable.getOrPut(p) { ArrayList() }.addAll(res.getOrDefault(emptyList()))
                        }
                        val rawByPlatform = rawByPlatformMutable.mapValues { (_, list) ->
                            list.distinctBy { it.platform to it.id }
                        }
                        val perPlatformTranslations = transResults.flatMap { it.second.getOrDefault(emptyList()) }
                        val overviewTranslations = overviewRes.getOrDefault(emptyList())
                        val rawTranslations = mergeRawTranslations(perPlatformTranslations + overviewTranslations)

                        val transByPlatformId = rawTranslations.associateBy { it.platform to it.id }
                        val transById = rawTranslations.associateBy { it.id }
                        val allMain = rawByPlatform.values.flatten()
                        val mainByPlatformId = allMain.associateBy { it.platform to it.id }
                        val mainById = allMain.associateBy { it.id }

                        val gamesByPlatform = rawByPlatform.mapValues { (_, list) ->
                            deduplicateCatalogEntries(
                                list.map { main ->
                                    val trans = transByPlatformId[main.platform to main.id] ?: transById[main.id]
                                    enrichMainWithTranslation(main, trans)
                                },
                            )
                        }
                        val translations = deduplicateCatalogEntries(
                            rawTranslations.map { trans ->
                                val main = mainByPlatformId[trans.platform to trans.id] ?: mainById[trans.id]
                                enrichTranslationWithMain(trans, main)
                            },
                        )

                        val allMergedMain = gamesByPlatform.values.flatten()
                        val errors = mainResults.mapNotNull { it.second.exceptionOrNull()?.message } +
                            transResults.mapNotNull { it.second.exceptionOrNull()?.message }
                        val err = errors.takeIf { allMergedMain.isEmpty() && translations.isEmpty() }?.firstOrNull()

                        val installedMeta = GrafxPrefs.getSgwInstalledMeta()
                        val updates = withContext(Dispatchers.Default) {
                            SgwVersionMatcher.findUpdates(
                                localRoms = localRoms,
                                mainEntries = allMergedMain,
                                translationEntries = translations,
                                installedMetaByUri = installedMeta,
                            )
                        }
                        SgwCatalogSnapshot(
                            gamesByPlatform = gamesByPlatform,
                            translations = translations,
                            updates = updates,
                            fetchedAtEpochMs = if (errors.isEmpty() || allMergedMain.isNotEmpty()) System.currentTimeMillis() else 0L,
                            errorMessage = err,
                        )
                    }
                }
                _snapshot.value = fetched
                fetched
            } finally {
                _isLoading.value = false
            }
        }
    }

    suspend fun recomputeUpdates(localRoms: List<RomEntry>) {
        val current = _snapshot.value
        if (current.allMainGames.isEmpty() && current.translations.isEmpty()) return
        val installedMeta = GrafxPrefs.getSgwInstalledMeta()
        val updates = withContext(Dispatchers.Default) {
            SgwVersionMatcher.findUpdates(
                localRoms = localRoms,
                mainEntries = current.allMainGames,
                translationEntries = current.translations,
                installedMetaByUri = installedMeta,
            )
        }
        _snapshot.value = current.copy(updates = updates)
    }

    suspend fun downloadEntry(
        context: Context,
        entry: SgwGameEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult = RomFileReplacementManager.downloadNewRom(context, entry, onProgress, isCancelled)

    suspend fun updateLocalRom(
        context: Context,
        candidate: SgwUpdateCandidate,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult = RomFileReplacementManager.downloadAndReplaceRom(
        context = context,
        oldRom = candidate.localRom,
        entry = candidate.remoteEntry,
        onProgress = onProgress,
        isCancelled = isCancelled,
    )

    private fun enrichMainWithTranslation(main: SgwGameEntry, trans: SgwGameEntry?): SgwGameEntry {
        if (trans == null) return main
        if (!(main.id == trans.id && SgwVersionMatcher.isTranslatedCatalogEntry(main)) && !main.hasTranslation) return main
        val combinedUrls = (
            listOfNotNull(trans.translationReleaseId?.takeIf { it > 0 }?.let { "${SgwApiClient.BASE_URL}/dl/$it" }) +
                listOf(trans.downloadUrl) + trans.fallbackDownloadUrls + listOfNotNull(trans.fallbackDownloadUrl) +
                listOfNotNull(
                    "${SgwApiClient.BASE_URL}/dl/game/${main.id}",
                    "${SgwApiClient.BASE_URL}/api/games/${main.id}/download",
                ) +
                listOf(main.downloadUrl) + main.fallbackDownloadUrls + listOfNotNull(main.fallbackDownloadUrl)
            ).filter { it.isNotBlank() }.distinct()
        val primaryUrl = combinedUrls.firstOrNull() ?: main.downloadUrl
        val fallbacks = combinedUrls.drop(1)
        val preservedGameVersion = main.gameVersion?.takeIf { it.isNotBlank() }
            ?: main.version.takeIf { it.isNotBlank() }
            ?: trans.gameVersion?.takeIf { it.isNotBlank() }
        return main.copy(
            version = preservedGameVersion ?: main.version,
            gameVersion = preservedGameVersion,
            coverUrl = main.coverUrl ?: trans.coverUrl,
            rawCoverUrl = main.rawCoverUrl ?: trans.rawCoverUrl,
            downloadUrl = primaryUrl,
            fallbackDownloadUrl = fallbacks.firstOrNull(),
            fallbackDownloadUrls = fallbacks,
            hasTranslation = true,
            translationReleaseId = trans.translationReleaseId ?: main.translationReleaseId,
            translatorTeam = trans.translatorTeam?.takeIf { it.isNotBlank() } ?: main.translatorTeam,
            translationVersion = trans.translationVersion?.takeIf { it.isNotBlank() } ?: main.translationVersion,
            translationType = trans.translationType?.takeIf { it.isNotBlank() } ?: main.translationType,
            translationProgress = trans.translationProgress ?: main.translationProgress,
            translationNotes = trans.translationNotes?.takeIf { it.isNotBlank() } ?: main.translationNotes,
            isStormTeam = trans.isStormTeam || main.isStormTeam,
            fileSizeBytes = if (trans.fileSizeBytes > 0L) trans.fileSizeBytes else main.fileSizeBytes,
            regions = main.regions.ifEmpty { trans.regions },
            codeName = main.codeName ?: trans.codeName,
            serialId = main.serialId ?: trans.serialId,
            md5 = trans.md5?.takeIf { it.isNotBlank() } ?: main.md5,
            crc = trans.crc?.takeIf { it.isNotBlank() } ?: main.crc,
            fileName = trans.fileName?.takeIf { it.isNotBlank() } ?: main.fileName,
            chdSha1 = trans.chdSha1?.takeIf { it.isNotBlank() } ?: main.chdSha1,
            releaseFingerprints = (trans.releaseFingerprints + main.releaseFingerprints).distinctBy { Triple(it.releaseId, it.md5, it.chdSha1) },
        )
    }

    private fun enrichTranslationWithMain(trans: SgwGameEntry, main: SgwGameEntry?): SgwGameEntry {
        if (main == null) return trans
        val combinedUrls = (
            listOfNotNull(trans.translationReleaseId?.takeIf { it > 0 }?.let { "${SgwApiClient.BASE_URL}/dl/$it" }) +
                listOf(trans.downloadUrl) + trans.fallbackDownloadUrls + listOfNotNull(trans.fallbackDownloadUrl) +
                listOfNotNull(
                    "${SgwApiClient.BASE_URL}/dl/game/${trans.id}",
                    "${SgwApiClient.BASE_URL}/api/games/${trans.id}/download",
                ) +
                listOf(main.downloadUrl) + main.fallbackDownloadUrls + listOfNotNull(main.fallbackDownloadUrl)
            ).filter { it.isNotBlank() }.distinct()
        val primaryUrl = combinedUrls.firstOrNull() ?: trans.downloadUrl
        val fallbacks = combinedUrls.drop(1)
        val preservedGameVersion = trans.gameVersion?.takeIf { it.isNotBlank() }
            ?: main.gameVersion?.takeIf { it.isNotBlank() }
            ?: main.version.takeIf { it.isNotBlank() }
            ?: trans.version
        return trans.copy(
            version = preservedGameVersion,
            gameVersion = preservedGameVersion,
            coverUrl = trans.coverUrl ?: main.coverUrl,
            rawCoverUrl = trans.rawCoverUrl ?: main.rawCoverUrl,
            downloadUrl = primaryUrl,
            fallbackDownloadUrl = fallbacks.firstOrNull(),
            fallbackDownloadUrls = fallbacks,
            fileSizeBytes = if (trans.fileSizeBytes > 0L) trans.fileSizeBytes else main.fileSizeBytes,
            regions = trans.regions.ifEmpty { main.regions },
            codeName = trans.codeName ?: main.codeName,
            serialId = trans.serialId ?: main.serialId,
            md5 = trans.md5?.takeIf { it.isNotBlank() } ?: main.md5,
            crc = trans.crc?.takeIf { it.isNotBlank() } ?: main.crc,
            fileName = trans.fileName?.takeIf { it.isNotBlank() } ?: main.fileName,
            chdSha1 = trans.chdSha1?.takeIf { it.isNotBlank() } ?: main.chdSha1,
            releaseFingerprints = (trans.releaseFingerprints + main.releaseFingerprints).distinctBy { Triple(it.releaseId, it.md5, it.chdSha1) },
        )
    }

    private data class CatalogGroupKey(val platform: SgwPlatform, val canonicalTitle: String, val regionKey: String)
    private data class TranslationVariantKey(val translatorKey: String, val versionKey: String)

    private fun deduplicateCatalogEntries(entries: List<SgwGameEntry>): List<SgwGameEntry> {
        if (entries.size <= 1) return entries.map(::normalizeTranslatedVersion)
        val grouped = LinkedHashMap<CatalogGroupKey, MutableList<SgwGameEntry>>()
        for (entry in entries) {
            val canonical = SgwVersionMatcher.normalizeTitle(entry.title).ifBlank { entry.normalizedTitle }
            val regionKey = entry.regions.map { it.uppercase(Locale.ROOT) }.sorted().joinToString(",")
            grouped.getOrPut(CatalogGroupKey(entry.platform, canonical, regionKey)) { ArrayList() }.add(entry)
        }
        val out = ArrayList<SgwGameEntry>(grouped.size)
        for (group in grouped.values) {
            val (translated, untranslated) = group.partition { SgwVersionMatcher.isTranslatedCatalogEntry(it) }
            if (untranslated.isNotEmpty()) out.add(mergeDuplicates(untranslated))
            if (translated.isNotEmpty()) {
                val rich = translated.filterNot(::isBareLegacyStub)
                val activeTranslated = if (rich.isNotEmpty()) rich else translated
                val byVariant = LinkedHashMap<TranslationVariantKey, MutableList<SgwGameEntry>>()
                for (item in activeTranslated) {
                    val tKey = item.translatorTeam?.trim()?.lowercase(Locale.ROOT).orEmpty()
                    val vKey = item.translationVersion?.let(SgwApiClient::stripVersionPrefix)?.takeIf { it.isNotBlank() } ?: "1.0"
                    byVariant.getOrPut(TranslationVariantKey(tKey, vKey)) { ArrayList() }.add(item)
                }
                for (variantGroup in byVariant.values) out.add(normalizeTranslatedVersion(mergeDuplicates(variantGroup)))
            }
        }
        return out
    }

    private fun isBareLegacyStub(entry: SgwGameEntry): Boolean =
        entry.hasTranslation && entry.translatorTeam.isNullOrBlank() && entry.translationVersion.isNullOrBlank() && entry.translationReleaseId == null

    private fun normalizeTranslatedVersion(entry: SgwGameEntry): SgwGameEntry {
        if (!SgwVersionMatcher.isTranslatedCatalogEntry(entry)) return entry
        val clean = entry.translationVersion?.let(SgwApiClient::stripVersionPrefix)?.takeIf { it.isNotBlank() } ?: "1.0"
        return if (clean == entry.translationVersion) entry else entry.copy(translationVersion = clean)
    }

    private fun mergeDuplicates(group: List<SgwGameEntry>): SgwGameEntry {
        if (group.size == 1) return group[0]
        val best = group.maxWithOrNull(compareBy<SgwGameEntry> { entryRichnessScore(it) }.thenBy { -it.id }) ?: group[0]
        val mergedUrls = group.flatMap { listOf(it.downloadUrl) + it.fallbackDownloadUrls + listOfNotNull(it.fallbackDownloadUrl) }
            .filter { it.isNotBlank() }.distinct()
        val primaryUrl = best.downloadUrl.takeIf { it.isNotBlank() } ?: mergedUrls.firstOrNull().orEmpty()
        val fallbackUrls = mergedUrls.filter { it != primaryUrl }
        return best.copy(
            downloadUrl = primaryUrl,
            fallbackDownloadUrl = fallbackUrls.firstOrNull(),
            fallbackDownloadUrls = fallbackUrls,
            codeName = best.codeName ?: group.firstNotNullOfOrNull { it.codeName?.takeIf(String::isNotBlank) },
            serialId = best.serialId ?: group.firstNotNullOfOrNull { it.serialId?.takeIf(String::isNotBlank) },
            coverUrl = best.coverUrl ?: group.firstNotNullOfOrNull { it.coverUrl?.takeIf(String::isNotBlank) },
            rawCoverUrl = best.rawCoverUrl ?: group.firstNotNullOfOrNull { it.rawCoverUrl?.takeIf(String::isNotBlank) },
            fileSizeBytes = if (best.fileSizeBytes > 0L) best.fileSizeBytes else group.maxOf { it.fileSizeBytes },
            md5 = best.md5?.takeIf(String::isNotBlank) ?: group.firstNotNullOfOrNull { it.md5?.takeIf(String::isNotBlank) },
            crc = best.crc?.takeIf(String::isNotBlank) ?: group.firstNotNullOfOrNull { it.crc?.takeIf(String::isNotBlank) },
            fileName = best.fileName?.takeIf(String::isNotBlank) ?: group.firstNotNullOfOrNull { it.fileName?.takeIf(String::isNotBlank) },
            chdSha1 = best.chdSha1?.takeIf(String::isNotBlank) ?: group.firstNotNullOfOrNull { it.chdSha1?.takeIf(String::isNotBlank) },
            releaseFingerprints = group.flatMap { it.releaseFingerprints }.distinctBy { Triple(it.releaseId, it.md5, it.chdSha1) },
            gameVersion = best.gameVersion ?: group.firstNotNullOfOrNull { it.gameVersion?.takeIf(String::isNotBlank) },
            regions = best.regions.ifEmpty { group.firstOrNull { it.regions.isNotEmpty() }?.regions.orEmpty() },
            releaseYear = best.releaseYear ?: group.firstNotNullOfOrNull { it.releaseYear },
            translationReleaseId = best.translationReleaseId ?: group.firstNotNullOfOrNull { it.translationReleaseId },
            translationType = best.translationType ?: group.firstNotNullOfOrNull { it.translationType?.takeIf(String::isNotBlank) },
            translationProgress = best.translationProgress ?: group.firstNotNullOfOrNull { it.translationProgress },
            translationNotes = best.translationNotes ?: group.firstNotNullOfOrNull { it.translationNotes?.takeIf(String::isNotBlank) },
        )
    }

    private fun mergeRawTranslations(entries: List<SgwGameEntry>): List<SgwGameEntry> {
        if (entries.size <= 1) return entries
        val grouped = LinkedHashMap<Pair<SgwPlatform, Int>, MutableList<SgwGameEntry>>()
        for (item in entries) {
            grouped.getOrPut(item.platform to item.id) { ArrayList(2) }.add(item)
        }
        return grouped.values.map { group ->
            if (group.size == 1) group[0] else mergeDuplicates(group)
        }
    }

    private fun entryRichnessScore(entry: SgwGameEntry): Int {
        var score = 0
        if (entry.isStormTeam) score += 16
        if (!entry.translatorTeam.isNullOrBlank()) score += 8
        if (!entry.translationVersion.isNullOrBlank()) score += 4
        if (entry.translationReleaseId != null) score += 8
        if (!entry.codeName.isNullOrBlank()) score += 4
        if (!entry.serialId.isNullOrBlank()) score += 2
        if (!entry.coverUrl.isNullOrBlank()) score += 2
        if (entry.fileSizeBytes > 0L) score += 2
        if (!entry.md5.isNullOrBlank() || !entry.crc.isNullOrBlank()) score += 2
        if (!entry.chdSha1.isNullOrBlank()) score += 3
        if (entry.releaseFingerprints.isNotEmpty()) score += 2
        if (!entry.fileName.isNullOrBlank()) score += 1
        return score
    }
}
