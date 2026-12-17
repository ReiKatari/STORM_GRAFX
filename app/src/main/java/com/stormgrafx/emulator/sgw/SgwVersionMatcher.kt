package com.stormgrafx.emulator.sgw

import com.stormgrafx.emulator.model.RomEntry
import java.util.Locale

object SgwVersionMatcher : SgwVersionMatcherBase() {

    internal fun normalizeRegionTag(raw: String): String? {
        val u = raw.trim().uppercase(Locale.ROOT)
        if (u.isBlank()) return null
        return when {
            u == "US" || u == "USA" || u == "U" || "USA" in u -> "US"
            u == "EU" || u == "EUR" || u == "EUROPE" || u == "E" || "EUROPE" in u -> "EU"
            u == "JP" || u == "JPN" || u == "JAPAN" || u == "J" || "JAPAN" in u -> "JP"
            u == "WW" || u == "WORLD" || u == "W" || u == "WLD" || "WORLD" in u -> "WW"
            u == "AU" || u == "AUS" || u == "AUSTRALIA" || "AUSTRALIA" in u -> "AU"
            u == "RU" || u == "RUS" || u == "RUSSIA" || "RUSSIA" in u -> "RU"
            else -> null
        }
    }

    fun findMatchingUpdate(entry: SgwGameEntry, updates: List<SgwUpdateCandidate>): SgwUpdateCandidate? {
        val entryTranslated = isTranslatedCatalogEntry(entry)
        return updates.firstOrNull { candidate ->
            val remote = candidate.remoteEntry
            if (remote.platform != entry.platform || remote.id != entry.id) {
                return@firstOrNull false
            }
            if (isTranslatedCatalogEntry(remote) != entryTranslated) {
                return@firstOrNull false
            }
            if (entryTranslated &&
                entry.translationReleaseId != null &&
                remote.translationReleaseId != null &&
                remote.translationReleaseId != entry.translationReleaseId
            ) {
                return@firstOrNull false
            }
            true
        }
    }

    fun findInstalledRomForEntry(
        entry: SgwGameEntry,
        localRoms: List<RomEntry>,
        installedMetaByUri: Map<String, SgwInstalledMeta>,
    ): RomEntry? {
        if (localRoms.isEmpty()) return null

        val isTranslatedEntry = isTranslatedCatalogEntry(entry)
        val entryTargetVer = effectiveVersion(entry)
        val entryRegions = normalizeRegions(entry.regions)
        val metaByFileName = buildMetaByFileName(installedMetaByUri)
        val remoteMd5 = entry.md5?.trim()?.lowercase(Locale.ROOT).orEmpty()

        for (rom in localRoms) {
            val romPlatform = SgwPlatform.fromNativePlatform(rom.platform)
            if (romPlatform != entry.platform) continue

            // Exact MD5 match proves identical ROM payload
            val localMd5 = rom.md5.trim().lowercase(Locale.ROOT)
            if (localMd5.isNotBlank() && remoteMd5.isNotBlank() && localMd5 == remoteMd5) {
                return rom
            }

            val exactMeta = installedMetaByUri[rom.uriString]
            val meta = (exactMeta ?: metaByFileName[rom.fileName.lowercase(Locale.ROOT)])
                ?.takeIf { it.platform == null || it.platform == entry.platform }

            // Check A: recorded SgwInstalledMeta
            if (meta != null && meta.gameId > 0) {
                if (meta.gameId == entry.id && meta.isTranslated == isTranslatedEntry) {
                    val sameRelease = !isTranslatedEntry ||
                        meta.releaseId <= 0 ||
                        entry.translationReleaseId == null ||
                        entry.translationReleaseId <= 0 ||
                        meta.releaseId == entry.translationReleaseId
                    if (sameRelease) {
                        val metaEffectiveVer = if (isTranslatedEntry) {
                            metaEffectiveVersion(meta)
                        } else {
                            stripVersionPrefix(meta.version)
                        }
                        if (!isRemoteNewer(metaEffectiveVer, entryTargetVer)) {
                            return rom
                        }
                    }
                }
                if (exactMeta != null && exactMeta.gameId > 0 && exactMeta.gameId != entry.id) {
                    continue
                }
            }

            // Check B: pre-existing local ROM without matching SGW meta
            val localTranslated = isRomTranslated(rom, meta)
            if (localTranslated != isTranslatedEntry) continue
            if (localTranslated && !translatorsCompatible(rom, meta, entry)) continue

            // Exact downloadable file hash match (md5 or crc, never serialId)
            if (matchesExactFileHash(rom, entry)) {
                return rom
            }

            // Otherwise require strict identity + compatible region + exact version match
            if (!matchesIdentity(rom, entry)) continue

            val localRegions = resolveLocalRegions(rom, meta)
            if (!regionsCompatibleForExactMatch(localRegions, entryRegions)) continue

            val localVer = localVersionForRom(rom, meta)
            if (isRemoteNewer(localVer, entryTargetVer)) continue
            if (compareVersions(localVer ?: "1.0", entryTargetVer.ifBlank { "1.0" }) != 0) continue

            return rom
        }
        return null
    }

