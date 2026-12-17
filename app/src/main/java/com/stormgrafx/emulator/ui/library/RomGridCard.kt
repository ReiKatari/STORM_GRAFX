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



fun platformBadgeColors(platform: Int): Pair<Color, Color> = when (platform) {
    NativeCore.PLATFORM_TG16 -> Color(0xFFEA580C) to Color.White
    NativeCore.PLATFORM_TGCD -> Color(0xFF0284C7) to Color.White
    NativeCore.PLATFORM_SGFX -> Color(0xFF7C3AED) to Color.White
    NativeCore.PLATFORM_PCFX -> Color(0xFF4F46E5) to Color.White
    NativeCore.PLATFORM_PC6001 -> Color(0xFFD97706) to Color.White
    NativeCore.PLATFORM_PC8001, NativeCore.PLATFORM_PC8801 -> Color(0xFF059669) to Color.White
    NativeCore.PLATFORM_PC9801, NativeCore.PLATFORM_PC9821 -> Color(0xFF2563EB) to Color.White
    else -> Color(0xFF059669) to Color.White
}

internal val GrafxDiscBadgeRegex = Regex(
    """(?i)(?:^|[^A-Z0-9])(DISC|CD|DISK|SIDE)\s*[-_.]?\s*([A-Z0-9]{1,2})(?=$|[^A-Z0-9])"""
)

fun resolveRomDiscBadge(vararg candidates: String): String? {
    for (raw in candidates) {
        if (raw.isBlank()) continue
        val m = GrafxDiscBadgeRegex.find(raw) ?: continue
        val kind = m.groupValues[1].uppercase()
        val num = m.groupValues[2].uppercase()
        val label = when (kind) {
            "CD", "DISK" -> "DISC"
            else -> kind
        }
        return "$label $num"
    }
    return null
}

fun resolveRomRegionBadge(rom: RomEntry): Pair<String, String> {
    val regions = SgwVersionMatcher.extractRegionsFromRom(rom.gameCode, rom.fileName, rom.displayTitle)
    val candidate = regions.firstOrNull() ?: rom.region
    return mapRegionToFlagAndCode(candidate)
}

internal fun mapRegionToFlagAndCode(region: String): Pair<String, String> {
    return when (region.trim().uppercase(Locale.ROOT)) {
        "US", "USA", "UNITED STATES" -> "🇺🇸" to "USA"
        "EU", "EUR", "EUROPE", "PAL" -> "🇪🇺" to "EUR"
        "JP", "JPN", "JAPAN" -> "🇯🇵" to "JPN"
        "RU", "RUS", "RUSSIA" -> "🇷🇺" to "RUS"
        "AU", "AUS", "AUSTRALIA" -> "🇦🇺" to "AUS"
        "KR", "KOR", "KOREA", "SOUTH KOREA" -> "🇰🇷" to "KOR"
        "CN", "CHN", "CHINA" -> "🇨🇳" to "CHN"
        "DE", "DEU", "GER", "GERMANY" -> "🇩🇪" to "GER"
        "FR", "FRA", "FRANCE" -> "🇫🇷" to "FRA"
        "IT", "ITA", "ITALY" -> "🇮🇹" to "ITA"
        "ES", "ESP", "SPA", "SPAIN" -> "🇪🇸" to "SPA"
        "TW", "TWN", "TAIWAN" -> "🇹🇼" to "TWN"
        "WORLD", "WLD", "WW", "W" -> "🌐" to "WW"
        else -> "🌐" to "WW"
    }
}

