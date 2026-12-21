package com.stormgrafx.emulator.data

import android.content.Context
import android.content.res.AssetManager
import android.net.Uri
import androidx.annotation.StringRes
import com.stormgrafx.emulator.R
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

abstract class ShaderRepositoryBase {

    protected val STAMP_FILE_NAME = ".storm_shaders_stamp"

    protected val PREF_FAVORITE_SHADERS = "grafx_favorite_shader_ids"

    protected val SLANG_PACK_URL = "https://github.com/libretro/slang-shaders/archive/refs/heads/master.zip"

    protected val GLSL_PACK_URL = "https://github.com/libretro/glsl-shaders/archive/refs/heads/master.zip"

    protected val SHADER_EXTENSIONS = setOf("slangp", "slang", "glslp", "glsl")

    protected val PACK_ALLOWED_EXTENSIONS = setOf(
        "slangp", "slang", "glslp", "glsl", "inc", "h", "hlsl", "png", "jpg", "jpeg", "tga", "bmp"
    )

    protected data class BuiltInDef(
        val file: String,
        @StringRes val displayNameRes: Int,
        @StringRes val descRes: Int,
    )

    protected val BUILT_INS = listOf(
        BuiltInDef("crt-scanlines.slangp", R.string.shader_preset_crt_name, R.string.shader_preset_crt_desc),
        BuiltInDef("lcd3x-sharp.slangp", R.string.shader_preset_lcd3x_name, R.string.shader_preset_lcd3x_desc),
        BuiltInDef("sharp-bilinear.slangp", R.string.shader_preset_sharp_bilinear_name, R.string.shader_preset_sharp_bilinear_desc),
        BuiltInDef("fsr1-easu-rcas.slangp", R.string.shader_preset_fsr1_name, R.string.shader_preset_fsr1_desc),
        BuiltInDef("fsr3-temporal-rcas.slangp", R.string.shader_preset_fsr3_name, R.string.shader_preset_fsr3_desc),
        BuiltInDef("xbrz-smooth.slangp", R.string.shader_preset_xbrz_name, R.string.shader_preset_xbrz_desc),
        BuiltInDef("vibrant-hd.slangp", R.string.shader_preset_vibrant_name, R.string.shader_preset_vibrant_desc),
    )

    protected val BUILTIN_RES_MAP = BUILT_INS.associateBy { it.file }

    protected val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    protected fun copyAssetDirRecursively(assets: AssetManager, assetPath: String, outDir: File) {
        val children = assets.list(assetPath) ?: return
        if (children.isEmpty()) {
            // Single file
            outDir.parentFile?.mkdirs()
            assets.open(assetPath).use { inp ->
                FileOutputStream(outDir).use { outp -> inp.copyTo(outp) }
            }
            return
        }
        outDir.mkdirs()
        for (child in children) {
            val childAsset = "$assetPath/$child"
            val subList = assets.list(childAsset)
            val target = File(outDir, child)
            if (!subList.isNullOrEmpty()) {
                copyAssetDirRecursively(assets, childAsset, target)
            } else {
                runCatching {
                    assets.open(childAsset).use { inp ->
                        FileOutputStream(target).use { outp -> inp.copyTo(outp) }
                    }
                }
            }
        }
    }

    fun getCustomShadersDir(context: Context): File =
        File(StormUserStorage.resolveSubdir(context, "shaders"), "custom").apply { mkdirs() }

    fun getRetroArchPackDir(context: Context): File =
        File(context.filesDir, "retroarch_pack").apply { mkdirs() }

    fun friendlyFormatLabel(format: String?, path: String = ""): String {
        val raw = (format?.takeIf { it.isNotBlank() } ?: File(path).extension).lowercase()
        return when (raw) {
            "glsl" -> ".slangp/.glsl"
            "glslp" -> ".slangp/.glslp"
            "slang" -> ".slang"
            "slangp" -> ".slangp"
            else -> raw.ifBlank { ".slangp" }
        }
    }

