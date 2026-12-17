package com.stormgrafx.emulator.data

import java.io.File
import kotlin.math.roundToInt

data class ShaderParamDef(
    val name: String,
    val label: String,
    val defaultVal: Float,
    val minVal: Float,
    val maxVal: Float,
    val step: Float,
)

data class PresetPassSpec(
    val shaderPath: String,
    val filterLinear: Boolean? = null,
    val scaleType: String? = null,
    val scaleTypeX: String? = null,
    val scaleTypeY: String? = null,
    val scale: Float? = null,
    val scaleX: Float? = null,
    val scaleY: Float? = null,
    val wrapMode: String? = null,
    val floatFramebuffer: Boolean? = null,
    val srgbFramebuffer: Boolean? = null,
    val mipmapInput: Boolean? = null,
    val frameCountMod: Int? = null,
    val alias: String? = null,
)

data class PresetTextureSpec(
    val name: String,
    val path: String,
    val linear: Boolean? = null,
    val wrapMode: String? = null,
    val mipmap: Boolean? = null,
)

data class PresetManifest(
    val passes: List<PresetPassSpec>,
    val textures: List<PresetTextureSpec>,
    val parameters: List<String>,
    val paramOverrides: Map<String, Float>,
)

object RetroArchShaderConverter : RetroArchShaderConverterBase() {

    fun parseShaderParametersFromFile(file: File): List<ShaderParamDef> {
        if (!file.exists() || !file.isFile) return emptyList()
        val ext = file.extension.lowercase()
        if (ext == "slangp" || ext == "glslp") {
            val direct = runCatching { parseShaderParameters(file.readText()) }.getOrDefault(emptyList())
            val passes = parsePresetPasses(file)
            val combined = LinkedHashMap<String, ShaderParamDef>()
            direct.forEach { combined[it.name] = it }
            for (pass in passes) {
                val passFile = File(pass.shaderPath)
                for (p in collectParamsRecursive(passFile, mutableSetOf())) {
                    combined.putIfAbsent(p.name, p)
                }
            }
            return combined.values.toList()
        }
        return collectParamsRecursive(file, mutableSetOf())
    }

    private fun collectParamsRecursive(file: File, visited: MutableSet<String>): List<ShaderParamDef> {
        if (!file.exists() || !file.isFile) return emptyList()
        val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
        if (!visited.add(canonical)) return emptyList()
        val text = runCatching { file.readText() }.getOrNull() ?: return emptyList()
        val result = LinkedHashMap<String, ShaderParamDef>()
        for (p in parseShaderParameters(text)) {
            result.putIfAbsent(p.name, p)
        }
        val parent = file.parentFile
        if (parent != null) {
            for (line in text.lineSequence()) {
                val inc = INCLUDE_REGEX.matchEntire(line)?.groupValues?.getOrNull(1) ?: continue
                val incFile = File(parent, inc)
                for (p in collectParamsRecursive(incFile, visited)) {
                    result.putIfAbsent(p.name, p)
                }
            }
        }
        return result.values.toList()
    }

    fun collectParametersForPasses(
        passes: List<ShaderPassConfig>,
        extraPresetFile: File? = null,
    ): List<ShaderParamDef> {
        val result = LinkedHashMap<String, ShaderParamDef>()
        if (extraPresetFile != null && extraPresetFile.exists()) {
            val presetText = runCatching { extraPresetFile.readText() }.getOrDefault("")
            for (p in parseShaderParameters(presetText)) {
                result.putIfAbsent(p.name, p)
            }
        }
        val visited = mutableSetOf<String>()
        for (pass in passes) {
            val f = File(pass.shaderPath)
            if (f.exists()) {
                val ext = f.extension.lowercase()
                if (ext == "slangp" || ext == "glslp") {
                    for (p in parseShaderParametersFromFile(f)) {
                        result.putIfAbsent(p.name, p)
                    }
                } else {
                    for (p in collectParamsRecursive(f, visited)) {
                        result.putIfAbsent(p.name, p)
                    }
                }
            }
        }
        return result.values.toList()
    }