    fun findExistingRomForReplacement(
        entry: SgwGameEntry,
        localRoms: List<RomEntry>,
        installedMetaByUri: Map<String, SgwInstalledMeta>,
        updates: List<SgwUpdateCandidate> = emptyList(),
    ): RomEntry? {
        findMatchingUpdate(entry, updates)?.localRom?.let { return it }
        findInstalledRomForEntry(entry, localRoms, installedMetaByUri)?.let { return it }
        if (localRoms.isEmpty()) return null

        val isTranslatedEntry = isTranslatedCatalogEntry(entry)
        val entryRegions = normalizeRegions(entry.regions)
        val targetFileName = entry.fileName?.trim().orEmpty()
        val metaByFileName = buildMetaByFileName(installedMetaByUri)

        if (targetFileName.isNotBlank()) {
            for (rom in localRoms) {
                if (SgwPlatform.fromNativePlatform(rom.platform) != entry.platform) continue
                if (rom.fileName.equals(targetFileName, ignoreCase = true)) {
                    return rom
                }
            }
        }

        for (rom in localRoms) {
            if (SgwPlatform.fromNativePlatform(rom.platform) != entry.platform) continue
            val exactMeta = installedMetaByUri[rom.uriString]
            val meta = (exactMeta ?: metaByFileName[rom.fileName.lowercase(Locale.ROOT)])
                ?.takeIf { it.platform == null || it.platform == entry.platform }
            val sameGameId = meta != null && meta.gameId > 0 && meta.gameId == entry.id
            if (!sameGameId && !matchesIdentity(rom, entry)) continue

            val localRegions = resolveLocalRegions(rom, meta)
            if (!regionsCompatibleForExactMatch(localRegions, entryRegions)) continue

            val localTranslated = isRomTranslated(rom, meta)
            if (localTranslated != isTranslatedEntry) continue
            if (localTranslated && !translatorsCompatible(rom, meta, entry)) continue
            return rom
        }
        return null
    }

    fun evaluateEntryStatus(
        entry: SgwGameEntry,
        localRoms: List<RomEntry>,
        installedMetaByUri: Map<String, SgwInstalledMeta>,
        updates: List<SgwUpdateCandidate>,
    ): SgwEntryStatus {
        if (findMatchingUpdate(entry, updates) != null) {
            return SgwEntryStatus.UPDATE_AVAILABLE
        }
        if (findInstalledRomForEntry(entry, localRoms, installedMetaByUri) != null) {
            return SgwEntryStatus.INSTALLED
        }
        return SgwEntryStatus.NOT_INSTALLED
    }

