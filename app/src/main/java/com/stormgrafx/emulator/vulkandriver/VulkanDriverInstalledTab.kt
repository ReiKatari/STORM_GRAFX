package com.stormgrafx.emulator.vulkandriver

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.RadioButton
import androidx.compose.material.RadioButtonDefaults
import androidx.compose.material.Surface
import androidx.compose.material.Tab
import androidx.compose.material.TabRow
import androidx.compose.material.TabRowDefaults
import androidx.compose.material.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.GetApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.ui.common.StormBottomBackBar
import com.stormgrafx.emulator.ui.common.StormDialogImmersiveEffect
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonColors
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GpuTelemetryHeader(
    profile: GpuDeviceProfile,
    installedDrivers: List<InstalledVulkanDriver>,
    activeDriverPath: String,
) {
    val colors = watermelon
    val tel = profile.telemetry
    val isCustomActive = activeDriverPath.isNotBlank() && java.io.File(activeDriverPath).isFile
    val activeCustom = activeDriverPath.takeIf { isCustomActive }?.let { path ->
        installedDrivers.firstOrNull { it.soPath == path }
    }
    val activeLabel = activeCustom?.displayName
        ?: activeDriverPath.takeIf { isCustomActive }?.let { File(it).name }
        ?: stringResource(R.string.vk_mgr_system_title)

    val vkVerText = if (tel.vulkanSupported) {
        val ver = tel.vulkanDeviceApi.ifBlank { tel.vulkanInstanceApi }.ifBlank { "1.1" }
        stringResource(R.string.vk_api_fmt, ver)
    } else {
        stringResource(R.string.vid_vk_not_supported)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = colors.surface,
        border = BorderStroke(1.dp, if (profile.supportsCustomDrivers) colors.line else colors.redGlow),
        elevation = 4.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Memory,
                    contentDescription = null,
                    tint = if (profile.supportsCustomDrivers) colors.green else colors.red,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = profile.gpuDescription.ifBlank { profile.vendorFamily.localizedName() },
                    color = colors.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TelemetryPill(
                    text = vkVerText,
                    bg = colors.surface2,
                    fg = colors.text2,
                )
                TelemetryPill(
                    text = activeLabel,
                    bg = if (isCustomActive) colors.greenDim else colors.surface2,
                    fg = if (isCustomActive) colors.green else colors.text2,
                )
                TelemetryPill(
                    text = stringResource(if (isCustomActive) R.string.vk_mgr_mode_custom else R.string.vk_mgr_mode_system),
                    bg = colors.surface3,
                    fg = colors.text3,
                )
                val recommendedTitle = profile.recommendedDriverTitle
                if (profile.supportsCustomDrivers) {
                    val recText = if (!recommendedTitle.isNullOrBlank()) {
                        stringResource(R.string.vk_mgr_recommended_pill_fmt, recommendedTitle)
                    } else {
                        stringResource(R.string.vk_mgr_recommended_pill_fmt, stringResource(R.string.vk_mgr_system_title))
                    }
                    TelemetryPill(
                        text = recText,
                        bg = WatermelonColors.gold.copy(alpha = 0.18f),
                        fg = WatermelonColors.gold,
                    )
                }
            }
            if (profile.driverInfo.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = profile.driverInfo,
                    color = colors.text3,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun BlockedDeviceContent(
    profile: GpuDeviceProfile,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                backgroundColor = colors.surface,
                border = BorderStroke(1.5.dp, colors.red),
                elevation = 4.dp,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.red, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.vk_mgr_blocked_title), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = profile.blockReason?.takeIf { it.isNotBlank() } ?: stringResource(R.string.vk_mgr_blocked_desc),
                        color = colors.text2,
                        fontSize = 13.sp,
                    )
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                backgroundColor = colors.surface,
                border = BorderStroke(1.5.dp, colors.green),
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = true,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = colors.green),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.vk_mgr_system_title), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(stringResource(R.string.vk_mgr_system_sub), color = colors.text2, fontSize = 12.sp)
                    }
                    TelemetryPill(stringResource(R.string.vk_mgr_active_badge), colors.greenDim, colors.green)
                }
            }
        }
    }
}

