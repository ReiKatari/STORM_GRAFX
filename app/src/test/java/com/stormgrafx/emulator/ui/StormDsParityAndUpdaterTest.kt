package com.stormgrafx.emulator.ui

import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.ImageBezelDef
import com.stormgrafx.emulator.data.RetroArchShaderConverter
import com.stormgrafx.emulator.data.RomDiscCompanionHelper
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.model.OrientationControlsLayout
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.sgw.SgwApiClient
import com.stormgrafx.emulator.sgw.SgwPlatform
import com.stormgrafx.emulator.ui.emulator.GrafxPauseMenuOption
import com.stormgrafx.emulator.ui.emulator.PauseMenuCustomizationStore
import com.stormgrafx.emulator.ui.emulator.PauseOptionId
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import com.stormgrafx.emulator.ui.sgw.SgwStoreTab
import com.stormgrafx.emulator.update.UpdateDownloadSource
import com.stormgrafx.emulator.vulkandriver.VulkanDriverRepository
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.grafx.NativeCore

class StormDsParityAndUpdaterTest {
    private fun findRepoRoot(): File {
        var cur: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not locate repo root")
    }

    private fun readPackageSources(root: File, relDir: String): String {
        val dir = File(root, relDir)
        return dir.listFiles { f -> f.isFile && f.extension == "kt" }
            ?.sortedBy { it.name }
            ?.joinToString("\n") { it.readText() }
            .orEmpty()
    }

    @Test
    fun parseHumanSizeToBytes_handlesRussianAndEnglishUnits() {
        val chdBytes = SgwApiClient.parseHumanSizeToBytes("370,22 МБ")
        assertTrue("Expected ~388 MB, got $chdBytes", chdBytes in 380_000_000L..395_000_000L)
        val gbBytes = SgwApiClient.parseHumanSizeToBytes("1.25 GB")
        assertTrue("Expected ~1.34 GB, got $gbBytes", gbBytes > 1_300_000_000L)
        assertEquals(0L, SgwApiClient.parseHumanSizeToBytes(null))
        assertEquals(0L, SgwApiClient.parseHumanSizeToBytes(""))
    }

    @Test
    fun parseRomInfo_parsesTenColumnTsvRecordCleanly() {
        val raw = "2\tDragon Slayer - The Legend of Heroes\tTGXCD1029\tNEC\tUSA\t123456\tabcdef0123456789\t388206529\t1\tSTORM CORE"
        val parsed = requireNotNull(NativeCore.parseRomInfo(raw))
        assertEquals(NativeCore.PLATFORM_TGCD, parsed.platform)
        assertEquals("Dragon Slayer - The Legend of Heroes", parsed.title)
        assertEquals("TGXCD1029", parsed.gameCode)
        assertEquals("USA", parsed.region)
        assertEquals(388206529L, parsed.romSize)
        assertEquals("STORM CORE", parsed.activeCore)
    }

    @Test
    fun allNecPlatformNamesAreFullAndNotAbbreviated() {
        ConsoleSystem.entries.forEach { sys ->
            assertTrue("Expected full NEC label for $sys, got ${sys.label}", sys.label.startsWith("NEC "))
        }
        assertEquals("NEC PC Engine CD", ConsoleSystem.PC_ENGINE_CD.label)
        SgwPlatform.entries.forEach { plat ->
            assertTrue("Expected full NEC label for $plat, got ${plat.label}", plat.label.startsWith("NEC "))
            assertFalse(plat.label in setOf("TG16", "TGCD", "SGFX", "TE"))
        }
    }

    @Test
    fun updateDownloadSourceParsesPreferencesCleanly() {
        assertEquals(UpdateDownloadSource.ASK, UpdateDownloadSource.fromPreference("ask"))
        assertEquals(UpdateDownloadSource.GITHUB, UpdateDownloadSource.fromPreference("github"))
        assertEquals(UpdateDownloadSource.STORM_GAMES_WORLD, UpdateDownloadSource.fromPreference("storm"))
    }