    fun findUpdates(
        localRoms: List<RomEntry>,
        mainEntries: List<SgwGameEntry>,
        translationEntries: List<SgwGameEntry>,
        installedMetaByUri: Map<String, SgwInstalledMeta> = emptyMap(),
    ): List<SgwUpdateCandidate> {
        if (localRoms.isEmpty()) return emptyList()

        val allTransPool = (translationEntries + mainEntries.filter(::isTranslatedCatalogEntry))
            .distinctBy { it.entryKey }

        val mainByPlatformId = mainEntries.groupBy { it.platform to it.id }
        val mainByPlatformTitle = mainEntries.groupBy { it.platform to it.normalizedTitle }
        val mainByPlatformCode = indexByCode(mainEntries)
        val mainByPlatformHash = indexByHash(mainEntries)

        val transByPlatformId = allTransPool.groupBy { it.platform to it.id }
        val transByPlatformTitle = allTransPool.groupBy { it.platform to it.normalizedTitle }
        val transByPlatformCode = indexByCode(allTransPool)
        val transByPlatformHash = indexByHash(allTransPool)

        val metaByFileName = buildMetaByFileName(installedMetaByUri)
        val observationsByTarget = LinkedHashMap<RemoteTargetKey, MutableList<UpdateObservation>>()

        for (rom in localRoms) {
            val platform = SgwPlatform.fromNativePlatform(rom.platform)
            val exactMeta = installedMetaByUri[rom.uriString]
            val localMeta = (exactMeta ?: metaByFileName[rom.fileName.lowercase(Locale.ROOT)])
                ?.takeIf { it.platform == null || it.platform == platform }

            val localVer = localVersionForRom(rom, localMeta)
            val localTranslated = isRomTranslated(rom, localMeta)
            val localRegions = resolveLocalRegions(rom, localMeta)
            val localCode = rom.gameCode.trim().uppercase(Locale.ROOT)
            val key = normalizeTitle(rom.fileName)
                .ifBlank { normalizeTitle(rom.displayTitle) }
                .ifBlank { normalizeTitle(rom.internalTitle) }

            val hasMetaId = localMeta != null && localMeta.gameId > 0
            if (key.length < 2 && localCode.length != 4 && !hasMetaId) continue

            val transCandidates = if (localTranslated) {
                gatherCandidates(
                    rom = rom,
                    platform = platform,
                    key = key,
                    localCode = localCode,
                    localMeta = localMeta,
                    localRegions = localRegions,
                    byId = transByPlatformId,
                    byTitle = transByPlatformTitle,
                    byCode = transByPlatformCode,
                    byHash = transByPlatformHash,
                ).filter { entry ->
                    isTranslatedCatalogEntry(entry) && translatorsCompatible(rom, localMeta, entry)
                }
            } else {
                emptyList()
            }
            val mainCandidates = if (!localTranslated) {
                gatherCandidates(
                    rom = rom,
                    platform = platform,
                    key = key,
                    localCode = localCode,
                    localMeta = localMeta,
                    localRegions = localRegions,
                    byId = mainByPlatformId,
                    byTitle = mainByPlatformTitle,
                    byCode = mainByPlatformCode,
                    byHash = mainByPlatformHash,
                ).filter { entry -> !isTranslatedCatalogEntry(entry) }
            } else {
                emptyList()
            }

            val transMatch = pickBestMatchingEntry(transCandidates, rom, localMeta, localRegions)
            val mainMatch = pickBestMatchingEntry(mainCandidates, rom, localMeta, localRegions)

            val observation = evaluateUpdateObservation(
                rom = rom,
                localMeta = localMeta,
                localVer = localVer,
                localTranslated = localTranslated,
                mainMatch = mainMatch,
                transMatch = transMatch,
            )
            if (observation != null) {
                val targetKey = remoteTargetKey(observation.remoteEntry)
                observationsByTarget.getOrPut(targetKey) { ArrayList(2) }.add(observation)
            }
        }

        val updates = ArrayList<SgwUpdateCandidate>(observationsByTarget.size)
        for (group in observationsByTarget.values) {
            if (group.any { it.isAlreadyUpToDate }) continue
            pickBestUpdateObservation(group)?.let(updates::add)
        }
        return updates
    }

    private fun evaluateUpdateObservation(
        rom: RomEntry,
        localMeta: SgwInstalledMeta?,
        localVer: String?,
        localTranslated: Boolean,
        mainMatch: SgwGameEntry?,
        transMatch: SgwGameEntry?,
    ): UpdateObservation? {
        if (localTranslated) {
            if (transMatch != null &&
                isTranslatedCatalogEntry(transMatch) &&
                translatorsCompatible(rom, localMeta, transMatch)
            ) {
                val remoteVer = effectiveVersion(transMatch)
                val upToDate = isAlreadyUpToDate(rom, localMeta, localVer, true, transMatch) ||
                    !isRemoteNewer(localVer, remoteVer)
                val cand = if (!upToDate) {
                    SgwUpdateCandidate(rom, localVer, transMatch, SgwUpdateReason.TRANSLATION_UPDATE)
                } else {
                    null
                }
                return UpdateObservation(rom, localMeta, localVer, transMatch, upToDate, cand)
            }
            return null
        }

        if (mainMatch != null && !isTranslatedCatalogEntry(mainMatch)) {
            val remoteVer = effectiveVersion(mainMatch)
            val upToDate = isAlreadyUpToDate(rom, localMeta, localVer, false, mainMatch) ||
                !isRemoteNewer(localVer, remoteVer)
            val cand = if (!upToDate) {
                SgwUpdateCandidate(rom, localVer, mainMatch, SgwUpdateReason.NEWER_VERSION)
            } else {
                null
            }
            return UpdateObservation(rom, localMeta, localVer, mainMatch, upToDate, cand)
        }
        return null
    }

