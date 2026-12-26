package com.stormgrafx.emulator

import com.stormgrafx.emulator.data.BundledShaderPreset
import com.stormgrafx.emulator.data.RetroArchShaderPreset
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.ui.emulator.overlay.SpeedHotkeyGestureController
import com.stormgrafx.emulator.ui.emulator.overlay.SpeedHotkeyGestureTiming
import com.stormgrafx.emulator.ui.sgw.SgwRegionFilter
import com.stormgrafx.emulator.ui.sgw.SgwStatusFilter
import com.stormgrafx.emulator.ui.sgw.sgwRegionIconRes
import com.stormgrafx.emulator.ui.sgw.sgwSourceIconRes
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Rules25To27Test {

    private fun findRepoRoot(): File {
        var cur: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not locate repo root")
    }

    @Test
    fun rule25_sgwRegionAndSourceIconsMapEveryCaseAndExistOnBothPlatforms() {
        assertEquals(R.drawable.ic_reg_all, sgwRegionIconRes(SgwRegionFilter.ALL.code))
        assertEquals(R.drawable.ic_reg_usa, sgwRegionIconRes("USA"))
        assertEquals(R.drawable.ic_reg_eur, sgwRegionIconRes("EUR"))
        assertEquals(R.drawable.ic_reg_jpn, sgwRegionIconRes("JPN"))
        assertEquals(R.drawable.ic_reg_ww, sgwRegionIconRes("WW"))
        assertEquals(R.drawable.ic_reg_bra, sgwRegionIconRes("BRA"))
        assertEquals(R.drawable.ic_reg_kor, sgwRegionIconRes("KOR"))
        assertEquals(R.drawable.ic_reg_ww, sgwRegionIconRes("RUS"))
        assertEquals(R.drawable.ic_reg_ww, sgwRegionIconRes("UNKNOWN"))

        assertEquals(R.drawable.ic_src_all, sgwSourceIconRes(SgwStatusFilter.ALL))
        assertEquals(R.drawable.ic_src_storm_team, sgwSourceIconRes(SgwStatusFilter.STORM_TEAM))
        assertEquals(R.drawable.ic_cat_translations, sgwSourceIconRes(SgwStatusFilter.TRANSLATIONS))
        assertEquals(R.drawable.ic_src_installed, sgwSourceIconRes(SgwStatusFilter.INSTALLED))
        assertEquals(R.drawable.ic_src_other_team, sgwSourceIconRes(SgwStatusFilter.TRANSLATIONS, "Chief-Net"))
        assertEquals(R.drawable.ic_src_other_team, sgwSourceIconRes("Magic Team"))
        assertEquals(R.drawable.ic_src_storm_team, sgwSourceIconRes("STORM TEAM"))

        val root = findRepoRoot()
        val requiredIcons = listOf(
            "ic_reg_all.png", "ic_reg_usa.png", "ic_reg_eur.png", "ic_reg_jpn.png",
            "ic_reg_ww.png", "ic_reg_bra.png", "ic_reg_kor.png",
            "ic_src_all.png", "ic_src_storm_team.png", "ic_src_installed.png", "ic_src_other_team.png",
            "ic_cat_translations.png",
        )
        requiredIcons.forEach { name ->
            assertTrue("Missing Android icon $name", File(root, "app/src/main/res/drawable-nodpi/$name").isFile)
        }
        assertTrue("Missing Windows icon.png", File(root, "windows/assets/icon.png").isFile)
        val winAppJs = File(root, "windows/ui/app.js").readText(Charsets.UTF_8)
        assertTrue("Missing SVG ICON map in windows/ui/app.js", winAppJs.contains("const ICON = {"))
        assertTrue("Missing sgwPlatform filter in windows/ui/app.js", winAppJs.contains("sgwPlatform"))
    }

    @Test
    fun rule26_shaderCatalogsAreDeduplicatedAndSingleSelectionMatchesByIdOrNormalizedPath() {
        val root = findRepoRoot()
        val catalogFiles = listOf(
            File(root, "app/src/main/assets/shaders/shaders_catalog.json"),
        )
        assertTrue("Rust shaders.js must exist", File(root, "windows/ui/shaders.js").isFile)
        val winShadersDir = File(root, "windows/assets/shaders")
        assertTrue("Rust windows/assets/shaders must exist", winShadersDir.isDirectory && (winShadersDir.listFiles()?.isNotEmpty() == true))
        for (file in catalogFiles) {
            assertTrue("Missing catalog: ${file.path}", file.isFile)
            val arr = Json.parseToJsonElement(file.readText()).jsonArray
            val ids = mutableSetOf<String>()
            val effectivePaths = mutableSetOf<String>()
            for (el in arr) {
                val obj = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.content?.trim().orEmpty()
                val pp = obj["presetPath"]?.jsonPrimitive?.content?.trim().orEmpty()
                val fb = obj["slangpFallback"]?.jsonPrimitive?.content?.trim().orEmpty()
                val eff = (fb.ifBlank { pp }).replace('\\', '/').lowercase()
                assertTrue("Duplicate shader id $id in ${file.name}", ids.add(id.lowercase()))
                assertTrue("Duplicate shader target $eff in ${file.name}", effectivePaths.add(eff))
            }
            assertFalse("dot_matrix_slang alias must be removed", "dot_matrix_slang" in ids)
            assertFalse("ds_builtin_lcd alias must be removed", "ds_builtin_lcd" in ids)
            assertFalse("ds_builtin_scanlines alias must be removed", "ds_builtin_scanlines" in ids)
            assertFalse("ds_builtin_hq4x alias must be removed", "ds_builtin_hq4x" in ids)
            assertFalse("ds_builtin_ai_upscale alias must be removed", "ds_builtin_ai_upscale" in ids)
            assertFalse("storm_lcd3x_sharp alias must be removed", "storm_lcd3x_sharp" in ids)
        }

        val dedupedBundled = ShaderRepository.deduplicateBundledPresets(
            listOf(
                BundledShaderPreset("dot_glsl", "Dot Matrix (dot.glsl)", "handheld", "handheld/shaders/dot.glsl", "/a/dot.slangp", "dot.slangp"),
                BundledShaderPreset("dot_matrix_slang", "Dot Matrix (RetroArch)", "handheld", "dot.slangp", "/a/dot.slangp"),
                BundledShaderPreset("dot_glsl", "Dot Matrix Duplicate ID", "handheld", "other.slangp", "/a/other.slangp"),
                BundledShaderPreset("custom_1", "Custom Shader", "custom", "custom.slangp", "/custom/a.slangp", isCustom = true),
            ),
        )
        assertEquals(2, dedupedBundled.size)

        val off = RetroArchShaderPreset(id = "", name = "Off", description = "", path = "")
        val presets = ShaderRepository.deduplicatePresets(
            listOf(
                RetroArchShaderPreset(id = "ra_crt_lottes", name = "CRT Lottes", description = "", path = "/shaders/crt/crt-lottes.slangp"),
                RetroArchShaderPreset(id = "custom_crt", name = "My CRT Lottes", description = "", path = "/custom/crt-lottes.slangp", isBuiltIn = false, category = "custom"),
            ),
        )
        val pickedById = ShaderRepository.resolveSingleSelectedPreset(presets, "custom_crt", "/shaders/crt/crt-lottes.slangp", off)
        assertEquals("custom_crt", pickedById.id)
        val matchedCount = presets.count {
            it.id == pickedById.id && ShaderRepository.normalizeShaderPath(it.path) == ShaderRepository.normalizeShaderPath(pickedById.path)
        }
        assertEquals(1, matchedCount)

        val pickedByNormPath = ShaderRepository.resolveSingleSelectedPreset(presets, null, "\\custom\\crt-lottes.slangp", off)
        assertEquals("custom_crt", pickedByNormPath.id)
    }

    @Test
    fun rule27_speedHotkeyGestureControllerSupportsTapToggleHoldMomentaryAndDoubleTapWheel() {
        var active = false
        var wheelOpened = 0
        val ctrl = SpeedHotkeyGestureController(
            isActive = { active },
            onSetActive = { active = it },
            onOpenSpeedWheel = { wheelOpened++ },
        )

        // 1. Short tap (< 260ms) toggles ON, second tap after double-tap window toggles OFF
        assertTrue(ctrl.onPressDown(1000L))
        ctrl.onRelease(1150L)
        assertTrue("Short tap must toggle ON", active)
        assertEquals(0, wheelOpened)

        assertTrue(ctrl.onPressDown(1700L))
        ctrl.onRelease(1800L)
        assertFalse("Second spaced tap must toggle OFF", active)
        assertEquals(0, wheelOpened)

        // 2. Press-and-hold (>= 260ms) activates momentarily and turns OFF on release without opening wheel
        assertTrue(ctrl.onPressDown(2350L))
        ctrl.onHoldTimerFired(2350L + SpeedHotkeyGestureTiming.HOLD_THRESHOLD_MS)
        assertTrue("Hold must activate momentarily", active)
        ctrl.onRelease(2750L)
        assertFalse("Hold release must turn OFF", active)
        assertEquals(0, wheelOpened)

        // 3. Fast double-tap when OFF restores OFF state cleanly and opens speed wheel
        assertTrue(ctrl.onPressDown(3000L))
        ctrl.onRelease(3080L)
        assertTrue(active)
        assertFalse(ctrl.onPressDown(3080L + SpeedHotkeyGestureTiming.DOUBLE_TAP_WINDOW_MS))
        ctrl.onRelease(3420L)
        assertFalse("Double-tap must restore pre-tap OFF state", active)
        assertEquals(1, wheelOpened)

        // 4. Fast double-tap when ALREADY ON restores ON state cleanly and opens speed wheel
        active = true
        assertTrue(ctrl.onPressDown(5000L))
        ctrl.onRelease(5090L)
        assertFalse(active)
        assertFalse(ctrl.onPressDown(5200L))
        ctrl.onRelease(5450L)
        assertTrue("Double-tap when initially ON must restore ON state", active)
        assertEquals(2, wheelOpened)
    }

    @Test
    fun touchedFilesContainZeroForbiddenDashesAndVersion1103Parity() {
        val root = findRepoRoot()
        val forbidden = charArrayOf('\u2012', '\u2013', '\u2014', '\u2015')
        val touched = listOf(
            "app/src/main/java/com/stormgrafx/emulator/ui/sgw/SgwHeaderAndFilters.kt",
            "app/src/main/java/com/stormgrafx/emulator/ui/sgw/StormGamesWorldScreen.kt",
            "app/src/main/java/com/stormgrafx/emulator/data/ShaderRepository.kt",
            "app/src/main/java/com/stormgrafx/emulator/ui/common/StormShaderGalleryDialog.kt",
            "app/src/main/java/com/stormgrafx/emulator/ui/emulator/overlay/SpeedHotkeyGestureController.kt",
            "app/src/main/java/com/stormgrafx/emulator/ui/emulator/overlay/GamepadPlatformDockControls.kt",
            "app/src/main/java/com/stormgrafx/emulator/ui/emulator/overlay/GamepadDockBar.kt",
            "app/src/main/java/com/stormgrafx/emulator/ui/emulator/overlay/VirtualGamepadOverlay.kt",
            "app/src/main/java/com/stormgrafx/emulator/ui/emulator/EmulatorRuntimeBridge.kt",
            "app/src/main/java/com/stormgrafx/emulator/ui/emulator/EmulatorActivity.kt",
            "windows/src/main.rs",
            "windows/src/core_abi.rs",
            "windows/src/sgw.rs",
            "windows/src/input.rs",
            "windows/src/models.rs",
            "windows/ui/app.js",
            "windows/ui/shaders.js",
            "windows/ui/viewport.js",
            "windows/ui/i18n.js",
        )
        for (rel in touched) {
            val txt = File(root, rel).readText()
            for (ch in forbidden) {
                assertFalse("$rel contains forbidden dash U+${ch.code.toString(16)}", txt.indexOf(ch) >= 0)
            }
        }

        val cargoToml = File(root, "windows/Cargo.toml").readText()
        assertTrue(cargoToml.contains("version = \"1.10.19\""))
        val gradle = File(root, "app/build.gradle.kts").readText()
        assertTrue(gradle.contains("versionName = \"1.10.19\""))
        assertTrue(gradle.contains("versionCode = 11019"))
    }
}
