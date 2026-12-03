package com.stormgrafx.emulator.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import com.stormgrafx.emulator.model.BiosPolicy
import com.stormgrafx.emulator.model.BiosStatusKind
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.SystemBiosInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.stormgames.grafx.NativeCore
import java.io.File
import java.security.MessageDigest
import java.util.Locale

object BiosRepository {
    private val KNOWN_MD5_MAP = mapOf(
        "ff1a674273fe3540ccef576376407d1d" to "syscard3.pce",
        "38179df8f4ac870017db21ebcbf53114" to "syscard3.pce",
        "522911257206792a6a2a8f635116380a" to "syscard2.pce",
        "2b5b75fe22f5dc7156f9220e88869d73" to "syscard1.pce",
        "08e36edbea28a017f79f8d4f7ff9b6d7" to "pcfx.rom",
        "e4be1f9e3cf46719a115e93fb8e3136b" to "pcfxv101.bin",
    )

    fun expectedFilesFor(system: ConsoleSystem): List<String> = when (system) {
        ConsoleSystem.TG16, ConsoleSystem.SGFX, ConsoleSystem.TURBOEXPRESS -> emptyList()
        ConsoleSystem.TGCD -> listOf("syscard3.pce", "syscard2.pce", "syscard1.pce", "gexpress.pce")
        ConsoleSystem.PCFX -> listOf("pcfx.rom", "pcfxv101.bin")
        ConsoleSystem.PC6001 -> listOf("BASICROM.60", "CGROM60.60")
        ConsoleSystem.PC6601 -> listOf("BASICROM.66", "CGROM66.66")
        ConsoleSystem.PC8001 -> listOf("N80.ROM", "DISK.ROM")
        ConsoleSystem.PC8801 -> listOf("N88.ROM", "N88_0.ROM", "N88_1.ROM", "N88_2.ROM", "N88_3.ROM", "DISK.ROM")
        ConsoleSystem.PC9801, ConsoleSystem.PC9821 -> listOf("BIOS.ROM", "FONT.ROM", "SOUND.ROM", "ITF.ROM")
    }

    fun effectiveBiosDir(context: Context): File {
        val external = File("/storage/emulated/0/STORM GRAFX/bios")
        val fallback = File(context.filesDir, "bios")
        val canUseExt = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R || Environment.isExternalStorageManager()
        val target = if (canUseExt || external.exists()) external else fallback
        target.mkdirs()
        return target
    }

    fun inspectSystem(context: Context, system: ConsoleSystem): SystemBiosInfo {
        val dir = effectiveBiosDir(context)
        val expected = expectedFilesFor(system)
        val existing = dir.listFiles()?.map { it.name } ?: emptyList()
        val found = expected.filter { exp -> existing.any { it.equals(exp, ignoreCase = true) } }

        val nativeStatus = runCatching {
            val raw = NativeCore.nativeCheckBios(system.platformId, dir.absolutePath)
            if (raw.isNotBlank()) JSONObject(raw) else null
        }.getOrNull()

        val status = when (system.biosPolicy) {
            BiosPolicy.NOT_REQUIRED -> BiosStatusKind.NOT_REQUIRED
            BiosPolicy.REQUIRED -> {
                val ready = nativeStatus?.optBoolean("ready", false) == true || found.isNotEmpty()
                if (ready) BiosStatusKind.VERIFIED_REAL else BiosStatusKind.MISSING_REQUIRED
            }
            BiosPolicy.BUILTIN_COMPATIBLE -> {
                if (found.isNotEmpty()) BiosStatusKind.VERIFIED_REAL else BiosStatusKind.BUILTIN_COMPATIBLE
            }
        }
        return SystemBiosInfo(
            system = system,
            status = status,
            expectedFiles = expected,
            foundFiles = found,
            note = nativeStatus?.optString("message", "") ?: "",
        )
    }

    @Synchronized
    fun ensureBundledBiosExtracted(context: Context) {
        val dirs = listOfNotNull(
            File(context.filesDir, "bios").apply { mkdirs() },
            runCatching { effectiveBiosDir(context) }.getOrNull(),
        ).distinctBy { it.absolutePath }
        for (targetRoot in dirs) {
            runCatching { copyAssetTreeIfMissing(context.assets, "bios", targetRoot) }
        }
    }

    private fun copyAssetTreeIfMissing(assets: android.content.res.AssetManager, assetPath: String, target: File) {
        val list = assets.list(assetPath) ?: return
        if (list.isEmpty()) {
            target.parentFile?.mkdirs()
            if (!target.exists() || target.length() == 0L) {
                assets.open(assetPath).use { inp ->
                    java.io.FileOutputStream(target).use { out -> inp.copyTo(out) }
                }
            }
            return
        }
        target.mkdirs()
        for (child in list) {
            copyAssetTreeIfMissing(assets, "$assetPath/$child", File(target, child))
        }
    }

    fun inspectAllSystems(context: Context): List<SystemBiosInfo> =
        ConsoleSystem.entries.map { inspectSystem(context, it) }

    suspend fun importBiosUri(context: Context, uri: Uri): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Cannot read selected BIOS file")
            val origName = queryDisplayName(context, uri)
            val md5 = MessageDigest.getInstance("MD5").digest(bytes)
                .joinToString("") { "%02x".format(it) }.lowercase(Locale.ROOT)
            val targetName = classifyBiosFilename(origName, bytes.size, md5)
            val destDir = effectiveBiosDir(context)
            File(destDir, targetName).writeBytes(bytes)
            val internalDir = File(context.filesDir, "bios").apply { mkdirs() }
            if (internalDir.absolutePath != destDir.absolutePath) {
                runCatching { File(internalDir, targetName).writeBytes(bytes) }
            }
            targetName to md5
        }
    }

    private fun classifyBiosFilename(origName: String, sizeBytes: Int, md5: String): String {
        KNOWN_MD5_MAP[md5]?.let { return it }
        val lower = origName.lowercase(Locale.ROOT)
        return when {
            lower.contains("pcfx") && sizeBytes >= 900_000 -> "pcfx.rom"
            (lower.contains("syscard") || lower.contains("scd")) && sizeBytes in 200_000..300_000 -> {
                when {
                    lower.contains("1") -> "syscard1.pce"
                    lower.contains("2") -> "syscard2.pce"
                    else -> "syscard3.pce"
                }
            }
            sizeBytes == 1_048_576 && !lower.contains("n88") -> "pcfx.rom"
            sizeBytes == 262_144 && (lower.endsWith(".pce") || lower.endsWith(".bin") || lower.contains("card")) -> "syscard3.pce"
            else -> origName.ifBlank { "bios_${md5.take(8)}.rom" }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return c.getString(idx) ?: "bios.rom"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "bios.rom"
    }
}
