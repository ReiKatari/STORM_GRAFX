package com.stormgrafx.emulator.vulkandriver

import android.content.Context
import android.os.Build
import android.os.Process
import okhttp3.OkHttpClient
import org.json.JSONArray
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

abstract class VulkanDriverRepositoryBase {

    protected val CACHE_TTL_MS = 30L * 60L * 1000L

    protected val RELEASES_PER_PAGE = 12

    protected val MAX_CONCURRENT_REQUESTS = 4

    val STORM_DRIVER_MIRRORS: List<String> = listOf(
        "https://stormgamesworld.ru/uploads/programs/STORM_DRIVER/STORM_DRIVER_13.0.0.zip",
        "https://github.com/ReiKatari/STORM_DRIVER/releases/download/13.0.0/STORM_DRIVER_13.0.0.zip",
        "https://media.githubusercontent.com/media/ReiKatari/STORM_GAMES_WORLD/main/Files/STORM_DRIVER_13.0.0.zip",
        "https://github.com/ReiKatari/STORM_GAMES_WORLD/raw/main/Files/STORM_DRIVER_13.0.0.zip",
    )

    val ALL_REPOSITORIES: List<VulkanDriverRepoSpec> = listOf(
        VulkanDriverRepoSpec(
            id = "storm_driver",
            displayName = "STORM DRIVER",
            repoPath = "ReiKatari/STORM_DRIVER",
            category = DriverRepoCategory.STORM,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "kimchi",
            displayName = "KIMCHI Turnip Drivers",
            repoPath = "K11MCH1/AdrenoToolsDrivers",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "balemuni",
            displayName = "Balemuni Turnip (Apex)",
            repoPath = "Balemuni/Balemunis-Aurora",
            category = DriverRepoCategory.TURNIP,
            useTagName = false,
            sortByPublishTime = false,
        ),
        VulkanDriverRepoSpec(
            id = "mrpurple",
            displayName = "Mr. Purple Turnip",
            repoPath = "MrPurple666/purple-turnip",
            category = DriverRepoCategory.TURNIP,
            useTagName = false,
            sortByPublishTime = false,
        ),
        VulkanDriverRepoSpec(
            id = "weabchan",
            displayName = "Weab-Chan Freedreno CI",
            repoPath = "Weab-chan/freedreno_turnip-CI",
            category = DriverRepoCategory.TURNIP,
            useTagName = false,
            sortByPublishTime = false,
        ),
        VulkanDriverRepoSpec(
            id = "whitebelyash",
            displayName = "Whitebelyash Turnip Hub",
            repoPath = "whitebelyash/freedreno_turnip-CI",
            category = DriverRepoCategory.TURNIP,
            useTagName = false,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "crueter_8elite",
            displayName = "GameHub Adreno 8xx",
            repoPath = "crueter/GameHub-8Elite-Drivers",
            category = DriverRepoCategory.QUALCOMM_8XX,
            useTagName = false,
            sortByPublishTime = false,
        ),
        VulkanDriverRepoSpec(
            id = "amaral",
            displayName = "Amaral Adreno Tools",
            repoPath = "rickamaral94/Amaral-Adreno-Tools",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "winnative",
            displayName = "WinNative Drivers",
            repoPath = "WinNative-Emu/Drivers",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "ak_turnip",
            displayName = "AK-Turnip (Mesa Unified)",
            repoPath = "aydar-kamaltdinov/mesa-unified",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "stevenmx_ci",
            displayName = "StevenMX Turnip CI",
            repoPath = "StevenMXZ/freedreno_turnip-CI",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "the412banner",
            displayName = "The412Banner Nightly Turnip",
            repoPath = "The412Banner/Banners-Turnip",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "vauzi_710",
            displayName = "Vauzi-17 Adreno 710 / 720 / 722 Turnip",
            repoPath = "Vauzi-17/710",
            category = DriverRepoCategory.ADRENO_710,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "stevenmx_tools",
            displayName = "StevenMXZ Adreno Tools",
            repoPath = "StevenMXZ/Adreno-Tools-Drivers",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "malisx2",
            displayName = "malisx2 (Arm Mali PanVK)",
            repoPath = "bmdhacks/malisx2",
            category = DriverRepoCategory.ALL,
            useTagName = true,
            sortByPublishTime = true,
        ),
    )

