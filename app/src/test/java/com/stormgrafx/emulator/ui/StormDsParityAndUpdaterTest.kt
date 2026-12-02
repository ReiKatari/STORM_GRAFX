package com.stormgrafx.emulator.ui

import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.sgw.SgwApiClient
import com.stormgrafx.emulator.sgw.SgwPlatform
import com.stormgrafx.emulator.ui.emulator.GrafxPauseMenuOption
import com.stormgrafx.emulator.ui.emulator.PauseMenuCustomizationStore
import com.stormgrafx.emulator.ui.emulator.PauseOptionId
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import com.stormgrafx.emulator.ui.sgw.SgwStoreTab
import com.stormgrafx.emulator.update.UpdateDownloadSource
import java.io.File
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
        val parsed = NativeCore.parseRomInfo(raw)
        assertNotNull(parsed)
        parsed!!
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
    fun headerHasNoDuplicateViewToggleAndSettingsUsesUnifiedStormCore() {
        val root = findRepoRoot()
        val browserText = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/library/RomBrowserScreen.kt").readText()
        val headerStart = browserText.indexOf("private fun WatermelonLibraryHeader(")
        val headerEnd = browserText.indexOf("private fun FilterChipsRow(", headerStart)
        assertTrue(headerStart >= 0 && headerEnd > headerStart)
        val headerBlock = browserText.substring(headerStart, headerEnd)
        assertFalse("Header must not contain duplicate view-mode toggle", headerBlock.contains("onToggleViewMode"))
        assertFalse("Header must not contain duplicate ViewList/GridModule icon", headerBlock.contains("Icons.Filled.GridView") || headerBlock.contains("Icons.Filled.ViewList"))

        val settingsText = File(root, "app/src/main/java/com/stormgrafx/emulator/ui/settings/SettingsActivity.kt").readText()
        assertFalse("SettingsActivity must not expose showPceCoreChoice", settingsText.contains("showPceCoreChoice"))
        assertFalse("SettingsActivity must not expose sys_core_pce", settingsText.contains("sys_core_pce"))
        val raBranch = settingsText.substringAfter("SettingsPage.RETROACHIEVEMENTS ->").substringBefore("SettingsPage.LIBRARY ->")
        assertFalse("SettingsActivity must not double-pad RetroAchievementsSettingsContent", raBranch.contains("padding(horizontal = 16.dp"))
    }

    @Test
    fun allElevenStringsXmlFilesHaveParityAndZeroBrandLeaksOrForbiddenDashes() {
        val root = findRepoRoot()
        val resDir = File(root, "app/src/main/res")
        val valueDirs = resDir.listFiles { f -> f.isDirectory && f.name.startsWith("values") }?.sortedBy { it.name } ?: emptyList()
        assertEquals("Expected 11 strings.xml locales", 11, valueDirs.count { File(it, "strings.xml").isFile })
        val nameRegex = Regex("<string name=\"([^\"]+)\"")
        val stringValRegex = Regex("<string name=\"[^\"]+\">(.*?)</string>")
        val unescapedQuoteRegex = Regex("(?<!\\\\)'")
        val leakTerms = listOf("Pokemon Mini", "STORM GBCA", "Nintendo DS", "STORM Compiler")
        val forbiddenDashes = charArrayOf('\u2014', '\u2013', '\u2012', '\u2015')
        var baseKeys: Set<String>? = null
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
            stringValRegex.findAll(content).forEach { match ->
                val rawVal = match.groupValues[1]
                assertFalse("${dir.name}/strings.xml has unescaped apostrophe in: $rawVal", unescapedQuoteRegex.containsMatchIn(rawVal))
            }
            val keys = nameRegex.findAll(content).map { it.groupValues[1] }.toSet()
            if (baseKeys == null) baseKeys = keys else assertEquals("${dir.name}/strings.xml key parity mismatch", baseKeys, keys)
        }
        val notes = File(root, "RELEASE_NOTES.md").readText()
        forbiddenDashes.forEach { ch ->
            assertFalse("RELEASE_NOTES.md contains forbidden dash", notes.indexOf(ch) >= 0)
        }
        assertFalse("RELEASE_NOTES.md must not prefix version with v1.3.0", notes.contains("v1.3.0", ignoreCase = true))
        assertFalse("RELEASE_NOTES.md must not prefix version with v1.2.0", notes.contains("v1.2.0", ignoreCase = true))
        assertFalse("RELEASE_NOTES.md must not prefix version with v1.1.0", notes.contains("v1.1.0", ignoreCase = true))
        assertTrue("RELEASE_NOTES.md must document 1.3.0", notes.contains("1.3.0"))
    }

    @Test
    fun sgwStoreTabsIncludeAllAndEveryNecPlatform() {
        assertEquals(SgwStoreTab.ALL, SgwStoreTab.entries.first())
        assertTrue(SgwStoreTab.ALL.platform == null)
        val tabPlatforms = SgwStoreTab.entries.mapNotNull { it.platform }.toSet()
        assertEquals(SgwPlatform.entries.toSet(), tabPlatforms)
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
}
