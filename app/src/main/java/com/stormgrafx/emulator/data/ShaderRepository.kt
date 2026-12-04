package com.stormgrafx.emulator.data

import android.content.Context
import android.content.res.AssetManager
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.documentfile.provider.DocumentFile
import androidx.preference.PreferenceManager
import androidx.compose.ui.res.stringResource
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

data class ShaderPassConfig(
    val shaderPath: String,
    val filterMode: Int = 0, // 0=default, 1=nearest, 2=linear
    val scaleMode: Int = 0,  // 0=default, 1=1x..5=5x, 6=viewport
)

data class BundledShaderPreset(
    val id: String,
    val name: String,
    val category: String,
    val presetPath: String,
    val resolvedPath: String,
    val slangpFallback: String? = null,
    val passes: Int = 1,
    val featured: Boolean = false,
    val format: String = "slangp",
    val isCustom: Boolean = false,
) {
    val friendlyFormatLabel: String
        get() = ShaderRepository.friendlyFormatLabel(format, presetPath)
}

data class ShaderFileEntry(
    val name: String,
    val relativeLabel: String,
    val path: String,
    val format: String,
    val isFeatured: Boolean = false,
    val isCustom: Boolean = false,
)

data class RetroArchShaderPreset(
    val id: String,
    val name: String,
    val description: String,
    val path: String,
    val isBuiltIn: Boolean = true,
    @StringRes val displayNameRes: Int = 0,
    @StringRes val descriptionRes: Int = 0,
    val category: String = "all",
    val passes: Int = 1,
    val featured: Boolean = false,
    val format: String = "slangp",
) {
    val displayName: String
        get() = if (displayNameRes != 0) StormGrafxApplication.appString(displayNameRes) else name

    fun localizedName(@Suppress("UNUSED_PARAMETER") context: Context): String =
        if (displayNameRes != 0) StormGrafxApplication.appString(displayNameRes) else name

    @Composable
    fun localizedName(): String =
        if (displayNameRes != 0) stringResource(displayNameRes) else name

    @Composable
    fun localizedDescription(): String =
        if (descriptionRes != 0) stringResource(descriptionRes) else description
}

object ShaderRepository {

    const val SHADER_EXTRACT_VERSION = "5"
    private const val STAMP_FILE_NAME = ".storm_shaders_stamp"

    const val CATEGORY_ALL = "all"
    const val CATEGORY_HANDHELD = "handheld"
    const val CATEGORY_CRT = "crt"
    const val CATEGORY_PIXEL = "pixel"
    const val CATEGORY_AA_NTSC = "aa_ntsc"
    const val CATEGORY_UPSCALE_AA = "upscale_aa"
    const val CATEGORY_ANALOG_FX = "analog_fx"
    const val CATEGORY_CUSTOM = "custom"
    private const val PREF_FAVORITE_SHADERS = "grafx_favorite_shader_ids"

    fun getFavoriteShaderIds(context: Context): Set<String> {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return prefs.getStringSet(PREF_FAVORITE_SHADERS, emptySet())?.toSet() ?: emptySet()
    }

    fun toggleFavoriteShader(context: Context, shaderId: String): Set<String> {
        if (shaderId.isBlank()) return getFavoriteShaderIds(context)
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val next = (prefs.getStringSet(PREF_FAVORITE_SHADERS, emptySet()) ?: emptySet()).toMutableSet()
        if (!next.add(shaderId)) {
            next.remove(shaderId)
        }
        prefs.edit().putStringSet(PREF_FAVORITE_SHADERS, next).apply()
        return next
    }