    fun parsePresetParamOverrides(presetFile: File): Map<String, Float> {
        if (!presetFile.exists() || !presetFile.isFile) return emptyMap()
        val ext = presetFile.extension.lowercase()
        if (ext != "slangp" && ext != "glslp") return emptyMap()
        return parsePresetManifest(presetFile).paramOverrides
    }

    fun parsePresetPasses(presetFile: File): List<ShaderPassConfig> {
        if (!presetFile.exists() || !presetFile.isFile) return emptyList()
        val ext = presetFile.extension.lowercase()
        if (ext == "glsl" || ext == "slang") {
            return listOf(ShaderPassConfig(shaderPath = presetFile.absolutePath))
        }
        if (ext != "slangp" && ext != "glslp") return emptyList()
        val manifest = parsePresetManifest(presetFile)
        return manifest.passes.map { spec ->
            val filterMode = when (spec.filterLinear) {
                false -> 1
                true -> 2
                null -> 0
            }
            val effectiveScaleType = (spec.scaleType ?: spec.scaleTypeX ?: "").lowercase()
            val effectiveScale = spec.scale ?: spec.scaleX
            val scaleMode = when (effectiveScaleType) {
                "viewport" -> 6
                "source" -> {
                    val intScale = effectiveScale?.roundToInt() ?: 0
                    if (intScale in 1..5) intScale else 0
                }
                else -> 0
            }
            ShaderPassConfig(
                shaderPath = spec.shaderPath,
                filterMode = filterMode,
                scaleMode = scaleMode,
            )
        }
    }

    fun parsePresetManifest(presetFile: File): PresetManifest {
        val rawText = runCatching { presetFile.readText() }.getOrDefault("")
        val kv = LinkedHashMap<String, String>()
        for (rawLine in rawText.lineSequence()) {
            val cleaned = stripIniComment(rawLine).trim()
            if (cleaned.isEmpty() || cleaned.startsWith("#")) continue
            val m = KEY_VAL_REGEX.matchEntire(cleaned) ?: continue
            val key = m.groupValues[1].trim()
            val value = unquote(m.groupValues[2].trim())
            kv[key] = value
        }

        val baseDir = presetFile.parentFile ?: File(".")
        val shaderCount = (kv["shaders"]?.toIntOrNull() ?: 0).coerceIn(0, 32)
        val passes = mutableListOf<PresetPassSpec>()
        for (i in 0 until shaderCount) {
            val rawShader = kv["shader$i"] ?: continue
            val resolvedShader = resolveRelativeFile(baseDir, rawShader).absolutePath
            passes.add(
                PresetPassSpec(
                    shaderPath = resolvedShader,
                    filterLinear = parseBoolOpt(kv["filter_linear$i"]),
                    scaleType = kv["scale_type$i"],
                    scaleTypeX = kv["scale_type_x$i"],
                    scaleTypeY = kv["scale_type_y$i"],
                    scale = kv["scale$i"]?.toFloatOrNull(),
                    scaleX = kv["scale_x$i"]?.toFloatOrNull(),
                    scaleY = kv["scale_y$i"]?.toFloatOrNull(),
                    wrapMode = kv["wrap_mode$i"],
                    floatFramebuffer = parseBoolOpt(kv["float_framebuffer$i"]),
                    srgbFramebuffer = parseBoolOpt(kv["srgb_framebuffer$i"]),
                    mipmapInput = parseBoolOpt(kv["mipmap_input$i"]),
                    frameCountMod = kv["frame_count_mod$i"]?.toIntOrNull(),
                    alias = kv["alias$i"],
                )
            )
        }

        val textureNames = kv["textures"]
            ?.split(';')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()
        val textures = textureNames.mapNotNull { tName ->
            val rawTexPath = kv[tName] ?: return@mapNotNull null
            PresetTextureSpec(
                name = tName,
                path = resolveRelativeFile(baseDir, rawTexPath).absolutePath,
                linear = parseBoolOpt(kv["${tName}_linear"]),
                wrapMode = kv["${tName}_wrap_mode"],
                mipmap = parseBoolOpt(kv["${tName}_mipmap"]),
            )
        }

        val declaredParams = kv["parameters"]
            ?.split(';')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

        val reservedKeys = buildSet {
            add("shaders")
            add("textures")
            add("parameters")
            add("feedback_pass")
            for (t in textureNames) {
                add(t)
                add("${t}_linear")
                add("${t}_wrap_mode")
                add("${t}_mipmap")
            }
        }
        val passKeyPattern = Regex(
            """^(shader|filter_linear|scale_type|scale_type_x|scale_type_y|scale|scale_x|scale_y|wrap_mode|float_framebuffer|srgb_framebuffer|mipmap_input|frame_count_mod|alias)\d+$"""
        )
        val overrides = LinkedHashMap<String, Float>()
        for ((k, v) in kv) {
            if (k in reservedKeys || passKeyPattern.matches(k)) continue
            val fv = v.toFloatOrNull() ?: continue
            overrides[k] = fv
        }

        return PresetManifest(
            passes = passes,
            textures = textures,
            parameters = declaredParams,
            paramOverrides = overrides,
        )
    }

