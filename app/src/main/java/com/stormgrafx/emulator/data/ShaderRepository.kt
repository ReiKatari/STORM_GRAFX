package com.stormgrafx.emulator.data

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.documentfile.provider.DocumentFile
import androidx.preference.PreferenceManager
import androidx.compose.ui.res.stringResource
import com.stormgrafx.emulator.StormGrafxApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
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

object ShaderRepository : ShaderRepositoryBase() {

    const val SHADER_EXTRACT_VERSION = "7"

    const val CATEGORY_ALL = "all"

    const val CATEGORY_HANDHELD = "handheld"

    const val CATEGORY_CRT = "crt"

    const val CATEGORY_PIXEL = "pixel"

    const val CATEGORY_AA_NTSC = "aa_ntsc"

    const val CATEGORY_UPSCALE_AA = "upscale_aa"

    const val CATEGORY_ANALOG_FX = "analog_fx"

    const val CATEGORY_CUSTOM = "custom"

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

    fun getShaderCacheDir(context: Context): File =
        File(context.filesDir, "shader_cache").apply { mkdirs() }

    fun isRetroArchPackInstalled(context: Context): Boolean {
        val packDir = getRetroArchPackDir(context)
        val slangCount = File(packDir, "slang-shaders").listFiles()?.size ?: 0
        val glslCount = File(packDir, "glsl-shaders").listFiles()?.size ?: 0
        return slangCount > 0 || glslCount > 0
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
                    val preferFallbackSlangp = fallbackFile != null &&
                        fallbackFile.exists() &&
                        fallbackFile.extension.equals("slangp", ignoreCase = true) &&
                        !target.extension.equals("slangp", ignoreCase = true)
                    val resolved = when {
                        preferFallbackSlangp -> fallbackFile!!.absolutePath
                        target.exists() -> target.absolutePath
                        fallbackFile != null && fallbackFile.exists() -> fallbackFile.absolutePath
                        else -> continue
                    }
                    val resolvedExt = File(resolved).extension.lowercase()
                    items.add(
                        BundledShaderPreset(
                            id = id,
                            name = name,
                            category = category,
                            presetPath = if (preferFallbackSlangp) fallback!! else presetPath,
                            resolvedPath = resolved,
                            slangpFallback = fallback,
                            passes = if (resolvedExt == "glsl") {
                                RetroArchShaderConverter.parsePresetPasses(File(resolved)).size.coerceAtLeast(1)
                            } else {
                                passes
                            },
                            featured = featured,
                            format = resolvedExt,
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

        return deduplicateBundledPresets(items).sortedWith(
            compareByDescending<BundledShaderPreset> { it.id == "dot_glsl" || it.presetPath.endsWith("dot.glsl", true) }
                .thenByDescending { it.featured }
        )
    }

    internal fun normalizeShaderPath(path: String?): String =
        path.orEmpty().trim().replace('\\', '/').replace(Regex("/+"), "/").lowercase()

    internal fun deduplicateBundledPresets(items: List<BundledShaderPreset>): List<BundledShaderPreset> {
        val out = ArrayList<BundledShaderPreset>(items.size)
        val seenIds = HashSet<String>()
        val seenResolved = HashSet<String>()
        val seenBuiltInPresetPaths = HashSet<String>()
        for (item in items) {
            val idKey = item.id.trim().lowercase()
            if (idKey.isNotEmpty() && !seenIds.add(idKey)) continue
            val normResolved = normalizeShaderPath(item.resolvedPath)
            if (normResolved.isNotEmpty() && !seenResolved.add(normResolved)) continue
            if (!item.isCustom) {
                val normPreset = normalizeShaderPath(item.slangpFallback?.takeIf { it.isNotBlank() } ?: item.presetPath)
                if (normPreset.isNotEmpty() && !seenBuiltInPresetPaths.add(normPreset)) continue
            }
            out.add(item)
        }
        return out
    }

    internal fun deduplicatePresets(items: List<RetroArchShaderPreset>): List<RetroArchShaderPreset> {
        val out = ArrayList<RetroArchShaderPreset>(items.size)
        val seenIds = HashSet<String>()
        val seenPaths = HashSet<String>()
        for (item in items) {
            val idKey = item.id.trim().lowercase()
            if (idKey.isNotEmpty() && !seenIds.add(idKey)) continue
            val normPath = normalizeShaderPath(item.path)
            if (normPath.isNotEmpty() && !seenPaths.add(normPath)) continue
            out.add(item)
        }
        return out
    }

    internal fun resolveSingleSelectedPreset(
        presets: List<RetroArchShaderPreset>,
        selectedPresetId: String?,
        activeShaderPath: String,
        offPreset: RetroArchShaderPreset,
    ): RetroArchShaderPreset {
        if (selectedPresetId != null) {
            if (selectedPresetId.isEmpty()) return offPreset
            presets.firstOrNull { it.id == selectedPresetId }?.let { return it }
        }
        val normActive = normalizeShaderPath(activeShaderPath)
        if (normActive.isEmpty()) return offPreset
        return presets.firstOrNull { normalizeShaderPath(it.path) == normActive } ?: offPreset
    }

    fun listCatalogPresets(
        context: Context,
        category: String = CATEGORY_ALL,
        query: String = "",
    ): List<BundledShaderPreset> {
        val bundled = loadBundledCatalog(context)
        val customPresets = scanCustomAndPackPresets(context)
        val combined = deduplicateBundledPresets(bundled + customPresets)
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
        return deduplicatePresets(result)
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
