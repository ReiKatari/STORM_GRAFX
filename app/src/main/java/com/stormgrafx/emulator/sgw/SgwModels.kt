package com.stormgrafx.emulator.sgw

import android.net.Uri
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RomEntry
import kotlinx.serialization.Serializable

enum class SgwPlatform(
    val platformId: Int,
    val label: String,
    val shortLabel: String,
    val linkedGroup: String,
    val queryApi: Boolean = true,
) {
    TG16(170, "NEC TurboGrafx-16", "NEC TurboGrafx-16", "tg16_pce"),
    PC_ENGINE(170, "NEC PC Engine", "NEC PC Engine", "tg16_pce", queryApi = false),
    TURBOEXPRESS(648, "NEC TurboExpress", "NEC TurboExpress", "tg16_pce"),
    TGCD(171, "NEC TurboGrafx-CD", "NEC TurboGrafx-CD", "tgcd_pcecd"),
    PC_ENGINE_CD(171, "NEC PC Engine CD", "NEC PC Engine CD", "tgcd_pcecd", queryApi = false),
    SGFX(172, "NEC SuperGrafx", "NEC SuperGrafx", "sgfx"),
    PCFX(177, "NEC PC-FX", "NEC PC-FX", "pcfx"),
    PC6001(173, "NEC PC-6001", "NEC PC-6001", "pc6001_6601"),
    PC6601(746, "NEC PC-6601", "NEC PC-6601", "pc6001_6601"),
    PC8001(174, "NEC PC-8001", "NEC PC-8001", "pc8001"),
    PC8801(175, "NEC PC-8801", "NEC PC-8801", "pc8801"),
    PC9801(176, "NEC PC-9801", "NEC PC-9801", "pc9801"),
    PC9821(745, "NEC PC-9821", "NEC PC-9821", "pc9821");

    fun toConsoleSystem(): ConsoleSystem = when (this) {
        TG16 -> ConsoleSystem.TG16
        PC_ENGINE -> ConsoleSystem.PC_ENGINE
        TURBOEXPRESS -> ConsoleSystem.TURBOEXPRESS
        TGCD -> ConsoleSystem.TGCD
        PC_ENGINE_CD -> ConsoleSystem.PC_ENGINE_CD
        SGFX -> ConsoleSystem.SGFX
        PCFX -> ConsoleSystem.PCFX
        PC6001 -> ConsoleSystem.PC6001
        PC6601 -> ConsoleSystem.PC6601
        PC8001 -> ConsoleSystem.PC8001
        PC8801 -> ConsoleSystem.PC8801
        PC9801 -> ConsoleSystem.PC9801
        PC9821 -> ConsoleSystem.PC9821
    }

    fun matchesFilter(entry: SgwGameEntry): Boolean =
        entry.platform == this || entry.platform.linkedGroup == linkedGroup

    fun matchesPlatform(other: SgwPlatform): Boolean =
        other == this || other.linkedGroup == linkedGroup

    companion object {
        val ALL_PLATFORM_IDS: Set<Int> = entries.filter { it.queryApi }.map { it.platformId }.toSet()

        fun matchesFilter(filterPlatform: SgwPlatform?, entry: SgwGameEntry): Boolean =
            filterPlatform == null || filterPlatform.matchesFilter(entry)

        fun fromPlatformId(id: Int): SgwPlatform? =
            entries.firstOrNull { it.queryApi && it.platformId == id }
                ?: entries.firstOrNull { it.platformId == id }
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
    val md5: String? = null,
    val crc: String? = null,
    val chdSha1: String? = null,
)

data class SgwReleaseFingerprint(
    val releaseId: Int,
    val version: String,
    val fileSizeBytes: Long,
    val md5: String? = null,
    val crc: String? = null,
    val chdSha1: String? = null,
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
    val rawCoverUrl: String? = null,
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
    val chdSha1: String? = null,
    val releaseFingerprints: List<SgwReleaseFingerprint> = emptyList(),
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