    protected fun scanCustomAndPackPresets(context: Context): List<BundledShaderPreset> {
        val out = mutableListOf<BundledShaderPreset>()
        val seenPaths = mutableSetOf<String>()

        fun scanRoot(root: File, sourceTag: String) {
            if (!root.exists()) return
            root.walkTopDown()
                .filter { it.isFile && it.extension.lowercase() in SHADER_EXTENSIONS }
                .sortedBy { it.relativeTo(root).path.lowercase() }
                .forEach { file ->
                    // Inside pack dirs, prefer presets (.slangp / .glslp) or standalone shaders in custom_shaders root
                    val ext = file.extension.lowercase()
                    val isPackRoot = sourceTag == "pack"
                    if (isPackRoot && (ext == "slang" || ext == "glsl")) {
                        return@forEach
                    }
                    val abs = file.absolutePath
                    if (!seenPaths.add(abs)) return@forEach
                    val rel = file.relativeTo(root).path.replace('\\', '/')
                    val passCount = RetroArchShaderConverter.parsePresetPasses(file).size.coerceAtLeast(1)
                    out.add(
                        BundledShaderPreset(
                            id = "${sourceTag}_$rel",
                            name = if (ext == "glsl" || ext == "glslp") "${file.nameWithoutExtension} (${friendlyFormatLabel(ext)})" else file.nameWithoutExtension,
                            category = if (isPackRoot) inferCategoryFromPath(rel) else ShaderRepository.CATEGORY_CUSTOM,
                            presetPath = rel,
                            resolvedPath = abs,
                            passes = passCount,
                            featured = false,
                            format = ext,
                            isCustom = true,
                        )
                    )
                }
        }

        scanRoot(getCustomShadersDir(context), "custom")
        scanRoot(getRetroArchPackDir(context), "pack")
        return out
    }

    protected fun inferCategoryFromPath(relPath: String): String {
        val lower = relPath.lowercase()
        return when {
            lower.contains("handheld") || lower.contains("dot") || lower.contains("lcd") -> ShaderRepository.CATEGORY_HANDHELD
            lower.contains("crt") -> ShaderRepository.CATEGORY_CRT
            lower.contains("anti-aliasing") || lower.contains("ntsc") || lower.contains("vhs") ||
                lower.contains("sharpen") || lower.contains("blur") -> ShaderRepository.CATEGORY_AA_NTSC
            else -> ShaderRepository.CATEGORY_PIXEL
        }
    }

    protected fun importShaderZipPack(
        context: Context,
        uri: Uri,
        safeZipName: String,
        customDir: File,
    ): RetroArchShaderPreset? {
        val packFolderName = safeZipName.substringBeforeLast('.').ifBlank { "shader_pack" }
        val packRoot = File(customDir, packFolderName).apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val canonicalPackRoot = packRoot.canonicalPath + File.separator
        val extractedShaders = mutableListOf<File>()

        val ok = runCatching {
            context.contentResolver.openInputStream(uri)?.use { rawIn ->
                ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                    var entry = zis.nextEntry
                    val buffer = ByteArray(16 * 1024)
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val entryName = entry.name.replace('\\', '/').trimStart('/')
                            val outFile = File(packRoot, entryName)
                            val canonicalTarget = outFile.canonicalPath
                            if (canonicalTarget.startsWith(canonicalPackRoot)) {
                                val ext = outFile.extension.lowercase()
                                if (ext in PACK_ALLOWED_EXTENSIONS) {
                                    outFile.parentFile?.mkdirs()
                                    FileOutputStream(outFile).use { fos ->
                                        while (true) {
                                            val read = zis.read(buffer)
                                            if (read <= 0) break
                                            fos.write(buffer, 0, read)
                                        }
                                    }
                                    if (ext in SHADER_EXTENSIONS) {
                                        extractedShaders.add(outFile)
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: return null
            true
        }.getOrDefault(false)

        if (!ok || extractedShaders.isEmpty()) {
            packRoot.deleteRecursively()
            return null
        }

        val primary = extractedShaders.sortedWith(
            compareBy<File>(
                {
                    when (it.extension.lowercase()) {
                        "slangp" -> 0
                        "glslp" -> 1
                        "slang" -> 2
                        "glsl" -> 3
                        else -> 4
                    }
                },
                { it.relativeTo(packRoot).path.count { ch -> ch == '/' || ch == '\\' } },
                { it.name.lowercase() },
            )
        ).first()

        return RetroArchShaderPreset(
            id = "${packFolderName}/${primary.name}",
            name = primary.nameWithoutExtension,
            description = primary.absolutePath,
            path = primary.absolutePath,
            isBuiltIn = false,
            category = ShaderRepository.CATEGORY_CUSTOM,
            passes = RetroArchShaderConverter.parsePresetPasses(primary).size.coerceAtLeast(1),
            format = primary.extension.lowercase(),
        )
    }

    protected fun downloadFileWithProgress(
        url: String,
        destFile: File,
        onFraction: (Float) -> Unit,
    ) {
        val request = Request.Builder().url(url).build()
        downloadClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} downloading $url")
            }
            val body = response.body ?: throw IllegalStateException("Empty body for $url")
            val totalBytes = body.contentLength()
            var downloaded = 0L
            val buffer = ByteArray(32 * 1024)
            body.byteStream().use { inp ->
                FileOutputStream(destFile).use { out ->
                    while (true) {
                        val read = inp.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        downloaded += read
                        val frac = if (totalBytes > 0L) {
                            (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                            (downloaded.toFloat() / (16f * 1024f * 1024f)).coerceIn(0f, 0.95f)
                        }
                        onFraction(frac)
                    }
                }
            }
        }
    }
}