    @Test
    fun headerHasNoDuplicateViewToggleAndSettingsLayoutIsClean() {
        val root = findRepoRoot()
        val headerText = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/library/RomBrowserHeader.kt").readText()
        assertTrue(headerText.contains("fun WatermelonLibraryHeader("))
        assertFalse("Header must not contain duplicate view-mode toggle", headerText.contains("onToggleViewMode"))
        assertFalse(
            "Header must not contain duplicate ViewList/GridModule icon",
            headerText.contains("Icons.Filled.GridView") || headerText.contains("Icons.Filled.ViewList"),
        )

        val settingsRoot = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/settings/SettingsScreenRoot.kt").readText()
        val raBranch = settingsRoot.substringAfter("SettingsPage.RETROACHIEVEMENTS ->").substringBefore("SettingsPage.LIBRARY ->")
        assertFalse("SettingsScreenRoot must not double-pad RetroAchievementsSettingsContent", raBranch.contains("padding(horizontal = 16.dp"))
    }

    @Test
    fun allTwelveStringsXmlFilesHaveParityZeroBrandLeaksAndZeroForbiddenDashes() {
        val root = findRepoRoot()
        val resDir = File(root, "app/src/main/res")
        val valueDirs = resDir.listFiles { f -> f.isDirectory && f.name.startsWith("values") }?.sortedBy { it.name } ?: emptyList()
        assertEquals("Expected 12 strings.xml locales", 12, valueDirs.count { File(it, "strings.xml").isFile })
        val nameRegex = Regex("<string name=\"([^\"]+)\"")
        val stringValRegex = Regex("<string name=\"([^\"]+)\">(.*?)</string>")
        val unescapedQuoteRegex = Regex("(?<!\\\\)'")
        val leakTerms = listOf("Pokemon Mini", "STORM GBCA", "Nintendo DS", "STORM Compiler", "RetroArch", "Bezel Project")
        val forbiddenDashes = charArrayOf('\u2014', '\u2013', '\u2012', '\u2015')
        var baseKeys: Set<String>? = null
        val enValues = mutableMapOf<String, String>()
        valueDirs.forEach { dir ->
            val xml = File(dir, "strings.xml")
            if (!xml.isFile) return@forEach
            val content = xml.readText()
            leakTerms.forEach { term ->
                assertFalse("${dir.name}/strings.xml contains forbidden term: $term", content.contains(term))
            }
            forbiddenDashes.forEach { ch ->
                assertFalse("${dir.name}/strings.xml contains forbidden dash U+${ch.code.toString(16)}", content.indexOf(ch) >= 0)
            }
            val map = mutableMapOf<String, String>()
            stringValRegex.findAll(content).forEach { match ->
                val key = match.groupValues[1]
                val rawVal = match.groupValues[2]
                map[key] = rawVal
                assertFalse("${dir.name}/strings.xml has unescaped apostrophe in: $rawVal", unescapedQuoteRegex.containsMatchIn(rawVal))
            }
            if (dir.name == "values") enValues.putAll(map)
            val keys = nameRegex.findAll(content).map { it.groupValues[1] }.toSet()
            if (baseKeys == null) baseKeys = keys else assertEquals("${dir.name}/strings.xml key parity mismatch", baseKeys, keys)
        }

        // Indonesian locale must be fully translated (< 2% English fallback on multi-word prose)
        val idXml = File(resDir, "values-b+id/strings.xml").readText()
        val idMap = stringValRegex.findAll(idXml).associate { it.groupValues[1] to it.groupValues[2] }
        val proseKeys = enValues.filter { (_, v) ->
            v.split(" ").size >= 4 && !v.contains("STORM") && !v.contains("NEC ") && !v.contains("http")
        }
        val sameInId = proseKeys.count { (k, v) -> idMap[k] == v }
        val ratio = if (proseKeys.isEmpty()) 0.0 else sameInId.toDouble() / proseKeys.size.toDouble()
        assertTrue("values-b+id English fallback ratio too high: ${"%.2f".format(ratio * 100)}%", ratio < 0.02)

        val notes = File(root, "RELEASE_NOTES.md").readText()
        val notes110 = File(root, "RELEASE_NOTES_1.10.17.md").readText()
        forbiddenDashes.forEach { ch ->
            assertFalse("RELEASE_NOTES.md contains forbidden dash", notes.indexOf(ch) >= 0)
            assertFalse("RELEASE_NOTES_1.10.17.md contains forbidden dash", notes110.indexOf(ch) >= 0)
        }
        assertFalse("RELEASE_NOTES.md must not prefix version with v1.10.17", notes.contains("v1.10.17", ignoreCase = true))
        assertFalse("RELEASE_NOTES_1.10.17.md must not prefix version with v1.10.17", notes110.contains("v1.10.17", ignoreCase = true))
        assertTrue("RELEASE_NOTES.md must document 1.10.17", notes.contains("1.10.17"))
        assertTrue("RELEASE_NOTES_1.10.17.md must document 1.10.17", notes110.contains("1.10.17"))
        assertTrue("Expected >= 1570 string keys, got ${baseKeys?.size}", (baseKeys?.size ?: 0) >= 1570)
    }

