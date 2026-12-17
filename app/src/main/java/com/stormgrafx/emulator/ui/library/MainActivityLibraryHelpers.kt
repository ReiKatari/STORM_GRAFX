package com.stormgrafx.emulator.ui.library

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.stormgrafx.emulator.data.BoxArtRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.model.RomFilter
import com.stormgrafx.emulator.model.RomModFilter
import com.stormgrafx.emulator.model.RomModTagExtractor
import com.stormgrafx.emulator.model.RomSortMode
import com.stormgrafx.emulator.sgw.SgwDirectPlayManager
import com.stormgrafx.emulator.sgw.SgwInstalledMeta
import com.stormgrafx.emulator.sgw.SgwVersionMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import ru.stormgames.grafx.NativeCore
import java.util.concurrent.ConcurrentHashMap

internal object MainActivityLibraryHelpers {
    fun filterAndSortRoms(
        roms: List<RomEntry>,
        activeFilter: RomFilter,
        modFilter: RomModFilter,
        sortMode: RomSortMode,
        sortAscending: Boolean,
        searchQuery: String,
        confirmedRaHashes: Set<String>,
        romsWithSaves: Set<String>,
        installedMetaByUri: Map<String, SgwInstalledMeta>,
        useHeaderTitle: Boolean,
    ): List<RomEntry> {
        val q = searchQuery.trim().lowercase()
        val filtered = roms.filter { rom ->
            val matchesFilter = when (activeFilter) {
                RomFilter.ALL -> true
                RomFilter.FAVORITES -> rom.isFavorite
                RomFilter.RECENTLY_PLAYED -> rom.lastPlayedEpochMs > 0L
                RomFilter.UNPLAYED -> rom.lastPlayedEpochMs == 0L && rom.totalPlaySeconds == 0L
                RomFilter.HAS_SAVES -> rom.uriString in romsWithSaves
                RomFilter.RUS_TRANSLATIONS -> SgwVersionMatcher.hasTranslationMarker(rom.fileName) ||
                    installedMetaByUri[rom.uriString]?.isRussian == true ||
                    (rom.isCloudSgw && rom.sgwHasTranslation)
                RomFilter.RETRO_ACHIEVEMENTS -> rom.md5.lowercase() in confirmedRaHashes
                else -> activeFilter.matchesPlatform(rom.platform)
            }
            val matchesMod = RomModTagExtractor.matchesModFilter(rom, modFilter, installedMetaByUri[rom.uriString])
            val matchesQuery = q.isEmpty() ||
                rom.displayTitle.lowercase().contains(q) ||
                rom.internalTitle.lowercase().contains(q) ||
                rom.gameCode.lowercase().contains(q)
            matchesFilter && matchesMod && matchesQuery
        }
        val sorted = when (sortMode) {
            RomSortMode.TITLE -> filtered.sortedBy { it.formattedTitle(useHeaderTitle).lowercase() }
            RomSortMode.RECENT -> filtered.sortedBy { it.lastPlayedEpochMs }
            RomSortMode.PLATFORM -> filtered.sortedWith(
                compareBy({ it.platform }, { it.formattedTitle(useHeaderTitle).lowercase() }),
            )
            RomSortMode.PLAY_TIME -> filtered.sortedBy { it.totalPlaySeconds }
        }
        return if (sortAscending) sorted else sorted.asReversed()
    }

    suspend fun computeSavesAndQuickResume(
        context: Context,
        roms: List<RomEntry>,
        continuePlayingRoms: List<RomEntry>,
    ): Triple<Set<String>, Boolean, Long?> = withContext(Dispatchers.IO) {
        val set = roms.filter { rom ->
            RomRepository.getSramFile(context, rom).exists() ||
                (0..10).any { slot -> RomRepository.getStateFile(context, rom, slot).exists() }
        }.mapTo(HashSet()) { it.uriString }

        val topRom = continuePlayingRoms.firstOrNull()
        var hasQuickSave = false
        var quickTs: Long? = null
        if (topRom != null) {
            val activeSlot = GrafxPrefs.getActiveQuickSlot()
            val candidateFiles = listOf(
                RomRepository.getStateFile(context, topRom, 0),
                RomRepository.getStateFile(context, topRom, activeSlot),
            ).filter { it.isFile && it.length() > 0L }
            val newest = candidateFiles.maxByOrNull { it.lastModified() }
            if (newest != null) {
                hasQuickSave = true
                quickTs = newest.lastModified()
            } else {
                val sram = RomRepository.getSramFile(context, topRom)
                if (sram.isFile && sram.length() > 0L) {
                    hasQuickSave = true
                    quickTs = sram.lastModified()
                }
            }
        }
        Triple(set, hasQuickSave, quickTs)
    }

