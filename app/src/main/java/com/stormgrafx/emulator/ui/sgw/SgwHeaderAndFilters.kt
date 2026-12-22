package com.stormgrafx.emulator.ui.sgw

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.sgw.SgwCatalogSnapshot
import com.stormgrafx.emulator.sgw.SgwDownloadProgress
import com.stormgrafx.emulator.sgw.SgwPlatform
import com.stormgrafx.emulator.ui.common.StormDropdownOption
import com.stormgrafx.emulator.ui.common.StormIconDropdown
import com.stormgrafx.emulator.ui.common.StormPillPalette
import com.stormgrafx.emulator.ui.common.WatermelonRowSeparator
import com.stormgrafx.emulator.ui.common.bouncingClickable
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.watermelon

@Composable
internal fun SgwTopHeaderBar(
    snapshot: SgwCatalogSnapshot,
    totalCatalogCount: Int,
    downloadProgress: SgwDownloadProgress?,
    isLoading: Boolean,
    refreshRotation: Float,
    onRefresh: () -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .stormTopSystemBarPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudDownload,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sgw_store_title),
                    color = colors.text,
                    fontFamily = Manrope,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitleText = when {
                    downloadProgress != null -> {
                        val pct = if (downloadProgress.totalBytes > 0L) {
                            ((downloadProgress.downloadedBytes * 100L) / downloadProgress.totalBytes)
                                .toInt().coerceIn(0, 100)
                        } else null
                        if (pct != null) {
                            "${downloadProgress.statusText}: $pct% (${downloadProgress.title})"
                        } else {
                            "${downloadProgress.statusText}: ${downloadProgress.title}"
                        }
                    }
                    totalCatalogCount > 0 -> {
                        val parts = SgwPlatform.entries.mapNotNull { plat ->
                            val c = snapshot.gamesFor(plat).size
                            if (c > 0) "${plat.label}: $c" else null
                        }.joinToString(", ")
                        if (parts.isNotEmpty()) {
                            "${stringResource(R.string.sgw_filter_all)}: $totalCatalogCount ($parts)"
                        } else {
                            stringResource(
                                R.string.sgw_catalog_count_summary,
                                totalCatalogCount,
                                snapshot.translations.size,
                                snapshot.updates.size,
                            )
                        }
                    }
                    else -> stringResource(R.string.sgw_store_subtitle)
                }
                Text(
                    text = subtitleText,
                    color = if (downloadProgress != null) colors.green else colors.text2,
                    fontFamily = Manrope,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .bouncingClickable(enabled = !isLoading, onClick = onRefresh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.retry),
                    tint = if (isLoading) colors.green else colors.text,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = if (isLoading) refreshRotation else 0f },
                )
            }
        }
        WatermelonRowSeparator()
    }
}

@DrawableRes
internal fun sgwRegionIconRes(regionCode: String?): Int = when (regionCode?.trim()?.uppercase(java.util.Locale.ROOT)) {
    null, "", "ALL" -> R.drawable.ic_reg_all
    "USA", "US" -> R.drawable.ic_reg_usa
    "EUR", "EU" -> R.drawable.ic_reg_eur
    "JPN", "JP" -> R.drawable.ic_reg_jpn
    "WW", "WORLD" -> R.drawable.ic_reg_ww
    "BRA", "BR", "BRAZIL" -> R.drawable.ic_reg_bra
    "KOR", "KR", "KOREA" -> R.drawable.ic_reg_kor
    else -> R.drawable.ic_reg_ww
}

@DrawableRes
internal fun sgwSourceIconRes(status: SgwStatusFilter, teamName: String? = null): Int = when {
    !teamName.isNullOrBlank() -> if (teamName.trim().equals("STORM TEAM", ignoreCase = true)) {
        R.drawable.ic_src_storm_team
    } else {
        R.drawable.ic_src_other_team
    }
    status == SgwStatusFilter.ALL -> R.drawable.ic_src_all
    status == SgwStatusFilter.STORM_TEAM -> R.drawable.ic_src_storm_team
    status == SgwStatusFilter.TRANSLATIONS -> R.drawable.ic_cat_translations
    status == SgwStatusFilter.INSTALLED -> R.drawable.ic_src_installed
    else -> R.drawable.ic_src_other_team
}

@DrawableRes
internal fun sgwSourceIconRes(sourceKeyOrTeam: String?): Int = when (sourceKeyOrTeam?.trim()?.uppercase(java.util.Locale.ROOT)) {
    null, "", "ALL" -> R.drawable.ic_src_all
    "STORM_TEAM", "STORM TEAM" -> R.drawable.ic_src_storm_team
    "TRANSLATIONS" -> R.drawable.ic_cat_translations
    "INSTALLED" -> R.drawable.ic_src_installed
    else -> R.drawable.ic_src_other_team
}

@DrawableRes
internal fun sgwPlatformIconRes(platform: SgwPlatform?): Int = when (platform) {
    null -> R.drawable.ic_plat_all
    SgwPlatform.TG16 -> R.drawable.ic_plat_tg16
    SgwPlatform.PC_ENGINE -> R.drawable.ic_plat_pc_engine
    SgwPlatform.TURBOEXPRESS -> R.drawable.ic_plat_turboexpress
    SgwPlatform.TGCD -> R.drawable.ic_plat_tgcd
    SgwPlatform.PC_ENGINE_CD -> R.drawable.ic_plat_pce_cd
    SgwPlatform.SGFX -> R.drawable.ic_plat_supergrafx
    SgwPlatform.PCFX -> R.drawable.ic_plat_pcfx
    SgwPlatform.PC6001 -> R.drawable.ic_plat_pc6001
    SgwPlatform.PC6601 -> R.drawable.ic_plat_pc6601
    SgwPlatform.PC8001 -> R.drawable.ic_plat_pc8001
    SgwPlatform.PC8801 -> R.drawable.ic_plat_pc8801
    SgwPlatform.PC9801 -> R.drawable.ic_plat_pc9801
    SgwPlatform.PC9821 -> R.drawable.ic_plat_pc9821
}