    fun findCompanionSlangPreset(glslOrPresetFile: File): File? {
        if (!glslOrPresetFile.exists()) return null
        val baseName = glslOrPresetFile.nameWithoutExtension
        val parent = glslOrPresetFile.parentFile ?: return null
        val sameDirSlangp = File(parent, "$baseName.slangp")
        if (sameDirSlangp.exists() && sameDirSlangp.isFile) return sameDirSlangp
        if (parent.name.equals("shaders", ignoreCase = true)) {
            val parentSlangp = parent.parentFile?.let { File(it, "$baseName.slangp") }
            if (parentSlangp != null && parentSlangp.exists() && parentSlangp.isFile) {
                return parentSlangp
            }
        }
        return null
    }

    fun preparePresetForLibrashader(
        sourcePath: String,
        cacheRoot: File,
        customPasses: List<ShaderPassConfig>? = null,
        paramOverrides: Map<String, Float> = emptyMap(),
    ): String {
        cacheRoot.mkdirs()
        val transpiledDir = File(cacheRoot, "transpiled").apply { mkdirs() }

        if (customPasses != null) {
            if (customPasses.isEmpty()) return ""
            val activePasses = customPasses.take(8)
            val sb = StringBuilder()
            sb.appendLine("shaders = \"${activePasses.size}\"")
            sb.appendLine()

            val resolvedPaths = mutableListOf<File>()
            activePasses.forEachIndexed { index, pass ->
                val slangFile = resolveSingleShaderToSlangFile(File(pass.shaderPath), transpiledDir)
                resolvedPaths.add(slangFile)
                val pathRef = relativeOrAbsolutePath(cacheRoot, slangFile)
                sb.appendLine("shader$index = \"$pathRef\"")
                when (pass.filterMode) {
                    1 -> sb.appendLine("filter_linear$index = \"false\"")
                    2 -> sb.appendLine("filter_linear$index = \"true\"")
                }
                when (pass.scaleMode) {
                    in 1..5 -> {
                        sb.appendLine("scale_type$index = \"source\"")
                        sb.appendLine("scale$index = \"${pass.scaleMode}.0\"")
                    }
                    6 -> sb.appendLine("scale_type$index = \"viewport\"")
                }
                sb.appendLine()
            }

            if (paramOverrides.isNotEmpty()) {
                val knownParams = collectParametersForPasses(
                    resolvedPaths.map { ShaderPassConfig(it.absolutePath) }
                ).map { it.name }.toSet()
                val validOverrides = if (knownParams.isNotEmpty()) {
                    paramOverrides.filterKeys { it in knownParams }
                } else {
                    paramOverrides
                }
                if (validOverrides.isNotEmpty()) {
                    sb.appendLine("parameters = \"${validOverrides.keys.joinToString(";")}\"")
                    for ((k, v) in validOverrides) {
                        sb.appendLine("$k = \"$v\"")
                    }
                }
            }

            val outPreset = File(cacheRoot, "custom_chain.slangp")
            outPreset.writeText(sb.toString())
            return outPreset.absolutePath
        }

        if (sourcePath.isBlank()) return ""
        val srcFile = File(sourcePath)
        if (!srcFile.exists()) return sourcePath

        val ext = srcFile.extension.lowercase()
        return when (ext) {
            "slangp" -> {
                if (paramOverrides.isEmpty()) {
                    srcFile.absolutePath
                } else {
                    rewritePresetWithOverrides(srcFile, cacheRoot, transpiledDir, paramOverrides)
                }
            }
            "slang" -> {
                writeSinglePassSlangPreset(srcFile, null, cacheRoot, paramOverrides)
            }
            "glsl" -> {
                val companionPreset = findCompanionSlangPreset(srcFile)
                if (companionPreset != null && paramOverrides.isEmpty()) {
                    return companionPreset.absolutePath
                }
                val companionSlang = findCompanionSlang(srcFile)
                if (companionSlang != null) {
                    val companionManifest = companionPreset?.let { parsePresetManifest(it) }
                    return writeSinglePassSlangPreset(
                        slangFile = companionSlang,
                        templateSpec = companionManifest?.passes?.firstOrNull(),
                        cacheRoot = cacheRoot,
                        paramOverrides = paramOverrides,
                    )
                }
                val transpiled = transpileFileToCache(srcFile, transpiledDir)
                writeSinglePassSlangPreset(transpiled, null, cacheRoot, paramOverrides)
            }
            "glslp" -> {
                val companionPreset = findCompanionSlangPreset(srcFile)
                if (companionPreset != null && paramOverrides.isEmpty()) {
                    return companionPreset.absolutePath
                }
                rewritePresetWithOverrides(srcFile, cacheRoot, transpiledDir, paramOverrides)
            }
            else -> srcFile.absolutePath
        }
    }

