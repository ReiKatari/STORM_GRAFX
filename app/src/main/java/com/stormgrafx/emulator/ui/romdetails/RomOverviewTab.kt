package com.stormgrafx.emulator.ui.romdetails

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.sgw.SgwInstalledMeta
import com.stormgrafx.emulator.ui.common.StormPopupImmersiveEffect
import com.stormgrafx.emulator.ui.common.StormBoxArtAspectRatio
import com.stormgrafx.emulator.ui.common.StormColorPill
import com.stormgrafx.emulator.ui.common.StormCoverPlatformPill
import com.stormgrafx.emulator.ui.common.bouncingClickable
import com.stormgrafx.emulator.ui.common.platformCoverPillColor
import com.stormgrafx.emulator.ui.common.rememberStormPillPalette
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.library.PlatformBadge
import com.stormgrafx.emulator.ui.library.RegionBadge
import com.stormgrafx.emulator.ui.library.fallbackGradient
import com.stormgrafx.emulator.ui.library.formatPlayTime
import com.stormgrafx.emulator.ui.library.resolveRomRegionBadge
import com.stormgrafx.emulator.ui.library.resolveRomVersionLabel
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonColors
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RomDetailsCompactTopBar(
    rom: RomEntry,
    boxArtPath: String?,
    showQuickLaunch: Boolean,
    onLaunchRom: () -> Unit,
    onOpenCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = GrafxPrefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.bg)
            .stormTopSystemBarPadding()
            .stormHorizontalSafePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(remember(title) { fallbackGradient(title) })
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenCover),
                contentAlignment = Alignment.Center,
            ) {
                if (!boxArtPath.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(File(boxArtPath)).size(160, 160).build(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = rom.platformLabel,
                        color = Color.White,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = remember(rom.gameCode, rom.fileExtension) {
                    listOfNotNull(
                        rom.gameCode.takeIf { it.isNotBlank() },
                        rom.fileExtension.takeIf { it != "-" },
                    ).joinToString(" · ").ifBlank { rom.fileName }
                }
                Text(
                    text = subtitle,
                    color = colors.text3,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(8.dp))
            PlatformBadge(platform = rom.platform, label = rom.platformLabel, fontSize = 8.5.sp)

            if (showQuickLaunch) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.red)
                        .bouncingClickable(onClick = onLaunchRom)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(R.string.play).uppercase(),
                            color = Color.White,
                            fontFamily = SpaceGrotesk,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

@Composable
fun RomOverviewTab(
    rom: RomEntry,
    boxArtPath: String?,
    installedMeta: SgwInstalledMeta?,
    hasSaveFile: Boolean,
    isLandscape: Boolean,
    initialFocusRequester: FocusRequester,
    onLaunchRom: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSendSaveFile: () -> Unit,
    onImportSaveFile: () -> Unit,
    onOpenCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isLandscape) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
            ) {
                HeroShowcaseCard(
                    rom = rom,
                    boxArtPath = boxArtPath,
                    installedMeta = installedMeta,
                    onToggleFavorite = onToggleFavorite,
                    onOpenCover = onOpenCover,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OverviewActionDeck(
                    rom = rom,
                    initialFocusRequester = initialFocusRequester,
                    onLaunchRom = onLaunchRom,
                    onToggleFavorite = onToggleFavorite,
                    onSendSaveFile = onSendSaveFile,
                    onImportSaveFile = onImportSaveFile,
                    onOpenCover = onOpenCover,
                )
                RomTechPassportCard(
                    rom = rom,
                    hasSaveFile = hasSaveFile,
                    onOpenCover = onOpenCover,
                )
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            HeroShowcaseCard(
                rom = rom,
                boxArtPath = boxArtPath,
                installedMeta = installedMeta,
                onToggleFavorite = onToggleFavorite,
                onOpenCover = onOpenCover,
            )
            OverviewActionDeck(
                rom = rom,
                initialFocusRequester = initialFocusRequester,
                onLaunchRom = onLaunchRom,
                onToggleFavorite = onToggleFavorite,
                onSendSaveFile = onSendSaveFile,
                onImportSaveFile = onImportSaveFile,
                onOpenCover = onOpenCover,
            )
            RomTechPassportCard(
                rom = rom,
                hasSaveFile = hasSaveFile,
                onOpenCover = onOpenCover,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroShowcaseCard(
    rom: RomEntry,
    boxArtPath: String?,
    installedMeta: SgwInstalledMeta?,
    onToggleFavorite: () -> Unit,
    onOpenCover: () -> Unit,
) {
    val colors = watermelon
    val pills = rememberStormPillPalette()
    val context = LocalContext.current
    val cfg = GrafxPrefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    val (regFlag, regCode) = remember(rom.gameCode, rom.fileName, rom.region) { resolveRomRegionBadge(rom) }
    val versionLabel = remember(rom.fileName, installedMeta) { resolveRomVersionLabel(rom, installedMeta) }
    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)
    val playTime = remember(rom.totalPlaySeconds, hoursUnit, minutesUnit) {
        formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit)
    }
    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    val lastPlayed = remember(rom.lastPlayedEpochMs) {
        if (rom.lastPlayedEpochMs > 0L) dateFormat.format(Date(rom.lastPlayedEpochMs))
        else context.getString(R.string.rom_info_never_played)
    }

    val cardShape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surface)
            .border(1.dp, colors.line, cardShape),
    ) {
        if (!boxArtPath.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(File(boxArtPath)).size(420, 420).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.18f),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.surface.copy(alpha = 0.45f),
                                colors.surface.copy(alpha = 0.88f),
                                colors.surface,
                            )
                        )
                    ),
            )
        }

        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(106.dp)
                        .aspectRatio(StormBoxArtAspectRatio)
                        .shadow(10.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .background(remember(title) { fallbackGradient(title) })
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenCover),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!boxArtPath.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(File(boxArtPath)).size(420, 420).build(),
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = rom.platformLabel,
                            color = Color.White.copy(alpha = 0.5f),
                            fontFamily = SpaceGrotesk,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.Transparent))),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = title,
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = if (rom.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = null,
                                tint = if (rom.isFavorite) WatermelonColors.favoriteStar else colors.text3,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        StormCoverPlatformPill(
                            text = rom.platformLabel,
                            accent = platformCoverPillColor(rom.platform),
                        )
                        RegionBadge(flag = regFlag, code = regCode)
                        if (versionLabel.isNotBlank()) {
                            StormColorPill(
                                text = versionLabel,
                                bg = pills.cyanBg,
                                textColor = pills.cyanText,
                                fontSize = 9.5.sp,
                                mono = true,
                            )
                        }
                        if (installedMeta?.isRussian == true) {
                            StormColorPill(
                                text = stringResource(R.string.sgw_badge_rus),
                                bg = pills.emeraldBg,
                                textColor = pills.emeraldText,
                                fontSize = 9.5.sp,
                            )
                        }
                    }

                    installedMeta?.translatorTeam?.takeIf { it.isNotBlank() }?.let { team ->
                        Text(
                            text = team,
                            color = pills.emeraldText,
                            fontFamily = Manrope,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Text(
                        text = stringResource(R.string.rom_info_last_played_label) + ": " + lastPlayed,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                    )
                    if (playTime.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.rom_info_play_time_label) + ": " + playTime,
                            color = colors.green,
                            fontFamily = WatermelonMono,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewActionDeck(
    rom: RomEntry,
    initialFocusRequester: FocusRequester,
    onLaunchRom: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSendSaveFile: () -> Unit,
    onImportSaveFile: () -> Unit,
    onOpenCover: () -> Unit,
) {
    val colors = watermelon
    var savesExpanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .focusRequester(initialFocusRequester)
                .shadow(10.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(colors.red)
                .bouncingClickable(onClick = onLaunchRom),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                Text(
                    text = stringResource(R.string.play).uppercase(),
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                QuickActionTile(
                    icon = Icons.Filled.Save,
                    label = stringResource(R.string.v870_rom_header_saves_label),
                    onClick = { savesExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownMenu(
                    expanded = savesExpanded,
                    onDismissRequest = { savesExpanded = false },
                ) {
                    StormPopupImmersiveEffect()
                    DropdownMenuItem(onClick = { savesExpanded = false; onSendSaveFile() }) {
                        Icon(Icons.Filled.Share, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.rom_action_send_save_file))
                    }
                    DropdownMenuItem(onClick = { savesExpanded = false; onImportSaveFile() }) {
                        Icon(Icons.Filled.Download, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.rom_action_import_save_file))
                    }
                }
            }

            QuickActionTile(
                icon = Icons.Filled.Image,
                label = stringResource(R.string.v870_rom_header_cover_label),
                onClick = onOpenCover,
                modifier = Modifier.weight(1f),
            )

            QuickActionTile(
                icon = if (rom.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                iconTint = if (rom.isFavorite) WatermelonColors.favoriteStar else colors.text2,
                label = stringResource(R.string.filter_favorites),
                onClick = onToggleFavorite,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = watermelon.green,
) {
    val colors = watermelon
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .bouncingClickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RomTechPassportCard(
    rom: RomEntry,
    hasSaveFile: Boolean,
    onOpenCover: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(true) }

    val formattedSize = if (rom.romSize <= 0L) {
        "-"
    } else {
        val mb = rom.romSize / (1024.0 * 1024.0)
        if (mb >= 1.0) stringResource(R.string.unit_mb_fmt, mb)
        else stringResource(R.string.unit_kb_fmt, rom.romSize / 1024.0)
    }
    val crcHex = remember(rom.crc32) {
        if (rom.crc32 != 0L) rom.crc32.toString(16).uppercase(Locale.ROOT).padStart(8, '0') else "-"
    }
    val hwSummary = remember(rom.platform, rom.hwFlags) {
        buildList {
            if (rom.hasCdAudio) add("CD-ROM")
            if (rom.consoleSystem.isHuCardConsole && !rom.hasCdAudio) add("HuCard")
            if (rom.hasSixButton) add("6-BTN")
            if (rom.requiresBios) add("BIOS")
            if (rom.consoleSystem.isComputer) add("Keyboard")
        }.joinToString(", ")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(colors.green),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.v870_rom_header_passport),
                color = colors.text2,
                fontFamily = SpaceGrotesk,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.text3,
                modifier = Modifier.size(18.dp),
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    RomInfoChip(stringResource(R.string.v870_rom_header_platform), rom.platformLabel, Modifier.weight(1f))
                    RomInfoChip(stringResource(R.string.v870_rom_header_format), rom.fileExtension, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    RomInfoChip(
                        stringResource(R.string.rom_info_game_code_label),
                        rom.gameCode.ifBlank { "-" },
                        Modifier.weight(1f),
                        accentValue = rom.gameCode.isNotBlank(),
                    )
                    RomInfoChip(
                        stringResource(R.string.v870_rom_header_sav_status),
                        stringResource(if (hasSaveFile) R.string.v870_rom_header_sav_found else R.string.v870_rom_header_sav_none),
                        Modifier.weight(1f),
                        accentValue = hasSaveFile,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    RomInfoChip(stringResource(R.string.info_size), formattedSize, Modifier.weight(1f))
                    RomInfoChip("CRC32", crcHex, Modifier.weight(1f))
                }

                PassportTextRow(stringResource(R.string.info_filename), rom.fileName)
                if (hwSummary.isNotBlank()) {
                    PassportTextRow(stringResource(R.string.rom_info_hardware_label), hwSummary)
                }
                if (rom.md5.isNotBlank()) {
                    PassportTextRow("MD5", rom.md5.uppercase(Locale.ROOT), mono = true)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    if (rom.gameCode.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface2)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("GameCode", rom.gameCode))
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.v870_rom_header_gamecode_copied, rom.gameCode),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.v870_rom_header_copy_gamecode),
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenCover)
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.v870_rom_header_view_cover),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RomInfoChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accentValue: Boolean = false,
) {
    val colors = watermelon
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (accentValue) colors.green.copy(alpha = 0.10f) else colors.surface2)
            .border(1.dp, if (accentValue) colors.green.copy(alpha = 0.45f) else colors.line, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label.uppercase(Locale.ROOT),
            color = colors.text3,
            fontFamily = SpaceGrotesk,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = if (accentValue) colors.green else colors.text,
            fontFamily = WatermelonMono,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PassportTextRow(
    label: String,
    value: String,
    mono: Boolean = false,
) {
    val colors = watermelon
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            color = colors.text3,
            fontFamily = SpaceGrotesk,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = value,
            color = colors.text2,
            fontFamily = if (mono) WatermelonMono else Manrope,
            fontSize = if (mono) 10.5.sp else 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