    protected val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(40, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    protected val MALI_MODEL_REGEX = Regex("(?:mali|immortalis)?[^a-z0-9]*(t\\d{2,4}|g\\d{2,3}(?:ae)?)")

    protected val ADRENO_710_TOKEN_REGEX = Regex("(^|[^a-z0-9])(a?710|a?720|a?722|adreno[_\\s-]*(710|720|722))([^a-z0-9]|$)")

    protected val ADRENO_8XX_TOKEN_REGEX = Regex("(^|[^a-z0-9])(825|829|830|840|845|850|a830|a840|a8xx|gen8|8elite|sm8750|sm8850)([^a-z0-9]|$)")

    protected fun readSysfsGpuModel(): String {
        return listOf(
            "/sys/class/kgsl/kgsl-3d0/gpu_model",
            "/sys/class/kgsl/kgsl-3d0/gpu_model_name",
            "/sys/class/misc/mali0/device/gpuinfo",
            "/proc/gpuinfo",
        ).firstNotNullOfOrNull { path ->
            runCatching {
                File(path).takeIf { it.isFile }?.readText()?.takeIf { it.isNotBlank() }
            }.getOrNull()
        }.orEmpty().trim()
    }

    protected fun readSocModel(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty()
        } else {
            ""
        }
    }

    protected fun hasMaliKbaseKernel(): Boolean =
        File("/dev/mali0").exists() || File("/sys/class/misc/mali0").exists()

    protected fun detectPanfrostKernel(): Boolean = runCatching {
        val dri = File("/sys/class/drm")
        if (!dri.isDirectory) return@runCatching false
        dri.listFiles().orEmpty().any { card ->
            val drv = File(card, "device/driver").canonicalPath.lowercase(Locale.ROOT)
            drv.contains("panfrost") || drv.contains("panthor")
        }
    }.getOrDefault(false)

    protected fun is64BitArmProcess(): Boolean {
        val is64 = runCatching { Process.is64Bit() }.getOrDefault(false)
        return is64 && Build.SUPPORTED_64_BIT_ABIS.orEmpty().any { it.equals("arm64-v8a", ignoreCase = true) }
    }

    protected fun isKnownNonAdrenoName(nameLower: String): Boolean {
        if (nameLower.isBlank()) return false
        return nameLower.contains("mali") ||
            nameLower.contains("immortalis") ||
            nameLower.contains("xclipse") ||
            nameLower.contains("powervr") ||
            nameLower.contains("rogue") ||
            nameLower.contains("b-series") ||
            nameLower.contains("maleoon") ||
            nameLower.contains("swiftshader") ||
            nameLower.contains("llvmpipe") ||
            nameLower.contains("virgl") ||
            nameLower.contains("tegra") ||
            nameLower.contains("nvidia") ||
            nameLower.contains("radeon") ||
            nameLower.contains("intel")
    }

    protected fun isAdrenoDevice(vkName: String): Boolean {
        val vkLower = vkName.lowercase(Locale.ROOT)
        if (isKnownNonAdrenoName(vkLower)) return false
        if (vkLower.contains("adreno")) return true

        val sysfsModel = readSysfsGpuModel().lowercase(Locale.ROOT)
        if (isKnownNonAdrenoName(sysfsModel)) return false
        if (sysfsModel.contains("adreno")) return true

        val hardware = Build.HARDWARE.orEmpty().lowercase(Locale.ROOT)
        val soc = readSocModel().lowercase(Locale.ROOT)
        if (hardware.startsWith("mt") ||
            hardware.contains("exynos") ||
            hardware.contains("samsung") ||
            hardware.contains("kirin") ||
            hardware.contains("s5e") ||
            hardware.contains("tensor") ||
            hardware.contains("ranchu") ||
            hardware.contains("goldfish") ||
            soc.startsWith("mt") ||
            soc.contains("dimensity") ||
            soc.contains("exynos") ||
            soc.contains("tensor") ||
            soc.contains("kirin") ||
            hasMaliKbaseKernel()
        ) {
            return false
        }

        if (File("/sys/class/kgsl/kgsl-3d0").exists()) return true

        return hardware == "qcom" ||
            hardware.contains("qualcomm") ||
            soc.startsWith("sm") ||
            soc.startsWith("sdm") ||
            soc.startsWith("qcm") ||
            soc.startsWith("qcs")
    }

