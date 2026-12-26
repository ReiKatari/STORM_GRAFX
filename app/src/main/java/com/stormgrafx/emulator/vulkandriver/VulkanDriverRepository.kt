package com.stormgrafx.emulator.vulkandriver

import android.app.ActivityManager
import android.content.Context
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import ru.stormgames.grafx.NativeCore
import java.util.Locale

object VulkanDriverRepository : VulkanDriverRepositoryBase() {

    const val LATEST_STORM_DRIVER_VERSION = "13.0.0"

    const val USER_AGENT = "STORM-GRAFX/1.10.3 (Android)"

    fun readGraphicsTelemetry(context: Context): GraphicsTelemetry {
        val drvPath = runCatching { com.stormgrafx.emulator.data.GrafxPrefs.coreConfigState.value.customVulkanDriverPath }.getOrDefault("")
        val natDir = context.applicationInfo?.nativeLibraryDir.orEmpty()
        val tmpDir = context.cacheDir?.absolutePath.orEmpty()
        val rawVk = runCatching { NativeCore.nativeGetVulkanInfoWithDriver(drvPath, natDir, tmpDir) }
            .getOrElse { runCatching { NativeCore.nativeGetVulkanInfo() }.getOrDefault("") }
            .trim()
        val parts = rawVk.split('|')
        val gpuName = parts.getOrNull(0)?.trim().orEmpty()
        val devApi = parts.getOrNull(1)?.trim().orEmpty()
        val instApi = parts.getOrNull(2)?.trim().orEmpty()
        val driverInfo = parts.getOrNull(3)?.trim().orEmpty()
        val vkSupported = gpuName.isNotBlank() || devApi.isNotBlank()

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val amGles = am?.deviceConfigurationInfo?.glEsVersion?.trim().orEmpty()
        val nativeGles = runCatching { NativeCore.nativeGetGlesVersion() }.getOrDefault("").trim()
        val nativeVerMatch = Regex("""\b([0-9]+\.[0-9]+(?:\.[0-9]+)?)\b""").find(nativeGles)?.groupValues?.getOrNull(1).orEmpty()
        val glesVer = when {
            nativeVerMatch.isNotBlank() && nativeVerMatch.startsWith("3") -> nativeVerMatch
            amGles.isNotBlank() -> amGles
            nativeVerMatch.isNotBlank() -> nativeVerMatch
            else -> "3.0"
        }

        return GraphicsTelemetry(
            vulkanSupported = vkSupported,
            gpuName = gpuName,
            vulkanDeviceApi = devApi,
            vulkanInstanceApi = instApi,
            glesVersion = glesVer,
            driverInfo = driverInfo,
        )
    }