    private fun pickBestUpdateObservation(observations: List<UpdateObservation>): SgwUpdateCandidate? {
        val candidates = observations.mapNotNull { obs -> obs.candidate?.let { obs to it } }
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates[0].second
        return candidates.maxWithOrNull { (obsA, candA), (obsB, candB) ->
            val metaIdA = if (obsA.localMeta?.gameId == candA.remoteEntry.id && candA.remoteEntry.id > 0) 1 else 0
            val metaIdB = if (obsB.localMeta?.gameId == candB.remoteEntry.id && candB.remoteEntry.id > 0) 1 else 0
            if (metaIdA != metaIdB) return@maxWithOrNull metaIdA.compareTo(metaIdB)

            val platA = if (SgwPlatform.fromNativePlatform(obsA.rom.platform) == candA.remoteEntry.platform) 1 else 0
            val platB = if (SgwPlatform.fromNativePlatform(obsB.rom.platform) == candB.remoteEntry.platform) 1 else 0
            if (platA != platB) return@maxWithOrNull platA.compareTo(platB)

            val verCmp = compareVersions(obsA.localVer ?: "1.0", obsB.localVer ?: "1.0")
            if (verCmp != 0) return@maxWithOrNull verCmp

            val hasMetaA = if (obsA.localMeta != null) 1 else 0
            val hasMetaB = if (obsB.localMeta != null) 1 else 0
            hasMetaA.compareTo(hasMetaB)
        }?.second
    }

    private fun gatherCandidates(
        rom: RomEntry,
        platform: SgwPlatform,
        key: String,
        localCode: String,
        localMeta: SgwInstalledMeta?,
        localRegions: List<String>,
        byId: Map<Pair<SgwPlatform, Int>, List<SgwGameEntry>>,
        byTitle: Map<Pair<SgwPlatform, String>, List<SgwGameEntry>>,
        byCode: Map<Pair<SgwPlatform, String>, List<SgwGameEntry>>,
        byHash: Map<Pair<SgwPlatform, String>, List<SgwGameEntry>>,
    ): List<SgwGameEntry> {
        val raw = LinkedHashMap<String, SgwGameEntry>()
        if (localMeta != null && localMeta.gameId > 0) {
            byId[platform to localMeta.gameId].orEmpty().forEach { raw[it.entryKey] = it }
        }
        val exactTitleHits = if (key.length >= 2) byTitle[platform to key].orEmpty() else emptyList()
        exactTitleHits.forEach { raw[it.entryKey] = it }
        if (exactTitleHits.isEmpty() && localCode.length == 4) {
            val variantKeys = linkedSetOf(
                normalizeTitle(rom.cleanTitleBeforeYear),
                key.replace(Regex("""\s+(?:19|20)\d{2}$"""), "").trim(),
                normalizeTitle(rom.displayTitle.substringBefore(" - ")),
                normalizeTitle(rom.displayTitle.substringBefore(": ")),
            )
            for (variant in variantKeys) {
                if (variant.length >= 2 && variant != key) {
                    byTitle[platform to variant].orEmpty().forEach { entry ->
                        if (entry.codeName.isNullOrBlank() || entry.codeName.contains(localCode, ignoreCase = true)) {
                            raw[entry.entryKey] = entry
                        }
                    }
                }
            }
        }
        if (localCode.length == 4) {
            byCode[platform to localCode].orEmpty().forEach { raw[it.entryKey] = it }
        }
        val localCrc = romCrcHex(rom)
        if (localCrc.isNotBlank()) {
            byHash[platform to localCrc].orEmpty().forEach { raw[it.entryKey] = it }
        }
        val localMd5 = rom.md5.trim().lowercase(Locale.ROOT)
        if (localMd5.isNotBlank()) {
            byHash[platform to localMd5].orEmpty().forEach { raw[it.entryKey] = it }
        }

        return raw.values.filter { entry ->
            val idMatch = localMeta != null && localMeta.gameId > 0 && localMeta.gameId == entry.id
            if (idMatch) {
                true
            } else {
                val entryRegions = normalizeRegions(entry.regions)
                regionsCompatibleForExactMatch(localRegions, entryRegions)
            }
        }
    }

