package com.stormgrafx.emulator.ui.sgw

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.sgw.SgwApiClient
import com.stormgrafx.emulator.sgw.SgwCatalogSnapshot
import com.stormgrafx.emulator.sgw.SgwDownloadProgress
import com.stormgrafx.emulator.sgw.SgwEntryStatus
import com.stormgrafx.emulator.sgw.SgwGameEntry
import com.stormgrafx.emulator.sgw.SgwInstalledMeta
import com.stormgrafx.emulator.sgw.SgwPlatform
import com.stormgrafx.emulator.sgw.SgwReplaceResult
import com.stormgrafx.emulator.ui.common.StormBottomBackBar
import com.stormgrafx.emulator.ui.common.StormDropdownOption
import com.stormgrafx.emulator.ui.common.StormIconDropdown
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.stormgrafx.emulator.sgw.SgwUpdateCandidate
import com.stormgrafx.emulator.sgw.SgwVersionMatcher
import com.stormgrafx.emulator.ui.common.rememberStormPillPalette
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.theme.StormTvCalibrationBackgroundLayer
import com.stormgrafx.emulator.ui.theme.TvCalibrationMode
import com.stormgrafx.emulator.ui.theme.watermelon
import java.io.File
import java.util.Locale

internal enum class SgwStatusFilter(val labelRes: Int?) {
    ALL(R.string.sgw_filter_all),
    STORM_TEAM(null),
    TRANSLATIONS(R.string.sgw_filter_translations),
    INSTALLED(R.string.sgw_filter_installed),
}

internal data class SgwSourceFilterKey(
    val status: SgwStatusFilter = SgwStatusFilter.ALL,
    val teamName: String? = null,
)

internal enum class SgwRegionFilter(val code: String?) {
    ALL(null),
    USA("USA"),
    EUR("EUR"),
    JPN("JPN"),
    WW("WW"),
    BRA("BRA"),
    KOR("KOR"),
    RUS("RUS"),
}

internal enum class SgwSortMode(val labelRes: Int) {
    NAME_ASC(R.string.sgw_sort_name_asc),
    NAME_DESC(R.string.sgw_sort_name_desc),
    TRANSLATIONS_FIRST(R.string.sgw_sort_translations_first),
    INSTALLED_FIRST(R.string.sgw_sort_installed_first),
    SIZE_DESC(R.string.sgw_sort_size_desc),
    SIZE_ASC(R.string.sgw_sort_size_asc),
}