    private fun resolveSingleShaderToSlangFile(shaderFile: File, transpiledDir: File): File {
        if (!shaderFile.exists()) return shaderFile
        return when (shaderFile.extension.lowercase()) {
            "slang" -> shaderFile
            "glsl" -> {
                findCompanionSlang(shaderFile) ?: transpileFileToCache(shaderFile, transpiledDir)
            }
            "slangp", "glslp" -> {
                val passes = parsePresetPasses(shaderFile)
                val first = passes.firstOrNull()?.let { File(it.shaderPath) }
                if (first != null && first.exists()) {
                    resolveSingleShaderToSlangFile(first, transpiledDir)
                } else {
                    shaderFile
                }
            }
            else -> shaderFile
        }
    }

    private fun writeSinglePassSlangPreset(
        slangFile: File,
        templateSpec: PresetPassSpec?,
        cacheRoot: File,
        paramOverrides: Map<String, Float>,
    ): String {
        val hash = shortHash(slangFile.absolutePath)
        val outPreset = File(cacheRoot, "${hash}_${slangFile.nameWithoutExtension}.slangp")
        val sb = StringBuilder()
        sb.appendLine("shaders = \"1\"")
        sb.appendLine()
        sb.appendLine("shader0 = \"${relativeOrAbsolutePath(cacheRoot, slangFile)}\"")
        templateSpec?.filterLinear?.let { sb.appendLine("filter_linear0 = \"$it\"") }
        templateSpec?.scaleType?.let { sb.appendLine("scale_type0 = \"$it\"") }
        templateSpec?.scaleTypeX?.let { sb.appendLine("scale_type_x0 = \"$it\"") }
        templateSpec?.scaleTypeY?.let { sb.appendLine("scale_type_y0 = \"$it\"") }
        templateSpec?.scale?.let { sb.appendLine("scale0 = \"$it\"") }
        templateSpec?.scaleX?.let { sb.appendLine("scale_x0 = \"$it\"") }
        templateSpec?.scaleY?.let { sb.appendLine("scale_y0 = \"$it\"") }
        templateSpec?.wrapMode?.let { sb.appendLine("wrap_mode0 = \"$it\"") }
        templateSpec?.floatFramebuffer?.let { sb.appendLine("float_framebuffer0 = \"$it\"") }
        templateSpec?.srgbFramebuffer?.let { sb.appendLine("srgb_framebuffer0 = \"$it\"") }
        if (paramOverrides.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("parameters = \"${paramOverrides.keys.joinToString(";")}\"")
            for ((k, v) in paramOverrides) {
                sb.appendLine("$k = \"$v\"")
            }
        }
        outPreset.writeText(sb.toString())
        return outPreset.absolutePath
    }

