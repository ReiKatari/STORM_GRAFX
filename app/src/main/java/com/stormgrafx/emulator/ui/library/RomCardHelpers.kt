package com.stormgrafx.emulator.ui.library

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.model.RomModTagExtractor
import com.stormgrafx.emulator.sgw.SgwInstalledMeta
import com.stormgrafx.emulator.sgw.SgwUpdateCandidate
import com.stormgrafx.emulator.sgw.SgwUpdateReason
import com.stormgrafx.emulator.sgw.SgwVersionMatcher
import com.stormgrafx.emulator.ui.common.StormBoxArtAspectRatio
import com.stormgrafx.emulator.ui.common.StormColorPill
import com.stormgrafx.emulator.ui.common.StormCoverModPill
import com.stormgrafx.emulator.ui.common.StormCoverPlatformPill
import com.stormgrafx.emulator.ui.common.platformCoverPillColor
import com.stormgrafx.emulator.ui.common.rememberStormPillPalette
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonColors
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import ru.stormgames.grafx.NativeCore
import java.io.File
import java.util.Locale
import kotlin.math.absoluteValue


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RomListRow(
    rom: RomEntry,
    boxArtPath: String?,
    installedMeta: SgwInstalledMeta? = null,
    hasRaAchievements: Boolean = false,
    gameUpdate: SgwUpdateCandidate? = null,
    onSgwBadgeClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onOpenDetails: () -> Unit = onLongPress,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val pills = rememberStormPillPalette()
    val context = LocalContext.current
    val cfg = GrafxPrefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    val (regFlag, regCode) = remember(rom.gameCode, rom.fileName, rom.region) { resolveRomRegionBadge(rom) }
    val isTranslated = remember(rom.fileName, rom.isCloudSgw, rom.sgwHasTranslation, installedMeta) {
        SgwVersionMatcher.hasTranslationMarker(rom.fileName) ||
            installedMeta?.isRussian == true ||
            (rom.isCloudSgw && rom.sgwHasTranslation)
    }
    val versionSplit = remember(rom.fileName, rom.isCloudSgw, rom.sgwVersion, installedMeta) {
        val base = resolveRomBaseAndTranslationVersions(rom, installedMeta)
        if (rom.isCloudSgw && rom.sgwVersion.isNotBlank()) {
            base.copy(
                baseVersion = rom.sgwVersion.takeIf { !rom.sgwHasTranslation } ?: base.baseVersion,
                translationVersion = rom.sgwVersion.takeIf { rom.sgwHasTranslation } ?: base.translationVersion,
            )
        } else {
            base
        }
    }
    val baseVersionLabel = versionSplit.baseVersion
    val transVersionLabel = versionSplit.translationVersion
    val modLabel = remember(rom.fileName, rom.displayTitle, rom.internalTitle) {
        RomModTagExtractor.primaryModTag(rom)
    }
    val discBadge = remember(rom.fileName, rom.displayTitle, rom.internalTitle) {
        resolveRomDiscBadge(rom.fileName, rom.displayTitle, rom.internalTitle)
    }
    val hwTags = remember(rom.platform, rom.hwFlags, discBadge) {
        buildList {
            if (discBadge != null) add(discBadge)
            if (rom.hasCdAudio) add("CD")
            if (rom.hasSixButton) add("6-BTN")
            if (rom.requiresBios) add("BIOS")
            if (rom.consoleSystem.isComputer) add("KBD")
        }
    }

    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)
    val playTime = remember(rom.totalPlaySeconds, hoursUnit, minutesUnit) {
        formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit)
    }
    val showUpdateBadge = gameUpdate != null && gameUpdate.updateReason != SgwUpdateReason.RUSSIAN_TRANSLATION_AVAILABLE
    val subtitle = remember(rom.gameCode, rom.isCloudSgw, rom.sgwTranslator, installedMeta?.translatorTeam, hwTags, cfg.showHardwareBadges) {
        listOfNotNull(
            if (rom.isCloudSgw) "SGW" else null,
            rom.gameCode.takeIf { it.isNotBlank() },
            (installedMeta?.translatorTeam ?: rom.sgwTranslator).takeIf { it.isNotBlank() },
            hwTags.takeIf { cfg.showHardwareBadges && it.isNotEmpty() }?.joinToString(" · "),
        ).joinToString(" · ")
    }

    val cardStyle by AppThemeManager.cardStyleState
    val cardCorner = when (cardStyle) {
        "3d_boxart" -> 4.dp
        "flat_minimal" -> 0.dp
        else -> 8.dp
    }
    val shape = RoundedCornerShape(cardCorner)
    val cardBorderWidth = when (cardStyle) {
        "3d_boxart" -> 1.2.dp
        "flat_minimal" -> 0.5.dp
        else -> 0.75.dp
    }
    val cardBorderColor = if (cardStyle == "3d_boxart") Color.White.copy(alpha = 0.22f) else colors.line
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "list_row_press",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .padding(horizontal = 10.dp, vertical = 2.5.dp)
            .clip(shape)
            .background(colors.surface)
            .border(cardBorderWidth, cardBorderColor, shape)
            .then(if (focused) Modifier.border(2.5.dp, colors.red, shape) else Modifier)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongPress,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 10.dp,
                    end = 10.dp,
                    top = if (showUpdateBadge) 15.dp else 7.dp,
                    bottom = 7.dp,
                ),
        ) {
            // 1. Box Art with Platform Pill, Favorite Star & MOD Pill (1:1 STORM DS RomListRow)
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .aspectRatio(StormBoxArtAspectRatio)
                    .clip(RoundedCornerShape(7.dp))
                    .background(remember(title) { fallbackGradient(title) }),
                contentAlignment = Alignment.Center,
            ) {
                if (!boxArtPath.isNullOrBlank()) {
                    val imageRequest = remember(boxArtPath) {
                        ImageRequest.Builder(context)
                            .data(File(boxArtPath))
                            .size(240, 240)
                            .allowRgb565(true)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val initials = title.split(' ', '-', ':', '_').filter { it.isNotBlank() }.take(2)
                        .joinToString("") { it.take(1).uppercase() }.ifBlank { rom.platformLabel.take(2) }
                    Text(
                        text = initials,
                        color = Color.White.copy(alpha = 0.22f),
                        fontFamily = SpaceGrotesk,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                ScanlinesOverlay()

                if (rom.isFavorite) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = WatermelonColors.favoriteStar,
                            modifier = Modifier.size(10.dp),
                        )
                    }
                }

                if (modLabel != null) {
                    StormCoverModPill(
                        text = modLabel,
                        compact = true,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 2.dp, end = 2.dp, bottom = 2.dp),
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            // 2. Title & Subtitle (3-line title, 1-line subtitle)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 13.5.sp,
                    lineHeight = 17.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.text3,
                        fontFamily = Manrope,
                        fontSize = 11.5.sp,
                        lineHeight = 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            // 3. Right Badges stacked: RA + Cyan Version -> Blue Region + RUS -> Mono Playtime (1:1 STORM DS)
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (rom.isCloudSgw || (cfg.showRaBadge && hasRaAchievements) || !baseVersionLabel.isNullOrBlank() || !transVersionLabel.isNullOrBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (rom.isCloudSgw) {
                            StormColorPill(
                                text = "SGW",
                                bg = pills.emeraldBg,
                                textColor = pills.emeraldText,
                                fontSize = 8.5.sp,
                                mono = true,
                                horizontalPadding = 5.dp,
                                verticalPadding = 1.5.dp,
                            )
                        }
                        if (cfg.showRaBadge && hasRaAchievements) {
                            RaTrophyBadge(fontSize = 7.5.sp, iconSize = 9.dp)
                        }
                        if (!baseVersionLabel.isNullOrBlank()) {
                            StormColorPill(
                                text = if (!transVersionLabel.isNullOrBlank()) {
                                    stringResource(R.string.rom_ver_base_fmt, baseVersionLabel)
                                } else {
                                    baseVersionLabel
                                },
                                bg = pills.cyanBg,
                                textColor = pills.cyanText,
                                fontSize = 8.5.sp,
                                mono = true,
                                horizontalPadding = 5.dp,
                                verticalPadding = 1.5.dp,
                            )
                        }
                        if (!transVersionLabel.isNullOrBlank()) {
                            StormColorPill(
                                text = stringResource(R.string.rom_ver_translation_fmt, transVersionLabel),
                                bg = pills.emeraldBg,
                                textColor = pills.emeraldText,
                                fontSize = 8.5.sp,
                                mono = true,
                                horizontalPadding = 5.dp,
                                verticalPadding = 1.5.dp,
                            )
                        }
                    }
                }
                if (cfg.showRegionBadge || (isTranslated && modLabel == null)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (cfg.showRegionBadge) {
                            StormColorPill(
                                text = "$regFlag ${localizedRegionLabel(regCode)}",
                                bg = pills.blueBg,
                                textColor = pills.blueText,
                                fontSize = 8.5.sp,
                                horizontalPadding = 5.dp,
                                verticalPadding = 1.5.dp,
                            )
                        }
                        if (isTranslated && modLabel == null) {
                            StormColorPill(
                                text = stringResource(R.string.sgw_badge_rus),
                                bg = pills.emeraldBg,
                                textColor = pills.emeraldText,
                                fontSize = 8.5.sp,
                                horizontalPadding = 5.dp,
                                verticalPadding = 1.5.dp,
                            )
                        }
                    }
                }
                if (playTime.isNotBlank()) {
                    Text(
                        text = playTime,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
            }

            // 4. MoreVert -> opens RomContextMenu (1:1 STORM DS)
            IconButton(
                onClick = onOpenDetails,
                modifier = Modifier
                    .size(34.dp)
                    .padding(start = 2.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.more_options),
                    tint = colors.text3,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        // Top-Center Attached Update Tab
        if (showUpdateBadge) {
            val badgeShape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .clip(badgeShape)
                    .background(colors.surface2.copy(alpha = 0.94f))
                    .background(colors.green.copy(alpha = 0.16f))
                    .border(0.85.dp, colors.green.copy(alpha = 0.70f), badgeShape)
                    .let { m -> if (onSgwBadgeClick != null) m.clickable(onClick = onSgwBadgeClick) else m }
                    .padding(horizontal = 8.dp, vertical = 1.5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdateAlt,
                        contentDescription = null,
                        tint = colors.green,
                        modifier = Modifier.size(9.dp),
                    )
                    Text(
                        text = stringResource(R.string.sgw_badge_update),
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 8.5.sp,
                        lineHeight = 10.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