    @Test
    fun sgwStoreTabsIncludeAllFirstAndEveryNecPlatform() {
        assertEquals(SgwStoreTab.ALL, SgwStoreTab.entries.first())
        assertTrue(SgwStoreTab.ALL.platform == null)
        val tabSgwIds = SgwStoreTab.entries.mapNotNull { it.platform?.platformId }.toSet()
        assertEquals(SgwPlatform.entries.map { it.platformId }.toSet(), tabSgwIds)
        assertTrue(SgwStoreTab.TRANSLATIONS in SgwStoreTab.entries)
        assertTrue(SgwStoreTab.UPDATES in SgwStoreTab.entries)
    }

    @Test
    fun rightStickModeHasExpectedEntries() {
        assertEquals(
            listOf(
                RightStickMode.AUTO,
                RightStickMode.NEC_MOUSE,
                RightStickMode.FACE_BUTTONS,
                RightStickMode.DPAD_MIRROR,
                RightStickMode.HOTKEYS,
                RightStickMode.OFF,
            ),
            RightStickMode.entries,
        )
    }

    @Test
    fun pauseOptionIdAndCustomizationStoreDefaultsAreValid() {
        val options: List<PauseOptionId> = GrafxPauseMenuOption.entries
        assertTrue(options.isNotEmpty())
        assertEquals(options.size, options.map { it.key }.toSet().size)
        assertTrue(GrafxPauseMenuOption.SETTINGS in options)
        assertFalse(
            "SETTINGS must never be in DEFAULT_EXTENDED_OPTIONS",
            GrafxPauseMenuOption.SETTINGS in PauseMenuCustomizationStore.DEFAULT_EXTENDED_OPTIONS,
        )
        assertTrue(
            "All DEFAULT_EXTENDED_OPTIONS must belong to GrafxPauseMenuOption",
            PauseMenuCustomizationStore.DEFAULT_EXTENDED_OPTIONS.all { it in options },
        )
        assertTrue(GrafxPauseMenuOption.NEC_HARDWARE in PauseMenuCustomizationStore.DEFAULT_EXTENDED_OPTIONS)
        assertTrue(GrafxPauseMenuOption.QUICK_SLOT_CAROUSEL in PauseMenuCustomizationStore.DEFAULT_EXTENDED_OPTIONS)
    }

    @Test
    fun defaultOverlayDisables3dShellAndEmptySkinKeyResolvesToNone() {
        ConsoleSystem.entries.forEach { sys ->
            val def = GrafxPrefs.defaultOverlayFor(sys)
            assertFalse("Expected enable3dShell == false for $sys", def.enable3dShell)
            assertEquals("none", def.skinId)
            assertEquals(1, def.portraitScreen.screenPreset)
            assertEquals(1, def.landscapeScreen.screenPreset)
            assertEquals(GrafxSkinId.NONE, GrafxSkinId.fromKey("", sys))
            assertEquals(GrafxSkinId.NONE, GrafxSkinId.fromKey("none", sys))
            assertEquals(GrafxSkinId.NONE, GrafxSkinId.fromKey(null, sys))
        }
    }

