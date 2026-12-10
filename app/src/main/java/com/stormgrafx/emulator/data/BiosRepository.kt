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
        "0754f903b52e3b3342202bdafb13efa5" to "syscard3u.pce",
        "522911257206792a6a2a8f635116380a" to "syscard2.pce",
        "3cdd6614a918616bfc41c862e889dd79" to "syscard2.pce",
        "94279f315e8b52904f65ab3108542afe" to "syscard2u.pce",
        "2b5b75fe22f5dc7156f9220e88869d73" to "syscard1.pce",
        "2b7ccb3d86baa18f6402c176f3065082" to "syscard1.pce",
        "6d2cb14fc3e1f65ceb135633d1694122" to "gexpress.pce",
        "08e36edbea28a017f79f8d4f7ff9b6d7" to "pcfx.rom",
        "e4be1f9e3cf46719a115e93fb8e3136b" to "pcfxv101.bin",
        "e2fb7c7220e3a7838c2dd7e401a7f3d8" to "pcfxv101.bin",
    )

    @Volatile
    private var bundledManifestCache: Map<String, Pair<Long, String>>? = null

    fun expectedFilesFor(system: ConsoleSystem): List<String> = when (system) {
        ConsoleSystem.TG16, ConsoleSystem.PC_ENGINE, ConsoleSystem.TURBOEXPRESS, ConsoleSystem.SGFX -> emptyList()
        ConsoleSystem.TGCD, ConsoleSystem.PC_ENGINE_CD -> listOf("syscard3.pce", "syscard2.pce", "syscard1.pce", "gexpress.pce")
        ConsoleSystem.PCFX -> listOf("pcfx.rom", "pcfxv101.bin")
        ConsoleSystem.PC6001, ConsoleSystem.PC6601 -> listOf("BASICROM.60", "CGROM60.60")
        ConsoleSystem.PC8001 -> listOf("N80.ROM", "DISK.ROM")
        ConsoleSystem.PC8801 -> listOf("N88.ROM", "N88_0.ROM", "N88_1.ROM", "N88_2.ROM", "N88_3.ROM", "DISK.ROM")
        ConsoleSystem.PC9801, ConsoleSystem.PC9821 -> listOf("BIOS.ROM", "FONT.ROM", "SOUND.ROM", "ITF.ROM")
    }

    private fun md5Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("MD5").digest(bytes)
            .joinToString("") { "%02x".format(it) }.lowercase(Locale.ROOT)

    private fun fileSizeAndMd5(file: File): Pair<Long, String>? {
        if (!file.isFile) return null
        return runCatching {
            val md = MessageDigest.getInstance("MD5")
            val buf = ByteArray(16384)
            var total = 0L
            file.inputStream().use { inp ->
                while (true) {
                    val read = inp.read(buf)
                    if (read <= 0) break
                    md.update(buf, 0, read)
                    total += read
                }
            }
            val hex = md.digest().joinToString("") { "%02x".format(it) }.lowercase(Locale.ROOT)
            total to hex
        }.getOrNull()
    }

    private fun getBundledManifest(assets: android.content.res.AssetManager): Map<String, Pair<Long, String>> {
        bundledManifestCache?.let { return it }
        val result = linkedMapOf<String, Pair<Long, String>>()
        fun walk(assetPath: String, relPath: String) {
            val list = assets.list(assetPath) ?: return
            if (list.isEmpty()) {
                val bytes = assets.open(assetPath).use { it.readBytes() }
                result[relPath] = bytes.size.toLong() to md5Hex(bytes)
                return
            }
            for (child in list) {
                val nextRel = if (relPath.isEmpty()) child else "$relPath/$child"
                walk("$assetPath/$child", nextRel)
            }
        }
        runCatching { walk("bios", "") }
        if (result.isNotEmpty()) {
            bundledManifestCache = result
        }
        return result
    }

    private fun isValidUserImportedBios(file: File, md5: String): Boolean {
        val mapped = KNOWN_MD5_MAP[md5] ?: return false
        return file.name.equals(mapped, ignoreCase = true) ||
            (mapped == "gexpress.pce" && file.name.equals("gecard.pce", ignoreCase = true)) ||
            (mapped == "pcfx.rom" && file.name.equals("pcfxbios.bin", ignoreCase = true))
    }

    private fun isDirWritableAndReadable(dir: File): Boolean {
        return runCatching {
            if (!dir.exists() && !dir.mkdirs()) return@runCatching false
            if (!dir.isDirectory || !dir.canRead() || !dir.canWrite()) return@runCatching false
            val probe = File(dir, ".storm_bios_probe_${System.nanoTime()}.tmp")
            probe.writeText("ok")
            val readBack = probe.readText()
            probe.delete()
            readBack == "ok"
        }.getOrDefault(false)
    }

    private fun verifyBundledBiosInDir(context: Context, dir: File): Boolean {
        if (!dir.isDirectory) return false
        val manifest = getBundledManifest(context.assets)
        if (manifest.isEmpty()) return false
        for ((relPath, expected) in manifest) {
            val (expectedSize, expectedMd5) = expected
            val f = File(dir, relPath)
            if (!f.isFile || f.length() != expectedSize) return false
            val actual = fileSizeAndMd5(f) ?: return false
            if (actual.first != expectedSize) return false
            if (actual.second != expectedMd5 && !isValidUserImportedBios(f, actual.second)) {
                return false
            }
        }
        return true
    }

    fun effectiveBiosDir(context: Context): File {
        val fallback = File(context.filesDir, "bios").apply { mkdirs() }
        if (!verifyBundledBiosInDir(context, fallback)) {
            extractAndVerifyDir(context.assets, fallback)
        }
        val canUseExtPerm =
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R ||
                Environment.isExternalStorageManager()
        if (canUseExtPerm) {
            val external = File("/storage/emulated/0/STORM GRAFX/bios")
            if (isDirWritableAndReadable(external) && verifyBundledBiosInDir(context, external)) {
                return external
            }
        }
        return fallback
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
        val internalDir = File(context.filesDir, "bios").apply { mkdirs() }
        runCatching { extractAndVerifyDir(context.assets, internalDir) }

        val canUseExtPerm =
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R ||
                Environment.isExternalStorageManager()
        if (canUseExtPerm) {
            val external = File("/storage/emulated/0/STORM GRAFX/bios")
            if (isDirWritableAndReadable(external)) {
                runCatching { extractAndVerifyDir(context.assets, external) }
            }
        }
    }

    private fun extractAndVerifyDir(assets: android.content.res.AssetManager, targetRoot: File) {
        targetRoot.mkdirs()
        copyAndVerifyAssetTree(assets, "bios", targetRoot)
    }

    private fun copyAndVerifyAssetTree(
        assets: android.content.res.AssetManager,
        assetPath: String,
        target: File,
    ) {
        val list = assets.list(assetPath) ?: return
        if (list.isEmpty()) {
            target.parentFile?.mkdirs()
            val assetBytes = assets.open(assetPath).use { it.readBytes() }
            val assetSize = assetBytes.size.toLong()
            val assetMd5 = md5Hex(assetBytes)

            val existing = fileSizeAndMd5(target)
            val alreadyMatchesAsset = existing != null &&
                existing.first == assetSize &&
                existing.second == assetMd5
            val validUserImported = existing != null &&
                existing.first > 0L &&
                isValidUserImportedBios(target, existing.second)

            if (!alreadyMatchesAsset && !validUserImported) {
                val tmp = File(target.parentFile, ".${target.name}.tmp")
                java.io.FileOutputStream(tmp).use { out ->
                    out.write(assetBytes)
                    out.flush()
                    out.fd.sync()
                }
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    target.writeBytes(assetBytes)
                    tmp.delete()
                }
            }
            return
        }
        target.mkdirs()
        for (child in list) {
            copyAndVerifyAssetTree(assets, "$assetPath/$child", File(target, child))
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