    protected fun detectAdrenoSubFamily(vkName: String): AdrenoSubFamily {
        if (!isAdrenoDevice(vkName)) return AdrenoSubFamily.NON_ADRENO

        val vkDevice = vkName.lowercase(Locale.ROOT)
        val sysfs = readSysfsGpuModel().lowercase(Locale.ROOT)
        val combinedModel = "$vkDevice $sysfs".trim()
        val soc = readSocModel().lowercase(Locale.ROOT)
        val hardware = Build.HARDWARE.orEmpty().lowercase(Locale.ROOT)
        val board = Build.BOARD.orEmpty().lowercase(Locale.ROOT)

        if (soc.contains("7635") || hardware.contains("volcano") || board.contains("volcano") || combinedModel.contains("810")) {
            return AdrenoSubFamily.ADRENO_710_720
        }

        if (soc.contains("8850") ||
            soc.contains("8845") ||
            soc.contains("8835") ||
            hardware.contains("canoe") ||
            board.contains("canoe") ||
            combinedModel.contains("840") ||
            combinedModel.contains("845") ||
            combinedModel.contains("850") ||
            combinedModel.contains("adreno (tm) 84") ||
            combinedModel.contains("adreno 84") ||
            combinedModel.contains("adreno (tm) 9") ||
            combinedModel.contains("adreno 9")
        ) {
            return AdrenoSubFamily.ADRENO_840_PLUS
        }

        if (soc.contains("8750") ||
            soc.contains("8735") ||
            combinedModel.contains("830") ||
            combinedModel.contains("829") ||
            combinedModel.contains("825") ||
            combinedModel.contains("adreno 8") ||
            combinedModel.contains("adreno8") ||
            combinedModel.contains("adreno (tm) 8") ||
            combinedModel.contains("adreno x1")
        ) {
            return AdrenoSubFamily.ADRENO_8XX_ELITE
        }

        if (combinedModel.contains("710") || combinedModel.contains("720") || combinedModel.contains("722")) {
            return AdrenoSubFamily.ADRENO_710_720
        }

        if (combinedModel.contains("750") ||
            combinedModel.contains("740") ||
            combinedModel.contains("735") ||
            combinedModel.contains("732") ||
            combinedModel.contains("730") ||
            combinedModel.contains("725") ||
            combinedModel.contains("702") ||
            combinedModel.contains("adreno 7") ||
            combinedModel.contains("adreno7") ||
            combinedModel.contains("adreno (tm) 7")
        ) {
            return AdrenoSubFamily.ADRENO_7XX_MODERN
        }

        if (combinedModel.contains("adreno 6") ||
            combinedModel.contains("adreno6") ||
            combinedModel.contains("adreno (tm) 6") ||
            Regex("\\b6[0-9]{2}\\b").containsMatchIn(combinedModel)
        ) {
            return AdrenoSubFamily.ADRENO_6XX
        }

        val modelNumber = Regex("adreno[^0-9]*([0-9]{3})").find(combinedModel)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (modelNumber != null && modelNumber < 600) {
            return AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN
        }

        return AdrenoSubFamily.ADRENO_7XX_MODERN
    }

    protected fun classifyMaliArchFamily(gpuModelText: String?): MaliArchFamily {
        val text = gpuModelText.orEmpty().trim().lowercase(Locale.ROOT)
        if (text.isBlank()) return MaliArchFamily.NON_MALI
        if (text.contains("adreno") || text.contains("xclipse") || text.contains("powervr") ||
            text.contains("rogue") || text.contains("maleoon") || text.contains("nvidia") ||
            text.contains("tegra") || text.contains("swiftshader")
        ) {
            return MaliArchFamily.NON_MALI
        }

        val tokens = MALI_MODEL_REGEX.findAll(text).mapNotNull { it.groupValues.getOrNull(1) }.toList()
        for (token in tokens) {
            when (token) {
                "g31", "g51", "g52", "g76" -> return MaliArchFamily.V7_BIFROST
                "g57", "g68", "g77", "g78", "g78ae" -> return MaliArchFamily.V9_VALHALL
                "g310", "g510", "g610", "g710" -> return MaliArchFamily.V10_VALHALL
                "g615", "g715" -> return MaliArchFamily.V11_VALHALL
                "g620", "g720" -> return MaliArchFamily.V12_FIFTH_GEN
                "g71", "g72" -> return MaliArchFamily.UNSUPPORTED_MIDGARD_OR_V6
                "g725", "g925" -> return MaliArchFamily.V13_FIFTH_GEN
            }
            if (token.startsWith("t") && token.drop(1).all { it.isDigit() }) {
                return MaliArchFamily.UNSUPPORTED_MIDGARD_OR_V6
            }
        }
        if (text.contains("mali") || text.contains("immortalis")) {
            return MaliArchFamily.UNKNOWN_MALI
        }
        return MaliArchFamily.NON_MALI
    }

