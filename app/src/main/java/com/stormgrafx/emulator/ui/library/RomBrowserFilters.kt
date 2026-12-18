package com.stormgrafx.emulator.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.ViewList
import com.stormgrafx.emulator.ui.common.StormDropdownOption
import com.stormgrafx.emulator.ui.common.StormIconDropdown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.model.RomFilter
import com.stormgrafx.emulator.model.RomModFilter
import com.stormgrafx.emulator.model.RomModFilterOption
import com.stormgrafx.emulator.model.RomModTagExtractor
import com.stormgrafx.emulator.model.RomSortMode
import com.stormgrafx.emulator.model.RomViewMode
import com.stormgrafx.emulator.ui.common.StormPopupImmersiveEffect
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon

@Composable
internal fun FilterChipsRow(
    selected: RomFilter,
    onFilterSelected: (RomFilter) -> Unit,
    modifier: Modifier = Modifier,
    hasActiveModFilter: Boolean = false,
    modSelected: RomModFilter = RomModFilter.NONE,
    totalModCount: Int = 0,
    modOptions: List<RomModFilterOption> = emptyList(),
    onModFilterSelected: (RomModFilter) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
) {
    val categoryItems = remember {
        listOf(
            RomFilter.ALL,
            RomFilter.FAVORITES,
            RomFilter.RECENTLY_PLAYED,
            RomFilter.UNPLAYED,
            RomFilter.HAS_SAVES,
            RomFilter.RUS_TRANSLATIONS,
            RomFilter.RETRO_ACHIEVEMENTS,
        )
    }
    val platformItems = remember {
        listOf(
            RomFilter.TG16,
            RomFilter.PC_ENGINE,
            RomFilter.SGFX,
            RomFilter.TGCD,
            RomFilter.PC_ENGINE_CD,
            RomFilter.TURBOEXPRESS,
            RomFilter.PCFX,
            RomFilter.PC6001,
            RomFilter.PC6601,
            RomFilter.PC8001,
            RomFilter.PC8801,
            RomFilter.PC9801,
            RomFilter.PC9821,
        )
    }

    @Composable
    fun categoryLabel(filter: RomFilter): String = when (filter) {
        RomFilter.ALL -> stringResource(R.string.library_all_games)
        RomFilter.FAVORITES -> stringResource(R.string.filter_favorites)
        RomFilter.RECENTLY_PLAYED -> stringResource(R.string.library_filter_recent)
        RomFilter.UNPLAYED -> stringResource(R.string.library_filter_unplayed)
        RomFilter.HAS_SAVES -> stringResource(R.string.library_filter_has_saves)
        RomFilter.RUS_TRANSLATIONS -> stringResource(R.string.library_filter_rus)
        RomFilter.RETRO_ACHIEVEMENTS -> stringResource(R.string.library_filter_ra)
        else -> stringResource(R.string.library_all_games)
    }

    @Composable
    fun platformLabel(filter: RomFilter?): String = when (filter) {
        null -> stringResource(R.string.lib_platform_all)
        RomFilter.TG16 -> ConsoleSystem.TG16.fullName
        RomFilter.PC_ENGINE -> ConsoleSystem.PC_ENGINE.fullName
        RomFilter.TURBOEXPRESS -> ConsoleSystem.TURBOEXPRESS.fullName
        RomFilter.TGCD -> ConsoleSystem.TGCD.fullName
        RomFilter.PC_ENGINE_CD -> ConsoleSystem.PC_ENGINE_CD.fullName
        RomFilter.SGFX -> ConsoleSystem.SGFX.fullName
        RomFilter.PCFX -> ConsoleSystem.PCFX.fullName
        RomFilter.PC6001 -> ConsoleSystem.PC6001.fullName
        RomFilter.PC6601 -> ConsoleSystem.PC6601.fullName
        RomFilter.PC8001 -> ConsoleSystem.PC8001.fullName
        RomFilter.PC8801 -> ConsoleSystem.PC8801.fullName
        RomFilter.PC9801 -> ConsoleSystem.PC9801.fullName
        RomFilter.PC9821 -> ConsoleSystem.PC9821.fullName
        else -> stringResource(R.string.lib_platform_all)
    }

    @DrawableRes
    fun categoryIcon(filter: RomFilter): Int = when (filter) {
        RomFilter.ALL -> R.drawable.ic_cat_all_games
        RomFilter.FAVORITES -> R.drawable.ic_cat_favorites
        RomFilter.RECENTLY_PLAYED -> R.drawable.ic_cat_recent
        RomFilter.UNPLAYED -> R.drawable.ic_cat_unplayed
        RomFilter.HAS_SAVES -> R.drawable.ic_cat_saves
        RomFilter.RUS_TRANSLATIONS -> R.drawable.ic_cat_translations
        RomFilter.RETRO_ACHIEVEMENTS -> R.drawable.ic_cat_achievements
        else -> R.drawable.ic_cat_all_games
    }

    @DrawableRes
    fun platformIcon(filter: RomFilter?): Int = when (filter) {
        null -> R.drawable.ic_plat_all
        RomFilter.TG16 -> R.drawable.ic_plat_tg16
        RomFilter.PC_ENGINE -> R.drawable.ic_plat_pc_engine
        RomFilter.TURBOEXPRESS -> R.drawable.ic_plat_turboexpress
        RomFilter.TGCD -> R.drawable.ic_plat_tgcd
        RomFilter.PC_ENGINE_CD -> R.drawable.ic_plat_pce_cd
        RomFilter.SGFX -> R.drawable.ic_plat_supergrafx
        RomFilter.PCFX -> R.drawable.ic_plat_pcfx
        RomFilter.PC6001 -> R.drawable.ic_plat_pc6001
        RomFilter.PC6601 -> R.drawable.ic_plat_pc6601
        RomFilter.PC8001 -> R.drawable.ic_plat_pc8001
        RomFilter.PC8801 -> R.drawable.ic_plat_pc8801
        RomFilter.PC9801 -> R.drawable.ic_plat_pc9801
        RomFilter.PC9821 -> R.drawable.ic_plat_pc9821
        else -> R.drawable.ic_plat_all
    }

    val isPlatformSelected = selected in platformItems
    val activeCategory = if (selected in categoryItems) selected else RomFilter.ALL
    val activePlatform = if (isPlatformSelected) selected else null
    val categoryHighlighted = activeCategory != RomFilter.ALL && !hasActiveModFilter
    val platformHighlighted = isPlatformSelected
    val accentColor = Color(AppThemeManager.getAccentColor())
    val colors = watermelon

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StormFilterDropdownBox(
            label = categoryLabel(activeCategory),
            selectedIconRes = categoryIcon(activeCategory),
            highlighted = categoryHighlighted,
            accentColor = accentColor,
            options = categoryItems.map { Triple(it, categoryLabel(it), categoryIcon(it)) },
            selectedKey = activeCategory,
            onSelect = { onFilterSelected(it) },
            iconOnly = true,
            modifier = Modifier.weight(1f),
        )
        StormFilterDropdownBox(
            label = if (activePlatform != null) {
                stringResource(R.string.lib_platform_fmt, platformLabel(activePlatform))
            } else {
                platformLabel(null)
            },
            selectedIconRes = platformIcon(activePlatform),
            highlighted = platformHighlighted,
            accentColor = accentColor,
            options = listOf(Triple(null, platformLabel(null), R.drawable.ic_plat_all)) +
                platformItems.map { Triple(it, platformLabel(it), platformIcon(it)) },
            selectedKey = activePlatform,
            onSelect = { onFilterSelected(it ?: RomFilter.ALL) },
            iconOnly = true,
            modifier = Modifier.weight(1f),
        )
        if (modOptions.isNotEmpty()) {
            val allModsLabel = stringResource(R.string.rom_filter_mods_all)
            val modDropdownOptions = buildList {
                add(Triple<RomModFilter, String, Int>(RomModFilter.NONE, "$allModsLabel ($totalModCount)", R.drawable.ic_mod_all))
                modOptions.forEach { opt ->
                    add(Triple<RomModFilter, String, Int>(RomModFilter.SPECIFIC(opt.tag), "${opt.tag} (${opt.count})", modTagIconRes(opt.tag)))
                }
            }
            val activeModKey: RomModFilter = when (modSelected) {
                is RomModFilter.SPECIFIC -> modOptions.firstOrNull { it.tag.equals(modSelected.tag, ignoreCase = true) }?.let { RomModFilter.SPECIFIC(it.tag) } ?: RomModFilter.NONE
                else -> RomModFilter.NONE
            }
            val activeModTriple = modDropdownOptions.firstOrNull { it.first == activeModKey } ?: modDropdownOptions.first()
            StormFilterDropdownBox(
                label = activeModTriple.second,
                selectedIconRes = activeModTriple.third,
                highlighted = activeModKey != RomModFilter.NONE,
                accentColor = colors.green,
                options = modDropdownOptions,
                selectedKey = activeModKey,
                onSelect = { chosen -> if (chosen != modSelected) onModFilterSelected(chosen) },
                iconOnly = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun <T> StormFilterDropdownBox(
    label: String,
    @DrawableRes selectedIconRes: Int,
    highlighted: Boolean,
    accentColor: Color,
    options: List<Triple<T, String, Int>>,
    selectedKey: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    iconOnly: Boolean = false,
) {
    val colors = watermelon
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val shape = RoundedCornerShape(12.dp)
    val bgColor = when {
        highlighted -> accentColor.copy(alpha = if (colors.isDark) 0.16f else 0.14f)
        isHovered -> colors.surface3
        colors.isDark -> colors.surface2
        else -> colors.surface3
    }
    val borderColor = when {
        isFocused -> Color(0xFF00E5FF)
        isHovered -> Color(0x6600E5FF)
        highlighted -> accentColor
        else -> colors.line
    }
    val borderWidth = when {
        isFocused -> 2.dp
        isHovered -> 1.5.dp
        highlighted -> 1.25.dp
        else -> 0.85.dp
    }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(shape)
                .background(bgColor)
                .border(borderWidth, borderColor, shape)
                .hoverable(interactionSource = interactionSource)
                .clickable(interactionSource = interactionSource, indication = null) { expanded = true }
                .padding(horizontal = if (iconOnly) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (iconOnly) Arrangement.Center else Arrangement.SpaceBetween,
        ) {
            Image(
                painter = painterResource(selectedIconRes),
                contentDescription = if (iconOnly) label else null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(if (iconOnly) 24.dp else 20.dp),
            )
            if (iconOnly) {
                Spacer(Modifier.width(4.dp))
            } else {
                Spacer(Modifier.width(7.dp))
                Text(
                    text = label,
                    color = if (highlighted) accentColor else colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 4.dp),
                )
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = if (highlighted) accentColor else colors.text2,
                modifier = Modifier
                    .size(if (iconOnly) 16.dp else 18.dp)
                    .graphicsLayer { rotationZ = if (expanded) 180f else 0f },
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(colors.surface)
                .heightIn(max = 360.dp),
        ) {
            StormPopupImmersiveEffect()
            options.forEach { (key, optionLabel, optionIconRes) ->
                val isSelected = key == selectedKey
                DropdownMenuItem(
                    onClick = {
                        expanded = false
                        onSelect(key)
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Image(
                            painter = painterResource(optionIconRes),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = optionLabel,
                            color = if (isSelected) accentColor else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}


@androidx.annotation.DrawableRes
internal fun modTagIconRes(tag: String?): Int {
    val norm = tag?.trim()?.uppercase(java.util.Locale.ROOT)?.replace(Regex("""[\s_\-]+"""), " ").orEmpty()
    if (norm.isEmpty()) return R.drawable.ic_mod_all
    val isMachine = Regex("""\bM\.?(?:\s|$)""").containsMatchIn(norm) || "MACHINE" in norm || "AUTO" in norm
    val isVoice = "VOICE" in norm || ("DUB" in norm && "UNDUB" !in norm)
    return when {
        "UNDUB" in norm -> R.drawable.ic_mod_undub
        "60FPS" in norm || "60 FPS" in norm || "WIDESCREEN" in norm || "16:9" in norm || "FPS" in norm -> R.drawable.ic_mod_60fps
        ("RUS" in norm || "RU " in norm || norm.endsWith(" RU")) && isVoice -> R.drawable.ic_mod_rus_voice
        ("ENG" in norm || "EN " in norm || norm.endsWith(" EN")) && isVoice -> R.drawable.ic_mod_eng_voice
        ("RUS" in norm || "RU " in norm || norm.endsWith(" RU")) && isMachine -> R.drawable.ic_mod_m_rus
        ("RUS" in norm || "RU " in norm || norm.endsWith(" RU")) -> R.drawable.ic_mod_rus
        ("ENG" in norm || "EN " in norm || norm.endsWith(" EN")) && isMachine -> R.drawable.ic_mod_m_eng
        ("ENG" in norm || "EN " in norm || norm.endsWith(" EN")) -> R.drawable.ic_mod_eng
        else -> R.drawable.ic_mod_other
    }
}

@Composable
internal fun ModFilterChipsRow(
    selected: RomModFilter,
    totalModCount: Int,
    options: List<RomModFilterOption>,
    onModFilterSelected: (RomModFilter) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp),
) {
    if (options.isEmpty()) return
    val colors = watermelon
    val allModsLabel = stringResource(R.string.rom_filter_mods_all)
    val dropdownOptions = buildList {
        add(Triple<RomModFilter, String, Int>(RomModFilter.NONE, "$allModsLabel ($totalModCount)", R.drawable.ic_mod_all))
        options.forEach { opt ->
            add(Triple<RomModFilter, String, Int>(RomModFilter.SPECIFIC(opt.tag), "${opt.tag} (${opt.count})", modTagIconRes(opt.tag)))
        }
    }
    val activeKey: RomModFilter = when (selected) {
        is RomModFilter.SPECIFIC -> options.firstOrNull { it.tag.equals(selected.tag, ignoreCase = true) }?.let { RomModFilter.SPECIFIC(it.tag) } ?: RomModFilter.NONE
        else -> RomModFilter.NONE
    }
    val activeTriple = dropdownOptions.firstOrNull { it.first == activeKey } ?: dropdownOptions.first()
    Row(
        modifier = modifier.fillMaxWidth().padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StormFilterDropdownBox(
            label = activeTriple.second,
            selectedIconRes = activeTriple.third,
            highlighted = activeKey != RomModFilter.NONE,
            accentColor = colors.green,
            options = dropdownOptions,
            selectedKey = activeKey,
            onSelect = { chosen -> if (chosen != selected) onModFilterSelected(chosen) },
            modifier = Modifier.fillMaxWidth(0.58f),
        )
    }
}

@Composable
internal fun LibrarySectionHeader(
    title: String,
    sortMode: RomSortMode,
    sortAscending: Boolean,
    gamesCount: Int,
    viewMode: RomViewMode,
    onToggleViewMode: () -> Unit,
    onSortSelected: (RomSortMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.library_sort_label),
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 104.dp),
        )
        Spacer(Modifier.width(8.dp))
        val arrow = if (sortAscending) " ↑" else " ↓"
        val sortOptions = listOf(
            StormDropdownOption(
                key = RomSortMode.TITLE,
                label = "A-Z" + if (sortMode == RomSortMode.TITLE) arrow else "",
                iconRes = R.drawable.ic_sort_az,
            ),
            StormDropdownOption(
                key = RomSortMode.RECENT,
                label = stringResource(R.string.library_sort_recent_chip) + if (sortMode == RomSortMode.RECENT) arrow else "",
                iconRes = R.drawable.ic_sort_recent,
            ),
            StormDropdownOption(
                key = RomSortMode.PLAY_TIME,
                label = stringResource(R.string.library_sort_most_played_chip) + if (sortMode == RomSortMode.PLAY_TIME) arrow else "",
                iconRes = R.drawable.ic_sort_most_played,
            ),
            StormDropdownOption(
                key = RomSortMode.PLATFORM,
                label = stringResource(R.string.library_sort_platform_chip) + if (sortMode == RomSortMode.PLATFORM) arrow else "",
                iconRes = R.drawable.ic_sort_platform,
            ),
        )
        val activeSortOpt = sortOptions.firstOrNull { it.key == sortMode } ?: sortOptions.first()
        StormIconDropdown(
            selectedKey = sortMode,
            options = sortOptions,
            triggerLabel = activeSortOpt.label,
            triggerIconRes = activeSortOpt.iconRes,
            triggerVectorIcon = activeSortOpt.vectorIcon,
            accentColor = colors.green,
            onSelect = onSortSelected,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.library_games_count, gamesCount),
            color = colors.text3,
            fontFamily = WatermelonMono,
            fontSize = 10.sp,
            maxLines = 1,
        )
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                .clickable(onClick = onToggleViewMode),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (viewMode == RomViewMode.GRID) Icons.Filled.ViewList else Icons.Filled.GridView,
                contentDescription = stringResource(R.string.rom_view_toggle),
                tint = colors.green,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
internal fun ContinuePlayingShelf(
    roms: List<RomEntry>,
    boxArtMap: Map<String, String>,
    quickResumeHasSave: Boolean = false,
    quickResumeSaveTimestampMs: Long? = null,
    onRomClicked: (RomEntry) -> Unit,
    onRomLongPressed: (RomEntry) -> Unit,
    horizontalPadding: Dp = 16.dp,
) {
    if (roms.isEmpty()) return
    val colors = watermelon
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    var isCollapsed by remember { mutableStateOf(prefs.getBoolean("continue_playing_shelf_collapsed", false)) }

    Column(modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    val next = !isCollapsed
                    isCollapsed = next
                    prefs.edit().putBoolean("continue_playing_shelf_collapsed", next).apply()
                }
                .padding(start = horizontalPadding, end = horizontalPadding, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.library_continue_playing),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = roms.size.toString(),
                        color = colors.text3,
                        fontSize = 11.sp,
                        fontFamily = WatermelonMono,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isCollapsed) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                    contentDescription = stringResource(if (isCollapsed) R.string.v870_action_expand else R.string.v870_action_collapse),
                    tint = colors.text2,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = !isCollapsed,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val topRom = roms.firstOrNull()
                if (topRom != null) {
                    QuickResumeBannerCard(
                        rom = topRom,
                        boxArtPath = boxArtMap[topRom.uriString],
                        hasQuickSave = quickResumeHasSave,
                        quickSaveTimestampMs = quickResumeSaveTimestampMs,
                        onQuickResume = { onRomClicked(topRom) },
                        onLongPress = { onRomLongPressed(topRom) },
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(roms, key = { it.uriString }) { rom ->
                        ContinuePlayingCard(
                            rom = rom,
                            boxArtPath = boxArtMap[rom.uriString],
                            onClick = { onRomClicked(rom) },
                            onLongPress = { onRomLongPressed(rom) },
                        )
                    }
                }
            }
        }
    }
}