    fun detectGpuProfile(context: Context): GpuDeviceProfile {
        val telemetry = readGraphicsTelemetry(context)
        val adrenoSub = detectAdrenoSubFamily(telemetry.gpuName)
        val sysfs = readSysfsGpuModel()
        val soc = readSocModel()
        val hardware = Build.HARDWARE.orEmpty()
        val combined = "${telemetry.gpuName} $sysfs $soc $hardware".lowercase(Locale.ROOT)

        val vendorFamily = when {
            adrenoSub != AdrenoSubFamily.NON_ADRENO -> GpuVendorFamily.ADRENO
            combined.contains("xclipse") || combined.contains("s5e") || combined.contains("exynos") -> GpuVendorFamily.SAMSUNG_XCLIPSE
            combined.contains("powervr") || combined.contains("rogue") || combined.contains("b-series") -> GpuVendorFamily.POWERVR
            combined.contains("mali") || combined.contains("immortalis") || hardware.lowercase(Locale.ROOT).startsWith("mt") ||
                soc.lowercase(Locale.ROOT).startsWith("mt") || combined.contains("dimensity") || hasMaliKbaseKernel() -> GpuVendorFamily.ARM_MALI
            else -> GpuVendorFamily.OTHER
        }

        val maliArch = if (vendorFamily == GpuVendorFamily.ARM_MALI) {
            val classified = classifyMaliArchFamily("${telemetry.gpuName} $sysfs $soc $hardware")
            if (classified != MaliArchFamily.NON_MALI) classified else MaliArchFamily.UNKNOWN_MALI
        } else {
            MaliArchFamily.NON_MALI
        }

        val malisx2Supported = maliArch.isSupportedByMalisx2() &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            is64BitArmProcess()

        val turnipCapable = adrenoSub != AdrenoSubFamily.NON_ADRENO &&
            adrenoSub != AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN

        val supportsCustom = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && is64BitArmProcess()
        val blockReason = if (!supportsCustom) {
            StormGrafxApplication.appString(R.string.vk_req_arm64)
        } else {
            null
        }

        val bestName = telemetry.gpuName.ifBlank { sysfs }
        val desc = when {
            bestName.isNotBlank() && soc.isNotBlank() && !bestName.contains(soc, ignoreCase = true) -> "$bestName ($soc)"
            bestName.isNotBlank() -> bestName
            vendorFamily == GpuVendorFamily.ADRENO -> "Qualcomm Adreno ($soc)"
            else -> "${vendorFamily.localizedName(context)} (${soc.ifBlank { hardware }})"
        }

        val hasPanfrost = detectPanfrostKernel()
        val recommendedTitle = getRecommendedDriverDisplayTitle(adrenoSub, malisx2Supported)
        val drvInfo = buildString {
            if (telemetry.vulkanDeviceApi.isNotBlank()) {
                append(StormGrafxApplication.appString(R.string.vk_device_api_fmt, telemetry.vulkanDeviceApi))
            }
            if (telemetry.vulkanInstanceApi.isNotBlank()) {
                if (isNotEmpty()) append(" | ")
                append(StormGrafxApplication.appString(R.string.vk_instance_api_fmt, telemetry.vulkanInstanceApi))
            }
            if (telemetry.driverInfo.isNotBlank()) {
                if (isNotEmpty()) append(" | ")
                append(telemetry.driverInfo)
            }
        }

        return GpuDeviceProfile(
            telemetry = telemetry,
            gpuDescription = desc,
            vendorFamily = vendorFamily,
            adrenoSubFamily = adrenoSub,
            maliArchFamily = maliArch,
            isAdrenoTurnipCapable = turnipCapable,
            isMalisx2Supported = malisx2Supported,
            hasPanfrostKernel = hasPanfrost,
            driverInfo = drvInfo,
            recommendedDriverTitle = recommendedTitle,
            supportsCustomDrivers = supportsCustom,
            blockReason = blockReason,
        )
    }

    fun getRecommendedDriverDisplayTitle(
        subFamily: AdrenoSubFamily,
        malisx2Supported: Boolean = false,
    ): String? {
        if (subFamily == AdrenoSubFamily.NON_ADRENO && malisx2Supported) {
            return "malisx2 (Arm Mali PanVK)"
        }
        return when (subFamily) {
            AdrenoSubFamily.ADRENO_840_PLUS -> "STORM DRIVER $LATEST_STORM_DRIVER_VERSION / GameHub 8xx"
            AdrenoSubFamily.ADRENO_8XX_ELITE -> "STORM DRIVER $LATEST_STORM_DRIVER_VERSION / GameHub 8xx"
            AdrenoSubFamily.ADRENO_710_720 -> "STORM DRIVER $LATEST_STORM_DRIVER_VERSION / Vauzi-17 Turnip"
            AdrenoSubFamily.ADRENO_7XX_MODERN,
            AdrenoSubFamily.ADRENO_6XX,
            -> "STORM DRIVER $LATEST_STORM_DRIVER_VERSION / KIMCHI Turnip"
            AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN,
            AdrenoSubFamily.NON_ADRENO,
            -> null
        }
    }

