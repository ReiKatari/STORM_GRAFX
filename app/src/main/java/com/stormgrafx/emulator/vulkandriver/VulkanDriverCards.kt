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


@Composable
internal fun RepoGroupCard(
    group: VulkanDriverRepoGroup,
    isRecommended: Boolean,
    expanded: Boolean,
    searchQuery: String,
    onToggleExpand: () -> Unit,
    installedDrivers: List<InstalledVulkanDriver>,
    activeDriverPath: String,
    isBusy: Boolean,
    maxReleasesShown: Int,
    onSelectDriver: (InstalledVulkanDriver) -> Unit,
    onInstallAsset: (VulkanDriverRelease, VulkanDriverAsset) -> Unit,
) {
    val colors = watermelon
    val buttonContentColor = if (colors.isDark) Color.Black else Color.White
    val visibleReleases = remember(group.releases, searchQuery, maxReleasesShown) {
        val q = searchQuery.trim()
        val matched = if (q.isBlank() ||
            group.spec.displayName.contains(q, ignoreCase = true) ||
            group.spec.repoPath.contains(q, ignoreCase = true)
        ) {
            group.releases
        } else {
            group.releases.filter { rel ->
                rel.title.contains(q, ignoreCase = true) ||
                    rel.tagName.contains(q, ignoreCase = true) ||
                    rel.assets.any { it.name.contains(q, ignoreCase = true) }
            }.ifEmpty { group.releases }
        }
        matched.take(maxReleasesShown)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = colors.surface,
        border = BorderStroke(
            width = if (group.spec.id == "storm_driver") 1.5.dp else 1.dp,
            color = if (group.spec.id == "storm_driver") WatermelonColors.gold else colors.line,
        ),
        elevation = 3.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (group.spec.id == "storm_driver") Icons.Filled.Bolt else Icons.Filled.Storage,
                    contentDescription = null,
                    tint = if (group.spec.id == "storm_driver") WatermelonColors.gold else colors.green,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = group.spec.displayName,
                            color = colors.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isRecommended) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Filled.Star, contentDescription = null, tint = WatermelonColors.gold, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            TelemetryPill(
                                text = stringResource(R.string.vk_mgr_recommended_badge),
                                bg = WatermelonColors.gold.copy(alpha = 0.2f),
                                fg = WatermelonColors.gold,
                            )
                        }
                    }
                    Text(group.spec.repoPath, color = colors.text3, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (group.releases.isNotEmpty()) {
                    TelemetryPill(stringResource(R.string.vk_mgr_releases_fmt, group.releases.size), colors.surface2, colors.text2)
                }
                Spacer(Modifier.width(4.dp))
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = colors.text2)
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                    if (group.error != null && visibleReleases.isEmpty()) {
                        Text(group.error, color = colors.red, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
                    }
                    visibleReleases.forEach { release ->
                        var showNotes by remember(release.id) { mutableStateOf(false) }
                        Divider(color = colors.line, thickness = 1.dp)
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(release.title, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            if (release.publishedAt.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                Text(release.publishedAt, color = colors.text3, fontSize = 11.sp)
                            }
                        }
                        if (release.isFromOfflineFallback || group.fromCache || release.releaseNotes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (release.isFromOfflineFallback) {
                                    TelemetryPill(
                                        text = stringResource(R.string.vk_mgr_offline_mirror),
                                        bg = WatermelonColors.gold.copy(alpha = 0.16f),
                                        fg = WatermelonColors.gold,
                                    )
                                } else if (group.fromCache) {
                                    TelemetryPill(
                                        text = stringResource(R.string.vk_mgr_cached_badge),
                                        bg = colors.surface2,
                                        fg = colors.text3,
                                    )
                                }
                                if (release.releaseNotes.isNotBlank()) {
                                    Text(
                                        text = stringResource(if (showNotes) R.string.vk_mgr_hide_notes else R.string.vk_mgr_show_notes),
                                        color = colors.green,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { showNotes = !showNotes }.padding(vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        if (showNotes && release.releaseNotes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = release.releaseNotes.take(700),
                                color = colors.text2,
                                fontSize = 11.5.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.bg)
                                    .padding(8.dp),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        release.assets.forEach { asset ->
                            val matching = installedDrivers.firstOrNull { inst ->
                                (inst.sourceRepo == group.spec.id && inst.assetFileName == asset.name) ||
                                    (release.assets.size == 1 && inst.displayName.equals(release.title, ignoreCase = true))
                            }
                            val isActive = matching != null && matching.soPath == activeDriverPath
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = colors.surface2,
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(asset.name, color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        if (asset.sizeBytes > 0L) {
                                            Text(stringResource(R.string.update_dialog_size_mb_fmt, asset.sizeBytes / (1024.0 * 1024.0)), color = colors.text3, fontSize = 11.sp)
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    when {
                                        isActive -> TelemetryPill(stringResource(R.string.vk_mgr_active_badge), colors.greenDim, colors.green)
                                        matching != null -> OutlinedButton(
                                            onClick = { onSelectDriver(matching) },
                                            enabled = !isBusy,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, colors.green),
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.vk_mgr_activate), color = colors.green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        else -> Button(
                                            onClick = { onInstallAsset(release, asset) },
                                            enabled = !isBusy,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(backgroundColor = colors.green, contentColor = buttonContentColor),
                                        ) {
                                            Icon(Icons.Filled.GetApp, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.vk_mgr_install), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}

internal fun mapDriverErrorMessage(context: android.content.Context, t: Throwable): String {
    val ex = t as? VulkanDriverManager.DriverException
    return when (ex?.reason) {
        VulkanDriverManager.DriverException.Reason.InvalidArchive,
        VulkanDriverManager.DriverException.Reason.InvalidZip,
        VulkanDriverManager.DriverException.Reason.NotZip,
        -> context.getString(R.string.vk_mgr_err_invalid_archive)
        VulkanDriverManager.DriverException.Reason.NoDriver,
        VulkanDriverManager.DriverException.Reason.AmbiguousDriver,
        -> context.getString(R.string.vk_mgr_err_no_driver)
        VulkanDriverManager.DriverException.Reason.ApiTooLow ->
            context.getString(R.string.vk_mgr_err_api_low_fmt, ex.detailInt)
        VulkanDriverManager.DriverException.Reason.UnsupportedDevice ->
            context.getString(R.string.vk_mgr_blocked_desc)
        VulkanDriverManager.DriverException.Reason.Cancelled ->
            context.getString(R.string.cancel)
        null ->
            context.getString(R.string.vk_mgr_err_download_fmt, t.localizedMessage ?: t.message ?: context.getString(R.string.err_generic))
    }
}
