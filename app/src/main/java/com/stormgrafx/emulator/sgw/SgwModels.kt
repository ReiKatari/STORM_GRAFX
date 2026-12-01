package com.stormgrafx.emulator.sgw

import android.net.Uri
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RomEntry
import kotlinx.serialization.Serializable

enum class SgwPlatform(val platformId: Int, val label: String, val shortLabel: String) {
    TG16(170, "NEC TurboGrafx-16", "TG16"),
    TGCD(171, "NEC TurboGrafx-CD", "TGCD"),
    SGFX(172, "NEC SuperGrafx", "SGFX"),
    TURBOEXPRESS(648, "NEC TurboExpress", "TE"),
    PCFX(177, "NEC PC-FX", "PC-FX"),
    PC6001(173, "NEC PC-6001", "PC-6001"),
    PC6601(746, "NEC PC-6601", "PC-6601"),
    PC8001(174, "NEC PC-8001", "PC-8001"),
    PC8801(175, "NEC PC-8801", "PC-8801"),
    PC9801(176, "NEC PC-9801", "PC-9801"),
    PC9821(745, "NEC PC-9821", "PC-9821");

    fun toConsoleSystem(): ConsoleSystem = when (this) {
        TG16 -> ConsoleSystem.TG16
        TGCD -> ConsoleSystem.TGCD
        SGFX -> ConsoleSystem.SGFX
        TURBOEXPRESS -> ConsoleSystem.TURBOEXPRESS
        PCFX -> ConsoleSystem.PCFX
        PC6001 -> ConsoleSystem.PC6001
        PC6601 -> ConsoleSystem.PC6601
        PC8001 -> ConsoleSystem.PC8001
        PC8801 -> ConsoleSystem.PC8801
        PC9801 -> ConsoleSystem.PC9801
        PC9821 -> ConsoleSystem.PC9821
    }

    companion object {
        val ALL_PLATFORM_IDS: Set<Int> = entries.map { it.platformId }.toSet()

        fun fromPlatformId(id: Int): SgwPlatform? = entries.firstOrNull { it.platformId == id }
        fun fromConsoleSystem(system: ConsoleSystem): SgwPlatform =
            entries.firstOrNull { it.toConsoleSystem() == system } ?: TG16
        fun fromNativePlatform(platform: Int): SgwPlatform =
            fromConsoleSystem(ConsoleSystem.fromPlatform(platform))
    }
}

enum class SgwSourceKind {
    MAIN_CATALOG,
    TRANSLATION,
}

enum class SgwEntryStatus {
    NOT_INSTALLED,
    INSTALLED,
    UPDATE_AVAILABLE,
}

data class SgwTranslationRelease(
    val id: Int,
    val gameId: Int,
    val version: String,
    val translatorTeam: String,
    val notes: String,
    val fileUrl: String,
    val fileSizeBytes: Long,
    val updatedAt: String,
    val translationType: String? = null,
    val progress: Int? = null,
    val fileName: String? = null,
)

data class SgwGameEntry(
    val id: Int,
    val title: String,
    val normalizedTitle: String,
    val platform: SgwPlatform,
    val version: String,
    val releaseYear: Int?,
    val fileSizeBytes: Long,
    val coverUrl: String?,
    val downloadUrl: String,
    val fallbackDownloadUrl: String?,
    val sourceKind: SgwSourceKind,
    val hasTranslation: Boolean = false,
    val translatorTeam: String? = null,
    val translationReleaseId: Int? = null,
    val isStormTeam: Boolean = false,
    val regions: List<String> = emptyList(),
    val codeName: String? = null,
    val serialId: String? = null,
    val translationVersion: String? = null,
    val translationType: String? = null,
    val translationProgress: Int? = null,
    val translationNotes: String? = null,
    val fallbackDownloadUrls: List<String> = emptyList(),
    val md5: String? = null,
    val crc: String? = null,
    val fileName: String? = null,
    val gameVersion: String? = null,
) {
    val entryKey: String
        get() = "${platform.name}_${sourceKind.name}_${id}_${translationReleaseId ?: 0}"
}

data class SgwUpdateCandidate(
    val localRom: RomEntry,
    val localVersion: String?,
    val remoteEntry: SgwGameEntry,
    val updateReason: SgwUpdateReason,
)

enum class SgwUpdateReason {
    NEWER_VERSION,
    RUSSIAN_TRANSLATION_AVAILABLE,
    TRANSLATION_UPDATE,
}

data class SgwCatalogSnapshot(
    val gamesByPlatform: Map<SgwPlatform, List<SgwGameEntry>> = emptyMap(),
    val translations: List<SgwGameEntry> = emptyList(),
    val updates: List<SgwUpdateCandidate> = emptyList(),
    val fetchedAtEpochMs: Long = 0L,
    val errorMessage: String? = null,
) {
    fun gamesFor(platform: SgwPlatform): List<SgwGameEntry> = gamesByPlatform[platform].orEmpty()
    val allMainGames: List<SgwGameEntry>
        get() = SgwPlatform.entries.flatMap { gamesFor(it) }
}

data class SgwDownloadProgress(
    val entryId: Int,
    val title: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val statusText: String,
    val isCompleted: Boolean = false,
    val isError: Boolean = false,
)

data class SgwReplaceResult(
    val success: Boolean,
    val newRomUri: Uri? = null,
    val newFileName: String? = null,
    val migratedSavesCount: Int = 0,
    val migratedStatesCount: Int = 0,
    val errorMessage: String? = null,
    val httpStatusCode: Int? = null,
)

@Serializable
data class SgwInstalledMeta(
    val uriString: String = "",
    val gameId: Int = 0,
    val releaseId: Int = 0,
    val platform: SgwPlatform? = null,
    val version: String = "",
    val translationVersion: String? = null,
    val internalBuild: Int = 0,
    val md5: String? = null,
    val crc32: String? = null,
    val isRussian: Boolean = false,
    val isTranslated: Boolean = false,
    val isStormTeam: Boolean = false,
    val translatorTeam: String? = null,
    val fileName: String = "",
    val regions: List<String> = emptyList(),
    val installedAtEpochMs: Long = 0L,
)