    fun getRecommendedRepoIds(profile: GpuDeviceProfile): List<String> {
        if (profile.adrenoSubFamily == AdrenoSubFamily.NON_ADRENO && profile.isMalisx2Supported) {
            return listOf("malisx2")
        }
        return when (profile.adrenoSubFamily) {
            AdrenoSubFamily.ADRENO_840_PLUS -> listOf("storm_driver", "crueter_8elite", "balemuni")
            AdrenoSubFamily.ADRENO_8XX_ELITE -> listOf("storm_driver", "crueter_8elite", "balemuni", "kimchi")
            AdrenoSubFamily.ADRENO_710_720 -> listOf("storm_driver", "vauzi_710", "kimchi", "mrpurple")
            AdrenoSubFamily.ADRENO_7XX_MODERN -> listOf("storm_driver", "kimchi", "mrpurple", "ak_turnip", "weabchan", "whitebelyash")
            AdrenoSubFamily.ADRENO_6XX -> listOf("storm_driver", "kimchi", "mrpurple", "stevenmx_tools", "weabchan")
            AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN, AdrenoSubFamily.NON_ADRENO -> emptyList()
        }
    }

    fun isRepoSupportedOnDevice(repoId: String, profile: GpuDeviceProfile): Boolean {
        if (repoId == "malisx2") {
            return profile.isMalisx2Supported && profile.adrenoSubFamily == AdrenoSubFamily.NON_ADRENO
        }
        return when (profile.adrenoSubFamily) {
            AdrenoSubFamily.NON_ADRENO,
            AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN,
            -> false
            AdrenoSubFamily.ADRENO_840_PLUS,
            AdrenoSubFamily.ADRENO_8XX_ELITE,
            -> repoId != "vauzi_710"
            AdrenoSubFamily.ADRENO_710_720 -> repoId != "crueter_8elite"
            AdrenoSubFamily.ADRENO_7XX_MODERN,
            AdrenoSubFamily.ADRENO_6XX,
            -> repoId != "crueter_8elite" && repoId != "vauzi_710"
        }
    }

    fun isAssetSupportedOnDevice(
        repoId: String,
        releaseTitle: String,
        tagName: String,
        assetName: String,
        profile: GpuDeviceProfile,
    ): Boolean {
        if (!isRepoSupportedOnDevice(repoId, profile)) return false
        if (repoId == "malisx2") {
            val lower = assetName.lowercase(Locale.ROOT)
            return lower.startsWith("malisx2-") && lower.endsWith(".zip") && !lower.endsWith(".sha256.zip")
        }
        if (repoId == "storm_driver") return true

        val text = "$releaseTitle $tagName $assetName".lowercase(Locale.ROOT)
        val hasUnifiedTag = text.contains("a6xx") || text.contains("a7xx") ||
            text.contains("6xx") || text.contains("7xx") ||
            text.contains("unified") || text.contains("all adreno")
        val has710OnlyTag = ADRENO_710_TOKEN_REGEX.containsMatchIn(text) &&
            !text.contains("a7xx") && !text.contains("6xx")

        return when (profile.adrenoSubFamily) {
            AdrenoSubFamily.NON_ADRENO,
            AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN,
            -> false
            AdrenoSubFamily.ADRENO_840_PLUS -> {
                if (has710OnlyTag) return false
                if (repoId == "crueter_8elite") return !text.contains("a7xx") && !text.contains("a6xx")
                text.contains("840") || text.contains("8850") || text.contains("gen 5") ||
                    text.contains("gen5") || text.contains("a840") || text.contains("gamehub") ||
                    text.contains("adreno 8") || text.contains("adreno8") || text.contains("8 elite") ||
                    text.contains("a8xx") || text.contains("849.") || text.contains("842.")
            }
            AdrenoSubFamily.ADRENO_8XX_ELITE -> {
                if (has710OnlyTag) return false
                if (repoId == "crueter_8elite") return !text.contains("a7xx") && !text.contains("a6xx")
                ADRENO_8XX_TOKEN_REGEX.containsMatchIn(text) ||
                    text.contains("adreno 8") || text.contains("adreno8") ||
                    text.contains("8 elite") || text.contains("gamehub") ||
                    text.contains("842.8") || text.contains("849.")
            }
            AdrenoSubFamily.ADRENO_710_720 -> {
                val is8xxOnly = (ADRENO_8XX_TOKEN_REGEX.containsMatchIn(text) ||
                    text.contains("adreno 8") || text.contains("adreno8") ||
                    text.contains("8 elite") || text.contains("849.") || text.contains("842.")) && !hasUnifiedTag
                !is8xxOnly
            }
            AdrenoSubFamily.ADRENO_7XX_MODERN,
            AdrenoSubFamily.ADRENO_6XX,
            -> {
                if (has710OnlyTag) return false
                val is8xxOnly = (ADRENO_8XX_TOKEN_REGEX.containsMatchIn(text) ||
                    text.contains("adreno 8") || text.contains("adreno8") ||
                    text.contains("8 elite") || text.contains("849.") || text.contains("842.")) && !hasUnifiedTag
                !is8xxOnly
            }
        }
    }