internal data class SgwDisplayItem(
    val key: String,
    val entry: SgwGameEntry,
    val installStatus: SgwEntryStatus,
    val updateCandidate: SgwUpdateCandidate?,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StormGamesWorldScreen(
    snapshot: SgwCatalogSnapshot,
    isLoading: Boolean,
    selectedTab: SgwStoreTab,
    searchQuery: String,
    downloadProgress: SgwDownloadProgress?,
    isBusy: Boolean = downloadProgress != null,
    highlightedRomUri: String? = null,
    lastReplaceResult: SgwReplaceResult?,
    installedRoms: List<RomEntry> = emptyList(),
    installedMetaByUri: Map<String, SgwInstalledMeta> = emptyMap(),
    coverFilesByKey: Map<String, File?> = emptyMap(),
    onResolveCover: (SgwGameEntry) -> Unit = {},
    onBack: () -> Unit,
    onSelectTab: (SgwStoreTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onDownloadEntry: (SgwGameEntry) -> Unit,
    onUpdateRom: (SgwUpdateCandidate) -> Unit,
    onCancelDownload: () -> Unit,
    onDismissResult: () -> Unit,
) {
    val colors = watermelon
    val pills = rememberStormPillPalette()
    val context = LocalContext.current
    val sgwImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .okHttpClient(SgwApiClient.imageHttpClient)
            .crossfade(true)
            .build()
    }

    var sourceFilter by remember { mutableStateOf(SgwSourceFilterKey()) }
    var regionFilter by remember { mutableStateOf(SgwRegionFilter.ALL) }
    var sortMode by remember { mutableStateOf(SgwSortMode.NAME_ASC) }
    var showSortDialog by remember { mutableStateOf(false) }
    var selectedItemKey by remember { mutableStateOf<String?>(null) }

    val refreshTransition = rememberInfiniteTransition(label = "sgw_refresh_spin")
    val refreshRotation by refreshTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sgw_refresh_rot",
    )

    val totalCatalogCount = snapshot.allMainGames.size
    val q = searchQuery.trim().lowercase(Locale.ROOT)

    val rawItemsForTab = remember(snapshot, selectedTab, installedRoms, installedMetaByUri) {
        when (selectedTab) {
            SgwStoreTab.UPDATES -> snapshot.updates
                .distinctBy { upd ->
                    val r = upd.remoteEntry
                    val tr = SgwVersionMatcher.isTranslatedCatalogEntry(r)
                    "${r.platform.name}|${if (r.id > 0) r.id else r.normalizedTitle}|$tr|${if (tr) r.translationReleaseId ?: 0 else 0}"
                }
                .map { upd ->
                    SgwDisplayItem(
                        key = "upd_${upd.remoteEntry.entryKey}",
                        entry = upd.remoteEntry,
                        installStatus = SgwEntryStatus.UPDATE_AVAILABLE,
                        updateCandidate = upd,
                    )
                }
            else -> {
                val list = when (selectedTab) {
                    SgwStoreTab.ALL -> snapshot.allMainGames
                    SgwStoreTab.TRANSLATIONS -> snapshot.translations
                    SgwStoreTab.UPDATES -> emptyList()
                    else -> selectedTab.platform?.let { snapshot.gamesFor(it) } ?: emptyList()
                }
                list.map { entry ->
                    val upd = SgwVersionMatcher.findMatchingUpdate(entry, snapshot.updates)
                    val st = SgwVersionMatcher.evaluateEntryStatus(entry, installedRoms, installedMetaByUri, snapshot.updates)
                    SgwDisplayItem(
                        key = entry.entryKey,
                        entry = entry,
                        installStatus = st,
                        updateCandidate = upd,
                    )
                }
            }
        }
    }

    val filteredAndSortedItems = remember(rawItemsForTab, q, sourceFilter, regionFilter, sortMode, selectedTab) {
        val filtered = rawItemsForTab.filter { item ->
            val e = item.entry
            val queryOk = q.isBlank() ||
                e.title.lowercase(Locale.ROOT).contains(q) ||
                e.platform.label.lowercase(Locale.ROOT).contains(q) ||
                (e.translatorTeam?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                (e.codeName?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                (e.serialId?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                e.regions.any { it.lowercase(Locale.ROOT).contains(q) }
            if (!queryOk) return@filter false

            val selectedTeam = sourceFilter.teamName
            val statusOk = if (!selectedTeam.isNullOrBlank()) {
                !e.isStormTeam && e.translatorTeam?.trim().equals(selectedTeam.trim(), ignoreCase = true)
            } else {
                when (sourceFilter.status) {
                    SgwStatusFilter.ALL -> true
                    SgwStatusFilter.STORM_TEAM -> e.isStormTeam
                    SgwStatusFilter.TRANSLATIONS -> e.hasTranslation
                    SgwStatusFilter.INSTALLED -> item.installStatus == SgwEntryStatus.INSTALLED ||
                        item.installStatus == SgwEntryStatus.UPDATE_AVAILABLE
                }
            }
            if (!statusOk) return@filter false

            val regionOk = when (val targetReg = regionFilter.code) {
                null -> true
                else -> e.regions.any { RomRepository.canonicalRegionCode(it).equals(targetReg, ignoreCase = true) } ||
                    SgwVersionMatcher.normalizeRegions(e.regions).any { RomRepository.canonicalRegionCode(it).equals(targetReg, ignoreCase = true) }
            }
            regionOk
        }

        when (sortMode) {
            SgwSortMode.NAME_ASC -> filtered.sortedBy { it.entry.title.lowercase(Locale.ROOT) }
            SgwSortMode.NAME_DESC -> filtered.sortedByDescending { it.entry.title.lowercase(Locale.ROOT) }
            SgwSortMode.TRANSLATIONS_FIRST -> filtered.sortedWith(
                compareByDescending<SgwDisplayItem> { it.entry.isStormTeam }
                    .thenByDescending { it.entry.hasTranslation }
                    .thenBy { it.entry.title.lowercase(Locale.ROOT) }
            )
            SgwSortMode.INSTALLED_FIRST -> filtered.sortedWith(
                compareByDescending<SgwDisplayItem> { it.installStatus != SgwEntryStatus.NOT_INSTALLED }
                    .thenByDescending { it.installStatus == SgwEntryStatus.UPDATE_AVAILABLE }
                    .thenBy { it.entry.title.lowercase(Locale.ROOT) }
            )
            SgwSortMode.SIZE_DESC -> filtered.sortedWith(
                compareByDescending<SgwDisplayItem> { it.entry.fileSizeBytes }
                    .thenBy { it.entry.title.lowercase(Locale.ROOT) }
            )
            SgwSortMode.SIZE_ASC -> filtered.sortedWith(
                compareBy<SgwDisplayItem> { if (it.entry.fileSizeBytes > 0L) it.entry.fileSizeBytes else Long.MAX_VALUE }
                    .thenBy { it.entry.title.lowercase(Locale.ROOT) }
            )
        }
    }

    val selectedItem = remember(filteredAndSortedItems, selectedItemKey) {
        filteredAndSortedItems.firstOrNull { it.key == selectedItemKey }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(selectedTab, highlightedRomUri, filteredAndSortedItems) {
        if (selectedTab == SgwStoreTab.UPDATES && !highlightedRomUri.isNullOrBlank()) {
            val idx = filteredAndSortedItems.indexOfFirst { it.updateCandidate?.localRom?.uriString == highlightedRomUri }
            if (idx >= 0) {
                selectedItemKey = filteredAndSortedItems[idx].key
                listState.animateScrollToItem(idx)
            }
        }
    }

    val hasActiveFilter = sourceFilter != SgwSourceFilterKey() ||
        regionFilter != SgwRegionFilter.ALL ||
        searchQuery.isNotBlank() ||
        sortMode != SgwSortMode.NAME_ASC
    val cfg by GrafxPrefs.coreConfigState
    val tvCalMode = TvCalibrationMode.fromId(cfg.tvCalibrationMode)
    val tvBgEnabled = cfg.tvCalibrationAsBackground && tvCalMode != TvCalibrationMode.OFF

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        StormTvCalibrationBackgroundLayer(
            mode = tvCalMode,
            enabled = tvBgEnabled,
            isDarkTheme = colors.isDark,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (tvBgEnabled) Color.Transparent else colors.bg),
        ) {
        SgwTopHeaderBar(
            snapshot = snapshot,
            totalCatalogCount = totalCatalogCount,
            downloadProgress = downloadProgress,
            isLoading = isLoading,
            refreshRotation = refreshRotation,
            onRefresh = onRefresh,
        )

        // 2. Main Interactive Area
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .stormHorizontalSafePadding(),
        ) {
            // Search bar + unified 3-dropdown layout (STORM DREAM parity, E323)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.sgw_search_hint),
                            color = colors.text3,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = TextStyle(color = colors.text, fontSize = 13.sp),
                        cursorBrush = SolidColor(colors.green),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = colors.text3,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onSearchChange("") },
                    )
                }
            }
            val tabOptions = listOf(
                StormDropdownOption(
                    key = SgwStoreTab.ALL,
                    label = stringResource(R.string.sgw_all_platforms),
                    iconRes = R.drawable.ic_plat_all,
                    countBadge = snapshot.allMainGames.size.toString(),
                ),
            ) + SgwPlatform.entries.mapNotNull { plat ->
                val tab = SgwStoreTab.entries.firstOrNull { it.platform == plat } ?: return@mapNotNull null
                StormDropdownOption(
                    key = tab,
                    label = plat.label,
                    iconRes = sgwPlatformIconRes(plat),
                    countBadge = snapshot.gamesFor(plat).size.toString(),
                )
            }
            val activeTabOpt = tabOptions.firstOrNull { it.key == selectedTab } ?: tabOptions.first()
            StormIconDropdown(
                selectedKey = selectedTab,
                options = tabOptions,
                triggerLabel = activeTabOpt.label,
                triggerIconRes = activeTabOpt.iconRes,
                triggerCountBadge = activeTabOpt.countBadge,
                highlighted = selectedTab != SgwStoreTab.ALL,
                onSelect = { tab ->
                    selectedItemKey = null
                    onSelectTab(tab)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            )
            val otherTeams = (snapshot.allMainGames + snapshot.translations)
                .filter { !it.isStormTeam }
                .mapNotNull { it.translatorTeam?.trim() }
                .filter { it.isNotBlank() && !it.equals("STORM TEAM", ignoreCase = true) && !it.equals("STORM", ignoreCase = true) }
                .distinctBy { it.lowercase(Locale.ROOT) }
                .sortedBy { it.lowercase(Locale.ROOT) }
            val statusOptions = SgwStatusFilter.entries.map { flt ->
                val label = when (flt) {
                    SgwStatusFilter.STORM_TEAM -> "STORM TEAM"
                    else -> flt.labelRes?.let { stringResource(it) } ?: flt.name
                }
                StormDropdownOption(
                    key = SgwSourceFilterKey(status = flt),
                    label = label,
                    iconRes = sgwSourceIconRes(flt),
                )
            } + otherTeams.map { team ->
                StormDropdownOption(
                    key = SgwSourceFilterKey(status = SgwStatusFilter.TRANSLATIONS, teamName = team),
                    label = team,
                    iconRes = sgwSourceIconRes(SgwStatusFilter.TRANSLATIONS, team),
                )
            }
            val regionOptions = SgwRegionFilter.entries.map { reg ->
                val label = when (reg) {
                    SgwRegionFilter.ALL -> stringResource(R.string.sgw_filter_region_all)
                    else -> reg.code ?: "WW"
                }
                StormDropdownOption(
                    key = reg,
                    label = label,
                    iconRes = sgwRegionIconRes(reg.code),
                )
            }
            val activeStatusOpt = statusOptions.firstOrNull { it.key == sourceFilter } ?: statusOptions.first()
            val activeRegionOpt = regionOptions.firstOrNull { it.key == regionFilter } ?: regionOptions.first()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StormIconDropdown(
                    selectedKey = sourceFilter,
                    options = statusOptions,
                    triggerLabel = activeStatusOpt.label,
                    triggerIconRes = activeStatusOpt.iconRes,
                    highlighted = sourceFilter != SgwSourceFilterKey(),
                    onSelect = { sourceFilter = it },
                    modifier = Modifier.weight(1f),
                )
                StormIconDropdown(
                    selectedKey = regionFilter,
                    options = regionOptions,
                    triggerLabel = activeRegionOpt.label,
                    triggerIconRes = activeRegionOpt.iconRes,
                    highlighted = regionFilter != SgwRegionFilter.ALL,
                    onSelect = { regionFilter = it },
                    modifier = Modifier.weight(1f),
                )
            }

            // Active Download Progress Card
            AnimatedVisibility(visible = downloadProgress != null) {
                downloadProgress?.let { dl ->
                    SgwGlobalDownloadBar(
                        downloadProgress = dl,
                        onCancelDownload = onCancelDownload,
                    )
                }
            }

            // Result Feedback Banner
            AnimatedVisibility(visible = lastReplaceResult != null) {
                lastReplaceResult?.let { res ->
                    val bgColor = if (res.success) colors.greenDim else colors.surface2
                    val borderColor = if (res.success) colors.green else colors.red
                    val message = if (res.success) {
                        stringResource(
                            R.string.sgw_operation_success,
                            res.newFileName ?: "ROM",
                            res.migratedSavesCount,
                            res.migratedStatesCount,
                        )
                    } else {
                        stringResource(
                            R.string.sgw_operation_failed,
                            res.errorMessage ?: stringResource(R.string.sgw_http_status_fmt, res.httpStatusCode ?: 0),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bgColor)
                            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = message,
                            color = colors.text,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = colors.text2,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(onClick = onDismissResult),
                        )
                    }
                }
            }

            // 3. Content Area: Responsive Master-Detail (STORM DS layout WITH region-matched covers)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    isLoading && totalCatalogCount == 0 && snapshot.translations.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = colors.green)
                        }
                    }
                    !snapshot.errorMessage.isNullOrBlank() && totalCatalogCount == 0 && snapshot.translations.isEmpty() -> {
                        SgwEmptyState(
                            text = snapshot.errorMessage,
                            showRetry = true,
                            onRetry = onRefresh,
                        )
                    }
                    filteredAndSortedItems.isEmpty() -> {
                        val emptyText = if (selectedTab == SgwStoreTab.UPDATES && !hasActiveFilter) {
                            stringResource(R.string.sgw_no_updates_found)
                        } else {
                            stringResource(R.string.sgw_empty_catalog)
                        }
                        SgwEmptyState(
                            text = emptyText,
                            showRetry = selectedTab != SgwStoreTab.UPDATES,
                            onRetry = onRefresh,
                        )
                    }
                    else -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val isSplitLandscape = maxWidth >= 680.dp
                            if (isSplitLandscape) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier
                                            .weight(0.56f)
                                            .fillMaxHeight(),
                                        contentPadding = PaddingValues(bottom = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        items(filteredAndSortedItems, key = { it.key }) { item ->
                                            val isHighlighted = !highlightedRomUri.isNullOrBlank() &&
                                                item.updateCandidate?.localRom?.uriString == highlightedRomUri
                                            SgwGameCard(
                                                entry = item.entry,
                                                installStatus = item.installStatus,
                                                updateCandidate = item.updateCandidate,
                                                isSelected = selectedItemKey == item.key,
                                                highlighted = isHighlighted,
                                                downloadingThis = downloadProgress?.entryId == item.entry.id,
                                                busy = isBusy,
                                                pills = pills,
                                                imageLoader = sgwImageLoader,
                                                coverFile = coverFilesByKey[item.entry.entryKey],
                                                onResolveCover = { onResolveCover(item.entry) },
                                                onSelect = { selectedItemKey = item.key },
                                                onActionClick = {
                                                    if (item.installStatus == SgwEntryStatus.UPDATE_AVAILABLE) {
                                                        item.updateCandidate?.let(onUpdateRom)
                                                    } else if (item.installStatus == SgwEntryStatus.NOT_INSTALLED) {
                                                        onDownloadEntry(item.entry)
                                                    }
                                                },
                                            )
                                        }
                                    }

                                    if (selectedItem != null) {
                                        SgwSelectedDetailsCard(
                                            item = selectedItem,
                                            isBusy = isBusy,
                                            downloadProgress = downloadProgress,
                                            pills = pills,
                                            imageLoader = sgwImageLoader,
                                            coverFile = coverFilesByKey[selectedItem.entry.entryKey],
                                            onResolveCover = { onResolveCover(selectedItem.entry) },
                                            showCloseButton = false,
                                            onClose = { selectedItemKey = null },
                                            onDownloadEntry = onDownloadEntry,
                                            onUpdateRom = onUpdateRom,
                                            onCancelDownload = onCancelDownload,
                                            modifier = Modifier
                                                .weight(0.44f)
                                                .fillMaxHeight()
                                                .padding(bottom = 10.dp),
                                        )
                                    } else {
                                        SgwDetailsPlaceholderCard(
                                            modifier = Modifier
                                                .weight(0.44f)
                                                .fillMaxHeight()
                                                .padding(bottom = 10.dp),
                                        )
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    AnimatedVisibility(visible = selectedItem != null) {
                                        selectedItem?.let { sel ->
                                            SgwSelectedDetailsCard(
                                                item = sel,
                                                isBusy = isBusy,
                                                downloadProgress = downloadProgress,
                                                pills = pills,
                                                imageLoader = sgwImageLoader,
                                                coverFile = coverFilesByKey[sel.entry.entryKey],
                                                onResolveCover = { onResolveCover(sel.entry) },
                                                showCloseButton = true,
                                                onClose = { selectedItemKey = null },
                                                onDownloadEntry = onDownloadEntry,
                                                onUpdateRom = onUpdateRom,
                                                onCancelDownload = onCancelDownload,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                                    .heightIn(max = 310.dp),
                                            )
                                        }
                                    }

                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        items(filteredAndSortedItems, key = { it.key }) { item ->
                                            val isHighlighted = !highlightedRomUri.isNullOrBlank() &&
                                                item.updateCandidate?.localRom?.uriString == highlightedRomUri
                                            SgwGameCard(
                                                entry = item.entry,
                                                installStatus = item.installStatus,
                                                updateCandidate = item.updateCandidate,
                                                isSelected = selectedItemKey == item.key,
                                                highlighted = isHighlighted,
                                                downloadingThis = downloadProgress?.entryId == item.entry.id,
                                                busy = isBusy,
                                                pills = pills,
                                                imageLoader = sgwImageLoader,
                                                coverFile = coverFilesByKey[item.entry.entryKey],
                                                onResolveCover = { onResolveCover(item.entry) },
                                                onSelect = {
                                                    selectedItemKey = if (selectedItemKey == item.key) null else item.key
                                                },
                                                onActionClick = {
                                                    if (item.installStatus == SgwEntryStatus.UPDATE_AVAILABLE) {
                                                        item.updateCandidate?.let(onUpdateRom)
                                                    } else if (item.installStatus == SgwEntryStatus.NOT_INSTALLED) {
                                                        onDownloadEntry(item.entry)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        SgwBottomSortBar(
            sortMode = sortMode,
            hasActiveFilter = hasActiveFilter,
            shownCount = filteredAndSortedItems.size,
            totalCount = rawItemsForTab.size,
            onOpenSort = { showSortDialog = true },
            onResetFilters = {
                sourceFilter = SgwSourceFilterKey()
                regionFilter = SgwRegionFilter.ALL
                sortMode = SgwSortMode.NAME_ASC
                onSearchChange("")
            },
            onBack = onBack,
            showBackBar = false,
        )
        StormBottomBackBar(
            onBack = onBack,
            backgroundColor = colors.bg,
            showDivider = true,
            applyNavigationBarPadding = true,
        )
        }
    }

    if (showSortDialog) {
        SgwSortModeDialog(
            sortMode = sortMode,
            onSelect = {
                sortMode = it
                showSortDialog = false
            },
            onDismiss = { showSortDialog = false },
        )
    }
}
