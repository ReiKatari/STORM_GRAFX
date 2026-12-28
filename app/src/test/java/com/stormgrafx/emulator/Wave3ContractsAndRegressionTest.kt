package com.stormgrafx.emulator

import com.stormgrafx.emulator.ui.emulator.EmulatorFramePacer
import com.stormgrafx.emulator.ui.emulator.overlay.STORM_FF_SPEED_OPTIONS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Wave3ContractsAndRegressionTest {

    private fun resolveRepoRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(6) {
            if (File(dir, "app/build.gradle.kts").isFile && File(dir, "core/CMakeLists.txt").isFile) {
                return dir
            }
            dir = dir.parentFile ?: return@repeat
        }
        return File("""F:\STORM GRAFX""")
    }

    @Test
    fun allEightFastForwardSpeedsAndFramePacerContractsHold() {
        assertEquals(listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 0.0f), STORM_FF_SPEED_OPTIONS.map { it.multiplier })
        val pacer = EmulatorFramePacer()
        assertEquals(1, pacer.computeFastForwardSteps(0.5f))
        assertEquals(16, pacer.computeFastForwardSteps(0.0f))
    }

    @Test
    fun audioDspOboeAndJniSafetyContractsHold() {
        val root = resolveRepoRoot()
        val dsp = File(root, "core/src/storm_audio_dsp.cpp").readText(Charsets.UTF_8)
        assertTrue(dsp.contains("0.97f"))
        assertFalse(dsp.contains("mult > 4.0f"))
        val oboe = File(root, "core/jni/storm_oboe_audio.cpp").readText(Charsets.UTF_8)
        assertTrue(oboe.contains("android_audio_poll_xrun_recovery"))
        val coreCpp = File(root, "core/jni/storm_grafx_jni.cpp").readText(Charsets.UTF_8)
        assertTrue(coreCpp.contains("android_audio_poll_xrun_recovery"))
        val jni = File(root, "core/jni/storm_grafx_jni.cpp").readText(Charsets.UTF_8)
        assertTrue(jni.contains("ExceptionCheck"))
    }

    @Test
    fun grafxWave3UiSecurityVulkanAutoSaveAndLockContractsHold() {
        val root = resolveRepoRoot()
        val act = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/emulator/EmulatorActivity.kt").readText(Charsets.UTF_8)
        assertTrue(act.contains("EXTRA_FRESH_START"))
        assertTrue(act.contains("isVulkanDeviceSupported"))
        assertTrue(act.contains("screenViewLocked"))
        assertTrue(act.contains("saveAutoStateOnExit"))
        val bridge = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/emulator/EmulatorRuntimeBridge.kt").readText(Charsets.UTF_8)
        assertTrue(bridge.contains("autoLoadOnStart"))
        assertTrue(bridge.contains("StormGrafxTeardown"))
        assertTrue(bridge.contains("nativeSetFastForward(nativeHandle, clamped)"))
        val upd = File(root, "app/src/main/java/com/stormgrafx/emulator/update/StormUpdateProgressCard.kt").readText(Charsets.UTF_8)
        assertTrue(upd.contains("StormDialogImmersiveEffect"))
        val editor = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/emulator/overlay/LayoutEditorActivity.kt").readText(Charsets.UTF_8)
        assertTrue(editor.contains("UnifiedBackButton"))
        val bezel = File(root, "app/src/main/assets/bezels/bezel_manifest.json").readText(Charsets.UTF_8)
        assertTrue(bezel.contains("pc8801__hardware_art") && bezel.contains("pc9821__hardware_art"))
        val chainKt = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/emulator/ShaderChainDialogs.kt").readText(Charsets.UTF_8)
        assertFalse("P1-QA02: ShaderChainDialogs must contain zero Cyrillic", Regex("[\\u0400-\\u04FF]").containsMatchIn(chainKt))
        val chainEditorKt = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/emulator/ShaderChainEditorDialog.kt").readText(Charsets.UTF_8)
        assertFalse("P1-QA02: ShaderChainEditorDialog must contain zero Cyrillic", Regex("[\\u0400-\\u04FF]").containsMatchIn(chainEditorKt))
    }
}