    suspend fun importCustomShaderFolder(context: Context, treeUri: Uri): List<RetroArchShaderPreset> =
        withContext(Dispatchers.IO) {
            val docTree = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
            val customRoot = getCustomShadersDir(context)
            val rawFolder = (docTree.name ?: "folder_${System.currentTimeMillis()}").trim()
            val safeFolder = rawFolder.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "custom_folder" }
            val dstRoot = File(customRoot, safeFolder).apply { mkdirs() }
            val allowedExts = setOf("slangp", "slang", "glslp", "glsl", "png", "lut", "inc", "h", "params")
            fun copyTree(dir: DocumentFile, dstDir: File, depth: Int) {
                if (depth > 3) return
                for (child in dir.listFiles()) {
                    val name = child.name ?: continue
                    val safeName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    if (child.isDirectory) {
                        copyTree(child, File(dstDir, safeName).apply { mkdirs() }, depth + 1)
                    } else if (child.isFile) {
                        val ext = safeName.substringAfterLast('.', "").lowercase()
                        if (ext in allowedExts) {
                            val dstFile = File(dstDir, safeName)
                            runCatching {
                                context.contentResolver.openInputStream(child.uri)?.use { input ->
                                    FileOutputStream(dstFile).use { output -> input.copyTo(output) }
                                }
                            }
                        }
                    }
                }
            }
            copyTree(docTree, dstRoot, 0)
            listPresets(context).filter { it.path.startsWith(dstRoot.absolutePath) }
        }

    val CATEGORIES = listOf(
        CATEGORY_ALL,
        CATEGORY_HANDHELD,
        CATEGORY_CRT,
        CATEGORY_PIXEL,
        CATEGORY_AA_NTSC,
        CATEGORY_CUSTOM,
    )

    private const val SLANG_PACK_URL = "https://github.com/libretro/slang-shaders/archive/refs/heads/master.zip"
    private const val GLSL_PACK_URL = "https://github.com/libretro/glsl-shaders/archive/refs/heads/master.zip"

    private val SHADER_EXTENSIONS = setOf("slangp", "slang", "glslp", "glsl")
    private val PACK_ALLOWED_EXTENSIONS = setOf(
        "slangp", "slang", "glslp", "glsl", "inc", "h", "hlsl", "png", "jpg", "jpeg", "tga", "bmp"
    )

    private data class BuiltInDef(
        val file: String,
        @StringRes val displayNameRes: Int,
        @StringRes val descRes: Int,
    )

    private val BUILT_INS = listOf(
        BuiltInDef("crt-scanlines.slangp", R.string.shader_preset_crt_name, R.string.shader_preset_crt_desc),
        BuiltInDef("lcd3x-sharp.slangp", R.string.shader_preset_lcd3x_name, R.string.shader_preset_lcd3x_desc),
        BuiltInDef("sharp-bilinear.slangp", R.string.shader_preset_sharp_bilinear_name, R.string.shader_preset_sharp_bilinear_desc),
        BuiltInDef("fsr1-easu-rcas.slangp", R.string.shader_preset_fsr1_name, R.string.shader_preset_fsr1_desc),
        BuiltInDef("fsr3-temporal-rcas.slangp", R.string.shader_preset_fsr3_name, R.string.shader_preset_fsr3_desc),
        BuiltInDef("xbrz-smooth.slangp", R.string.shader_preset_xbrz_name, R.string.shader_preset_xbrz_desc),
        BuiltInDef("vibrant-hd.slangp", R.string.shader_preset_vibrant_name, R.string.shader_preset_vibrant_desc),
    )

    private val BUILTIN_RES_MAP = BUILT_INS.associateBy { it.file }

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    @Synchronized
    fun ensureBuiltInShaders(context: Context): File {
        val dir = File(context.filesDir, "shaders").apply { mkdirs() }
        val stampFile = File(dir, STAMP_FILE_NAME)
        val currentStamp = runCatching { stampFile.takeIf { it.exists() }?.readText()?.trim() }.getOrNull()
        val catalogFile = File(dir, "shaders_catalog.json")
        val dotFile = File(dir, "handheld/shaders/dot.glsl")
        if (currentStamp != SHADER_EXTRACT_VERSION || !catalogFile.exists() || !dotFile.exists()) {
            runCatching {
                if (dir.exists() && currentStamp != SHADER_EXTRACT_VERSION) {
                    dir.deleteRecursively()
                }
                dir.mkdirs()
                copyAssetDirRecursively(context.assets, "shaders", dir)
                stampFile.writeText(SHADER_EXTRACT_VERSION)
            }
        }
        return dir
    }

    private fun copyAssetDirRecursively(assets: AssetManager, assetPath: String, outDir: File) {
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
        File(context.filesDir, "custom_shaders").apply { mkdirs() }

    fun getShaderCacheDir(context: Context): File =
        File(context.filesDir, "shader_cache").apply { mkdirs() }

    fun getRetroArchPackDir(context: Context): File =
        File(context.filesDir, "retroarch_pack").apply { mkdirs() }

    fun isRetroArchPackInstalled(context: Context): Boolean {
        val packDir = getRetroArchPackDir(context)
        val slangCount = File(packDir, "slang-shaders").listFiles()?.size ?: 0
        val glslCount = File(packDir, "glsl-shaders").listFiles()?.size ?: 0
        return slangCount > 0 || glslCount > 0
    }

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

    fun friendlyPresetTitle(path: String): String {
        if (path.isBlank()) return ""
        val f = File(path)
        if (f.name.equals("dot.glsl", ignoreCase = true) || f.name.equals("dot.glslp", ignoreCase = true)) {
            return "Dot Matrix (dot.glsl)"
        }
        if (f.name.equals("custom_chain.slangp", ignoreCase = true)) {
            return "Custom Shader Chain"
        }
        return f.name
    }

    fun loadBundledCatalog(context: Context): List<BundledShaderPreset> {
        val builtInDir = ensureBuiltInShaders(context)
        val catalogFile = File(builtInDir, "shaders_catalog.json")
        val items = mutableListOf<BundledShaderPreset>()

        if (catalogFile.exists()) {
            runCatching {
                val arr = JSONArray(catalogFile.readText())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val name = obj.optString("name").ifBlank { obj.optString("title", id) }
                    val category = obj.optString("category").ifBlank { obj.optString("group", CATEGORY_PIXEL) }
                    val presetPath = obj.optString("presetPath").ifBlank { obj.optString("path") }
                    val fallback = obj.optString("slangpFallback").takeIf { it.isNotBlank() }
                    val passes = obj.optInt("passes", 1).coerceAtLeast(1)
                    val featured = obj.optBoolean("featured", false)
                    val format = obj.optString("format", File(presetPath).extension.lowercase())
                    val target = File(builtInDir, presetPath)
                    val fallbackFile = fallback?.let { File(builtInDir, it) }
                    val resolved = when {
                        target.exists() -> target.absolutePath
                        fallbackFile != null && fallbackFile.exists() -> fallbackFile.absolutePath
                        else -> continue
                    }
                    items.add(
                        BundledShaderPreset(
                            id = id,
                            name = name,
                            category = category,
                            presetPath = presetPath,
                            resolvedPath = resolved,
                            slangpFallback = fallback,
                            passes = if (format.equals("glsl", true)) {
                                RetroArchShaderConverter.parsePresetPasses(File(resolved)).size.coerceAtLeast(1)
                            } else {
                                passes
                            },
                            featured = featured,
                            format = format,
                            isCustom = false,
                        )
                    )
                }
            }
        }

        // Fallback if catalog missing
        if (items.isEmpty()) {
            for (def in BUILT_INS) {
                val file = File(builtInDir, def.file)
                if (file.exists()) {
                    items.add(
                        BundledShaderPreset(
                            id = def.file,
                            name = def.file,
                            category = CATEGORY_PIXEL,
                            presetPath = def.file,
                            resolvedPath = file.absolutePath,
                            passes = RetroArchShaderConverter.parsePresetPasses(file).size.coerceAtLeast(1),
                            featured = false,
                            format = "slangp",
                            isCustom = false,
                        )
                    )
                }
            }
        }

        return items.sortedWith(
            compareByDescending<BundledShaderPreset> { it.id == "dot_glsl" || it.presetPath.endsWith("dot.glsl", true) }
                .thenByDescending { it.featured }
        )
    }

    fun listCatalogPresets(
        context: Context,
        category: String = CATEGORY_ALL,
        query: String = "",
    ): List<BundledShaderPreset> {
        val bundled = loadBundledCatalog(context)
        val customPresets = scanCustomAndPackPresets(context)
        val combined = bundled + customPresets
        val trimmedQuery = query.trim().lowercase()

        return combined.filter { item ->
            val catOk = when (category) {
                CATEGORY_ALL -> true
                CATEGORY_CUSTOM -> item.isCustom
                else -> item.category.equals(category, ignoreCase = true)
            }
            val queryOk = if (trimmedQuery.isEmpty()) {
                true
            } else {
                item.name.lowercase().contains(trimmedQuery) ||
                    item.presetPath.lowercase().contains(trimmedQuery) ||
                    item.format.lowercase().contains(trimmedQuery)
            }
            catOk && queryOk
        }.sortedWith(
            compareByDescending<BundledShaderPreset> { it.id == "dot_glsl" || it.presetPath.endsWith("dot.glsl", true) }
                .thenByDescending { it.featured }
                .thenBy { it.isCustom }
        )
    }

    private fun scanCustomAndPackPresets(context: Context): List<BundledShaderPreset> {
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
                            category = if (isPackRoot) inferCategoryFromPath(rel) else CATEGORY_CUSTOM,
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

    private fun inferCategoryFromPath(relPath: String): String {
        val lower = relPath.lowercase()
        return when {
            lower.contains("handheld") || lower.contains("dot") || lower.contains("lcd") -> CATEGORY_HANDHELD
            lower.contains("crt") -> CATEGORY_CRT
            lower.contains("anti-aliasing") || lower.contains("ntsc") || lower.contains("vhs") ||
                lower.contains("sharpen") || lower.contains("blur") -> CATEGORY_AA_NTSC
            else -> CATEGORY_PIXEL
        }
    }

    fun listAvailableShaderFiles(context: Context): List<ShaderFileEntry> {
        val builtInDir = ensureBuiltInShaders(context)
        val customDir = getCustomShadersDir(context)
        val packDir = getRetroArchPackDir(context)
        val result = mutableListOf<ShaderFileEntry>()
        val seen = mutableSetOf<String>()

        fun collect(root: File, prefix: String, isCustom: Boolean) {
            if (!root.exists()) return
            root.walkTopDown()
                .filter {
                    it.isFile && (it.extension.equals("glsl", true) || it.extension.equals("slang", true))
                }
                .forEach { file ->
                    val abs = file.absolutePath
                    if (!seen.add(abs)) return@forEach
                    val rel = file.relativeTo(root).path.replace('\\', '/')
                    val isDot = rel.equals("handheld/shaders/dot.glsl", ignoreCase = true) ||
                        file.name.equals("dot.glsl", ignoreCase = true)
                    result.add(
                        ShaderFileEntry(
                            name = file.name,
                            relativeLabel = if (prefix.isNotEmpty()) "$prefix/$rel" else rel,
                            path = abs,
                            format = file.extension.lowercase(),
                            isFeatured = isDot,
                            isCustom = isCustom,
                        )
                    )
                }
        }

        collect(builtInDir, "", isCustom = false)
        collect(customDir, "custom", isCustom = true)
        collect(packDir, "retroarch", isCustom = true)

        return result.sortedWith(
            compareByDescending<ShaderFileEntry> { it.relativeLabel.equals("handheld/shaders/dot.glsl", true) }
                .thenByDescending { it.isFeatured }
                .thenBy { it.isCustom }
                .thenBy { it.relativeLabel.lowercase() }
        )
    }

    fun listPresets(context: Context): List<RetroArchShaderPreset> {
        val catalog = listCatalogPresets(context, category = CATEGORY_ALL)
        val result = mutableListOf<RetroArchShaderPreset>()
        val seenPaths = mutableSetOf<String>()

        for (item in catalog) {
            if (!seenPaths.add(item.resolvedPath)) continue
            val builtInDef = BUILTIN_RES_MAP[item.presetPath]
            result.add(
                RetroArchShaderPreset(
                    id = item.id,
                    name = if (item.format.equals("glsl", true)) "${item.name} [${item.friendlyFormatLabel}]" else item.name,
                    description = "${item.friendlyFormatLabel} | ${item.passes} pass(es)",
                    path = item.resolvedPath,
                    isBuiltIn = !item.isCustom,
                    displayNameRes = builtInDef?.displayNameRes ?: 0,
                    descriptionRes = builtInDef?.descRes ?: 0,
                    category = item.category,
                    passes = item.passes,
                    featured = item.featured,
                    format = item.format,
                )
            )
        }
        return result
    }

    fun preparePresetForLibrashader(
        context: Context,
        sourcePath: String,
        customPasses: List<ShaderPassConfig>? = null,
        paramOverrides: Map<String, Float> = emptyMap(),
    ): String {
        ensureBuiltInShaders(context)
        return RetroArchShaderConverter.preparePresetForLibrashader(
            sourcePath = sourcePath,
            cacheRoot = getShaderCacheDir(context),
            customPasses = customPasses,
            paramOverrides = paramOverrides,
        )
    }

    suspend fun importCustomShader(
        context: Context,
        uri: Uri,
        displayName: String?,
    ): RetroArchShaderPreset? = withContext(Dispatchers.IO) {
        val rawName = displayName?.takeIf { it.isNotBlank() }
            ?: (uri.lastPathSegment?.substringAfterLast('/') ?: "custom.slangp")
        val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val customDir = getCustomShadersDir(context)

        if (safeName.endsWith(".zip", ignoreCase = true)) {
            return@withContext importShaderZipPack(context, uri, safeName, customDir)
        }

        val ext = File(safeName).extension.lowercase()
        val finalName = if (ext in SHADER_EXTENSIONS) safeName else "$safeName.slangp"
        val outFile = File(customDir, finalName)
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { inp ->
                FileOutputStream(outFile).use { out -> inp.copyTo(out) }
            } ?: return@withContext null

            val passCount = RetroArchShaderConverter.parsePresetPasses(outFile).size.coerceAtLeast(1)
            RetroArchShaderPreset(
                id = outFile.name,
                name = outFile.nameWithoutExtension,
                description = outFile.absolutePath,
                path = outFile.absolutePath,
                isBuiltIn = false,
                category = CATEGORY_CUSTOM,
                passes = passCount,
                format = outFile.extension.lowercase(),
            )
        }.getOrNull()
    }

    private fun importShaderZipPack(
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
            category = CATEGORY_CUSTOM,
            passes = RetroArchShaderConverter.parsePresetPasses(primary).size.coerceAtLeast(1),
            format = primary.extension.lowercase(),
        )
    }

    suspend fun downloadOfficialRetroArchPack(
        context: Context,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val packRoot = getRetroArchPackDir(context)
            val cacheTmp = File(context.cacheDir, "ra_pack_dl").apply { mkdirs() }
            var totalFiles = 0

            val slangZip = File(cacheTmp, "slang-shaders-master.zip")
            onProgress(0.02f, "Downloading slang-shaders...")
            downloadFileWithProgress(SLANG_PACK_URL, slangZip) { frac ->
                onProgress(0.02f + frac * 0.40f, "Downloading slang-shaders (${(frac * 100).toInt()}%)")
            }
            onProgress(0.43f, "Extracting slang-shaders...")
            totalFiles += extractPackZip(
                zipFile = slangZip,
                targetDir = File(packRoot, "slang-shaders"),
                stripTopDir = true,
            ) { frac ->
                onProgress(0.43f + frac * 0.07f, "Extracting slang-shaders...")
            }
            slangZip.delete()

            val glslZip = File(cacheTmp, "glsl-shaders-master.zip")
            onProgress(0.50f, "Downloading glsl-shaders...")
            downloadFileWithProgress(GLSL_PACK_URL, glslZip) { frac ->
                onProgress(0.50f + frac * 0.40f, "Downloading glsl-shaders (${(frac * 100).toInt()}%)")
            }
            onProgress(0.91f, "Extracting glsl-shaders...")
            totalFiles += extractPackZip(
                zipFile = glslZip,
                targetDir = File(packRoot, "glsl-shaders"),
                stripTopDir = true,
            ) { frac ->
                onProgress(0.91f + frac * 0.09f, "Extracting glsl-shaders...")
            }
            glslZip.delete()
            cacheTmp.deleteRecursively()

            onProgress(1.0f, "RetroArch Pack ready ($totalFiles files)")
            totalFiles
        }
    }

    private fun downloadFileWithProgress(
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

    private fun extractPackZip(
        zipFile: File,
        targetDir: File,
        stripTopDir: Boolean,
        onFraction: (Float) -> Unit,
    ): Int {
        if (targetDir.exists()) targetDir.deleteRecursively()
        targetDir.mkdirs()
        val canonicalRoot = targetDir.canonicalPath + File.separator
        val totalSize = zipFile.length().coerceAtLeast(1L)
        var processed = 0L
        var count = 0

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            val buffer = ByteArray(16 * 1024)
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    var rel = entry.name.replace('\\', '/').trimStart('/')
                    if (stripTopDir && rel.contains('/')) {
                        rel = rel.substringAfter('/')
                    }
                    if (rel.isNotEmpty()) {
                        val outFile = File(targetDir, rel)
                        val canonicalTarget = outFile.canonicalPath
                        val ext = outFile.extension.lowercase()
                        if (canonicalTarget.startsWith(canonicalRoot) && ext in PACK_ALLOWED_EXTENSIONS) {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos ->
                                while (true) {
                                    val read = zis.read(buffer)
                                    if (read <= 0) break
                                    fos.write(buffer, 0, read)
                                    processed += read
                                }
                            }
                            count++
                            onFraction((processed.toFloat() / (totalSize * 2f)).coerceIn(0f, 1f))
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return count
    }
}