    @Test
    fun bezelsCatalogCoversAllNecSystemsWithValidCutoutsAndExistingAssets() {
        val root = findRepoRoot()
        val assetsDir = File(root, "app/src/main/assets")
        val catalogFile = File(assetsDir, "bezels/bezels_catalog.json")
        assertTrue("bezels_catalog.json must exist", catalogFile.isFile)
        val json = Json { ignoreUnknownKeys = true }
        val bezels = json.decodeFromString<List<ImageBezelDef>>(catalogFile.readText())
        assertTrue("Expected at least 27 bezels in catalog, got ${bezels.size}", bezels.size >= 27)
        val catalogSystems = bezels.map { it.system.uppercase() }.toSet()
        ConsoleSystem.entries.forEach { sys ->
            val covered = sys.name in catalogSystems ||
                ConsoleSystem.entries.any { other -> other.matchesLinkedGroup(sys) && other.name in catalogSystems }
            assertTrue("bezels_catalog.json missing NEC system ${sys.name}", covered)
        }
        bezels.forEach { bezel ->
            assertTrue("Bezel ${bezel.id} cutLeft (${bezel.cutLeft}) must be < cutRight (${bezel.cutRight})", bezel.cutLeft < bezel.cutRight)
            assertTrue("Bezel ${bezel.id} cutTop (${bezel.cutTop}) must be < cutBottom (${bezel.cutBottom})", bezel.cutTop < bezel.cutBottom)
            val ext = File(bezel.assetFile).extension.lowercase()
            assertTrue("Bezel ${bezel.id} asset must be webp/png, got ${bezel.assetFile}", ext in setOf("webp", "png"))
            assertTrue("Bezel ${bezel.id} asset missing: ${bezel.assetFile}", File(assetsDir, bezel.assetFile).isFile)
        }
    }

    @Test
    fun shadersCatalogIncludesDotGlslAndTranspilerExtractsParameters() {
        val root = findRepoRoot()
        val shadersDir = File(root, "app/src/main/assets/shaders")
        val catalogFile = File(shadersDir, "shaders_catalog.json")
        assertTrue("shaders_catalog.json must exist", catalogFile.isFile)
        val entries = Json.parseToJsonElement(catalogFile.readText()).jsonArray
        val dotEntry = entries.firstOrNull { el ->
            val presetPath = el.jsonObject["presetPath"]?.jsonPrimitive?.content ?: ""
            presetPath.endsWith("dot.glsl", ignoreCase = true)
        }
        val dotObj = requireNotNull(dotEntry) { "shaders_catalog.json must include dot.glsl" }.jsonObject
        val dotPath = requireNotNull(dotObj["presetPath"]).jsonPrimitive.content
        val dotFile = File(shadersDir, dotPath)
        assertTrue("dot.glsl asset must exist at $dotPath", dotFile.isFile)

        val slang = RetroArchShaderConverter.transpileGlslToSlang(dotFile.readText(), dotFile.name)
        assertTrue("Transpiled Slang must start with #version 450", slang.startsWith("#version 450"))
        listOf("gamma", "shine", "blend", "soft").forEach { paramName ->
            assertTrue(
                "Transpiled dot.glsl Slang missing #pragma parameter $paramName",
                slang.contains("#pragma parameter $paramName "),
            )
        }
    }

    @Test
    fun librashaderJniLibrariesExistForDualTargetAbis() {
        val root = findRepoRoot()
        listOf("arm64-v8a", "armeabi-v7a").forEach { abi ->
            val soFile = File(root, "app/src/main/jniLibs/$abi/liblibrashader.so")
            assertTrue("Missing liblibrashader.so for ABI $abi", soFile.isFile && soFile.length() > 0L)
        }
    }

