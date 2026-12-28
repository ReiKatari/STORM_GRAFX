@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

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
internal fun NonAdrenoCompatibilityCard(
    profile: GpuDeviceProfile,
    showEmptyReposNotice: Boolean = false,
) {
    val colors = watermelon
    val gpuLabel = profile.gpuDescription.ifBlank { profile.vendorFamily.localizedName() }
    val baseDescription = if (profile.vendorFamily == GpuVendorFamily.ARM_MALI) {
        stringResource(R.string.vk_mgr_non_adreno_mali_desc)
    } else {
        stringResource(R.string.vk_mgr_non_adreno_other_desc_fmt, gpuLabel)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = colors.surface,
        border = BorderStroke(1.dp, WatermelonColors.gold.copy(alpha = 0.65f)),
        elevation = 3.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = WatermelonColors.gold, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.vk_mgr_non_adreno_title_fmt, profile.vendorFamily.localizedName()),
                    color = colors.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(text = baseDescription, color = colors.text2, fontSize = 12.sp, lineHeight = 17.sp)
            if (profile.hasPanfrostKernel) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.vk_mgr_non_adreno_panfrost),
                    color = colors.green,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (showEmptyReposNotice) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.vk_mgr_non_adreno_no_repos),
                    color = colors.text3,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
internal fun RecommendedDriversTabContent(
    profile: GpuDeviceProfile,
    recommendedGroups: List<VulkanDriverRepoGroup>,
    installedDrivers: List<InstalledVulkanDriver>,
    activeDriverPath: String,
    isBusy: Boolean,
    isSyncing: Boolean,
    onSelectSystem: () -> Unit,
    onInstallStorm: () -> Unit,
    onSelectDriver: (InstalledVulkanDriver) -> Unit,
    onInstallAsset: (VulkanDriverRepoSpec, VulkanDriverRelease, VulkanDriverAsset) -> Unit,
    onImportZip: () -> Unit,
) {
    val colors = watermelon
    val buttonContentColor = if (colors.isDark) Color.Black else Color.White
    val stormInstalled = installedDrivers.any {
        it.sourceRepo == "storm_driver" || it.displayName.contains("STORM", ignoreCase = true)
    }
    val adviceRes = when (profile.adrenoSubFamily) {
        AdrenoSubFamily.ADRENO_840_PLUS -> R.string.vk_mgr_series_840
        AdrenoSubFamily.ADRENO_8XX_ELITE -> R.string.vk_mgr_series_8xx
        AdrenoSubFamily.ADRENO_710_720 -> R.string.vk_mgr_series_710
        AdrenoSubFamily.ADRENO_7XX_MODERN -> R.string.vk_mgr_series_7xx
        AdrenoSubFamily.ADRENO_6XX -> R.string.vk_mgr_series_6xx
        AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN,
        AdrenoSubFamily.NON_ADRENO,
        -> if (profile.isMalisx2Supported) R.string.vk_mgr_advice_mali else R.string.vk_mgr_advice_system
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                backgroundColor = colors.surface,
                border = BorderStroke(1.dp, colors.green),
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = WatermelonColors.gold)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(adviceRes), color = colors.text, fontSize = 13.sp)
                }
            }
        }

        if (isSyncing) {
            item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp), color = colors.green, backgroundColor = colors.surface3)
            }
        }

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
                NonAdrenoCompatibilityCard(profile = profile, showEmptyReposNotice = true)
            }
            item {
                val isSystemActive = activeDriverPath.isBlank() || !java.io.File(activeDriverPath).isFile
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    backgroundColor = colors.surface,
                    border = BorderStroke(1.5.dp, if (isSystemActive) colors.green else WatermelonColors.gold),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.vk_mgr_system_title), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(stringResource(R.string.vk_mgr_system_sub), color = colors.text2, fontSize = 12.sp)
                        if (isSystemActive) {
                            TelemetryPill(stringResource(R.string.vk_mgr_active_badge), colors.greenDim, colors.green)
                        } else {
                            Button(
                                onClick = onSelectSystem,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(backgroundColor = colors.green, contentColor = buttonContentColor),
                            ) {
                                Text(stringResource(R.string.vk_mgr_activate), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        items(recommendedGroups, key = { "rec_${it.spec.id}" }) { group ->
            RepoGroupCard(
                group = group,
                isRecommended = true,
                expanded = true,
                searchQuery = "",
                onToggleExpand = {},
                installedDrivers = installedDrivers,
                activeDriverPath = activeDriverPath,
                isBusy = isBusy,
                maxReleasesShown = 3,
                onSelectDriver = onSelectDriver,
                onInstallAsset = { rel, asset -> onInstallAsset(group.spec, rel, asset) },
            )
        }

        item {
            OutlinedButton(
                enabled = !isBusy,
                onClick = onImportZip,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.line),
            ) {
                Icon(Icons.Filled.FileOpen, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.vk_mgr_import_zip), color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
internal fun CatalogDriversTabContent(
    profile: GpuDeviceProfile,
    repoGroups: List<VulkanDriverRepoGroup>,
    recommendedRepoIds: List<String>,
    installedDrivers: List<InstalledVulkanDriver>,
    activeDriverPath: String,
    searchQuery: String,
    selectedCategory: DriverRepoCategory,
    isSyncing: Boolean,
    isBusy: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onCategorySelect: (DriverRepoCategory) -> Unit,
    onSelectDriver: (InstalledVulkanDriver) -> Unit,
    onInstallAsset: (VulkanDriverRepoSpec, VulkanDriverRelease, VulkanDriverAsset) -> Unit,
    onImportZip: () -> Unit,
) {
    val colors = watermelon
    val buttonContentColor = if (colors.isDark) Color.Black else Color.White
    val query = searchQuery.trim()
    val expandedMap = remember { mutableStateMapOf("storm_driver" to true) }

    val availableCategories = remember(repoGroups) {
        val cats = repoGroups.map { it.spec.category }.toSet()
        buildList {
            add(DriverRepoCategory.ALL)
            if (DriverRepoCategory.STORM in cats) add(DriverRepoCategory.STORM)
            if (DriverRepoCategory.MALI in cats) add(DriverRepoCategory.MALI)
            if (DriverRepoCategory.TURNIP in cats) add(DriverRepoCategory.TURNIP)
            if (DriverRepoCategory.QUALCOMM_8XX in cats) add(DriverRepoCategory.QUALCOMM_8XX)
            if (DriverRepoCategory.ADRENO_710 in cats) add(DriverRepoCategory.ADRENO_710)
        }
    }
    val effectiveCategory = if (selectedCategory in availableCategories) selectedCategory else DriverRepoCategory.ALL

    val filtered = remember(repoGroups, query, effectiveCategory) {
        repoGroups.filter { group ->
            val catOk = effectiveCategory == DriverRepoCategory.ALL || group.spec.category == effectiveCategory
            if (!catOk) return@filter false
            if (query.isBlank()) return@filter true
            group.spec.displayName.contains(query, ignoreCase = true) ||
                group.spec.repoPath.contains(query, ignoreCase = true) ||
                group.releases.any { rel ->
                    rel.title.contains(query, ignoreCase = true) ||
                        rel.tagName.contains(query, ignoreCase = true) ||
                        rel.assets.any { it.name.contains(query, ignoreCase = true) }
                }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.vk_mgr_search_hint), color = colors.text3, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = colors.text2) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear), tint = colors.text2)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = colors.text,
                cursorColor = colors.green,
                focusedBorderColor = colors.green,
                unfocusedBorderColor = colors.line,
                backgroundColor = colors.surface,
            ),
        )

        if (availableCategories.size > 1) {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
                availableCategories.forEach { cat ->
                    val label = when (cat) {
                        DriverRepoCategory.ALL -> stringResource(R.string.vk_mgr_cat_all, repoGroups.size)
                        DriverRepoCategory.STORM -> stringResource(R.string.vk_mgr_cat_storm)
                            DriverRepoCategory.MALI -> "ARM Mali / PanVK"
                        DriverRepoCategory.TURNIP -> stringResource(R.string.vk_mgr_cat_turnip)
                        DriverRepoCategory.QUALCOMM_8XX -> stringResource(R.string.vk_mgr_cat_8xx)
                        DriverRepoCategory.ADRENO_710 -> stringResource(R.string.vk_mgr_cat_710)
                    }
                    val sel = effectiveCategory == cat
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (sel) colors.green else colors.surface,
                        border = BorderStroke(1.dp, if (sel) colors.green else colors.line),
                        modifier = Modifier.clickable { onCategorySelect(cat) },
                    ) {
                        Text(
                            text = label,
                            color = if (sel) buttonContentColor else colors.text,
                            fontSize = 12.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        if (isSyncing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp).height(3.dp),
                color = colors.green,
                backgroundColor = colors.surface3,
            )
            Text(
                text = stringResource(R.string.vk_mgr_loading),
                color = colors.text2,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (filtered.isEmpty() && !isSyncing) {
                if (repoGroups.isEmpty() && !profile.isAdrenoTurnipCapable && !profile.isMalisx2Supported) {
                    item {
                        NonAdrenoCompatibilityCard(profile = profile, showEmptyReposNotice = true)
                    }
                    item {
                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = onImportZip,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.line),
                        ) {
                            Icon(Icons.Filled.FileOpen, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.vk_mgr_import_zip), color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                } else {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), backgroundColor = colors.surface) {
                            Text(stringResource(R.string.vk_mgr_no_matches), color = colors.text2, modifier = Modifier.padding(16.dp))
                        }
                    }
                }
            } else {
                items(filtered, key = { it.spec.id }) { group ->
                    val expanded = if (query.isNotBlank()) true else (expandedMap[group.spec.id] == true)
                    RepoGroupCard(
                        group = group,
                        isRecommended = group.spec.id in recommendedRepoIds,
                        expanded = expanded,
                        searchQuery = query,
                        onToggleExpand = { expandedMap[group.spec.id] = !expanded },
                        installedDrivers = installedDrivers,
                        activeDriverPath = activeDriverPath,
                        isBusy = isBusy,
                        maxReleasesShown = 8,
                        onSelectDriver = onSelectDriver,
                        onInstallAsset = { rel, asset -> onInstallAsset(group.spec, rel, asset) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun StormQuickInstallCard(
    isInstalled: Boolean,
    isBusy: Boolean,
    onClick: () -> Unit,
) {
    val colors = watermelon
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = colors.surface,
        border = BorderStroke(1.5.dp, WatermelonColors.gold),
        elevation = 5.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = WatermelonColors.gold)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.vk_mgr_storm_title),
                            color = colors.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                        TelemetryPill(
                            text = stringResource(R.string.vk_mgr_recommended_badge),
                            bg = WatermelonColors.gold.copy(alpha = 0.2f),
                            fg = WatermelonColors.gold,
                        )
                    }
                    Text(stringResource(R.string.vk_mgr_storm_sub), color = colors.text2, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onClick,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = WatermelonColors.gold, contentColor = Color.Black),
            ) {
                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(if (isInstalled) R.string.vk_mgr_storm_reinstall else R.string.vk_mgr_storm_install),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
