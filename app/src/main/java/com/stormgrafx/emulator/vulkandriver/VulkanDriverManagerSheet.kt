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


internal data class PendingDriverInstall(
    val downloadKey: String,
    val displayName: String,
    val urls: List<String>,
    val sourceRepo: String,
    val assetFileName: String,
    val releaseVersion: String? = null,
)

@Composable
fun VulkanDriverManagerSheet(
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var gpuProfile by remember {
        mutableStateOf(
            GpuDeviceProfile(
                telemetry = GraphicsTelemetry(
                    vulkanSupported = false,
                    gpuName = "",
                    vulkanDeviceApi = "",
                    vulkanInstanceApi = "",
                    glesVersion = "3.0",
                ),
                gpuDescription = "",
                vendorFamily = GpuVendorFamily.OTHER,
                adrenoSubFamily = AdrenoSubFamily.NON_ADRENO,
                maliArchFamily = MaliArchFamily.NON_MALI,
                isAdrenoTurnipCapable = false,
                isMalisx2Supported = false,
                hasPanfrostKernel = false,
                driverInfo = "",
                recommendedDriverTitle = null,
                supportsCustomDrivers = false,
                blockReason = null,
            )
        )
    }
    val installedDrivers = GrafxPrefs.installedVulkanDriversState.value
    val activeDriverPath = GrafxPrefs.coreConfigState.value.customVulkanDriverPath

    var selectedTab by remember { mutableIntStateOf(0) }
    var repoGroups by remember { mutableStateOf<List<VulkanDriverRepoGroup>>(emptyList()) }
    var isSyncingRepos by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(DriverRepoCategory.ALL) }
    var downloadState by remember { mutableStateOf<DriverDownloadState>(DriverDownloadState.Idle) }
    var activeDownloadJob by remember { mutableStateOf<Job?>(null) }
    var isImportingLocal by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // msg to isError
    var pendingDelete by remember { mutableStateOf<InstalledVulkanDriver?>(null) }
    var pending8xxWarn by remember { mutableStateOf<PendingDriverInstall?>(null) }

    val recommendedRepoIds = remember(gpuProfile) { VulkanDriverRepository.getRecommendedRepoIds(gpuProfile) }
    val supportedCatalogGroups = remember(repoGroups, gpuProfile) {
        if (!gpuProfile.supportsCustomDrivers) {
            emptyList()
        } else if (gpuProfile.isAdrenoTurnipCapable || gpuProfile.isMalisx2Supported) {
            repoGroups.filter { VulkanDriverRepository.isRepoSupportedOnDevice(it.spec.id, gpuProfile) }
        } else {
            emptyList()
        }
    }
    val recommendedGroups = remember(repoGroups, gpuProfile) {
        VulkanDriverRepository.filterRecommendedGroups(repoGroups, gpuProfile)
    }

    fun syncRepos(force: Boolean) {
        scope.launch {
            isSyncingRepos = true
            repoGroups = VulkanDriverRepository.fetchAllRepositories(context, forceRefresh = force)
            isSyncingRepos = false
        }
    }

    LaunchedEffect(activeDriverPath) {
        val (profile, cached) = withContext(Dispatchers.IO) {
            VulkanDriverManager.syncInstalledDriversFromDisk(context)
            VulkanDriverRepository.detectGpuProfile(context) to
                VulkanDriverRepository.getCachedAllRepositories(context)
        }
        gpuProfile = profile
        repoGroups = cached
        syncRepos(force = false)
    }

    fun startInstall(req: PendingDriverInstall) {
        if (downloadState is DriverDownloadState.Downloading || isImportingLocal) return
        activeDownloadJob?.cancel()
        activeDownloadJob = scope.launch {
            downloadState = DriverDownloadState.Downloading(
                key = req.downloadKey,
                displayName = req.displayName,
                bytesRead = 0L,
                totalBytes = -1L,
                percent = -1,
            )
            val result = VulkanDriverManager.downloadAndInstall(
                context = context,
                urls = req.urls,
                fallbackDisplayName = req.displayName,
                sourceRepo = req.sourceRepo,
                assetFileName = req.assetFileName,
                fallbackVersion = req.releaseVersion,
            ) { bytes, total, pct ->
                downloadState = DriverDownloadState.Downloading(
                    key = req.downloadKey,
                    displayName = req.displayName,
                    bytesRead = bytes,
                    totalBytes = total,
                    percent = pct,
                )
            }
            result.onSuccess { drv ->
                downloadState = DriverDownloadState.Idle
                statusBanner = context.getString(R.string.vk_mgr_installed_ok_fmt, drv.displayName) to false
            }.onFailure { err ->
                downloadState = DriverDownloadState.Idle
                statusBanner = mapDriverErrorMessage(context, err) to true
            }
        }
    }

    fun requestInstallAsset(repo: VulkanDriverRepoSpec, release: VulkanDriverRelease, asset: VulkanDriverAsset) {
        val cleanAsset = asset.name
            .removeSuffix(".adpkg.zip")
            .removeSuffix(".zip")
            .removeSuffix(".adpkg")
        val displayName = if (release.assets.size > 1) "${release.title} - $cleanAsset" else release.title
        val req = PendingDriverInstall(
            downloadKey = asset.downloadUrl,
            displayName = displayName,
            urls = asset.allUrls(),
            sourceRepo = repo.id,
            assetFileName = asset.name,
            releaseVersion = release.tagName.takeIf { it.isNotBlank() },
        )
        val warn8xx = gpuProfile.isAdrenoTurnipCapable &&
            VulkanDriverRepository.isDriverPotentiallyIncompatibleWithAdreno8xx(
                driverName = "$displayName ${asset.name}",
                description = "${repo.displayName} ${release.releaseNotes}",
                version = release.tagName,
                subFamily = gpuProfile.adrenoSubFamily,
            )
        if (warn8xx) {
            pending8xxWarn = req
        } else {
            startInstall(req)
        }
    }

    fun installStormQuick() {
        val liveRelease = repoGroups.firstOrNull { it.spec.id == "storm_driver" }?.releases?.firstOrNull()
        val liveAsset = liveRelease?.assets?.firstOrNull()
        val urls = if (liveAsset != null) {
            if (liveAsset.name.equals("STORM_DRIVER_12.0.0.zip", ignoreCase = true)) {
                (liveAsset.allUrls() + VulkanDriverRepository.STORM_DRIVER_MIRRORS).distinct()
            } else {
                liveAsset.allUrls()
            }
        } else {
            VulkanDriverRepository.STORM_DRIVER_MIRRORS
        }
        startInstall(
            PendingDriverInstall(
                downloadKey = "storm_quick",
                displayName = liveRelease?.title ?: "STORM DRIVER 13.0.0",
                urls = urls,
                sourceRepo = "storm_driver",
                assetFileName = liveAsset?.name ?: "STORM_DRIVER_13.0.0.zip",
                releaseVersion = liveRelease?.tagName ?: "13.0.0",
            )
        )
    }

    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && !isImportingLocal && downloadState !is DriverDownloadState.Downloading) {
            scope.launch {
                isImportingLocal = true
                val res = VulkanDriverManager.importFromUri(context, uri)
                isImportingLocal = false
                res.onSuccess { drv ->
                    statusBanner = context.getString(R.string.vk_mgr_installed_ok_fmt, drv.displayName) to false
                }.onFailure { err ->
                    statusBanner = mapDriverErrorMessage(context, err) to true
                }
            }
        }
    }

    fun launchZipPicker() {
        zipPicker.launch(
            arrayOf(
                "application/zip",
                "application/x-zip-compressed",
                "application/octet-stream",
                "application/x-compressed",
                "*/*",
            )
        )
    }

    fun clearShaderCache() {
        scope.launch {
            val count = withContext(Dispatchers.IO) { VulkanDriverManager.clearShaderCache(context) }
            statusBanner = context.getString(R.string.vk_mgr_caches_cleared_fmt, count) to false
        }
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.vk_mgr_title),
        subtitle = gpuProfile.telemetry.gpuName.ifBlank { gpuProfile.gpuDescription },
        icon = Icons.Filled.Memory,
        iconTint = colors.green,
        maxWidth = 820.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
        headerAction = {
            if (gpuProfile.supportsCustomDrivers) {
                val busy = downloadState is DriverDownloadState.Downloading || isImportingLocal
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(enabled = !busy, onClick = { launchZipPicker() }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Filled.FileOpen,
                            contentDescription = stringResource(R.string.vk_mgr_import_zip),
                            tint = colors.text,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = { syncRepos(force = true) }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.vk_mgr_refresh),
                            tint = colors.text,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
                    GpuTelemetryHeader(
                        profile = gpuProfile,
                        installedDrivers = installedDrivers,
                        activeDriverPath = activeDriverPath,
                    )

                    // Status / Error Banner (green on success, red on error)
                    statusBanner?.let { (msg, isErr) ->
                        val bAccent = if (isErr) colors.red else colors.green
                        val bBg = if (isErr) colors.red.copy(alpha = 0.14f) else colors.greenDim
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bBg)
                                .border(1.dp, bAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(msg, color = bAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = null,
                                tint = bAccent,
                                modifier = Modifier.size(16.dp).clickable { statusBanner = null },
                            )
                        }
                    }

                    // Active Download Progress Banner with Cancel
                    val dl = downloadState as? DriverDownloadState.Downloading
                    if (dl != null) {
                        ActiveDriverDownloadBanner(
                            state = dl,
                            onCancel = {
                                VulkanDriverManager.cancelActiveDownload()
                                activeDownloadJob?.cancel()
                                downloadState = DriverDownloadState.Idle
                            },
                        )
                    }

                    if (!gpuProfile.supportsCustomDrivers) {
                        BlockedDeviceContent(
                            profile = gpuProfile,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        // 1:1 STORM DS Tab Order: Installed | Repositories | For your GPU
                        TabRow(
                            selectedTabIndex = selectedTab,
                            backgroundColor = colors.surface,
                            contentColor = colors.green,
                            indicator = { tabPositions ->
                                if (selectedTab < tabPositions.size) {
                                    TabRowDefaults.Indicator(
                                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                        color = colors.green,
                                        height = 3.dp,
                                    )
                                }
                            },
                        ) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                text = {
                                    Text(
                                        text = stringResource(R.string.vk_mgr_tab_installed, installedDrivers.size + 1),
                                        color = if (selectedTab == 0) colors.green else colors.text2,
                                        fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        softWrap = false,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                text = {
                                    Text(
                                        text = stringResource(R.string.vk_mgr_tab_catalog, supportedCatalogGroups.size),
                                        color = if (selectedTab == 1) colors.green else colors.text2,
                                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        softWrap = false,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                            Tab(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                text = {
                                    Text(
                                        text = stringResource(R.string.vk_mgr_tab_recommended),
                                        color = if (selectedTab == 2) colors.green else colors.text2,
                                        fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        softWrap = false,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (selectedTab) {
                                0 -> InstalledDriversTabContent(
                                    profile = gpuProfile,
                                    installedDrivers = installedDrivers,
                                    activeDriverPath = activeDriverPath,
                                    isBusy = dl != null || isImportingLocal,
                                    onSelectSystem = { VulkanDriverSafeProbe.clearDriverState(context); VulkanDriverManager.setSystemDriver() },
                                    onSelectDriver = { VulkanDriverSafeProbe.clearDriverState(context, it.soPath); VulkanDriverManager.selectDriver(it) },
                                    onDeleteDriver = { pendingDelete = it },
                                    onInstallStorm = { installStormQuick() },
                                    onImportZip = { launchZipPicker() },
                                    onClearCache = { clearShaderCache() },
                                )
                                1 -> CatalogDriversTabContent(
                                    profile = gpuProfile,
                                    repoGroups = supportedCatalogGroups,
                                    recommendedRepoIds = recommendedRepoIds,
                                    installedDrivers = installedDrivers,
                                    activeDriverPath = activeDriverPath,
                                    searchQuery = searchQuery,
                                    selectedCategory = selectedCategory,
                                    isSyncing = isSyncingRepos,
                                    isBusy = dl != null || isImportingLocal,
                                    onSearchQueryChange = { searchQuery = it },
                                    onCategorySelect = { selectedCategory = it },
                                    onSelectDriver = { VulkanDriverSafeProbe.clearDriverState(context, it.soPath); VulkanDriverManager.selectDriver(it) },
                                    onInstallAsset = { repo, rel, asset -> requestInstallAsset(repo, rel, asset) },
                                    onImportZip = { launchZipPicker() },
                                )
                                else -> RecommendedDriversTabContent(
                                    profile = gpuProfile,
                                    recommendedGroups = recommendedGroups,
                                    installedDrivers = installedDrivers,
                                    activeDriverPath = activeDriverPath,
                                    isBusy = dl != null || isImportingLocal,
                                    isSyncing = isSyncingRepos,
                                    onSelectSystem = { VulkanDriverSafeProbe.clearDriverState(context); VulkanDriverManager.setSystemDriver() },
                                    onInstallStorm = { installStormQuick() },
                                    onSelectDriver = { VulkanDriverSafeProbe.clearDriverState(context, it.soPath); VulkanDriverManager.selectDriver(it) },
                                    onInstallAsset = { repo, rel, asset -> requestInstallAsset(repo, rel, asset) },
                                    onImportZip = { launchZipPicker() },
                                )
                            }
                        }
                    }
        }
    }

    pendingDelete?.let { target ->
        StormDsDialogScaffold(
            onDismiss = { pendingDelete = null },
            title = stringResource(R.string.vk_mgr_delete_title),
            subtitle = target.displayName,
            icon = Icons.Filled.Delete,
            iconTint = colors.red,
            maxWidth = 520.dp,
            maxHeightFraction = 0.85f,
            showBottomBackButton = true,
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.vk_mgr_delete_msg_fmt, target.displayName),
                    color = colors.text2,
                    fontSize = 13.sp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        onClick = { pendingDelete = null },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.cancel), color = colors.text2)
                    }
                    Button(
                        onClick = {
                            VulkanDriverManager.deleteDriver(context, target.id)
                            pendingDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(backgroundColor = colors.red),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.vk_mgr_delete), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    pending8xxWarn?.let { pending ->
        StormDsDialogScaffold(
            onDismiss = { pending8xxWarn = null },
            title = stringResource(R.string.vk_mgr_warn_8xx_title),
            icon = Icons.Filled.Warning,
            iconTint = WatermelonColors.gold,
            maxWidth = 460.dp,
            maxHeightFraction = 0.85f,
            showBottomBackButton = true,
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.vk_mgr_warn_8xx_msg_fmt, pending.displayName),
                    color = colors.text2,
                    fontSize = 13.sp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        onClick = { pending8xxWarn = null },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.cancel), color = colors.text2)
                    }
                    Button(
                        onClick = {
                            pending8xxWarn = null
                            startInstall(pending)
                        },
                        colors = ButtonDefaults.buttonColors(backgroundColor = WatermelonColors.gold, contentColor = Color.Black),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.vk_mgr_install_anyway), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