    @Test
    fun unifiedSingleCoreStaticLink_v810Jit_andVulkanCompatHold() {
        val root = findRepoRoot()
        val cmake = File(root, "core/CMakeLists.txt").readText()
        assertTrue(cmake.contains("STORM_GRAFX_STATIC_ENGINES=1"))
        assertTrue(cmake.contains("storm_link_static_localized_engine(storm_engine_pce storm_engine_pce_entry)"))
        assertTrue(cmake.contains("storm_link_static_localized_engine(storm_engine_pcfx storm_engine_pcfx_entry)"))
        assertTrue(cmake.contains("storm_link_static_localized_engine(storm_engine_q88 storm_engine_q88_entry)"))
        assertTrue(cmake.contains("storm_link_static_localized_engine(storm_engine_np2 storm_engine_np2_entry)"))

        val gradle = File(root, "app/build.gradle.kts").readText()
        assertTrue(gradle.contains("""targets("storm_grafx_core")"""))
        assertFalse(gradle.contains("\"storm_engine_pce\""))

        val v810 = File(root, "core/src/storm_v810_jit.cpp").readText()
        assertTrue(v810.contains("V810MicroKind::NotReg"))
        assertTrue(v810.contains("V810MicroKind::ShlReg"))
        assertTrue(v810.contains("0x1AC32042u"))

        val vk = File(root, "core/jni/storm_vulkan_renderer.cpp").readText()
        assertTrue(vk.contains("VK_MAKE_VERSION(1, 10, 0)"))
        assertTrue(vk.contains("VK_KHR_portability_subset"))
    }

    @Test
    fun grafxCoreInvariants_bitReversedHuCards_archivePaths_andGamepadHotkeys() {
        val root = findRepoRoot()
        val media = File(root, "core/third_party/geargrafx/src/media.cpp").readText()
        assertTrue("Media::LoadHuCardFromBuffer must detect and decode bit-reversed TG16 HuCards", media.contains("Detected bit-reversed US TurboGrafx-16 HuCard ROM"))

        val bridge = File(root, "core/src/bridges/storm_geargrafx_bridge.cpp").readText()
        assertFalse(
            "Bridge must not blindly force GG_CONSOLE_TG16 on all .pce files",
            bridge.contains("else if (platform == STORM_PLATFORM_TG16 || platform == STORM_PLATFORM_TURBOEXPRESS) {\n        inst->core->GetMedia()->SetConsoleType(GG_CONSOLE_TG16);"),
        )

        val coreCpp = File(root, "core/src/storm_grafx_core.cpp").readText()
        assertTrue("resolve_engine_id must honor preferred_core_pce", coreCpp.contains("if (cfg.preferred_core_pce == STORM_CORE_BEETLE_PCE)"))
        assertTrue("extract_zip_media must use writable save_dir parent cache before temp fallback", coreCpp.contains("resolve_zip_extract_dir"))
        assertTrue(coreCpp.contains("supports_auto_rewind_platform"))
        assertTrue(coreCpp.contains("STORM_PLATFORM_PC6601"))

        val romRepo = File(root, "app/src/main/java/com/stormgrafx/emulator/data/RomRepository.kt").readText()
        assertTrue("ZIP/7z extraction must preserve CUE track filenames safely inside archiveDir", romRepo.contains("File(archiveDir, rel)"))

        val cfg = GrafxCoreConfig()
        assertTrue(cfg.keepHotkeysOnGamepad)
        assertFalse("FPS counter must be OFF by default", cfg.showFps)
        assertTrue("Vulkan shader cache must default to enabled", cfg.vkShaderCacheEnabled)

        val overlay = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/emulator/overlay/VirtualGamepadOverlay.kt").readText()
        assertTrue(overlay.contains("showGameplayControls: Boolean = true"))
    }

