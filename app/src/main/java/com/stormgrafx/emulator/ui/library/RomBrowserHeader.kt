package com.stormgrafx.emulator.ui.library

import com.stormgrafx.emulator.ui.common.stormTvFocusRing
import com.stormgrafx.emulator.ui.common.StormModalDialog
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.TextButton
import android.os.Process
import android.app.Activity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.model.RomViewMode
import com.stormgrafx.emulator.sgw.SgwInstalledMeta
import com.stormgrafx.emulator.sgw.SgwUpdateCandidate
import com.stormgrafx.emulator.ui.common.StormPopupImmersiveEffect
import com.stormgrafx.emulator.ui.common.WatermelonMark
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.watermelon

@OptIn(ExperimentalMaterialApi::class)
@Composable
internal fun LibraryItemsArea(
    roms: List<RomEntry>,
    boxArtMap: Map<String, String>,
    installedMetaByUri: Map<String, SgwInstalledMeta>,
    confirmedRaHashes: Set<String>,
    gameUpdatesMap: Map<String, SgwUpdateCandidate>,
    viewMode: RomViewMode,
    gridState: LazyGridState,
    listState: LazyListState,
    showAlphabetBar: Boolean,
    alphabetIndex: Map<Char, Int>,
    isScanning: Boolean,
    hasActiveSearchOrFilter: Boolean,
    hasConfiguredFolders: Boolean = false,
    emptyModFilterActive: Boolean = false,
    onRefresh: () -> Unit,
    onLaunchRom: (RomEntry) -> Unit,
    onLongPressRom: (RomEntry) -> Unit,
    onOpenDetailsRom: (RomEntry) -> Unit,
    onUpdateRomFromSgw: (SgwUpdateCandidate) -> Unit,
    onAddFolder: () -> Unit,
    onOpenSingleFile: () -> Unit,
    onAddVolumePath: (String) -> Unit = {},
    onOpenCatalog: (Boolean) -> Unit,
    onJumpToIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    var activeHoverChar by remember { mutableStateOf<Char?>(null) }
    val refreshState = rememberPullRefreshState(
        refreshing = isScanning,
        onRefresh = onRefresh,
    )

    Box(modifier = modifier.pullRefresh(refreshState)) {
        if (roms.isEmpty()) {
            when {
                isScanning -> ScanningLibraryCard()
                hasActiveSearchOrFilter -> Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(if (emptyModFilterActive) R.string.rom_filter_mod_empty else R.string.no_roms_found),
                        color = colors.text2,
                        textAlign = TextAlign.Center,
                    )
                }
                hasConfiguredFolders -> ConfiguredFolderEmptyCard(
                    onRefresh = onRefresh,
                    onAddFolder = onAddFolder,
                )
                else -> EmptyLibraryOnboarding(
                    isScanning = false,
                    onAddFolder = onAddFolder,
                    onAddVolumePath = onAddVolumePath,
                    onOpenSingleFile = onOpenSingleFile,
                    onOpenCatalog = { onOpenCatalog(false) },
                )
            }
        } else {
            AnimatedContent(
                targetState = viewMode,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(180)) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )) togetherWith fadeOut(animationSpec = tween(130))
                },
                label = "view_mode",
            ) { mode ->
                when (mode) {
                    RomViewMode.GRID -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 104.dp),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = if (showAlphabetBar) 28.dp else 16.dp,
                                top = 4.dp,
                                bottom = 28.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp),
                        ) {
                            items(roms, key = { it.uriString }) { rom ->
                                val upd = gameUpdatesMap[rom.uriString]
                                RomGridCard(
                                    rom = rom,
                                    boxArtPath = boxArtMap[rom.uriString],
                                    installedMeta = installedMetaByUri[rom.uriString],
                                    hasRaAchievements = rom.md5.lowercase() in confirmedRaHashes,
                                    gameUpdate = upd,
                                    onSgwBadgeClick = upd?.let { cand -> { onUpdateRomFromSgw(cand) } },
                                    onClick = { onLaunchRom(rom) },
                                    onLongPress = { onLongPressRom(rom) },
                                )
                            }
                        }
                    }
                    RomViewMode.LIST -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 4.dp,
                                end = if (showAlphabetBar) 28.dp else 4.dp,
                                top = 4.dp,
                                bottom = 28.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            items(roms, key = { it.uriString }) { rom ->
                                val upd = gameUpdatesMap[rom.uriString]
                                RomListRow(
                                    rom = rom,
                                    boxArtPath = boxArtMap[rom.uriString],
                                    installedMeta = installedMetaByUri[rom.uriString],
                                    hasRaAchievements = rom.md5.lowercase() in confirmedRaHashes,
                                    gameUpdate = upd,
                                    onSgwBadgeClick = upd?.let { cand -> { onUpdateRomFromSgw(cand) } },
                                    onClick = { onLaunchRom(rom) },
                                    onLongPress = { onLongPressRom(rom) },
                                    onOpenDetails = { onLongPressRom(rom) },
                                )
                            }
                        }
                    }
                }
            }
        }

        PullRefreshIndicator(
            refreshing = isScanning,
            state = refreshState,
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundColor = colors.surface,
            contentColor = colors.red,
        )

        if (showAlphabetBar) {
            val activeFirstVis by remember(viewMode) {
                derivedStateOf {
                    when (viewMode) {
                        RomViewMode.GRID -> gridState.firstVisibleItemIndex
                        RomViewMode.LIST -> listState.firstVisibleItemIndex
                    }
                }
            }
            val activeLetter by remember(alphabetIndex, viewMode) {
                derivedStateOf { letterForIndex(alphabetIndex, activeFirstVis) }
            }
            AlphabetIndexBar(
                alphabetIndex = alphabetIndex,
                activeLetter = activeLetter,
                onLetterTouched = { idx, _ -> onJumpToIndex(idx) },
                onHoverCharChanged = { activeHoverChar = it },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 8.dp, bottom = 12.dp, end = 2.dp),
            )
        }

        activeHoverChar?.let { ch ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(96.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(colors.red),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ch.toString(),
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
internal fun Pulse() {
    val transition = rememberInfiniteTransition(label = "pulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Restart),
        label = "phase",
    )
    Box(Modifier.size(8.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(8.dp)
                .scale(1f + phase * 1.6f)
                .alpha(0.75f * (1f - phase))
                .clip(CircleShape)
                .background(watermelon.green),
        )
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(watermelon.green),
        )
    }
}

@Composable
internal fun WatermelonLibraryHeader(
    searchOpen: Boolean,
    searchQuery: String,
    sgwUpdateCount: Int,
    @Suppress("UNUSED_PARAMETER") hasAppUpdate: Boolean,
    hasNearbyRooms: Boolean = false,
    onSearchOpenChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSingleRom: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onAddFolder: () -> Unit,
    onRefresh: () -> Unit,
    onCheckUpdates: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenAppUpdateDialog: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSgwStore: (Boolean) -> Unit,
    onOpenMultiplayer: () -> Unit,
    onLaunchRandomRom: () -> Unit,
    onShowPlayerStats: () -> Unit,
    onReportProblem: () -> Unit,
    tvBgEnabled: Boolean = false,
) {
    val colors = watermelon
    var overflowOpen by remember { mutableStateOf(false) }
    var showFullExitConfirm by remember { mutableStateOf(false) }
    val hostActivity = LocalContext.current as? Activity
    val searchFocusRequester = remember { FocusRequester() }

    BackHandler(enabled = searchOpen) {
        onSearchOpenChange(false)
    }

    Column(modifier = Modifier.fillMaxWidth().background(if (tvBgEnabled) Color.Transparent else colors.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (searchOpen) {
                IconButton(
                    onClick = { onSearchOpenChange(false) },
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.text2, modifier = Modifier.size(20.dp))
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = colors.text, fontSize = 15.sp),
                    cursorBrush = SolidColor(colors.red),
                    decorationBox = { innerTextField ->
                        Box {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.hint_search_roms),
                                    color = colors.text3,
                                    fontSize = 15.sp,
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .focusRequester(searchFocusRequester),
                )
                LaunchedEffect(Unit) {
                    runCatching { searchFocusRequester.requestFocus() }
                }
                IconButton(
                    onClick = {
                        if (searchQuery.isNotEmpty()) {
                            onSearchQueryChange("")
                        } else {
                            onSearchOpenChange(false)
                        }
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = colors.text2, modifier = Modifier.size(18.dp))
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    WatermelonMark(height = 22.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = colors.text, fontWeight = FontWeight.Bold)) {
                                append("STORM ")
                            }
                            withStyle(
                                SpanStyle(
                                    color = Color(0xFF00E5FF),
                                    fontWeight = FontWeight.Bold,
                                ),
                            ) {
                                append("GRAFX")
                            }
                        },
                        fontFamily = SpaceGrotesk,
                        fontSize = 15.5.sp,
                        letterSpacing = (-0.3).sp,
                        softWrap = false,
                        maxLines = 1,
                    )
                }

                Spacer(Modifier.weight(1f))

                // 1. Multiplayer (DS Order #1)
                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    IconButton(onClick = onOpenMultiplayer, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = stringResource(R.string.set_multiplayer_title),
                            tint = if (hasNearbyRooms) colors.green else colors.text2,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (hasNearbyRooms) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 5.dp),
                        ) {
                            Pulse()
                        }
                    }
                }

                // 2. STORM GAMES WORLD (DS Order #2)
                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    IconButton(onClick = { onOpenSgwStore(sgwUpdateCount > 0) }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = stringResource(R.string.sgw_store_title),
                            tint = if (sgwUpdateCount > 0) colors.green else colors.text2,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    if (sgwUpdateCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 3.dp)
                                .clip(CircleShape)
                                .background(colors.red)
                                .padding(horizontal = 4.dp, vertical = 0.5.dp),
                        ) {
                            Text(
                                text = sgwUpdateCount.coerceAtMost(99).toString(),
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // 3. Search (DS Order #3)
                IconButton(onClick = { onSearchOpenChange(true) }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.hint_search_roms), tint = colors.text2, modifier = Modifier.size(19.dp))
                }

                // 4. Overflow (top duplicate view-mode toggle removed - view toggle stays in LibrarySectionHeader)
                Box {
                    IconButton(onClick = { overflowOpen = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options), tint = colors.text2, modifier = Modifier.size(19.dp))
                    }
                    DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                        StormPopupImmersiveEffect()
                        DropdownMenuItem(onClick = { overflowOpen = false; onOpenSingleRom() }) {
                            Text(stringResource(R.string.open_rom_file))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onLaunchRandomRom() }) {
                            Text(stringResource(R.string.menu_random_rom))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onRefresh() }) {
                            Text(stringResource(R.string.action_refresh_rom_list))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onCheckUpdates() }) {
                            Text(stringResource(R.string.check_updates))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onOpenSgwStore(false) }) {
                            Text(stringResource(R.string.sgw_store_title))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onShowPlayerStats() }) {
                            Text(stringResource(R.string.menu_player_stats))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onReportProblem() }) {
                            Text(stringResource(R.string.menu_report_problem))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; showFullExitConfirm = true }) {
                            Text(stringResource(R.string.pause_exit), color = colors.red)
                        }
                    }
                }

                // 6. Settings (DS Order #6)
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.Tune, contentDescription = stringResource(R.string.settings), tint = colors.text2, modifier = Modifier.size(19.dp))
                }

                val tvContext = LocalContext.current
                val isTvDevice = remember(tvContext) { com.stormgrafx.emulator.ui.common.StormTvMode.isTv(tvContext) }
                if (isTvDevice) {
                    val exitBtnSrc = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = { showFullExitConfirm = true },
                        interactionSource = exitBtnSrc,
                        modifier = Modifier.size(40.dp).stormTvFocusRing(exitBtnSrc, CircleShape),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = stringResource(R.string.pause_exit),
                            tint = colors.red,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (showFullExitConfirm) {
                    StormModalDialog(onDismissRequest = { showFullExitConfirm = false }, maxWidth = 380.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.line, RoundedCornerShape(18.dp))
                                .padding(20.dp),
                        ) {
                            Text(stringResource(R.string.pause_exit), color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.pause_exit) + "?", color = colors.text2, fontSize = 14.sp)
                            Spacer(Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                val noSrc = remember { MutableInteractionSource() }
                                TextButton(onClick = { showFullExitConfirm = false }, interactionSource = noSrc, modifier = Modifier.stormTvFocusRing(noSrc, RoundedCornerShape(10.dp))) {
                                    Text(stringResource(R.string.cancel), color = colors.text)
                                }
                                val yesSrc = remember { MutableInteractionSource() }
                                TextButton(onClick = { showFullExitConfirm = false; hostActivity?.finishAffinity(); Process.killProcess(Process.myPid()) }, interactionSource = yesSrc, modifier = Modifier.stormTvFocusRing(yesSrc, RoundedCornerShape(10.dp))) {
                                    Text(stringResource(R.string.pause_exit), color = colors.red, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

@Composable
internal fun WatermelonChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedBg: Color = watermelon.red,
    unselectedBorderColor: Color? = null,
    fontSize: TextUnit = 11.5.sp,
    cornerRadius: Dp = 20.dp,
    horizontalPadding: Dp = 14.dp,
    verticalPadding: Dp = 7.dp,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "chip_press",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) selectedBg else if (colors.isDark) colors.surface2 else colors.surface3,
        label = "chip_bg",
    )
    val selectedContentColor = if (selectedBg.luminance() > 0.5f) Color(0xFF05060A) else Color.White
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(bgColor)
            .let { if (!selected && unselectedBorderColor != null && !isFocused) it.border(0.8.dp, unselectedBorderColor, shape) else it }
            .let { if (isFocused) it.border(1.dp, colors.red, shape) else it }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (selected) selectedContentColor else colors.text2,
            fontFamily = SpaceGrotesk,
            fontSize = fontSize,
            lineHeight = fontSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
        )
    }
}
