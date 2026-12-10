package com.stormgrafx.emulator.ui.sgw

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BoxArtRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.sgw.RomFileReplacementManager
import com.stormgrafx.emulator.sgw.SgwCatalogRepository
import com.stormgrafx.emulator.sgw.SgwCatalogSnapshot
import com.stormgrafx.emulator.sgw.SgwDownloadProgress
import com.stormgrafx.emulator.sgw.SgwGameEntry
import com.stormgrafx.emulator.sgw.SgwReplaceResult
import com.stormgrafx.emulator.sgw.SgwUpdateCandidate
import com.stormgrafx.emulator.sgw.SgwVersionMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

import com.stormgrafx.emulator.sgw.SgwPlatform

enum class SgwStoreTab(val platform: SgwPlatform? = null) {
    ALL(null),
    TG16(SgwPlatform.TG16),
    TGCD(SgwPlatform.TGCD),
    SGFX(SgwPlatform.SGFX),
    TURBOEXPRESS(SgwPlatform.TURBOEXPRESS),
    PCFX(SgwPlatform.PCFX),
    PC6001(SgwPlatform.PC6001),
    PC6601(SgwPlatform.PC6601),
    PC8001(SgwPlatform.PC8001),
    PC8801(SgwPlatform.PC8801),
    PC9801(SgwPlatform.PC9801),
    PC9821(SgwPlatform.PC9821),
    TRANSLATIONS(null),
    UPDATES(null),
}

class StormGamesWorldViewModel(application: Application) : AndroidViewModel(application) {
    val snapshot: StateFlow<SgwCatalogSnapshot> = SgwCatalogRepository.snapshot
    val isLoading: StateFlow<Boolean> = SgwCatalogRepository.isLoading

    private val _selectedTab = MutableStateFlow(SgwStoreTab.ALL)
    val selectedTab: StateFlow<SgwStoreTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _downloadProgress = MutableStateFlow<SgwDownloadProgress?>(null)
    val downloadProgress: StateFlow<SgwDownloadProgress?> = _downloadProgress.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _highlightedRomUri = MutableStateFlow<String?>(null)
    val highlightedRomUri: StateFlow<String?> = _highlightedRomUri.asStateFlow()

    private val _lastReplaceResult = MutableStateFlow<SgwReplaceResult?>(null)
    val lastReplaceResult: StateFlow<SgwReplaceResult?> = _lastReplaceResult.asStateFlow()

    private val _installedRoms = MutableStateFlow<List<RomEntry>>(GrafxPrefs.getCachedRoms())
    val installedRoms: StateFlow<List<RomEntry>> = _installedRoms.asStateFlow()

    private val _installedMetaByUri = MutableStateFlow(GrafxPrefs.getSgwInstalledMeta())
    val installedMetaByUri = _installedMetaByUri.asStateFlow()

    private val _coverFilesByKey = MutableStateFlow<Map<String, File?>>(emptyMap())
    val coverFilesByKey: StateFlow<Map<String, File?>> = _coverFilesByKey.asStateFlow()

    private val inflightCoverKeys = ConcurrentHashMap.newKeySet<String>()
    private val failedCoverAtMs = ConcurrentHashMap<String, Long>()
    private val coverSemaphore = Semaphore(6)

    private companion object {
        const val COVER_RETRY_COOLDOWN_MS = 4_000L
    }

    private var activeJob: Job? = null
    private val operationMutex = Mutex()
    private val cancelRequested = AtomicBoolean(false)

    init {
        viewModelScope.launch {
            combine(
                GrafxPrefs.cachedRomsFlow,
                GrafxPrefs.sgwInstalledMetaFlow,
            ) { roms, meta -> roms to meta }
                .distinctUntilChanged()
                .collect { (roms, meta) ->
                    _installedRoms.value = roms
                    _installedMetaByUri.value = meta
                    SgwCatalogRepository.recomputeUpdates(roms)
                }
        }
        refreshCatalog(force = false)
    }

    private var hasUserSelectedTab = false

