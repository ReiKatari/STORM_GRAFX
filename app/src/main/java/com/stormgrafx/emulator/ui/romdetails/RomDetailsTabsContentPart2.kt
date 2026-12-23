package com.stormgrafx.emulator.ui.romdetails

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RaAchievementBadge
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.CheatItem
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCategory
import com.stormgrafx.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormgrafx.emulator.ui.common.StormHintTrigger
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import com.stormgrafx.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormgrafx.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormgrafx.emulator.ui.ra.AchievementDetailOverlay
import com.stormgrafx.emulator.ui.ra.WatermelonAchievementList
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonColors
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.launch
import org.json.JSONArray
import ru.stormgames.grafx.NativeCore
import java.util.Locale
import java.util.UUID


@Composable
fun RomOfflineAchievementsTab(
    isRaLoggedIn: Boolean = GrafxPrefs.getRaUsername().isNotBlank() && GrafxPrefs.getRaToken().isNotBlank(),
    hasCachedAchievements: Boolean = GrafxPrefs.getCachedRaGameIds().isNotEmpty(),
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var offlineSoftcore by remember { mutableStateOf(GrafxPrefs.isRaOfflineSoftcore()) }
    var queueCount by remember { mutableIntStateOf(GrafxPrefs.getRaPendingQueueCount()) }
    var queueRaw by remember { mutableStateOf(GrafxPrefs.getRaPendingQueueJson()) }
    var syncing by remember { mutableStateOf(false) }

    val queueEntries = remember(queueRaw) {
        val arr = runCatching { JSONArray(queueRaw) }.getOrNull() ?: JSONArray()
        (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val kind = obj.optString("kind", "achievement")
            val id = obj.optInt("id", 0)
            val hc = obj.optBoolean("hardcore", false)
            Triple(kind, id, hc)
        }
    }
    val softcoreQueuedCount = remember(queueEntries) { queueEntries.count { !it.third } }
    val hardcoreQueuedCount = remember(queueEntries) { queueEntries.count { it.third } }

    val isEnabled = isRaLoggedIn && hasCachedAchievements
    val bannerTitleRes = when {
        !isRaLoggedIn -> R.string.offline_ach_status_not_logged_in
        !hasCachedAchievements -> R.string.offline_ach_status_no_cache
        else -> R.string.offline_ach_status_enabled
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Status Hero Gradient Banner (1:1 STORM DS OfflineAchievementsStatusUi)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.horizontalGradient(
                        if (isEnabled) listOf(Color(0xFF064E3B), Color(0xFF022C22))
                        else listOf(Color(0xFF451A03), Color(0xFF1C1917)),
                    ),
                )
                .border(
                    1.dp,
                    if (isEnabled) Color(0xFF10B981).copy(alpha = 0.5f) else Color(0xFFF59E0B).copy(alpha = 0.5f),
                    RoundedCornerShape(14.dp),
                )
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isEnabled) Color(0xFF10B981) else Color(0xFFF59E0B)),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(bannerTitleRes),
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = stringResource(R.string.rom_offline_queue_title),
                        fontFamily = WatermelonMono,
                        fontSize = 9.5.sp,
                        color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 2-Column Softcore (#38BDF8) vs Hardcore (#FBBF24) Ledger Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .border(1.dp, Color(0xFF0284C7).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF38BDF8)),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.ra_mode_softcore),
                            fontFamily = SpaceGrotesk,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = softcoreQueuedCount.toString(),
                        fontFamily = WatermelonMono,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.text,
                    )
                    Text(
                        text = stringResource(R.string.ra_softcore_badge),
                        fontFamily = WatermelonMono,
                        fontSize = 8.5.sp,
                        color = colors.text3,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .border(1.dp, Color(0xFFD97706).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFFBBF24)),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.ra_mode_hardcore),
                            fontFamily = SpaceGrotesk,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFBBF24),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = hardcoreQueuedCount.toString(),
                        fontFamily = WatermelonMono,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.text,
                    )
                    Text(
                        text = stringResource(R.string.ra_mode_hardcore).uppercase(),
                        fontFamily = WatermelonMono,
                        fontSize = 8.5.sp,
                        color = colors.text3,
                    )
                }
            }
        }

        // STORM DS Quick Sync Row Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.rom_offline_queue_title),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (queueCount == 0) {
                        stringResource(R.string.rom_offline_queue_empty)
                    } else {
                        stringResource(R.string.rom_offline_queue_count, queueCount)
                    },
                    color = colors.text3,
                    fontFamily = WatermelonMono,
                    fontSize = 10.5.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            StormHintTrigger(
                title = stringResource(R.string.rom_offline_queue_title),
                message = stringResource(R.string.ra_offline_casual_sub),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF0369A1))))
                    .clickable(enabled = !syncing) {
                        scope.launch {
                            syncing = true
                            val flushed = RetroAchievementsClient.syncPendingSubmissions()
                            queueCount = GrafxPrefs.getRaPendingQueueCount()
                            queueRaw = GrafxPrefs.getRaPendingQueueJson()
                            syncing = false
                            val msg = if (flushed > 0) {
                                context.getString(R.string.rom_offline_sync_done, flushed)
                            } else {
                                context.getString(R.string.rom_offline_sync_none)
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(
                    text = if (syncing) "..." else stringResource(R.string.rom_offline_sync_now),
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Cache Status & Offline Queue Toggle Card
        StormDsSwitchPreferenceCard(
            title = stringResource(R.string.ra_offline_softcore),
            summary = if (queueCount == 0) {
                stringResource(R.string.rom_offline_queue_empty)
            } else {
                stringResource(R.string.rom_offline_queue_count, queueCount)
            },
            checked = offlineSoftcore,
            onCheckedChange = {
                offlineSoftcore = it
                GrafxPrefs.setRaOfflineSoftcore(it)
            },
            icon = Icons.Filled.CloudSync,
            horizontalPadding = 0.dp,
        )

        if (queueEntries.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                queueEntries.forEachIndexed { idx, (kind, id, hc) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface2)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val kindLabel = if (kind.equals("leaderboard", ignoreCase = true)) {
                            stringResource(R.string.ra_kind_leaderboard)
                        } else {
                            stringResource(R.string.ra_kind_achievement)
                        }
                        Text(
                            text = "${idx + 1}. $kindLabel #$id",
                            color = colors.text,
                            fontFamily = WatermelonMono,
                            fontSize = 11.5.sp,
                        )
                        Text(
                            text = stringResource(if (hc) R.string.ra_mode_hardcore else R.string.ra_softcore_badge),
                            color = if (hc) WatermelonColors.gold else colors.green,
                            fontFamily = WatermelonMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (syncing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFFFF0055),
            )
        }

        // Full-Width Pink-Crimson Sync Action Button (0xFFFF0055 -> 0xFFBE123C)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFFFF0055), Color(0xFFBE123C))))
                .clickable(enabled = !syncing) {
                    scope.launch {
                        syncing = true
                        val flushed = RetroAchievementsClient.syncPendingSubmissions()
                        queueCount = GrafxPrefs.getRaPendingQueueCount()
                        queueRaw = GrafxPrefs.getRaPendingQueueJson()
                        syncing = false
                        val msg = if (flushed > 0) {
                            context.getString(R.string.rom_offline_sync_done, flushed)
                        } else {
                            context.getString(R.string.rom_offline_sync_none)
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (syncing) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = if (syncing) "..." else stringResource(R.string.rom_offline_sync_now),
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = Color.White,
                )
            }
        }
    }
}