    fun isDriverCompatibleWithCurrentGpu(
        driverName: String,
        description: String? = null,
        version: String? = null,
        sourceRepo: String? = null,
        profile: GpuDeviceProfile,
    ): Boolean {
        val combined = listOfNotNull(driverName, description, version, sourceRepo).joinToString(" ").lowercase(Locale.ROOT)
        val isPanvk = combined.contains("malisx2") || combined.contains("panvk") ||
            combined.contains("panfrost") || combined.contains("panthor") || combined.contains("libvulkan_panfrost")
        val isAdrenoPkg = combined.contains("turnip") || combined.contains("freedreno") ||
            combined.contains("adreno") || combined.contains("kimchi") ||
            combined.contains("storm_driver") || combined.contains("storm driver") ||
            combined.contains("mrpurple") || combined.contains("weab") ||
            combined.contains("whitebelyash") || combined.contains("gamehub") ||
            combined.contains("crueter") || combined.contains("gen8") ||
            combined.contains("a7xx") || combined.contains("a6xx")

        if (profile.isAdrenoTurnipCapable) {
            if (isPanvk || combined.contains("mali") || combined.contains("xclipse") || combined.contains("powervr")) {
                return false
            }
            if (profile.adrenoSubFamily == AdrenoSubFamily.ADRENO_840_PLUS ||
                profile.adrenoSubFamily == AdrenoSubFamily.ADRENO_8XX_ELITE
            ) {
                if (sourceRepo in setOf("storm_driver", "crueter_8elite")) return true
                return !isDriverPotentiallyIncompatibleWithAdreno8xx(driverName, description, version, profile.adrenoSubFamily)
            }
            return true
        }
        if (isAdrenoPkg) return false
        if (profile.vendorFamily == GpuVendorFamily.ARM_MALI) {
            if (isPanvk) return profile.isMalisx2Supported
            return combined.contains("mali") || (!combined.contains("xclipse") && !combined.contains("powervr"))
        }
        return !isPanvk && !combined.contains("mali")
    }

    fun isDriverPotentiallyIncompatibleWithAdreno8xx(
        driverName: String,
        description: String? = null,
        version: String? = null,
        subFamily: AdrenoSubFamily,
    ): Boolean {
        if (subFamily != AdrenoSubFamily.ADRENO_8XX_ELITE && subFamily != AdrenoSubFamily.ADRENO_840_PLUS) {
            return false
        }
        val combined = listOfNotNull(driverName, description, version).joinToString(" ").lowercase(Locale.ROOT)
        if (subFamily == AdrenoSubFamily.ADRENO_840_PLUS) {
            val ok = combined.contains("840") || combined.contains("8850") ||
                combined.contains("gen 5") || combined.contains("gen5") ||
                combined.contains("a840") || combined.contains("storm") ||
                combined.contains("gamehub") || combined.contains("elite gen")
            return !ok
        }
        val ok = combined.contains("830") || combined.contains("829") || combined.contains("825") ||
            combined.contains("adreno 8") || combined.contains("adreno8") ||
            combined.contains("8 elite") || combined.contains("gen8") ||
            combined.contains("gamehub") || combined.contains("842.8") ||
            combined.contains("849.") || combined.contains("storm")
        return !ok
    }