    fun selectTab(tab: SgwStoreTab) {
        hasUserSelectedTab = true
        _selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setHighlightedRomUri(uri: String?) {
        _highlightedRomUri.value = uri
    }

    fun clearLastResult() {
        _lastReplaceResult.value = null
    }

    fun resolveCoverForEntry(entry: SgwGameEntry) {
        val key = entry.entryKey
        if (_coverFilesByKey.value[key]?.let { it.isFile && it.length() > 128L } == true) {
            return
        }
        val lastFail = failedCoverAtMs[key]
        if (lastFail != null && (System.currentTimeMillis() - lastFail) < COVER_RETRY_COOLDOWN_MS) {
            return
        }
        if (!inflightCoverKeys.add(key)) {
            return
        }
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolved = coverSemaphore.withPermit {
                    BoxArtRepository.resolveCoverFileForSgw(
                        context = app,
                        title = entry.title,
                        platform = entry.platform.toConsoleSystem(),
                        regions = entry.regions,
                        explicitCoverUrl = entry.coverUrl ?: entry.rawCoverUrl,
                    )
                }
                if (resolved != null && resolved.isFile && resolved.length() > 128L) {
                    failedCoverAtMs.remove(key)
                    _coverFilesByKey.update { current ->
                        current + (key to resolved)
                    }
                } else {
                    failedCoverAtMs[key] = System.currentTimeMillis()
                }
            } finally {
                inflightCoverKeys.remove(key)
            }
        }
    }

    fun onResume() {
        viewModelScope.launch {
            syncLocalLibraryFromDisk(getApplication())
            if (!isLoading.value) {
                refreshCatalog(force = false)
            }
        }
    }

    suspend fun syncLocalLibraryFromDisk(context: Context = getApplication()): List<RomEntry> {
        val existing = withContext(Dispatchers.IO) {
            GrafxPrefs.pruneMissingCachedRoms(context)
        }
        _installedRoms.value = existing
        _installedMetaByUri.value = GrafxPrefs.getSgwInstalledMeta()
        SgwCatalogRepository.recomputeUpdates(existing)
        return existing
    }

    fun refreshCatalog(force: Boolean = true) {
        viewModelScope.launch {
            val localRoms = withContext(Dispatchers.IO) {
                GrafxPrefs.pruneMissingCachedRoms(getApplication())
            }
            _installedRoms.value = localRoms
            _installedMetaByUri.value = GrafxPrefs.getSgwInstalledMeta()
            SgwCatalogRepository.refreshCatalog(localRoms, forceRefresh = force)
            if (!hasUserSelectedTab) {
                val snap = snapshot.value
                val currentPlat = _selectedTab.value.platform
                if (currentPlat != null && snap.gamesFor(currentPlat).isEmpty()) {
                    val firstNonEmpty = SgwPlatform.entries.firstOrNull { snap.gamesFor(it).isNotEmpty() }
                    if (firstNonEmpty != null) {
                        SgwStoreTab.entries.firstOrNull { it.platform == firstNonEmpty }?.let {
                            _selectedTab.value = it
                        }
                    }
                }
            }
        }
    }

    fun downloadGame(entry: SgwGameEntry) {
        if (_isBusy.value || operationMutex.isLocked || activeJob?.isActive == true) return
        val app = getApplication<Application>()
        cancelRequested.set(false)
        activeJob = viewModelScope.launch {
            operationMutex.withLock {
                _isBusy.value = true
                try {
                    val statusText = app.getString(R.string.sgw_downloading_status)
                    _downloadProgress.value = SgwDownloadProgress(
                        entryId = entry.id,
                        title = entry.title,
                        downloadedBytes = 0L,
                        totalBytes = entry.fileSizeBytes,
                        statusText = statusText,
                    )
                    var lastProgressMs = 0L
                    val onProgress: (Long, Long) -> Unit = { dl, total ->
                        val now = SystemClock.elapsedRealtime()
                        if ((total > 0L && dl >= total) || now - lastProgressMs >= 100L) {
                            lastProgressMs = now
                            _downloadProgress.value = SgwDownloadProgress(
                                entryId = entry.id,
                                title = entry.title,
                                downloadedBytes = dl,
                                totalBytes = total,
                                statusText = statusText,
                            )
                        }
                    }
                    val existingRom = SgwVersionMatcher.findExistingRomForReplacement(
                        entry = entry,
                        localRoms = _installedRoms.value,
                        installedMetaByUri = _installedMetaByUri.value,
                        updates = snapshot.value.updates,
                    )
                    val result = if (existingRom != null) {
                        RomFileReplacementManager.downloadAndReplaceRom(
                            context = app,
                            oldRom = existingRom,
                            entry = entry,
                            onProgress = onProgress,
                            isCancelled = { cancelRequested.get() },
                        )
                    } else {
                        SgwCatalogRepository.downloadEntry(
                            context = app,
                            entry = entry,
                            onProgress = onProgress,
                            isCancelled = { cancelRequested.get() },
                        )
                    }
                    _downloadProgress.value = null
                    _lastReplaceResult.value = result
                    if (result.success) {
                        syncLocalLibraryFromDisk(app)
                    }
                } finally {
                    _downloadProgress.value = null
                    _isBusy.value = false
                }
            }
        }
    }

    fun updateInstalledRom(candidate: SgwUpdateCandidate) {
        if (_isBusy.value || operationMutex.isLocked || activeJob?.isActive == true) return
        val app = getApplication<Application>()
        cancelRequested.set(false)
        activeJob = viewModelScope.launch {
            operationMutex.withLock {
                _isBusy.value = true
                try {
                    val statusText = app.getString(R.string.sgw_updating_migrating_status)
                    _downloadProgress.value = SgwDownloadProgress(
                        entryId = candidate.remoteEntry.id,
                        title = candidate.remoteEntry.title,
                        downloadedBytes = 0L,
                        totalBytes = candidate.remoteEntry.fileSizeBytes,
                        statusText = statusText,
                    )
                    var lastProgressMs = 0L
                    val result = SgwCatalogRepository.updateLocalRom(
                        context = app,
                        candidate = candidate,
                        onProgress = { dl, total ->
                            val now = SystemClock.elapsedRealtime()
                            if ((total > 0L && dl >= total) || now - lastProgressMs >= 100L) {
                                lastProgressMs = now
                                _downloadProgress.value = SgwDownloadProgress(
                                    entryId = candidate.remoteEntry.id,
                                    title = candidate.remoteEntry.title,
                                    downloadedBytes = dl,
                                    totalBytes = total,
                                    statusText = statusText,
                                )
                            }
                        },
                        isCancelled = { cancelRequested.get() },
                    )
                    _downloadProgress.value = null
                    _lastReplaceResult.value = result
                    if (result.success) {
                        syncLocalLibraryFromDisk(app)
                    }
                } finally {
                    _downloadProgress.value = null
                    _isBusy.value = false
                }
            }
        }
    }

    fun cancelDownload() {
        cancelRequested.set(true)
        activeJob?.cancel()
        _downloadProgress.value = null
    }

    override fun onCleared() {
        cancelRequested.set(true)
        activeJob?.cancel()
        super.onCleared()
    }
}