    @Test
    fun grafx1100Wave2A_versionParity_dualAbi_cleanup_andUnifiedStandards() {
        val root = findRepoRoot()

        // 1. Version 1.10.18 (11018) parity across Gradle, Rust Cargo.toml, Native Header, README, Licenses, Release Notes
        val gradle = File(root, "app/build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 11018"))
        assertTrue(gradle.contains("versionName = \"1.10.18\""))
        assertTrue(gradle.contains("listOf(\"arm64-v8a\", \"armeabi-v7a\")"))
        assertFalse("x86_64 must be dropped from abiFilters", gradle.contains("\"x86_64\""))
        assertTrue(gradle.contains("DebugProbesKt.bin"))
        assertTrue(gradle.contains("META-INF/*.version"))

        val header = File(root, "core/include/storm_grafx_core.h").readText()
        assertTrue(header.contains("#define STORM_GRAFX_VERSION_STRING \"1.10.18\""))
        assertTrue(header.contains("storm_grafx_get_target_fps"))
        assertTrue(header.contains("STORM_COMPILER_AUTO"))

        val cargoToml = File(root, "windows/Cargo.toml").readText()
        assertTrue(cargoToml.contains("version = \"1.10.18\""))

        val readme = File(root, "README.md").readText()
        assertFalse(readme.contains("v1.10.18", ignoreCase = true))
        assertFalse(readme.contains("v1.10.17", ignoreCase = true))

        val licenses = File(root, "THIRD_PARTY_LICENSES.md").readText()
        assertFalse(licenses.contains("v1.10.18", ignoreCase = true))

        // 2. Files/ contains ONLY STORM_Certificate.cer & dist/ removed
        val filesDir = File(root, "Files")
        assertTrue(filesDir.isDirectory)
        val fileNames = filesDir.listFiles()?.map { it.name }.orEmpty()
        assertTrue("Files/ must contain STORM_Certificate.cer", "STORM_Certificate.cer" in fileNames)
        assertTrue("Files/ must contain only STORM_Certificate.cer or current release artifacts", fileNames.all { it == "STORM_Certificate.cer" || it.startsWith("STORM_GRAFX_1.10.18") })
        assertFalse("Legacy root dist/ directory must not exist", File(root, "dist").exists())

        // 3. Layout, auto-discovery (13 NEC platforms), companion dedup, SGW replacement & library UI
        val portrait = OrientationControlsLayout.defaultPortrait(true)
        assertEquals(0.185f, portrait.mediaBtnPos.xFraction, 0.0001f)
        assertEquals(0.618f, portrait.mediaBtnPos.yFraction, 0.0001f)
        assertEquals(0.455f, portrait.screenshotBtnPos.xFraction, 0.0001f)
        assertEquals(0.625f, portrait.screenshotBtnPos.yFraction, 0.0001f)
        assertEquals(12, SystemOverlayProfile().layoutVersion)
        ConsoleSystem.entries.forEach { sys ->
            assertEquals(12, GrafxPrefs.defaultOverlayFor(sys).layoutVersion)
        }

        assertEquals(13, RomRepository.AUTO_DISCOVERED_PLATFORM_FOLDERS.size)
        assertEquals(
            RomDiscCompanionHelper.canonicalPathKey("file:///storage/emulated/0/ROMs/Rondo.chd"),
            RomDiscCompanionHelper.canonicalPathKey("content://com.android.externalstorage.documents/document/primary%3AROMs%2FRondo.chd"),
        )

        val sgwPkg = readPackageSources(root, "app/src/main/java/com/stormgrafx/emulator/sgw")
        assertTrue(sgwPkg.contains("RomRepository.scanFolders(context, forceRescan = true)"))
        assertTrue(sgwPkg.contains("SgwVersionMatcher.isTranslatedCatalogEntry(entry)"))
        assertTrue(sgwPkg.contains("tryResolveDirectFile"))

        val libraryPkg = readPackageSources(root, "app/src/main/java/com/stormgrafx/emulator/ui/library")
        assertFalse(libraryPkg.contains("Icons.Filled.SystemUpdate,"))
        assertTrue(libraryPkg.contains("Color(0xFF00E5FF)"))
        assertTrue(libraryPkg.contains("R.string.library_filter_ra"))
        assertTrue(libraryPkg.contains("StormPopupImmersiveEffect"))
        assertFalse(libraryPkg.contains("\"🏆 RA\""))

