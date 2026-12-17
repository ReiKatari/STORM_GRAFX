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
fun RomGridCard(
    rom: RomEntry,
    boxArtPath: String?,
    installedMeta: SgwInstalledMeta? = null,
    hasRaAchievements: Boolean = false,
    gameUpdate: SgwUpdateCandidate? = null,
    onSgwBadgeClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = GrafxPrefs.coreConfigState.value
    val cardStyle = AppThemeManager.cardStyleState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)

    val corner = when (cardStyle) {
        "3d_boxart" -> 5.dp
        "flat_minimal" -> 2.dp
        else -> 14.dp
    }
    val shape = RoundedCornerShape(corner)
    val shadowElev = when (cardStyle) {
        "3d_boxart" -> 12.dp
        "flat_minimal" -> 0.dp
        else -> 6.dp
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else if (focused) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "card_scale",
    )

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
    val showLegacyRus = isTranslated && modLabel == null
    val hwTags = remember(rom.platform, rom.hwFlags, discBadge) {
        buildList {
            if (discBadge != null) add(discBadge)
            if (rom.hasCdAudio) add("CD")
            if (rom.hasSixButton) add("6-BTN")
            if (rom.requiresBios) add("BIOS")
            if (rom.consoleSystem.isComputer) add("KBD")
        }
    }

    var artLoaded by remember(boxArtPath) { mutableStateOf(false) }
    val bgGradient = remember(title) { fallbackGradient(title) }
    val showUpdateBadge = gameUpdate != null && gameUpdate.updateReason != SgwUpdateReason.RUSSIAN_TRANSLATION_AVAILABLE
    val topBadgeGap = if (showUpdateBadge) 21.dp else 6.dp

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .fillMaxWidth()
            .aspectRatio(StormBoxArtAspectRatio)
            .shadow(shadowElev, shape)
            .clip(shape)
            .background(bgGradient)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongPress,
            ),
    ) {
        if (boxArtPath.isNullOrBlank() || !artLoaded) {
            val initials = title.split(' ', '-', '_').filter { it.isNotBlank() }.take(2)
                .joinToString("") { it.take(1).uppercase() }.ifBlank { rom.platformLabel }
            Text(
                text = initials,
                color = Color.White.copy(alpha = 0.28f),
                fontFamily = SpaceGrotesk,
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        if (!boxArtPath.isNullOrBlank()) {
            val imageRequest = remember(boxArtPath) {
                ImageRequest.Builder(context)
                    .data(File(boxArtPath))
                    .size(400, 400)
                    .allowRgb565(true)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                onSuccess = { artLoaded = true },
                onError = { artLoaded = false },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Subtle vertical scanline vignette matching STORM DS WatermelonRomArt
        ScanlinesOverlay()

        // 3D Box Art Spine + Top Gloss / Glassmorphism Sheen / Flat Minimal Border
        val borderColor = when (cardStyle) {
            "flat_minimal" -> colors.line
            "3d_boxart" -> Color.White.copy(alpha = 0.40f)
            else -> Color.White.copy(alpha = 0.20f)
        }
        val borderWidth = when (cardStyle) {
            "3d_boxart" -> 1.5.dp
            "flat_minimal" -> 1.dp
            else -> 1.2.dp
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(borderWidth, borderColor, shape),
        )
        when (cardStyle) {
            "3d_boxart" -> {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(10.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.65f),
                                    Color.Black.copy(alpha = 0.40f),
                                    Color.White.copy(alpha = 0.35f),
                                    Color.Transparent,
                                )
                            )
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.30f),
                                    Color.White.copy(alpha = 0.05f),
                                    Color.Transparent,
                                )
                            )
                        ),
                )
            }
            "glassmorphism" -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.15f), Color.Transparent)
                            )
                        ),
                )
            }
        }

        // Top-Center: Attached SGW Update Tab
        if (showUpdateBadge) {
            val badgeShape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .clip(badgeShape)
                    .background(Color(0xD90A101C))
                    .border(0.85.dp, colors.green.copy(alpha = 0.85f), badgeShape)
                    .let { m -> if (onSgwBadgeClick != null) m.clickable(onClick = onSgwBadgeClick) else m }
                    .padding(horizontal = 8.dp, vertical = 2.dp),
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
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 8.5.sp,
                        lineHeight = 10.sp,
                        maxLines = 1,
                    )
                }
            }
        }

        // Top badges row: Left (Platform + Region, then MOD underneath); Right (Star, Version, RA) (1:1 STORM DS)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(start = 7.dp, end = 7.dp, top = topBadgeGap, bottom = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (cfg.showRegionBadge) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        RegionBadge(flag = regFlag, code = localizedRegionLabel(regCode))
                    }
                }
                if (rom.isCloudSgw) {
                    StormCoverPlatformPill(
                        text = "SGW",
                        accent = Color(0xD90284C7),
                    )
                }
                if (modLabel != null) {
                    StormCoverModPill(
                        text = modLabel,
                        compact = false,
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (rom.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = WatermelonColors.favoriteStar,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable(onClick = onLongPress),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.more_options),
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                if (!baseVersionLabel.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xD90F172A))
                            .border(0.7.dp, Color(0x9900E5FF), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = if (!transVersionLabel.isNullOrBlank()) {
                                stringResource(R.string.rom_ver_base_fmt, baseVersionLabel)
                            } else {
                                baseVersionLabel
                            },
                            color = Color(0xFF00E5FF),
                            fontFamily = WatermelonMono,
                            fontSize = 8.sp,
                            lineHeight = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
                if (!transVersionLabel.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xD9052E16))
                            .border(0.7.dp, Color(0xCC10B981), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.rom_ver_translation_fmt, transVersionLabel),
                            color = Color(0xFF6EE7B7),
                            fontFamily = WatermelonMono,
                            fontSize = 8.sp,
                            lineHeight = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
                if (cfg.showRaBadge && hasRaAchievements) {
                    RaTrophyBadge()
                }
            }
        }

        val hoursUnit = stringResource(R.string.unit_hours_short)
        val minutesUnit = stringResource(R.string.unit_minutes_short)

        // When art is loaded: keep cover unobstructed like STORM DS, showing only subtle RUS / HW pills at BottomStart if applicable.
        // When art is missing: show STORM DS gradient footer with title + playtime.
        if (!artLoaded) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
                    .padding(start = 8.dp, end = 8.dp, top = 22.dp, bottom = 7.dp),
            ) {
                if (showLegacyRus || (cfg.showHardwareBadges && hwTags.isNotEmpty())) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(bottom = 3.dp),
                    ) {
                        if (showLegacyRus) {
                            StormCoverPlatformPill(
                                text = stringResource(R.string.sgw_badge_rus),
                                accent = Color(0xD9059669),
                            )
                        }
                        if (cfg.showHardwareBadges) {
                            hwTags.forEach { tag -> CoverHardwareChip(tag) }
                        }
                    }
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val pt = formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit)
                if (pt.isNotEmpty()) {
                    Text(
                        text = pt,
                        color = Color.White.copy(alpha = 0.80f),
                        fontFamily = WatermelonMono,
                        fontSize = 8.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else if (showLegacyRus || (cfg.showHardwareBadges && hwTags.isNotEmpty())) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 6.dp),
            ) {
                if (showLegacyRus) {
                    StormCoverPlatformPill(
                        text = stringResource(R.string.sgw_badge_rus),
                        accent = Color(0xD9059669),
                    )
                }
                if (cfg.showHardwareBadges) {
                    hwTags.forEach { tag -> CoverHardwareChip(tag) }
                }
            }
        }

        if (focused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(3.dp, colors.red, shape),
            )
        }
    }
}

@Composable
fun ScanlinesOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.12f),
                    ),
                ),
            ),
    )
}
