package com.stormgrafx.emulator.ui

import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.sgw.SgwApiClient
import com.stormgrafx.emulator.sgw.SgwPlatform
import com.stormgrafx.emulator.update.UpdateDownloadSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.grafx.NativeCore

class StormDsParityAndUpdaterTest {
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
        val raw = "2\tDragon Slayer - The Legend of Heroes\tTGXCD1029\tNEC\tUSA\t123456\tabcdef0123456789\t388206529\t1\tGearGrafx"
        val parsed = NativeCore.parseRomInfo(raw)
        assertNotNull(parsed)
        parsed!!
        assertEquals(NativeCore.PLATFORM_TGCD, parsed.platform)
        assertEquals("Dragon Slayer - The Legend of Heroes", parsed.title)
        assertEquals("TGXCD1029", parsed.gameCode)
        assertEquals("USA", parsed.region)
        assertEquals(388206529L, parsed.romSize)
        assertEquals("GearGrafx", parsed.activeCore)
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
}
