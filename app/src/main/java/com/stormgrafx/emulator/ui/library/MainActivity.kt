package com.stormgrafx.emulator.ui.library

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.stormgrafx.emulator.common.DirectoryPermission
import com.stormgrafx.emulator.common.DirectoryPickerContract
import com.stormgrafx.emulator.common.takePersistableDirectoryPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.lifecycleScope
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BoxArtRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.data.RemovableStorageHelper
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.data.RomSaveFileManager
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.model.RomFilter
import com.stormgrafx.emulator.model.RomModFilter
import com.stormgrafx.emulator.model.RomModTagExtractor
import com.stormgrafx.emulator.model.RomSortMode
import com.stormgrafx.emulator.model.RomViewMode
import com.stormgrafx.emulator.sgw.SgwCatalogRepository
import com.stormgrafx.emulator.sgw.SgwDirectPlayManager
import com.stormgrafx.emulator.sgw.SgwInstalledMeta
import com.stormgrafx.emulator.ui.common.StormFolderPickerLogic
import com.stormgrafx.emulator.ui.common.StormTvInputDispatcher
import com.stormgrafx.emulator.ui.common.StormTvMode
import com.stormgrafx.emulator.ui.common.isSoftwareKeyboardVisible
import com.stormgrafx.emulator.ui.emulator.EmulatorActivity
import com.stormgrafx.emulator.ui.romdetails.RomDetailsActivity
import com.stormgrafx.emulator.ui.settings.SettingsActivity
import com.stormgrafx.emulator.ui.sgw.SgwStoreTab
import com.stormgrafx.emulator.ui.sgw.StormGamesWorldActivity
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.StormBlockFocusCycle
import com.stormgrafx.emulator.ui.theme.StormWatermelonTheme
import com.stormgrafx.emulator.ui.theme.cycleFocusBlock
import com.stormgrafx.emulator.update.DualMirrorUpdateBundle
import com.stormgrafx.emulator.update.StormUpdateInfoMode
import com.stormgrafx.emulator.update.StormUpdateSession
import com.stormgrafx.emulator.update.UpdateDownloadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class MainActivity : AppCompatActivity() {
    private val json = Json { encodeDefaults = true }

    private val romsState = mutableStateOf<List<RomEntry>>(emptyList())
    private val installedMetaByUriState = mutableStateOf<Map<String, SgwInstalledMeta>>(emptyMap())
    private val romsWithSavesState = mutableStateOf<Set<String>>(emptySet())
    private val boxArtMap = mutableStateMapOf<String, String>()
    private val confirmedRaHashesState = mutableStateOf<Set<String>>(emptySet())
    private val filterState = mutableStateOf(RomFilter.ALL)
    private val modFilterState = mutableStateOf<RomModFilter>(RomModFilter.NONE)
    private val sortModeState = mutableStateOf(RomSortMode.TITLE)
    private val sortAscendingState = mutableStateOf(true)
    private val viewModeState = mutableStateOf(RomViewMode.GRID)
    private val searchQueryState = mutableStateOf("")
    private val isScanningState = mutableStateOf(false)
    private val latestUpdateState = mutableStateOf<DualMirrorUpdateBundle?>(null)
    private val showFallbackFolderPickerState = mutableStateOf(false)
    private val showUpdateDialogState = mutableStateOf(false)
    private val activeProgressVersionState = mutableStateOf<String?>(null)
    private val updateInfoDialogState = mutableStateOf<Pair<StormUpdateInfoMode, String?>?>(null)
    private val showRaAccountDialogState = mutableStateOf(false)
    private val raGameDialogRomState = mutableStateOf<RomEntry?>(null)
    private val raGameSessionState = mutableStateOf<RaGameSession?>(null)
    private val raGameLoadingState = mutableStateOf(false)

    private var coverLoadJob: Job? = null
    private var sgwUpdateCheckJob: Job? = null
    private var pendingPatchRom: RomEntry? = null
    private var pendingCoverRom: RomEntry? = null
    private var pendingImportSaveTargetRom: RomEntry? = null
    private val pendingImportSaveConfirmState = mutableStateOf<Pair<RomEntry, Uri>?>(null)
    private val quickResumeHasSaveState = mutableStateOf(false)
    private val quickResumeTimestampState = mutableStateOf<Long?>(null)
    private val topToastMessageState = mutableStateOf<String?>(null)
    private val sgwStreamState = mutableStateOf<Triple<String, Long, Long>?>(null)
    private val sgwStreamStatusState = mutableStateOf("")
    private var topToastJob: Job? = null
    private var sgwStreamJob: Job? = null
    @Volatile private var sgwStreamCancelled = false
    private var lastKnownStoragePermGranted = false
    private val showStoragePermissionPromptState = mutableStateOf(false)
    private var pendingStorageMarkPrompted: (() -> Boolean)? = null
    private var activeFocusManager: FocusManager? = null
    private var homeBlockCycleRef: StormBlockFocusCycle? = null

    private val tvInputDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { activeFocusManager },
        imeVisibleProvider = { isSoftwareKeyboardVisible(window.decorView) },
        onBack = {
            when {
                showFallbackFolderPickerState.value -> {
                    showFallbackFolderPickerState.value = false
                    true
                }
                showUpdateDialogState.value -> {
                    showUpdateDialogState.value = false
                    true
                }
                updateInfoDialogState.value != null -> {
                    updateInfoDialogState.value = null
                    true
                }
                raGameDialogRomState.value != null -> {
                    raGameDialogRomState.value = null
                    true
                }
                showRaAccountDialogState.value -> {
                    showRaAccountDialogState.value = false
                    true
                }
                else -> false
            }
        },
        onMenu = {
            startActivity(Intent(this, SettingsActivity::class.java))
            true
        },
        onPrevTab = {
            val cycle = homeBlockCycleRef
            cycle != null && cycleFocusBlock(cycle, forward = false)
        },
        onNextTab = {
            val cycle = homeBlockCycleRef
            cycle != null && cycleFocusBlock(cycle, forward = true)
        },
    )

    private val folderPicker = registerForActivityResult(
        DirectoryPickerContract(DirectoryPermission.READ_WRITE)
    ) { uri ->
        if (uri != null) {
            this@MainActivity.takePersistableDirectoryPermission(uri)
            GrafxPrefs.addRomFolder(uri.toString())
            rescanLibrary()
        }
    }

    private val singleFilePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            openRomFromUri(uri)
        }
    }

    private val patchPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingPatchRom ?: return@registerForActivityResult
        pendingPatchRom = null
        if (uri != null) {
            RemovableStorageHelper.takePersistableUriPermissionSafe(contentResolver, uri)
            val updated = romsState.value.map {
                if (it.uriString == rom.uriString) it.copy(softPatchUri = uri.toString()) else it
            }
            romsState.value = updated
            GrafxPrefs.saveCachedRoms(updated)
            Toast.makeText(this, getString(R.string.toast_patch_linked), Toast.LENGTH_SHORT).show()
        }
    }

    private val coverPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingCoverRom ?: return@registerForActivityResult
        pendingCoverRom = null
        if (uri != null) {
            lifecycleScope.launch {
                val saved = BoxArtRepository.saveCustomCover(this@MainActivity, rom, uri)
                if (saved != null) {
                    boxArtMap[rom.uriString] = saved
                    Toast.makeText(this@MainActivity, getString(R.string.custom_cover_updated), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@MainActivity, getString(R.string.custom_cover_error), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val saveImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingImportSaveTargetRom ?: return@registerForActivityResult
        pendingImportSaveTargetRom = null
        if (uri != null) {
            pendingImportSaveConfirmState.value = rom to uri
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppThemeManager.init(this)
        setTheme(AppThemeManager.themeState.value.getThemeResId())
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)
        window?.decorView?.post { AppThemeManager.applyImmersiveFullscreen(this) }

        lifecycleScope.launch(Dispatchers.IO) {
            ShaderRepository.ensureBuiltInShaders(this@MainActivity)
            com.stormgrafx.emulator.data.BiosRepository.ensureBundledBiosExtracted(this@MainActivity)
        }
        lifecycleScope.launch {
            GrafxPrefs.cachedRomsFlow.collect { hydrated ->
                if (hydrated.isNotEmpty() || romsState.value.isEmpty()) {
                    romsState.value = hydrated
                }
            }
        }
        lifecycleScope.launch {
            GrafxPrefs.sgwInstalledMetaFlow.collect { meta ->
                installedMetaByUriState.value = meta
            }
        }

        filterState.value = RomFilter.ALL
        val initialSort = GrafxPrefs.getRomSortMode()
        sortModeState.value = initialSort
        sortAscendingState.value = initialSort == RomSortMode.TITLE || initialSort == RomSortMode.PLATFORM
        viewModeState.value = GrafxPrefs.getRomViewMode()
        romsState.value = GrafxPrefs.cachedRomsFlow.value
        installedMetaByUriState.value = GrafxPrefs.sgwInstalledMetaFlow.value

        setContent {
            StormWatermelonTheme {
                val fm = LocalFocusManager.current
                SideEffect { activeFocusManager = fm }
                val coreCfg = GrafxPrefs.coreConfigState.value
                val sgwSnapshot by SgwCatalogRepository.snapshot.collectAsState()
                val cloudFavorites = GrafxPrefs.sgwCloudFavoritesState.value
                LaunchedEffect(coreCfg.sgwDirectPlayEnabled) {
                    if (coreCfg.sgwDirectPlayEnabled && sgwSnapshot.allMainGames.isEmpty()) {
                        SgwCatalogRepository.refreshCatalog(romsState.value, forceRefresh = false)
                    }
                }
                val displayRoms = remember(
                    romsState.value,
                    coreCfg.sgwDirectPlayEnabled,
                    sgwSnapshot,
                    installedMetaByUriState.value,
                    cloudFavorites,
                ) {
                    if (coreCfg.sgwDirectPlayEnabled) {
                        SgwDirectPlayManager.mergeCloudCatalogIntoLibrary(
                            localRoms = romsState.value,
                            snapshot = sgwSnapshot,
                            installedMetaByUri = installedMetaByUriState.value,
                            favoriteUris = cloudFavorites,
                        )
                    } else {
                        romsState.value
                    }
                }
                val sgwUpdatesMap = remember(sgwSnapshot.updates, coreCfg.autoCheckGameUpdates) {
                    if (coreCfg.autoCheckGameUpdates) {
                        sgwSnapshot.updates.associateBy { it.localRom.uriString }
                    } else {
                        emptyMap()
                    }
                }
                val continuePlayingRoms = remember(displayRoms) {
                    displayRoms
                        .filter { it.lastPlayedEpochMs > 0L }
                        .sortedByDescending { it.lastPlayedEpochMs }
                        .take(10)
                }
                val (availableModOptions, totalModRomsCount) = remember(displayRoms, installedMetaByUriState.value) {
                    RomModTagExtractor.collectAvailableModOptions(displayRoms, installedMetaByUriState.value)
                }
                val filteredRoms = remember(
                    displayRoms,
                    filterState.value,
                    modFilterState.value,
                    sortModeState.value,
                    sortAscendingState.value,
                    searchQueryState.value,
                    confirmedRaHashesState.value,
                    romsWithSavesState.value,
                    installedMetaByUriState.value,
                    coreCfg.romDisplayNameMode,
                ) {
                    MainActivityLibraryHelpers.filterAndSortRoms(
                        roms = displayRoms,
                        activeFilter = filterState.value,
                        modFilter = modFilterState.value,
                        sortMode = sortModeState.value,
                        sortAscending = sortAscendingState.value,
                        searchQuery = searchQueryState.value,
                        confirmedRaHashes = confirmedRaHashesState.value,
                        romsWithSaves = romsWithSavesState.value,
                        installedMetaByUri = installedMetaByUriState.value,
                        useHeaderTitle = coreCfg.romDisplayNameMode == 1,
                    )
                }

                // Re-evaluate covers whenever ROM list, cover toggles, or cache clear generation changes!
                val coverCacheGen = GrafxPrefs.coverCacheGenState.value
                LaunchedEffect(displayRoms, coreCfg.showLibretroCovers, coreCfg.showRaCovers, coverCacheGen) {
                    if (coverCacheGen > 0) boxArtMap.clear()
                    preloadCovers(displayRoms, coreCfg.showLibretroCovers, coreCfg.showRaCovers)
                }

                // Refresh local saves/states index for HAS_SAVES filter + Quick Resume card metadata
                LaunchedEffect(displayRoms, continuePlayingRoms) {
                    val (savedUris, qrHasSave, qrTimestamp) = MainActivityLibraryHelpers.computeSavesAndQuickResume(
                        context = this@MainActivity,
                        roms = displayRoms,
                        continuePlayingRoms = continuePlayingRoms,
                    )
                    romsWithSavesState.value = savedUris
                    quickResumeHasSaveState.value = qrHasSave
                    quickResumeTimestampState.value = qrTimestamp
                }

                // Verify real RetroAchievements game support per ROM when RA badge or RA filter is used
                LaunchedEffect(displayRoms, coreCfg.showRaBadge, filterState.value) {
                    if ((coreCfg.showRaBadge || filterState.value == RomFilter.RETRO_ACHIEVEMENTS) && displayRoms.isNotEmpty()) {
                        verifyRaBadges(displayRoms)
                    }
                }

                RomBrowserScreen(
                    roms = filteredRoms,
                    continuePlayingRoms = continuePlayingRoms,
                    quickResumeHasSave = quickResumeHasSaveState.value,
                    quickResumeSaveTimestampMs = quickResumeTimestampState.value,
                    boxArtMap = boxArtMap,
                    installedMetaByUri = installedMetaByUriState.value,
                    confirmedRaHashes = confirmedRaHashesState.value,
                    gameUpdatesMap = sgwUpdatesMap,
                    filter = filterState.value,
                    modFilter = modFilterState.value,
                    availableModOptions = availableModOptions,
                    totalModRomsCount = totalModRomsCount,
                    sortMode = sortModeState.value,
                    sortAscending = sortAscendingState.value,
                    viewMode = viewModeState.value,
                    searchQuery = searchQueryState.value,
                    isScanning = isScanningState.value,
                    hasConfiguredFolders = GrafxPrefs.getRomFolders().isNotEmpty(),
                    hasUpdateAvailable = latestUpdateState.value != null,
                    onSearchQueryChange = { searchQueryState.value = it },
                    onFilterChange = { f ->
                        filterState.value = f
                        GrafxPrefs.setRomFilter(f)
                        if (f == RomFilter.ALL) {
                            modFilterState.value = RomModFilter.NONE
                        }
                    },
                    onModFilterChange = { sel ->
                        modFilterState.value = if (modFilterState.value == sel) RomModFilter.NONE else sel
                    },
                    onSortChange = { m ->
                        if (m == sortModeState.value) {
                            sortAscendingState.value = !sortAscendingState.value
                        } else {
                            sortModeState.value = m
                            sortAscendingState.value = (m == RomSortMode.TITLE || m == RomSortMode.PLATFORM)
                            GrafxPrefs.setRomSortMode(m)
                        }
                    },
                    onToggleViewMode = {
                        val next = if (viewModeState.value == RomViewMode.GRID) RomViewMode.LIST else RomViewMode.GRID
                        viewModeState.value = next
                        GrafxPrefs.setRomViewMode(next)
                    },
                    onOpenCatalog = { openUpdates ->
                        openStormGamesWorld(openUpdates = openUpdates)
                    },
                    onUpdateRomFromSgw = { cand ->
                        openStormGamesWorld(
                            openUpdates = true,
                            highlightRomUri = cand.localRom.uriString,
                        )
                    },
                    onAddFolder = {
                        if (StormTvMode.isTv(this@MainActivity)) {
                            showFallbackFolderPickerState.value = true
                        } else {
                            StormFolderPickerLogic.safeLaunchSaf(
                                folderPicker,
                                DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:GAMES"),
                            ) {
                                showFallbackFolderPickerState.value = true
                            }
                        }
                    },
                    onAddVolumePath = { volPath ->
                        if (!volPath.startsWith("content://") && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R && !android.os.Environment.isExternalStorageManager()) {
                            StormFolderPickerLogic.requestAllFilesAccess(this@MainActivity)
                        } else {
                            GrafxPrefs.addRomFolder(volPath)
                            rescanLibrary(forceRescan = true)
                        }
                    },
                    onOpenSingleFile = { singleFilePicker.launch(arrayOf("*/*")) },
                    onRefresh = { rescanLibrary(forceRescan = true) },
                    onCheckUpdates = { runManualUpdateCheck() },
                    onOpenSettings = { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) },
                    onOpenUpdateDialog = {
                        val st = StormUpdateSession.state.value
                        if (st is UpdateDownloadState.Downloading || st is UpdateDownloadState.Ready) {
                            StormUpdateSession.showForeground()
                        } else {
                            showUpdateDialogState.value = true
                        }
                    },
                    onLaunchRom = { launchRomOrStream(it) },
                    onOpenRomDetails = { rom ->
                        startActivity(RomDetailsActivity.createIntent(this@MainActivity, rom))
                    },
                    onToggleFavorite = { rom ->
                        if (rom.isCloudSgw) {
                            GrafxPrefs.toggleSgwCloudFavorite(rom.uriString)
                        } else {
                            val updated = romsState.value.map {
                                if (it.uriString == rom.uriString) it.copy(isFavorite = !it.isFavorite) else it
                            }
                            romsState.value = updated
                            GrafxPrefs.saveCachedRoms(updated)
                        }
                    },
                    onSendSaveFile = { rom ->
                        RomSaveFileManager.shareSaveFile(this@MainActivity, rom)
                    },
                    onImportSaveFile = { rom ->
                        pendingImportSaveTargetRom = rom
                        saveImportPicker.launch(arrayOf("*/*"))
                    },
                    onPickCustomCover = { rom ->
                        pendingCoverRom = rom
                        coverPicker.launch(arrayOf("image/*"))
                    },
                    onClearCustomCover = { rom ->
                        lifecycleScope.launch {
                            val removed = withContext(Dispatchers.IO) { BoxArtRepository.clearCustomCover(this@MainActivity, rom) }
                            val fallback = withContext(Dispatchers.IO) {
                                BoxArtRepository.getCachedBoxArtPath(
                                    this@MainActivity, rom,
                                    allowLibretro = GrafxPrefs.coreConfigState.value.showLibretroCovers,
                                    allowRa = GrafxPrefs.coreConfigState.value.showRaCovers,
                                )
                            }
                            if (fallback != null) boxArtMap[rom.uriString] = fallback else boxArtMap.remove(rom.uriString)
                            if (removed) Toast.makeText(this@MainActivity, getString(R.string.custom_cover_removed), Toast.LENGTH_SHORT).show()
                        }
                    },
                    hasCustomCover = { rom -> BoxArtRepository.hasCustomCover(this@MainActivity, rom) },
                    onDeleteRom = { rom ->
                        MainActivityCloudAndDelete.deleteLocalRom(
                            context = this@MainActivity,
                            scope = lifecycleScope,
                            rom = rom,
                            romsState = romsState,
                            boxArtMap = boxArtMap,
                            installedMetaState = installedMetaByUriState,
                            onShowTopToast = { msg ->
                                topToastJob = MainActivityCloudAndDelete.showAutoDismissTopToast(
                                    lifecycleScope,
                                    topToastMessageState,
                                    topToastJob,
                                    msg,
                                )
                            },
                            onRecomputeUpdates = { remaining ->
                                lifecycleScope.launch { SgwCatalogRepository.recomputeUpdates(remaining) }
                            },
                        )
                    },
                    topToastMessage = topToastMessageState.value,
                    onRegisterBlockCycle = { homeBlockCycleRef = it },
                )

                MainActivityModals(
                    activity = this@MainActivity,
                    coreCfg = coreCfg,
                    pendingImportSaveConfirm = pendingImportSaveConfirmState.value,
                    onDismissImportSave = { pendingImportSaveConfirmState.value = null },
                    onConfirmImportSave = { targetRom, importUri ->
                        pendingImportSaveConfirmState.value = null
                        lifecycleScope.launch {
                            val res = RomSaveFileManager.validateAndImportSaveFile(this@MainActivity, targetRom, importUri)
                            val msgRes = when (res) {
                                RomSaveFileManager.ImportResult.SUCCESS -> {
                                    romsWithSavesState.value = romsWithSavesState.value + targetRom.uriString
                                    R.string.rom_save_file_import_success
                                }
                                RomSaveFileManager.ImportResult.INVALID_FILE -> R.string.rom_save_file_import_invalid
                                RomSaveFileManager.ImportResult.FAILED -> R.string.rom_save_file_import_failed
                            }
                            Toast.makeText(this@MainActivity, getString(msgRes), Toast.LENGTH_SHORT).show()
                        }
                    },
                    showRaAccountDialog = showRaAccountDialogState.value,
                    onDismissRaAccount = { showRaAccountDialogState.value = false },
                    raGameDialogRom = raGameDialogRomState.value,
                    raGameSession = raGameSessionState.value,
                    raGameLoading = raGameLoadingState.value,
                    onOpenRaLoginFromGame = {
                        raGameDialogRomState.value = null
                        showRaAccountDialogState.value = true
                    },
                    onDismissRaGame = { raGameDialogRomState.value = null },
                    latestUpdate = latestUpdateState.value,
                    showUpdateDialog = showUpdateDialogState.value,
                    activeProgressVersion = activeProgressVersionState.value,
                    onSetActiveProgressVersion = { activeProgressVersionState.value = it },
                    onDismissUpdateDialog = { showUpdateDialogState.value = false },
                    showFallbackFolderPicker = showFallbackFolderPickerState.value,
                    onSelectFallbackFolder = { uri ->
                        this@MainActivity.takePersistableDirectoryPermission(uri)
                        GrafxPrefs.addRomFolder(uri.toString())
                        rescanLibrary(forceRescan = true)
                    },
                    onOpenSystemFolderPicker = {
                        StormFolderPickerLogic.safeLaunchSaf(
                            folderPicker,
                            DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:GAMES"),
                        ) {
                            Toast.makeText(this@MainActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismissFallbackFolderPicker = { showFallbackFolderPickerState.value = false },
                    updateInfoDialog = updateInfoDialogState.value,
                    onRetryManualUpdateCheck = { runManualUpdateCheck() },
                    onDismissUpdateInfo = { updateInfoDialogState.value = null },
                    sgwStreamState = sgwStreamState.value,
                    sgwStreamStatus = sgwStreamStatusState.value,
                    onCancelSgwStream = {
                        sgwStreamCancelled = true
                        sgwStreamJob?.cancel()
                        sgwStreamJob = null
                        sgwStreamState.value = null
                    },
                )
                if (showStoragePermissionPromptState.value) {
                    com.stormgrafx.emulator.ui.common.StoragePermissionPromptDialog(
                        onAllow = {
                            pendingStorageMarkPrompted?.invoke()
                            pendingStorageMarkPrompted = null
                            showStoragePermissionPromptState.value = false
                            launchStoragePermissionRequest()
                        },
                        onLater = {
                            pendingStorageMarkPrompted?.invoke()
                            pendingStorageMarkPrompted = null
                            showStoragePermissionPromptState.value = false
                        },
                    )
                }
            }
        }

        lastKnownStoragePermGranted = com.stormgrafx.emulator.data.StormUserStorage.hasStoragePermission(this)
        checkAndRequestStoragePermission()

        val viewDataUri = if (intent?.action == Intent.ACTION_VIEW) intent?.data else null
        if (viewDataUri != null) {
            openRomFromUri(viewDataUri)
        } else {
            rescanLibrary()
            checkUpdatesOnLaunch()
        }
    }

    override fun onResume() {
        super.onResume()
        val nowGranted = com.stormgrafx.emulator.data.StormUserStorage.hasStoragePermission(this)
        com.stormgrafx.emulator.data.StormUserStorage.ensureAndMigrateAsync(this, force = true)
        if (nowGranted && !lastKnownStoragePermGranted) {
            lastKnownStoragePermGranted = true
            rescanLibrary()
        } else {
            lastKnownStoragePermGranted = nowGranted
        }
        supportActionBar?.hide()
        window?.decorView?.post { AppThemeManager.applyImmersiveFullscreen(this) }
        StormUpdateSession.retryPendingInstallIfPermitted(this)
        installedMetaByUriState.value = GrafxPrefs.getSgwInstalledMeta()
        if (GrafxPrefs.consumeRomFoldersDirty()) {
            if (GrafxPrefs.getRomFolders().isEmpty() && !RomRepository.hasLocalFallbackRoms(this)) {
                GrafxPrefs.saveCachedRoms(emptyList())
                GrafxPrefs.saveSgwInstalledMetaMap(emptyMap())
                installedMetaByUriState.value = emptyMap()
                romsState.value = emptyList()
                lifecycleScope.launch { SgwCatalogRepository.recomputeUpdates(emptyList()) }
            } else {
                rescanLibrary()
            }
        } else {
            val cachedInitial = GrafxPrefs.getCachedRoms()
            romsState.value = cachedInitial
            if (!isScanningState.value) {
                sgwUpdateCheckJob?.cancel()
                sgwUpdateCheckJob = lifecycleScope.launch {
                    val cached = withContext(Dispatchers.IO) {
                        GrafxPrefs.pruneMissingCachedRoms(this@MainActivity)
                    }
                    romsState.value = cached
                    installedMetaByUriState.value = GrafxPrefs.getSgwInstalledMeta()
                    val cfg = GrafxPrefs.coreConfigState.value
                    preloadCovers(cached, cfg.showLibretroCovers, cfg.showRaCovers)
                    if (cfg.autoCheckGameUpdates && cached.isNotEmpty()) {
                        if (SgwCatalogRepository.snapshot.value.fetchedAtEpochMs == 0L) {
                            SgwCatalogRepository.refreshCatalog(cached, forceRefresh = false)
                        } else {
                            SgwCatalogRepository.recomputeUpdates(cached)
                        }
                    } else {
                        SgwCatalogRepository.recomputeUpdates(emptyList())
                    }
                }
            }
        }
    }

    private fun checkAndRequestStoragePermission() {
        if (com.stormgrafx.emulator.data.StormUserStorage.hasStoragePermission(this)) return
        val prefs = getSharedPreferences("storm_storage_prefs", MODE_PRIVATE)
        if (prefs.getBoolean("storage_all_files_prompted", false)) return
        window?.decorView?.post {
            if (isFinishing || isDestroyed) return@post
            if (com.stormgrafx.emulator.data.StormUserStorage.hasStoragePermission(this)) return@post
            if (prefs.getBoolean("storage_all_files_prompted", false)) return@post
            val markPrompted = {
                prefs.edit().putBoolean("storage_all_files_prompted", true).commit()
            }
            showStoragePermissionPromptDialog(markPrompted)
        }
    }

    private fun showStoragePermissionPromptDialog(markPrompted: () -> Boolean) {
        pendingStorageMarkPrompted = markPrompted
        showStoragePermissionPromptState.value = true
    }

    private fun launchStoragePermissionRequest() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val intent = Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
            }
            try {
                startActivity(intent)
            } catch (_: Exception) {
                runCatching {
                    startActivity(
                        Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                        }
                    )
                }
            }
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            androidx.core.app.ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ),
                4031,
            )
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            AppThemeManager.applyImmersiveFullscreen(this)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isSoftwareKeyboardVisible(window.decorView)) return super.dispatchKeyEvent(event)
        return tvInputDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window.decorView)) return super.dispatchGenericMotionEvent(event)
        return tvInputDispatcher.dispatchGenericMotionEvent(event) { super.dispatchGenericMotionEvent(it) }
    }

    private fun openRomAchievements(rom: RomEntry) = MainActivityCloudAndDelete.openRomAchievements(
        lifecycleScope, this, rom, raGameDialogRomState, raGameSessionState, raGameLoadingState,
    )

    private fun rescanLibrary(forceRescan: Boolean = false) {
        if (GrafxPrefs.getRomFolders().isEmpty() && !RomRepository.hasLocalFallbackRoms(this)) {
            GrafxPrefs.saveCachedRoms(emptyList())
            GrafxPrefs.saveSgwInstalledMetaMap(emptyMap())
            installedMetaByUriState.value = emptyMap()
            romsState.value = emptyList()
            lifecycleScope.launch { SgwCatalogRepository.recomputeUpdates(emptyList()) }
            isScanningState.value = false
            return
        }
        lifecycleScope.launch {
            isScanningState.value = true
            val scanned = RomRepository.scanFolders(this@MainActivity, forceRescan = forceRescan)
            withContext(Dispatchers.IO) {
                if (scanned.isNotEmpty()) {
                    GrafxPrefs.pruneMissingCachedRoms(this@MainActivity)
                }
            }
            installedMetaByUriState.value = GrafxPrefs.getSgwInstalledMeta()
            romsState.value = scanned
            isScanningState.value = false
            checkSgwGameUpdates(scanned)
        }
    }

    private fun checkSgwGameUpdates(roms: List<RomEntry>) {
        if (!GrafxPrefs.coreConfigState.value.autoCheckGameUpdates) {
            return
        }
        sgwUpdateCheckJob?.cancel()
        sgwUpdateCheckJob = lifecycleScope.launch {
            if (roms.isEmpty()) {
                SgwCatalogRepository.recomputeUpdates(emptyList())
            } else {
                SgwCatalogRepository.refreshCatalog(roms, forceRefresh = false)
            }
        }
    }

    private fun openStormGamesWorld(openUpdates: Boolean = false, highlightRomUri: String? = null) {
        val intent = Intent(this, StormGamesWorldActivity::class.java).apply {
            if (openUpdates) {
                putExtra(StormGamesWorldActivity.EXTRA_INITIAL_TAB, SgwStoreTab.UPDATES.name)
            }
            if (!highlightRomUri.isNullOrBlank()) {
                putExtra(StormGamesWorldActivity.EXTRA_HIGHLIGHT_ROM_URI, highlightRomUri)
            }
        }
        startActivity(intent)
    }

    private var raBadgeJob: Job? = null

    private fun verifyRaBadges(roms: List<RomEntry>) {
        raBadgeJob?.cancel()
        raBadgeJob = lifecycleScope.launch {
            MainActivityLibraryHelpers.verifyRaBadges(roms) { confirmedRaHashesState.value = it }
        }
    }

    private fun preloadCovers(roms: List<RomEntry>, useLibretro: Boolean, useRa: Boolean) {
        coverLoadJob?.cancel()
        if (roms.isEmpty()) {
            boxArtMap.clear()
            return
        }
        coverLoadJob = lifecycleScope.launch {
            MainActivityLibraryHelpers.preloadCovers(this@MainActivity, roms, useLibretro, useRa, boxArtMap)
        }
    }

    private fun openRomFromUri(uri: Uri) {
        RemovableStorageHelper.takePersistableUriPermissionSafe(contentResolver, uri)
        lifecycleScope.launch {
            val entry = withContext(Dispatchers.IO) { RomRepository.inspectUri(this@MainActivity, uri) }
            if (entry != null) {
                launchRom(entry)
            } else {
                Toast.makeText(this@MainActivity, getString(R.string.toast_unsupported_rom), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun launchRomOrStream(rom: RomEntry) {
        if (!rom.isCloudSgw) {
            launchRom(rom)
            return
        }
        sgwStreamCancelled = false
        MainActivityCloudAndDelete.launchCloudSgwRom(
            context = this,
            scope = lifecycleScope,
            rom = rom,
            streamProgressState = sgwStreamState,
            streamStatusState = sgwStreamStatusState,
            activeJobSetter = { sgwStreamJob = it },
            isCancelled = { sgwStreamCancelled },
            onReadyToLaunch = { stagedRom -> launchRom(stagedRom) },
        )
    }

    private fun launchRom(rom: RomEntry) {
        val intent = Intent(this, EmulatorActivity::class.java).apply {
            putExtra(EmulatorActivity.EXTRA_ROM_JSON, json.encodeToString(rom))
        }
        startActivity(intent)
    }

    private fun runManualUpdateCheck() = MainActivityCloudAndDelete.runManualUpdateCheck(
        lifecycleScope, latestUpdateState, showUpdateDialogState, updateInfoDialogState,
    )

    private fun checkUpdatesOnLaunch() = MainActivityCloudAndDelete.checkUpdatesOnLaunch(
        lifecycleScope, latestUpdateState, showUpdateDialogState,
    )
}
