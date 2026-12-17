package com.stormgrafx.emulator

import com.stormgrafx.emulator.data.RemovableStorageHelper
import com.stormgrafx.emulator.data.RomDeletionHelper
import com.stormgrafx.emulator.data.UnreachableFolderScope
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.sgw.SgwCatalogSnapshot
import com.stormgrafx.emulator.sgw.SgwDirectPlayManager
import com.stormgrafx.emulator.sgw.SgwGameEntry
import com.stormgrafx.emulator.sgw.SgwPlatform
import com.stormgrafx.emulator.sgw.SgwSourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SgwStorageDeleteTest {

    @Test
    fun safeVolumeUuidFallsBackWithoutDroppingUsbOtg() {
        assertEquals("ABCD-1234", RemovableStorageHelper.resolveSafeVolumeUuid("ABCD-1234", "abcd", "dir", 0))
        assertEquals("usb_vol", RemovableStorageHelper.resolveSafeVolumeUuid(null, "usb_vol", "dir", 1))
        assertEquals("otg_dir", RemovableStorageHelper.resolveSafeVolumeUuid("", null, "otg_dir", 2))
        assertEquals("usb_otg_3", RemovableStorageHelper.resolveSafeVolumeUuid(null, null, null, 3))
    }

    @Test
    fun unreachableFolderMatchesDisconnectedUsbPaths() {
        val scopes = listOf(
            UnreachableFolderScope(
                rawFolderUri = "/storage/USB-1234/ROMs",
                filePathPrefix = "/storage/USB-1234/ROMs",
            ),
            UnreachableFolderScope(
                rawFolderUri = "content://com.android.externalstorage.documents/tree/USB-1234%3AROMs",
                safTreePrefix = "content://com.android.externalstorage.documents/tree/USB-1234%3AROMs",
                safTreeDocIdPrefix = "USB-1234:ROMs",
            ),
        )
        assertTrue(RemovableStorageHelper.isUriUnderUnreachableFolder("file:///storage/USB-1234/ROMs/Bonk.pce", scopes))
        assertTrue(RemovableStorageHelper.isUriUnderUnreachableFolder("/storage/USB-1234/ROMs/Sub/Ys.chd", scopes))
        assertFalse(RemovableStorageHelper.isUriUnderUnreachableFolder("/storage/emulated/0/ROMs/Bonk.pce", scopes))
        assertTrue(
            RemovableStorageHelper.isUriUnderUnreachableFolder(
                "content://com.android.externalstorage.documents/tree/USB-1234%3AROMs/document/USB-1234%3AROMs%2FBonk.pce",
                scopes,
            ),
        )
    }

    @Test
    fun collectSafeLocalCompanionsKeepsSharedTracksAndDeletesExclusiveOnes() {
        val tmpDir = Files.createTempDirectory("storm_grafx_del_test").toFile()
        try {
            val cueA = File(tmpDir, "GameA.cue").apply {
                writeText("FILE \"GameA_Track1.bin\" BINARY\n  TRACK 01 MODE1/2352\nFILE \"SharedAudio.bin\" BINARY\n")
            }
            File(tmpDir, "GameB.cue").apply {
                writeText("FILE \"SharedAudio.bin\" BINARY\n  TRACK 01 AUDIO\n")
            }
            val exclusiveBin = File(tmpDir, "GameA_Track1.bin").apply { writeBytes(ByteArray(32)) }
            val sharedBin = File(tmpDir, "SharedAudio.bin").apply { writeBytes(ByteArray(32)) }

            val toDelete = RomDeletionHelper.collectSafeLocalCompanions(cueA)
            val names = toDelete.map { it.name }.toSet()
            assertTrue("Exclusive track must be collected for deletion", exclusiveBin.name in names)
            assertFalse("Shared track referenced by GameB.cue must NOT be deleted", sharedBin.name in names)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun mergeCloudCatalogDeduplicatesInstalledAndMarksCloudEntries() {
        val local = listOf(
            RomEntry(
                uriString = "file:///roms/Bonk.pce",
                fileName = "Bonk's Adventure (USA).pce",
                internalTitle = "Bonk's Adventure",
                platform = SgwPlatform.TG16.toConsoleSystem().platformId,
                gameCode = "TG001",
                region = "USA",
                crc32 = 0x12345678L,
                md5 = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                romSize = 524288L,
                hwFlags = 0,
            ),
        )
        val sgwInstalled = SgwGameEntry(
            id = 101,
            title = "Bonk's Adventure",
            normalizedTitle = "bonksadventure",
            platform = SgwPlatform.TG16,
            version = "1.0",
            releaseYear = 1990,
            fileSizeBytes = 524288L,
            coverUrl = "https://stormgamesworld.ru/covers/101.png",
            downloadUrl = "https://stormgamesworld.ru/api/games/101/download",
            fallbackDownloadUrl = null,
            sourceKind = SgwSourceKind.MAIN_CATALOG,
            hasTranslation = false,
            translatorTeam = null,
            md5 = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
        )
        val sgwCloud = SgwGameEntry(
            id = 202,
            title = "Ys Book I & II",
            normalizedTitle = "ysbookiii",
            platform = SgwPlatform.TGCD,
            version = "1.1",
            releaseYear = 1990,
            fileSizeBytes = 1048576L,
            coverUrl = "https://stormgamesworld.ru/covers/202.png",
            downloadUrl = "https://stormgamesworld.ru/api/games/202/download",
            fallbackDownloadUrl = null,
            sourceKind = SgwSourceKind.TRANSLATION,
            hasTranslation = true,
            translatorTeam = "STORM TEAM",
            translationReleaseId = 7,
            isStormTeam = true,
            regions = listOf("RUS"),
        )
        val snapshot = SgwCatalogSnapshot(
            gamesByPlatform = mapOf(SgwPlatform.TG16 to listOf(sgwInstalled)),
            translations = listOf(sgwCloud),
            updates = emptyList(),
        )
        val merged = SgwDirectPlayManager.mergeCloudCatalogIntoLibrary(
            localRoms = local,
            snapshot = snapshot,
            installedMetaByUri = emptyMap(),
            favoriteUris = setOf(SgwDirectPlayManager.buildCloudUri(sgwCloud)),
        )
        assertEquals(2, merged.size)
        assertFalse(merged[0].isCloudSgw)
        assertTrue(merged[1].isCloudSgw)
        assertTrue(merged[1].isFavorite)
        assertEquals(202, merged[1].sgwGameId)
        assertTrue(merged[1].uriString.startsWith("sgw://"))
    }

    @Test
    fun streamCacheLruEvictsOldestAndProtectsActiveDir() {
        val root = Files.createTempDirectory("storm_grafx_lru_test").toFile()
        try {
            val oldDir = File(root, "tg16_1_0").apply { mkdirs() }
            val oldFile = File(oldDir, "a.pce").apply { writeBytes(ByteArray(400)); setLastModified(1_000L) }
            oldDir.setLastModified(1_000L)

            val midDir = File(root, "tg16_2_0").apply { mkdirs() }
            File(midDir, "b.pce").apply { writeBytes(ByteArray(400)); setLastModified(2_000L) }
            midDir.setLastModified(2_000L)

            val protectedDir = File(root, "tg16_3_0").apply { mkdirs() }
            File(protectedDir, "c.pce").apply { writeBytes(ByteArray(400)); setLastModified(500L) }
            protectedDir.setLastModified(500L)

            SgwDirectPlayManager.enforceLruQuota(root, maxBytes = 850L, protectedDir = protectedDir)
            assertFalse("Oldest unprotected cache dir should be evicted", oldFile.exists())
            assertTrue("Newer cache dir should remain", midDir.exists())
            assertTrue("Protected active dir must never be evicted", protectedDir.exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
