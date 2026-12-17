package com.stormgrafx.emulator.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.StormBoxArtAspectRatio
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.platformCoverPillColor
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonColors
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlayerStatsDialog(
    roms: List<RomEntry>,
    boxArtMap: Map<String, String>,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = GrafxPrefs.coreConfigState.value
    val useHeaderTitle = cfg.romDisplayNameMode == 1
    var activeTab by remember { mutableStateOf(PlayerStatsTab.OVERVIEW) }

    val totalGames = roms.size
    val favoriteCount = roms.count { it.isFavorite }
    val playedGames = roms.count { it.totalPlaySeconds > 0L || it.lastPlayedEpochMs > 0L }
    val totalSeconds = roms.sumOf { it.totalPlaySeconds.coerceAtLeast(0L) }
    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)
    val formattedPlayTime = formatPlayTime(totalSeconds, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
    val avgPlayedSeconds = if (playedGames > 0) totalSeconds / playedGames else 0L
    val formattedAvgTime = formatPlayTime(avgPlayedSeconds, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }

    val systemRows = ConsoleSystem.entries.map { sys ->
        Triple(sys.label, sys.platformId, roms.filter { it.platform == sys.platformId })
    }
    val sortedByPlayTime = remember(roms, useHeaderTitle) {
        roms.sortedWith(
            compareByDescending<RomEntry> { it.totalPlaySeconds }
                .thenByDescending { it.lastPlayedEpochMs }
                .thenBy { it.formattedTitle(useHeaderTitle).lowercase() },
        )
    }
    val topPlayedRoms = remember(sortedByPlayTime) {
        sortedByPlayTime.filter { it.totalPlaySeconds > 0L }.take(7)
    }
    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.menu_player_stats),
        subtitle = stringResource(R.string.library_games_count, totalGames),
        icon = Icons.Filled.BarChart,
        maxWidth = 840.dp,
    ) {
        // 3 Navigation Tabs matching STORM DS PlayerStatsActivity
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatsTabChip(
                label = stringResource(R.string.rom_details_overview_tab),
                selected = activeTab == PlayerStatsTab.OVERVIEW,
                onClick = { activeTab = PlayerStatsTab.OVERVIEW },
                modifier = Modifier.weight(1f),
            )
            StatsTabChip(
                label = stringResource(R.string.stats_tab_analytics),
                selected = activeTab == PlayerStatsTab.ANALYTICS,
                onClick = { activeTab = PlayerStatsTab.ANALYTICS },
                modifier = Modifier.weight(1f),
            )
            StatsTabChip(
                label = stringResource(R.string.stats_tab_by_game),
                selected = activeTab == PlayerStatsTab.BY_GAME,
                onClick = { activeTab = PlayerStatsTab.BY_GAME },
                modifier = Modifier.weight(1f),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (activeTab) {
                PlayerStatsTab.OVERVIEW -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatsKpiTile(
                            icon = Icons.Filled.SportsEsports,
                            label = stringResource(R.string.stats_total_games),
                            value = totalGames.toString(),
                            accent = colors.green,
                            modifier = Modifier.weight(1f),
                        )
                        StatsKpiTile(
                            icon = Icons.Filled.Schedule,
                            label = stringResource(R.string.stats_total_playtime),
                            value = formattedPlayTime,
                            accent = colors.red,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatsKpiTile(
                            icon = Icons.Filled.Star,
                            label = stringResource(R.string.stats_favorites),
                            value = favoriteCount.toString(),
                            accent = WatermelonColors.favoriteStar,
                            modifier = Modifier.weight(1f),
                        )
                        StatsKpiTile(
                            icon = Icons.Filled.PlayArrow,
                            label = stringResource(R.string.stats_played_games),
                            value = "$playedGames / $totalGames",
                            accent = colors.green,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.stats_systems),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        val maxCount = systemRows.maxOfOrNull { it.third.size }?.coerceAtLeast(1) ?: 1
                        systemRows.forEach { (label, platform, list) ->
                            val pillColor = platformCoverPillColor(platform)
                            val sysSec = list.sumOf { it.totalPlaySeconds.coerceAtLeast(0L) }
                            val sysPt = formatPlayTime(sysSec, hoursUnit, minutesUnit)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = label,
                                        color = colors.text,
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = if (sysPt.isNotBlank()) "${list.size} · $sysPt" else "${list.size}",
                                        color = colors.text2,
                                        fontFamily = WatermelonMono,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(colors.surface3),
                                ) {
                                    val frac = if (list.isEmpty()) 0f else (list.size.toFloat() / maxCount.toFloat()).coerceIn(0.05f, 1f)
                                    if (frac > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(pillColor),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                PlayerStatsTab.ANALYTICS -> {
                    val chartItems = if (topPlayedRoms.isNotEmpty()) {
                        topPlayedRoms.map { rom ->
                            rom.formattedTitle(useHeaderTitle) to rom.totalPlaySeconds.coerceAtLeast(0L)
                        }
                    } else {
                        systemRows.map { (label, _, list) ->
                            label to list.size.toLong()
                        }
                    }
                    val chartIsPlaytime = topPlayedRoms.isNotEmpty()
                    val maxBarVal = (chartItems.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)
                    var selectedBarIdx by remember(activeTab, chartItems) { mutableIntStateOf(-1) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.BarChart,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(if (chartIsPlaytime) R.string.stats_most_played else R.string.stats_systems),
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        if (selectedBarIdx in chartItems.indices) {
                            Spacer(Modifier.height(8.dp))
                            val (selName, selVal) = chartItems[selectedBarIdx]
                            val selFormatted = if (chartIsPlaytime) {
                                formatPlayTime(selVal, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
                            } else {
                                stringResource(R.string.library_games_count, selVal.toInt())
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.greenDim)
                                    .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = selName,
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = selFormatted,
                                    color = colors.green,
                                    fontFamily = WatermelonMono,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        val barColor = colors.green
                        val gridLineColor = colors.line.copy(alpha = 0.45f)
                        val emptyBarColor = colors.surface3
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .pointerInput(chartItems) {
                                    detectTapGestures { offset ->
                                        if (chartItems.isNotEmpty()) {
                                            val stepX = size.width.toFloat() / chartItems.size.toFloat()
                                            val idx = (offset.x / stepX).toInt().coerceIn(0, chartItems.size - 1)
                                            selectedBarIdx = if (selectedBarIdx == idx) -1 else idx
                                        }
                                    }
                                },
                        ) {
                            val topPad = 8.dp.toPx()
                            val bottomPad = 8.dp.toPx()
                            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                            for (step in 0..3) {
                                val y = topPad + (chartH * step / 3f)
                                drawLine(
                                    color = gridLineColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx(),
                                )
                            }
                            if (chartItems.isEmpty()) return@Canvas
                            val stepX = size.width / chartItems.size.toFloat()
                            val barW = (stepX * 0.58f).coerceIn(8.dp.toPx(), 30.dp.toPx())
                            chartItems.forEachIndexed { i, (_, rawVal) ->
                                val cx = (i + 0.5f) * stepX
                                val ratio = (rawVal.toFloat() / maxBarVal.toFloat()).coerceIn(0.05f, 1f)
                                val barH = ratio * chartH
                                val top = size.height - bottomPad - barH
                                val isSel = i == selectedBarIdx
                                val brush = if (rawVal > 0L) {
                                    Brush.verticalGradient(
                                        listOf(barColor, barColor.copy(alpha = if (isSel) 0.95f else 0.45f)),
                                        startY = top,
                                        endY = size.height - bottomPad,
                                    )
                                } else {
                                    Brush.verticalGradient(listOf(emptyBarColor, emptyBarColor))
                                }
                                drawRoundRect(
                                    brush = brush,
                                    topLeft = Offset(cx - barW / 2f, top),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                )
                                if (isSel) {
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(cx - barW / 2f - 1.dp.toPx(), top - 1.dp.toPx()),
                                        size = Size(barW + 2.dp.toPx(), barH + 2.dp.toPx()),
                                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                                        style = Stroke(width = 1.5.dp.toPx()),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            chartItems.forEach { (label, _) ->
                                Text(
                                    text = label.take(6),
                                    color = colors.text3,
                                    fontFamily = WatermelonMono,
                                    fontSize = 8.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    val topRom = topPlayedRoms.firstOrNull()
                    val recentRom = roms.filter { it.lastPlayedEpochMs > 0L }.maxByOrNull { it.lastPlayedEpochMs }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TechInfoRow(
                            label = stringResource(R.string.stats_most_played),
                            value = if (topRom != null) {
                                "${topRom.formattedTitle(useHeaderTitle)} (${formatPlayTime(topRom.totalPlaySeconds, hoursUnit, minutesUnit)})"
                            } else {
                                stringResource(R.string.stats_no_playtime_yet)
                            },
                        )
                        TechInfoRow(
                            label = stringResource(R.string.stats_recently_played),
                            value = if (recentRom != null) {
                                "${recentRom.formattedTitle(useHeaderTitle)} (${dateFormat.format(Date(recentRom.lastPlayedEpochMs))})"
                            } else {
                                stringResource(R.string.rom_info_never_played)
                            },
                        )
                        TechInfoRow(
                            label = stringResource(R.string.stats_avg_playtime),
                            value = formattedAvgTime,
                            isMono = true,
                        )
                    }
                }

                PlayerStatsTab.BY_GAME -> {
                    if (sortedByPlayTime.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_roms_found),
                            color = colors.text2,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp),
                        )
                    } else {
                        val maxSec = sortedByPlayTime.maxOfOrNull { it.totalPlaySeconds.coerceAtLeast(0L) }?.coerceAtLeast(1L) ?: 1L
                        sortedByPlayTime.forEachIndexed { index, rom ->
                            val title = rom.formattedTitle(useHeaderTitle)
                            val sec = rom.totalPlaySeconds.coerceAtLeast(0L)
                            val pt = formatPlayTime(sec, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
                            val shareFrac = if (sec > 0L) (sec.toFloat() / maxSec.toFloat()).coerceIn(0.04f, 1f) else 0f
                            val rank = index + 1
                            val rankColor = when (rank) {
                                1 -> WatermelonColors.gold
                                2 -> colors.green
                                3 -> colors.red
                                else -> colors.text3
                            }
                            val boxArtPath = boxArtMap[rom.uriString]
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(colors.surface2)
                                    .border(1.dp, colors.line, RoundedCornerShape(13.dp))
                                    .padding(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(rankColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "#$rank",
                                        color = rankColor,
                                        fontFamily = WatermelonMono,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .width(42.dp)
                                        .aspectRatio(StormBoxArtAspectRatio)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(remember(title) { fallbackGradient(title) }),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (!boxArtPath.isNullOrBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context).data(File(boxArtPath)).size(160, 160).allowRgb565(true).build(),
                                            contentDescription = title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Text(
                                            text = rom.platformLabel,
                                            color = Color.White,
                                            fontFamily = WatermelonMono,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = title,
                                            color = colors.text,
                                            fontFamily = SpaceGrotesk,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        PlatformBadge(platform = rom.platform, label = rom.platformLabel, fontSize = 8.sp)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.5.dp)
                                            .clip(RoundedCornerShape(2.5.dp))
                                            .background(colors.surface3),
                                    ) {
                                        if (shareFrac > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(shareFrac)
                                                    .fillMaxHeight()
                                                    .clip(RoundedCornerShape(2.5.dp))
                                                    .background(colors.green),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = pt,
                                            color = colors.green,
                                            fontFamily = WatermelonMono,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = if (rom.lastPlayedEpochMs > 0L) dateFormat.format(Date(rom.lastPlayedEpochMs)) else stringResource(R.string.rom_info_never_played),
                                            color = colors.text3,
                                            fontFamily = WatermelonMono,
                                            fontSize = 9.sp,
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
}