    fun filterRecommendedGroups(groups: List<VulkanDriverRepoGroup>, profile: GpuDeviceProfile): List<VulkanDriverRepoGroup> {
        val recommendedIds = getRecommendedRepoIds(profile)
        return groups.mapNotNull { group ->
            if (!isRepoSupportedOnDevice(group.spec.id, profile)) return@mapNotNull null
            if (group.releases.isEmpty()) return@mapNotNull if (group.isLoading) group else null
            val filteredReleases = group.releases.mapNotNull { release ->
                val compatAssets = release.assets.filter { asset ->
                    isAssetSupportedOnDevice(group.spec.id, release.title, release.tagName, asset.name, profile)
                }
                if (compatAssets.isEmpty()) null else release.copy(assets = compatAssets)
            }
            if (filteredReleases.isEmpty() && !group.isLoading) null else group.copy(releases = filteredReleases)
        }.sortedWith(
            compareBy { group ->
                val idx = recommendedIds.indexOf(group.spec.id)
                if (idx >= 0) idx else Int.MAX_VALUE
            }
        )
    }

    fun getCachedAllRepositories(context: Context): List<VulkanDriverRepoGroup> {
        return ALL_REPOSITORIES.map { spec ->
            val file = cacheJsonFile(context, spec.id)
            if (file.isFile && file.length() >= 2L) {
                val parsed = runCatching {
                    parseReleasesJson(spec, file.readText(Charsets.UTF_8), isOfflineFallback = false)
                }.getOrNull()
                if (parsed != null) {
                    return@map VulkanDriverRepoGroup(
                        spec = spec,
                        releases = parsed.ifEmpty { getOfflineFallbackForRepo(spec) },
                        isLoading = false,
                        fromCache = true,
                    )
                }
            }
            VulkanDriverRepoGroup(
                spec = spec,
                releases = getOfflineFallbackForRepo(spec),
                isLoading = true,
                fromCache = false,
            )
        }
    }

    suspend fun fetchAllRepositories(context: Context, forceRefresh: Boolean = false): List<VulkanDriverRepoGroup> =
        withContext(Dispatchers.IO) {
            val semaphore = Semaphore(MAX_CONCURRENT_REQUESTS)
            coroutineScope {
                ALL_REPOSITORIES.map { spec ->
                    async {
                        semaphore.withPermit {
                            fetchSingleRepository(context, spec, forceRefresh)
                        }
                    }
                }.awaitAll()
            }
        }