    private fun pickBestMatchingEntry(
        candidates: List<SgwGameEntry>,
        rom: RomEntry,
        localMeta: SgwInstalledMeta?,
        localRegions: List<String>,
    ): SgwGameEntry? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates[0]

        val localCode = rom.gameCode.trim().uppercase(Locale.ROOT)

        return candidates.maxWithOrNull { a, b ->
            val aIdMatch = if (localMeta != null && localMeta.gameId > 0 && localMeta.gameId == a.id) 1 else 0
            val bIdMatch = if (localMeta != null && localMeta.gameId > 0 && localMeta.gameId == b.id) 1 else 0
            if (aIdMatch != bIdMatch) return@maxWithOrNull aIdMatch.compareTo(bIdMatch)

            val aHashMatch = if (matchesExactFileHash(rom, a)) 1 else 0
            val bHashMatch = if (matchesExactFileHash(rom, b)) 1 else 0
            if (aHashMatch != bHashMatch) return@maxWithOrNull aHashMatch.compareTo(bHashMatch)

            val aCodeMatch = if (localCode.length == 4 && a.codeName?.contains(localCode, ignoreCase = true) == true) 1 else 0
            val bCodeMatch = if (localCode.length == 4 && b.codeName?.contains(localCode, ignoreCase = true) == true) 1 else 0
            if (aCodeMatch != bCodeMatch) return@maxWithOrNull aCodeMatch.compareTo(bCodeMatch)

            val aRegs = normalizeRegions(a.regions)
            val bRegs = normalizeRegions(b.regions)
            val aRegScore = regionMatchScore(localRegions, aRegs)
            val bRegScore = regionMatchScore(localRegions, bRegs)
            if (aRegScore != bRegScore) return@maxWithOrNull aRegScore.compareTo(bRegScore)

            val aStorm = if (a.isStormTeam) 1 else 0
            val bStorm = if (b.isStormTeam) 1 else 0
            if (aStorm != bStorm) return@maxWithOrNull aStorm.compareTo(bStorm)

            compareVersions(effectiveVersion(a), effectiveVersion(b))
        }
    }

    private fun matchesIdentity(rom: RomEntry, entry: SgwGameEntry): Boolean {
        val localNorm = normalizeTitle(rom.fileName)
            .ifBlank { normalizeTitle(rom.displayTitle) }
            .ifBlank { normalizeTitle(rom.internalTitle) }
        if (localNorm.isNotBlank() && localNorm == entry.normalizedTitle) {
            return true
        }
        val localCode = rom.gameCode.trim().uppercase(Locale.ROOT)
        if (localCode.length == 4 && entry.codeName?.contains(localCode, ignoreCase = true) == true) {
            return true
        }
        val localCrc = romCrcHex(rom)
        val localMd5 = rom.md5.trim().lowercase(Locale.ROOT)
        val serial = entry.serialId?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (serial.isNotBlank()) {
            if (localCrc.isNotBlank() && serial.padStart(8, '0') == localCrc) return true
            if (localMd5.isNotBlank() && serial == localMd5) return true
        }
        return matchesExactFileHash(rom, entry)
    }

    private fun translatorsCompatible(rom: RomEntry, meta: SgwInstalledMeta?, entry: SgwGameEntry): Boolean {
        if (!isTranslatedCatalogEntry(entry)) return false

        if (meta != null && (meta.isStormTeam || !meta.translatorTeam.isNullOrBlank())) {
            val localStorm = meta.isStormTeam || meta.translatorTeam?.contains("STORM", ignoreCase = true) == true
            if (localStorm != entry.isStormTeam) return false
            if (!localStorm && !meta.translatorTeam.isNullOrBlank() && !entry.translatorTeam.isNullOrBlank()) {
                return meta.translatorTeam.trim().equals(entry.translatorTeam.trim(), ignoreCase = true)
            }
            return true
        }

        if (mentionsStormTeam(rom.fileName, rom.displayTitle, rom.internalTitle)) {
            return entry.isStormTeam || entry.translatorTeam.isNullOrBlank()
        }

        val rivalTeam = extractKnownThirdPartyTeam(rom.fileName, rom.displayTitle, rom.internalTitle)
        if (rivalTeam != null) {
            if (entry.isStormTeam) return false
            val remoteTeam = entry.translatorTeam?.trim().orEmpty()
            if (remoteTeam.isNotBlank()) {
                return remoteTeam.contains(rivalTeam, ignoreCase = true) ||
                    rivalTeam.contains(remoteTeam, ignoreCase = true)
            }
            return true
        }

        return true
    }
}