    suspend fun computeRaHashForRom(context: Context, rom: RomEntry): String = withContext(Dispatchers.IO) {
        if (rom.isCloudSgw) return@withContext rom.md5
        val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull() ?: return@withContext rom.md5
        val f = RomRepository.materializeUriToCache(context, uri, "ra_lookup")
        val computed = f?.let { NativeCore.nativeComputeRaHash(it.absolutePath, rom.platform) }
        if (f != null && f.absolutePath.startsWith(context.cacheDir.absolutePath)) {
            f.delete()
        }
        computed ?: rom.md5
    }

    suspend fun verifyRaBadges(
        roms: List<RomEntry>,
        onConfirmedUpdate: (Set<String>) -> Unit,
    ) {
        val (initialConfirmed, toCheck) = withContext(Dispatchers.IO) {
            val cached = GrafxPrefs.getCachedRaGameIds()
            val confirmed = HashSet<String>()
            for ((hash, id) in cached) {
                if (id > 0) confirmed.add(hash)
            }
            val missing = roms.map { it.md5.trim().lowercase() }
                .filter { it.length == 32 && !cached.containsKey(it) }
                .distinct()
            confirmed.toSet() to missing
        }
        onConfirmedUpdate(initialConfirmed)
        if (toCheck.isEmpty()) return

        val sem = Semaphore(6)
        val newlyConfirmed = ConcurrentHashMap.newKeySet<String>()
        coroutineScope {
            toCheck.forEach { hash ->
                launch(Dispatchers.IO) {
                    sem.withPermit {
                        if (RetroAchievementsClient.verifyRomHasAchievements(hash)) {
                            newlyConfirmed.add(hash)
                        }
                    }
                }
            }
        }
        if (newlyConfirmed.isNotEmpty()) {
            onConfirmedUpdate(initialConfirmed + newlyConfirmed)
        }
    }

    suspend fun preloadCovers(
        context: Context,
        roms: List<RomEntry>,
        useLibretro: Boolean,
        useRa: Boolean,
        boxArtMap: SnapshotStateMap<String, String>,
    ) {
        val (cachedMap, pending) = withContext(Dispatchers.IO) {
            val found = HashMap<String, String>(roms.size)
            val toFetch = ArrayList<RomEntry>()
            for (rom in roms) {
                val cached = if (rom.isCloudSgw) {
                    BoxArtRepository.getCachedBoxArtPath(
                        context,
                        rom,
                        allowLibretro = false,
                        allowRa = false,
                    )
                } else {
                    BoxArtRepository.getCachedBoxArtPath(
                        context,
                        rom,
                        allowLibretro = useLibretro,
                        allowRa = useRa,
                    )
                }
                if (cached != null) {
                    found[rom.uriString] = cached
                } else if ((rom.isCloudSgw && !rom.sgwCoverUrl.isNullOrBlank()) || useLibretro || useRa) {
                    toFetch.add(rom)
                }
            }
            found to toFetch
        }
        val activeUris = roms.mapTo(HashSet(roms.size)) { it.uriString }
        boxArtMap.keys.toList().forEach { key ->
            if (key !in activeUris) boxArtMap.remove(key)
        }
        if (cachedMap.isNotEmpty()) {
            boxArtMap.putAll(cachedMap)
        }
        if (pending.isEmpty()) return

        val semaphore = Semaphore(6)
        coroutineScope {
            pending.forEach { rom ->
                launch(Dispatchers.IO) {
                    semaphore.withPermit {
                        val fetched = if (rom.isCloudSgw && !rom.sgwCoverUrl.isNullOrBlank()) {
                            SgwDirectPlayManager.resolveOrFetchCloudCover(context, rom)
                        } else {
                            BoxArtRepository.fetchOrGetBoxArt(
                                context,
                                rom,
                                useLibretro = useLibretro,
                                useRa = useRa,
                            )
                        }
                        if (fetched != null) {
                            withContext(Dispatchers.Main) {
                                boxArtMap[rom.uriString] = fetched
                            }
                        }
                    }
                }
            }
        }
    }
}
