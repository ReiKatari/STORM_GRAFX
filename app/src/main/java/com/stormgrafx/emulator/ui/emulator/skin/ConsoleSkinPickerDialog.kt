package com.stormgrafx.emulator.ui.emulator.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormDsSwitch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon

@Composable
fun ConsoleSkinPickerDialog(
    initialSystem: ConsoleSystem,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(initialSystem) }

    val activeProfile = GrafxPrefs.overlayStates[activeTab]?.value ?: GrafxPrefs.getOverlayProfile(activeTab)
    val selectedKey = if (!activeProfile.enable3dShell) {
        GrafxSkinId.NONE.key
    } else {
        GrafxPrefs.skinStates[activeTab]?.value ?: GrafxPrefs.defaultSkinFor(activeTab)
    }
    val dimming = GrafxPrefs.skinDimmingStates[activeTab]?.intValue ?: 100
    val skins = remember(activeTab) { GrafxSkinId.forSystem(activeTab) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.skin_title),
        subtitle = stringResource(R.string.skin_subtitle),
        icon = Icons.Filled.Devices,
        iconTint = colors.green,
        maxWidth = 760.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
            Spacer(Modifier.height(10.dp))

                // NEC 11-System Tabs
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                ) {
                    ConsoleSystem.entries.forEach { sys ->
                        val selected = sys == activeTab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.green else colors.surface2)
                                .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                .clickable { activeTab = sys }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = sys.label,
                                color = if (selected) Color(0xFF05060A) else colors.text,
                                fontFamily = WatermelonMono,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Enable 3D Console Shell Switch
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = stringResource(R.string.ctrl_enable_3d_shell),
                            color = colors.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.ctrl_enable_3d_shell_sub),
                            color = colors.text2,
                            fontSize = 11.sp,
                        )
                    }
                    StormDsSwitch(
                        checked = activeProfile.enable3dShell,
                        onCheckedChange = { checked -> GrafxPrefs.set3dShellEnabled(activeTab, checked) },
                    )
                }

                // Night dimming slider
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.skin_brightness_fmt, activeTab.label), color = colors.text2, fontSize = 12.sp)
                        Text("$dimming%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = dimming.toFloat(),
                        onValueChange = { GrafxPrefs.setSkinDimming(activeTab, it.toInt()) },
                        valueRange = 30f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.green,
                            activeTrackColor = colors.green,
                            inactiveTrackColor = colors.surface3,
                        ),
                    )
                }

                // 2-Column Live Canvas Preview Grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 420.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(skins, key = { "${activeTab.name}_${it.key}" }) { skin ->
                        val isSelected = skin.key.equals(selectedKey, ignoreCase = true)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) colors.green.copy(alpha = 0.14f) else colors.surface2)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) colors.green else colors.line,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable {
                                    GrafxPrefs.setSkinKey(activeTab, skin.key)
                                }
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.85f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF0A0E17))
                                    .border(0.8.dp, colors.line, RoundedCornerShape(10.dp)),
                            ) {
                                SkinMiniPreview(
                                    system = activeTab,
                                    skinId = skin,
                                    dimming = dimming,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(colors.green),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = skin.localizedLabel(context),
                                color = if (isSelected) colors.green else colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                minLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 14.sp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
    }
}

@Composable
private fun SkinMiniPreview(
    system: ConsoleSystem,
    skinId: GrafxSkinId,
    dimming: Int,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val wPx = with(density) { maxWidth.toPx() }.toInt().coerceAtLeast(1)
        val hPx = with(density) { maxHeight.toPx() }.toInt().coerceAtLeast(1)
        val natW = if (system.isComputer) 640 else 256
        val natH = if (system.isComputer) 400 else 240
        val rect = remember(wPx, hPx, system, skinId) {
            computeGameViewportRect(wPx, hPx, system, skinId, 0, natW, natH)
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (skinId == GrafxSkinId.NONE) {
                drawRoundRect(
                    color = Color(0xFF334155),
                    topLeft = Offset(10f, 10f),
                    size = Size((size.width - 20f).coerceAtLeast(8f), (size.height - 20f).coerceAtLeast(8f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f),
                )
            } else {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF0F2B46), Color(0xFF1D4E89), Color(0xFF38BDF8)),
                        startY = rect.top,
                        endY = rect.bottom,
                    ),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                )
            }
        }
        if (skinId == GrafxSkinId.NONE) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "FULLSCREEN",
                    color = Color(0xFF94A3B8),
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        ConsoleSkinOverlayView(
            skinId = skinId,
            screenRect = rect,
            dimmingPercent = dimming,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
