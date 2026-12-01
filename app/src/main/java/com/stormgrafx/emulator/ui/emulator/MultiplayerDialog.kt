package com.stormgrafx.emulator.ui.emulator

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.common.StormModalDialog
import com.stormgrafx.emulator.ui.common.WatermelonCard
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.delay
import ru.stormgames.grafx.NativeCore

private const val LINK_NONE = 0
private const val LINK_LAN_HOST = 1

data class LinkStatusInfo(
    val mode: Int = LINK_NONE,
    val connected: Boolean = false,
    val playerId: Int = 0,
    val playerCount: Int = 1,
    val pingMs: Int = 0,
    val port: Int = 0,
    val roomName: String = "",
    val peerInfo: String = "",
    val statusText: String = "",
)

data class DiscoveredLanRoom(
    val hostIp: String,
    val port: Int,
    val mode: Int,
    val platform: Int,
    val playerCount: Int,
    val maxPlayers: Int,
    val roomName: String,
    val gameTitle: String,
)

fun parseLinkStatus(raw: String): LinkStatusInfo {
    val p = raw.split('\t')
    if (p.size < 9) return LinkStatusInfo(statusText = raw)
    return LinkStatusInfo(
        mode = p[0].toIntOrNull() ?: LINK_NONE,
        connected = (p[1].toIntOrNull() ?: 0) != 0,
        playerId = p[2].toIntOrNull() ?: 0,
        playerCount = p[3].toIntOrNull() ?: 1,
        pingMs = p[4].toIntOrNull() ?: 0,
        port = p[5].toIntOrNull() ?: 0,
        roomName = p[6],
        peerInfo = p[7],
        statusText = p[8],
    )
}

fun parseDiscoveredRooms(raw: String): List<DiscoveredLanRoom> {
    if (raw.isBlank()) return emptyList()
    return raw.lineSequence().mapNotNull { line ->
        val p = line.split('\t')
        if (p.size < 8) return@mapNotNull null
        DiscoveredLanRoom(
            hostIp = p[0],
            port = p[1].toIntOrNull() ?: 54320,
            mode = p[2].toIntOrNull() ?: LINK_LAN_HOST,
            platform = p[3].toIntOrNull() ?: NativeCore.PLATFORM_TG16,
            playerCount = p[4].toIntOrNull() ?: 1,
            maxPlayers = p[5].toIntOrNull() ?: 5,
            roomName = p[6],
            gameTitle = p[7],
        )
    }.toList()
}

@Composable
fun MultiplayerPanelContent(
    nativeHandle: Long,
    @Suppress("UNUSED_PARAMETER") onStartLink: ((mode: Int, ip: String, port: Int, clockPort: Int, roomName: String) -> Int)? = null,
    onStopLink: (() -> Unit)? = null,
    onStatusRefresh: (() -> LinkStatusInfo)? = null,
) {
    val colors = watermelon
    var selectedCategory by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(onStatusRefresh?.invoke() ?: LinkStatusInfo()) }

    LaunchedEffect(nativeHandle) {
        while (onStatusRefresh != null) {
            status = onStatusRefresh()
            delay(1000L)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WatermelonCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (status.mode != LINK_NONE && status.connected) Color(0xFF22C55E) else colors.red),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (status.mode == LINK_NONE) {
                            stringResource(R.string.mp_status_disconnected)
                        } else {
                            status.statusText.ifBlank {
                                stringResource(R.string.mp_status_active_fmt, status.playerId + 1, status.playerCount)
                            }
                        },
                        color = colors.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                    )
                    if (status.mode != LINK_NONE) {
                        Text(
                            text = "P${status.playerId + 1} | ${status.playerCount}P | ${status.pingMs} ms | ${status.peerInfo}",
                            color = colors.green,
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp,
                        )
                    }
                }
                if (status.mode != LINK_NONE && onStopLink != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.red.copy(alpha = 0.2f))
                            .border(1.dp, colors.red, RoundedCornerShape(9.dp))
                            .clickable {
                                onStopLink()
                                status = onStatusRefresh?.invoke() ?: LinkStatusInfo()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.LinkOff, contentDescription = null, tint = colors.red, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.mp_disconnect), color = colors.red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        val modes: List<Triple<Int, ImageVector, Int>> = listOf(
            Triple(0, Icons.Filled.Cable, R.string.mp_mode_lan_link),
            Triple(1, Icons.Filled.Wifi, R.string.mp_mode_wireless),
            Triple(2, Icons.Filled.Sensors, R.string.mp_mode_ir),
            Triple(3, Icons.Filled.SportsEsports, R.string.mp_mode_dolphin),
            Triple(4, Icons.Filled.Print, R.string.mp_mode_printer),
            Triple(5, Icons.Filled.Router, R.string.mp_mode_loopback),
        )
        WatermelonCard {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                modes.forEach { (idx, icon, titleRes) ->
                    val sel = selectedCategory == idx
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) colors.greenDim else colors.surface2)
                            .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(10.dp))
                            .clickable { selectedCategory = idx }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(icon, contentDescription = null, tint = if (sel) colors.green else colors.text, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(titleRes),
                            color = if (sel) colors.green else colors.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }

        WatermelonCard {
            Text(
                text = stringResource(R.string.mp_printer_saved),
                color = colors.text2,
                fontSize = 12.sp,
                modifier = Modifier.padding(14.dp),
            )
        }
    }
}

@Composable
fun MultiplayerDialog(
    nativeHandle: Long,
    onStartLink: (mode: Int, ip: String, port: Int, clockPort: Int, roomName: String) -> Int,
    onStopLink: () -> Unit,
    onStatusRefresh: () -> LinkStatusInfo,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    StormModalDialog(
        onDismissRequest = onDismiss,
        showBottomBackButton = true,
        maxWidth = 540.dp,
    ) {
        Surface(
            color = colors.bg,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 760.dp)
                .border(1.dp, colors.line, RoundedCornerShape(22.dp)),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Icon(Icons.Filled.Cable, contentDescription = null, tint = colors.green, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.mp_title),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = colors.text)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    MultiplayerPanelContent(
                        nativeHandle = nativeHandle,
                        onStartLink = onStartLink,
                        onStopLink = onStopLink,
                        onStatusRefresh = onStatusRefresh,
                    )
                }
            }
        }
    }
}