    protected fun cacheRoot(context: Context): File =
        File(context.cacheDir, "vulkan_driver_repos").apply { mkdirs() }

    protected fun cacheJsonFile(context: Context, repoId: String): File =
        File(cacheRoot(context), "$repoId.json")

    protected fun cacheEtagFile(context: Context, repoId: String): File =
        File(cacheRoot(context), "$repoId.etag")

    protected fun parseReleasesJson(
        spec: VulkanDriverRepoSpec,
        jsonText: String,
        isOfflineFallback: Boolean,
    ): List<VulkanDriverRelease> {
        val array = JSONArray(jsonText)
        val rawList = mutableListOf<Pair<Long, VulkanDriverRelease>>()

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue

            val tagName = obj.optString("tag_name").trim()
            val releaseName = obj.optString("name").trim()
            val title = if (spec.useTagName) {
                tagName.ifEmpty { releaseName }
            } else {
                releaseName.ifEmpty { tagName }
            }.ifEmpty { spec.displayName }

            val publishedRaw = obj.optString("published_at").trim()
            val publishedEpoch = parseIsoDateEpoch(publishedRaw)
            val publishedDate = publishedRaw.take(10)
            val notes = obj.optString("body").trim()

            val assetsJson = obj.optJSONArray("assets") ?: continue
            val assets = mutableListOf<VulkanDriverAsset>()
            for (j in 0 until assetsJson.length()) {
                val assetObj = assetsJson.optJSONObject(j) ?: continue
                val assetName = assetObj.optString("name").trim()
                val downloadUrl = assetObj.optString("browser_download_url").trim()
                val sizeBytes = assetObj.optLong("size", 0L)
                if (assetName.isEmpty() || downloadUrl.isEmpty()) continue
                if (!isSupportedDriverArchiveName(assetName, spec.id)) continue

                val extraMirrors = if (spec.id == "storm_driver" && assetName.equals("STORM_DRIVER_${VulkanDriverRepository.LATEST_STORM_DRIVER_VERSION}.zip", ignoreCase = true)) {
                    STORM_DRIVER_MIRRORS
                } else {
                    emptyList()
                }
                assets.add(
                    VulkanDriverAsset(
                        name = assetName,
                        downloadUrl = downloadUrl,
                        sizeBytes = sizeBytes,
                        mirrorUrls = extraMirrors,
                    )
                )
            }
            if (assets.isEmpty()) continue

            rawList.add(
                publishedEpoch to VulkanDriverRelease(
                    id = "${spec.id}:${obj.optLong("id", i.toLong())}",
                    repoId = spec.id,
                    repoDisplayName = spec.displayName,
                    title = title,
                    tagName = tagName,
                    publishedAt = publishedDate,
                    releaseNotes = notes,
                    assets = assets,
                    isFromOfflineFallback = isOfflineFallback,
                )
            )
        }

        return if (spec.sortByPublishTime) {
            rawList.sortedByDescending { it.first }.map { it.second }
        } else {
            rawList.map { it.second }
        }
    }

    protected fun isSupportedDriverArchiveName(name: String, repoId: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        if (repoId == "malisx2") {
            return lower.startsWith("malisx2-") &&
                lower.endsWith(".zip") &&
                !lower.endsWith(".sha256.zip") &&
                !lower.contains("source")
        }
        if (!lower.endsWith(".zip") && !lower.endsWith(".adpkg.zip") && !lower.endsWith(".adpkg")) {
            return false
        }
        return !lower.endsWith(".sha256.zip") && !lower.contains("source")
    }

    protected fun parseIsoDateEpoch(isoDate: String): Long {
        if (isoDate.isBlank()) return 0L
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            fmt.parse(isoDate)?.time ?: 0L
        }.getOrDefault(0L)
    }
}