        // 4. Vulkan Driver 13.0.0 & malisx2 0.7.0 (no v prefix), Multiplayer NEC-only, Third-party Credits, Stable-only updater
        assertEquals("13.0.0", VulkanDriverRepository.LATEST_STORM_DRIVER_VERSION)
        val vkPkg = readPackageSources(root, "app/src/main/java/com/stormgrafx/emulator/vulkandriver")
        assertFalse("Driver catalog must not use v0.7.0 tag prefix in UI", vkPkg.contains("\"v0.7.0\""))

        val mpText = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/emulator/MultiplayerDialog.kt").readText()
        assertFalse("MultiplayerDialog must not reference GB Printer", mpText.contains("mp_printer_saved"))
        assertFalse("MultiplayerDialog must not reference Game Boy IR", mpText.contains("GB Printer"))

        val settingsPkg = readPackageSources(root, "app/src/main/java/com/stormgrafx/emulator/ui/settings")
        val settingsUiOnly = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/settings")
            .listFiles { f -> f.isFile && f.extension == "kt" && f.name != "SettingsLibraryGeneralAboutPages.kt" }
            ?.sortedBy { it.name }
            ?.joinToString("\n") { it.readText() }
            .orEmpty()
        assertFalse("Settings UI must not expose third-party core selector", settingsPkg.contains("showPceCoreChoice"))
        assertFalse("Settings UI must not expose sys_core_pce", settingsUiOnly.contains("sys_core_pce"))
        assertFalse(
            "Settings UI must not mention third-party cores outside About credits",
            settingsUiOnly.contains("Geargrafx") || settingsUiOnly.contains("Beetle") || settingsUiOnly.contains("Mednafen"),
        )
        val aboutCredits = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/settings/SettingsLibraryGeneralAboutPages.kt").readText()
        assertTrue("About Credits must keep Geargrafx attribution", aboutCredits.contains("Geargrafx"))
        assertTrue("About Credits must keep Beetle PCE attribution", aboutCredits.contains("Beetle PCE (Mednafen)"))
        val pauseHwText = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/emulator/PauseMenuHardwareDialogs.kt").readText()
        assertFalse("PauseMenuHardwareDialogs must not contain CoreEngineDialog", pauseHwText.contains("CoreEngineDialog"))
        assertTrue(settingsPkg.contains("vkShaderCacheEnabled"))
        assertTrue(settingsPkg.contains("sharedConsoleBram"))
        assertFalse("Beta update channel must be removed", settingsPkg.contains("update_channel_beta"))

        // 5. Russian localization cleanliness & core bridge regressions
        val ruStrings = File(root, "app/src/main/res/values-b+ru/strings.xml").readText()
        assertFalse(ruStrings.contains("Быстр. сохр."))
        assertFalse(ruStrings.contains("Быстр. загр."))
        assertFalse(ruStrings.contains("(мин."))
        assertFalse(ruStrings.contains("Макс."))
        assertTrue(ruStrings.contains(">Переводчик, читы и достижения<"))
        assertTrue(ruStrings.contains(">Обновить<"))

        val np2Bridge = File(root, "core/src/bridges/storm_engine_np2.cpp").readText()
        assertTrue(np2Bridge.contains("\"Intel i486DX\""))
        assertFalse(np2Bridge.contains("\"Intel 80486DX\""))
        assertTrue(np2Bridge.contains("FONT.ROM"))
        assertTrue(np2Bridge.contains("np2kai_joynp2menu"))
        assertTrue(np2Bridge.contains("np2kai_keyboard"))

        val dspCpp = File(root, "core/src/storm_audio_dsp.cpp").readText()
        assertTrue(dspCpp.contains("process_wsola"))
        assertTrue(dspCpp.contains("set_rewind_active"))

        val q88Bridge = File(root, "core/src/bridges/storm_engine_q88.cpp").readText()
        assertTrue(q88Bridge.contains("\"q88_pcg-8100\"] = \"disabled\""))
    }
}