    suspend fun fetchSingleRepository(
        context: Context,
        spec: VulkanDriverRepoSpec,
        forceRefresh: Boolean = false,
    ): VulkanDriverRepoGroup = withContext(Dispatchers.IO) {
        val jsonFile = cacheJsonFile(context, spec.id)
        val etagFile = cacheEtagFile(context, spec.id)
        val now = System.currentTimeMillis()

        if (!forceRefresh && jsonFile.isFile && (now - jsonFile.lastModified() < CACHE_TTL_MS)) {
            val cached = runCatching {
                parseReleasesJson(spec, jsonFile.readText(Charsets.UTF_8), isOfflineFallback = false)
            }.getOrNull()
            if (cached != null) {
                return@withContext VulkanDriverRepoGroup(
                    spec = spec,
                    releases = cached.ifEmpty { getOfflineFallbackForRepo(spec) },
                    isLoading = false,
                    fromCache = true,
                )
            }
        }

        val apiUrl = "https://api.github.com/repos/${spec.repoPath}/releases?per_page=$RELEASES_PER_PAGE"
        val requestBuilder = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github.v3+json")
            .header("User-Agent", USER_AGENT)

        if (!forceRefresh && etagFile.isFile && jsonFile.isFile) {
            val etag = etagFile.readText(Charsets.UTF_8).trim()
            if (etag.isNotEmpty()) {
                requestBuilder.header("If-None-Match", etag)
            }
        }

        val networkAttempt = runCatching {
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == 304 && jsonFile.isFile) {
                    jsonFile.setLastModified(now)
                    val cached = parseReleasesJson(spec, jsonFile.readText(Charsets.UTF_8), isOfflineFallback = false)
                    return@use VulkanDriverRepoGroup(
                        spec = spec,
                        releases = if (cached.isNotEmpty()) cached else getOfflineFallbackForRepo(spec),
                        isLoading = false,
                        fromCache = true,
                    )
                }

                if (!response.isSuccessful) {
                    throw IllegalStateException(StormGrafxApplication.appString(R.string.err_http_fmt, response.code))
                }

                val bodyText = response.body?.string().orEmpty()
                if (bodyText.isBlank()) {
                    throw IllegalStateException(StormGrafxApplication.appString(R.string.err_empty_body))
                }

                val parsed = parseReleasesJson(spec, bodyText, isOfflineFallback = false)
                jsonFile.writeText(bodyText, Charsets.UTF_8)
                response.header("ETag")?.takeIf { it.isNotBlank() }?.let { etag ->
                    etagFile.writeText(etag, Charsets.UTF_8)
                }
                VulkanDriverRepoGroup(
                    spec = spec,
                    releases = parsed.ifEmpty { getOfflineFallbackForRepo(spec) },
                    isLoading = false,
                    fromCache = false,
                )
            }
        }

        networkAttempt.getOrElse { err ->
            val staleCached = if (jsonFile.isFile) {
                runCatching {
                    parseReleasesJson(spec, jsonFile.readText(Charsets.UTF_8), isOfflineFallback = false)
                }.getOrNull()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
            val fallback = staleCached ?: getOfflineFallbackForRepo(spec)
            VulkanDriverRepoGroup(
                spec = spec,
                releases = fallback,
                isLoading = false,
                fromCache = staleCached != null,
                error = if (fallback.isEmpty()) err.message else null,
            )
        }
    }

    private fun getOfflineFallbackForRepo(spec: VulkanDriverRepoSpec): List<VulkanDriverRelease> {
        return when (spec.id) {
            "storm_driver" -> listOf(
                VulkanDriverRelease(
                    id = "offline:storm_driver:$LATEST_STORM_DRIVER_VERSION",
                    repoId = spec.id,
                    repoDisplayName = spec.displayName,
                    title = "STORM DRIVER $LATEST_STORM_DRIVER_VERSION",
                    tagName = LATEST_STORM_DRIVER_VERSION,
                    publishedAt = "2026",
                    releaseNotes = StormGrafxApplication.appString(R.string.vk_storm_driver_desc),
                    assets = listOf(
                        VulkanDriverAsset(
                            name = "STORM_DRIVER_${LATEST_STORM_DRIVER_VERSION}.zip",
                            downloadUrl = STORM_DRIVER_MIRRORS.first(),
                            sizeBytes = 0L,
                            mirrorUrls = STORM_DRIVER_MIRRORS.drop(1),
                        )
                    ),
                    isFromOfflineFallback = true,
                )
            )
            "malisx2" -> listOf(
                VulkanDriverRelease(
                    id = "offline:malisx2:0.7.0",
                    repoId = spec.id,
                    repoDisplayName = spec.displayName,
                    title = "malisx2 0.7.0 (Arm Mali PanVK)",
                    tagName = "0.7.0",
                    publishedAt = "2026-04-06",
                    releaseNotes = "Open-source Mesa PanVK Vulkan driver for Arm Mali Bifrost, Valhall, and 5th Gen GPUs (bmdhacks/malisx2).",
                    assets = listOf(
                        VulkanDriverAsset(
                            name = "malisx2-0.7.0-7ff78affed.zip",
                            downloadUrl = "https://github.com/bmdhacks/malisx2/releases/download/" + "v" + "0.7.0/malisx2-0.7.0-7ff78affed.zip",
                            sizeBytes = 4249412L,
                        )
                    ),
                    isFromOfflineFallback = true,
                )
            )
            else -> emptyList()
        }
    }
}