    private fun rewritePresetWithOverrides(
        srcPreset: File,
        cacheRoot: File,
        transpiledDir: File,
        paramOverrides: Map<String, Float>,
    ): String {
        val manifest = parsePresetManifest(srcPreset)
        if (manifest.passes.isEmpty()) return srcPreset.absolutePath

        val hash = shortHash(srcPreset.absolutePath)
        val outPreset = File(cacheRoot, "${hash}_${srcPreset.nameWithoutExtension}.slangp")
        val sb = StringBuilder()
        sb.appendLine("shaders = \"${manifest.passes.size}\"")
        sb.appendLine()

        manifest.passes.forEachIndexed { idx, pass ->
            val resolved = resolveSingleShaderToSlangFile(File(pass.shaderPath), transpiledDir)
            sb.appendLine("shader$idx = \"${relativeOrAbsolutePath(cacheRoot, resolved)}\"")
            pass.filterLinear?.let { sb.appendLine("filter_linear$idx = \"$it\"") }
            pass.scaleType?.let { sb.appendLine("scale_type$idx = \"$it\"") }
            pass.scaleTypeX?.let { sb.appendLine("scale_type_x$idx = \"$it\"") }
            pass.scaleTypeY?.let { sb.appendLine("scale_type_y$idx = \"$it\"") }
            pass.scale?.let { sb.appendLine("scale$idx = \"$it\"") }
            pass.scaleX?.let { sb.appendLine("scale_x$idx = \"$it\"") }
            pass.scaleY?.let { sb.appendLine("scale_y$idx = \"$it\"") }
            pass.wrapMode?.let { sb.appendLine("wrap_mode$idx = \"$it\"") }
            pass.floatFramebuffer?.let { sb.appendLine("float_framebuffer$idx = \"$it\"") }
            pass.srgbFramebuffer?.let { sb.appendLine("srgb_framebuffer$idx = \"$it\"") }
            pass.mipmapInput?.let { sb.appendLine("mipmap_input$idx = \"$it\"") }
            pass.frameCountMod?.let { sb.appendLine("frame_count_mod$idx = \"$it\"") }
            pass.alias?.let { sb.appendLine("alias$idx = \"$it\"") }
            sb.appendLine()
        }

        if (manifest.textures.isNotEmpty()) {
            sb.appendLine("textures = \"${manifest.textures.joinToString(";") { it.name }}\"")
            for (tex in manifest.textures) {
                val texFile = File(tex.path)
                sb.appendLine("${tex.name} = \"${relativeOrAbsolutePath(cacheRoot, texFile)}\"")
                tex.linear?.let { sb.appendLine("${tex.name}_linear = \"$it\"") }
                tex.wrapMode?.let { sb.appendLine("${tex.name}_wrap_mode = \"$it\"") }
                tex.mipmap?.let { sb.appendLine("${tex.name}_mipmap = \"$it\"") }
            }
            sb.appendLine()
        }

        val mergedParams = LinkedHashMap<String, Float>(manifest.paramOverrides)
        mergedParams.putAll(paramOverrides)
        val paramOrder = LinkedHashSet<String>(manifest.parameters)
        paramOrder.addAll(mergedParams.keys)

        if (paramOrder.isNotEmpty() && mergedParams.isNotEmpty()) {
            sb.appendLine("parameters = \"${paramOrder.joinToString(";")}\"")
            for (k in paramOrder) {
                val v = mergedParams[k] ?: continue
                sb.appendLine("$k = \"$v\"")
            }
        }

        outPreset.writeText(sb.toString())
        return outPreset.absolutePath
    }
}