@Composable
internal fun TelemetryPill(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun ActiveDriverDownloadBanner(
    state: DriverDownloadState.Downloading,
    onCancel: () -> Unit,
) {
    val colors = watermelon
    val mbUnit = stringResource(R.string.update_dialog_unit_mb)
    val sizeText = when {
        state.totalBytes > 0L -> String.format(
            Locale.getDefault(),
            "%.1f / %.1f %s",
            state.bytesRead / (1024.0 * 1024.0),
            state.totalBytes / (1024.0 * 1024.0),
            mbUnit,
        )
        state.bytesRead > 0L -> stringResource(R.string.update_dialog_size_mb_fmt, state.bytesRead / (1024.0 * 1024.0))
        else -> "..."
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(10.dp),
        color = colors.surface2,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.vk_mgr_downloading_fmt, state.displayName, sizeText),
                    color = colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (state.percent in 0..100) {
                    Spacer(Modifier.width(6.dp))
                    Text("${state.percent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.cancel),
                    color = colors.red,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onCancel).padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            if (state.percent in 0..100) {
                LinearProgressIndicator(
                    progress = state.percent / 100f,
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = colors.green,
                    backgroundColor = colors.surface3,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = colors.green,
                    backgroundColor = colors.surface3,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InstalledDriversTabContent(
    profile: GpuDeviceProfile,
    installedDrivers: List<InstalledVulkanDriver>,
    activeDriverPath: String,
    isBusy: Boolean,
    onSelectSystem: () -> Unit,
    onSelectDriver: (InstalledVulkanDriver) -> Unit,
    onDeleteDriver: (InstalledVulkanDriver) -> Unit,
    onInstallStorm: () -> Unit,
    onImportZip: () -> Unit,
    onClearCache: () -> Unit,
) {
    val colors = watermelon
    val isSystemActive = activeDriverPath.isBlank() || !java.io.File(activeDriverPath).isFile
    val isSystemRecommended = !profile.isAdrenoTurnipCapable && !profile.isMalisx2Supported
    val stormInstalled = installedDrivers.any {
        it.sourceRepo == "storm_driver" || it.displayName.contains("STORM", ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (profile.isAdrenoTurnipCapable) {
            item {
                StormQuickInstallCard(isInstalled = stormInstalled, isBusy = isBusy, onClick = onInstallStorm)
            }
        } else if (profile.isMalisx2Supported) {
            item {
                Malisx2CompatibilityCard(profile = profile)
            }
        } else {
            item {
                NonAdrenoCompatibilityCard(profile = profile)
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onSelectSystem() },
                shape = RoundedCornerShape(12.dp),
                backgroundColor = colors.surface,
                border = BorderStroke(
                    width = if (isSystemActive) 1.5.dp else 1.dp,
                    color = when {
                        isSystemActive -> colors.green
                        isSystemRecommended -> WatermelonColors.gold
                        else -> colors.line
                    },
                ),
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = isSystemActive,
                        onClick = onSelectSystem,
                        colors = RadioButtonDefaults.colors(selectedColor = colors.green, unselectedColor = colors.text3),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.vk_mgr_system_title),
                                color = colors.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (isSystemRecommended) {
                                Spacer(Modifier.width(6.dp))
                                TelemetryPill(
                                    text = stringResource(R.string.vk_mgr_recommended_badge),
                                    bg = WatermelonColors.gold.copy(alpha = 0.2f),
                                    fg = WatermelonColors.gold,
                                )
                            }
                        }
                        Text(stringResource(R.string.vk_mgr_system_sub), color = colors.text2, fontSize = 12.sp)
                    }
                    if (isSystemActive) {
                        TelemetryPill(stringResource(R.string.vk_mgr_active_badge), colors.greenDim, colors.green)
                    }
                }
            }
        }

        if (installedDrivers.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    backgroundColor = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    Text(stringResource(R.string.vk_mgr_no_installed), color = colors.text3, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
                }
            }
        } else {
            items(installedDrivers, key = { it.id }) { drv ->
                val isActive = activeDriverPath == drv.soPath
                val isCompatible = VulkanDriverRepository.isDriverCompatibleWithCurrentGpu(
                    driverName = "${drv.displayName} ${drv.soFileName}",
                    description = drv.description,
                    version = drv.driverVersion,
                    sourceRepo = drv.sourceRepo ?: drv.assetFileName,
                    profile = profile,
                )
                val sizeLabel = remember(drv.id, drv.driverDir) { VulkanDriverManager.computeInstalledDriverSize(drv) }
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onSelectDriver(drv) },
                    shape = RoundedCornerShape(12.dp),
                    backgroundColor = colors.surface,
                    border = BorderStroke(
                        if (isActive) 1.5.dp else 1.dp,
                        when {
                            isActive -> colors.green
                            !isCompatible -> WatermelonColors.gold.copy(alpha = 0.65f)
                            else -> colors.line
                        },
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = isActive,
                                onClick = { onSelectDriver(drv) },
                                colors = RadioButtonDefaults.colors(selectedColor = colors.green, unselectedColor = colors.text3),
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(drv.displayName, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                drv.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                    Text(desc, color = colors.text2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            IconButton(onClick = { onDeleteDriver(drv) }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.vk_mgr_delete), tint = colors.red)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (isActive) {
                                TelemetryPill(stringResource(R.string.vk_mgr_active_badge), colors.greenDim, colors.green)
                            }
                            if (!isCompatible) {
                                TelemetryPill(stringResource(R.string.vk_mgr_incompatible_badge), colors.redGlow, colors.red)
                            }
                            TelemetryPill(drv.soFileName, colors.surface2, colors.text2)
                            sizeLabel?.let { TelemetryPill(it, colors.surface2, colors.text3) }
                            drv.driverVersion?.takeIf { it.isNotBlank() }?.let { ver ->
                                TelemetryPill(stringResource(R.string.vk_mgr_meta_version_fmt, ver), colors.surface3, colors.text2)
                            }
                            drv.author?.takeIf { it.isNotBlank() }?.let { auth ->
                                TelemetryPill(stringResource(R.string.vk_mgr_meta_author_fmt, auth), colors.surface3, colors.text3)
                            }
                        }
                    }
                }
            }
        }

        // Bottom dual action buttons: Import ZIP + Clear shader cache (1:1 STORM DS)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = onImportZip,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.line),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Filled.FileOpen, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.vk_mgr_import_zip), color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = onClearCache,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.line),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = colors.text2, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.vk_mgr_clear_cache), color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun Malisx2CompatibilityCard(profile: GpuDeviceProfile) {
    val colors = watermelon
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = colors.surface,
        border = BorderStroke(1.5.dp, colors.green.copy(alpha = 0.75f)),
        elevation = 4.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = colors.green, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.vk_mgr_malisx2_title, profile.maliArchFamily.localizedName()),
                    color = colors.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.vk_mgr_malisx2_desc),
                color = colors.text2,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
    }
}