@Composable
fun localizedRegionLabel(code: String): String = when (code.trim().uppercase(Locale.ROOT)) {
    "USA", "US", "UNITED STATES" -> "USA"
    "EUR", "EU", "EUROPE", "PAL" -> "EUR"
    "JPN", "JP", "JAPAN" -> "JPN"
    "RUS", "RU", "RUSSIA" -> "RUS"
    "AUS", "AU", "AUSTRALIA" -> "AUS"
    "KOR", "KR", "KOREA", "SOUTH KOREA" -> "KOR"
    "CHN", "CN", "CHINA" -> "CHN"
    "GER", "DEU", "DE", "GERMANY" -> "GER"
    "FRA", "FR", "FRANCE" -> "FRA"
    "ITA", "IT", "ITALY" -> "ITA"
    "SPA", "ESP", "ES", "SPAIN" -> "SPA"
    "TWN", "TW", "TAIWAN" -> "TWN"
    else -> "WW"
}

fun fallbackGradient(title: String): Brush {
    val hash = title.hashCode()
    val h1 = (hash.absoluteValue % 360).toFloat()
    val h2 = ((hash / 360).absoluteValue % 360).toFloat()
    return Brush.linearGradient(listOf(Color.hsl(h1, 0.65f, 0.44f), Color.hsl(h2, 0.58f, 0.24f)))
}

fun formatPlayTime(
    seconds: Long,
    hoursUnit: String = "h",
    minutesUnit: String = "m",
): String {
    if (seconds < 60L) return ""
    val mins = seconds / 60L
    val hours = mins / 60L
    val remMins = mins % 60L
    return if (hours > 0L) "${hours}${hoursUnit} ${remMins}${minutesUnit}" else "${remMins}${minutesUnit}"
}

data class RomVersionSplit(
    val baseVersion: String?,
    val translationVersion: String?,
)

fun resolveRomBaseAndTranslationVersions(rom: RomEntry, installedMeta: SgwInstalledMeta?): RomVersionSplit {
    val transVer = installedMeta?.translationVersion
        ?.let(SgwVersionMatcher::stripVersionPrefix)
        ?.takeIf { it.isNotBlank() }
    val baseVer = installedMeta?.version
        ?.let(SgwVersionMatcher::stripVersionPrefix)
        ?.takeIf { it.isNotBlank() }
        ?: SgwVersionMatcher.extractVersion(rom.fileName)
            ?.let(SgwVersionMatcher::stripVersionPrefix)
            ?.takeIf { it.isNotBlank() }
    return RomVersionSplit(
        baseVersion = baseVer ?: if (transVer == null) "1.0" else null,
        translationVersion = transVer,
    )
}

fun resolveRomVersionLabel(rom: RomEntry, installedMeta: SgwInstalledMeta?): String {
    val split = resolveRomBaseAndTranslationVersions(rom, installedMeta)
    return split.translationVersion ?: split.baseVersion ?: "1.0"
}

@Composable
fun RegionBadge(
    flag: String,
    code: String,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.40f))
            .padding(horizontal = 4.dp, vertical = 1.5.dp),
    ) {
        Text(
            text = flag,
            fontSize = 10.5.sp,
            lineHeight = 11.5.sp,
        )
        Spacer(Modifier.width(2.dp))
        Text(
            text = code,
            color = Color.White,
            fontFamily = WatermelonMono,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
    }
}

@Composable
fun PlatformBadge(
    platform: Int,
    label: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 8.5.sp,
) {
    val bgColor = platformCoverPillColor(platform)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = WatermelonMono,
            fontSize = fontSize,
            lineHeight = fontSize * 1.15f,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
fun RaTrophyBadge(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 8.sp,
    iconSize: Dp = 10.dp,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xD90F172A))
            .border(0.7.dp, WatermelonColors.gold.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = WatermelonColors.gold,
                modifier = Modifier.size(iconSize),
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = "RA",
                color = WatermelonColors.gold,
                fontFamily = WatermelonMono,
                fontSize = fontSize,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
internal fun CoverHardwareChip(tag: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xD90F172A))
            .border(0.7.dp, Color(0x9900E5FF), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Text(
            text = tag,
            color = Color(0xFF00E5FF),
            fontFamily = WatermelonMono,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
