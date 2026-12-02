package com.stormgrafx.emulator.data

import java.io.File
import java.security.MessageDigest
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

object RetroArchShaderConverter {

    private val PRAGMA_PARAM_REGEX = Regex(
        """^\s*#pragma\s+parameter\s+([A-Za-z_][A-Za-z0-9_]*)\s+"([^"]*)"\s+([+-]?(?:\d+\.?\d*|\.\d+)[fF]?)\s+([+-]?(?:\d+\.?\d*|\.\d+)[fF]?)\s+([+-]?(?:\d+\.?\d*|\.\d+)[fF]?)(?:\s+([+-]?(?:\d+\.?\d*|\.\d+)[fF]?))?.*$"""
    )
    private val INCLUDE_REGEX = Regex("""^\s*#include\s+"([^"]+)"\s*$""")
    private val KEY_VAL_REGEX = Regex("""^\s*([A-Za-z0-9_]+)\s*=\s*(.+?)\s*$""")
    private val VARYING_DECL_REGEX = Regex(
        """^\s*(?:COMPAT_VARYING|varying|out|in)\s+(?:(?:COMPAT_PRECISION|highp|mediump|lowp)\s+)*([A-Za-z_][A-Za-z0-9_]*)\s+([^;]+);.*$"""
    )
    private val ATTR_DECL_REGEX = Regex(
        """^\s*(?:COMPAT_ATTRIBUTE|attribute|in)\s+(?:(?:COMPAT_PRECISION|highp|mediump|lowp)\s+)*([A-Za-z_][A-Za-z0-9_]*)\s+([^;]+);.*$"""
    )
    private val UNIFORM_DECL_REGEX = Regex(
        """^\s*uniform\s+(?:(?:COMPAT_PRECISION|highp|mediump|lowp)\s+)*([A-Za-z_][A-Za-z0-9_]*)\s+([^;]+);.*$"""
    )

    private val BUILTIN_UNIFORMS = setOf(
        "MVPMatrix", "MVP",
        "FrameDirection", "FrameCount",
        "OrigTextureSize", "OrigInputSize", "OriginalSize",
        "TextureSize", "InputSize", "OutputSize", "SourceSize",
        "Texture", "Source", "OrigTexture", "Original",
        "PrevTexture", "Prev1Texture", "Prev2Texture", "Prev3Texture",
        "PassPrev0Texture", "PassPrev1Texture", "PassPrev2Texture",
    )

    private data class VaryingDecl(
        val type: String,
        val originalName: String,
        val slangName: String,
    )

    fun parseShaderParameters(text: String): List<ShaderParamDef> {
        val seen = LinkedHashMap<String, ShaderParamDef>()
        for (rawLine in text.lineSequence()) {
            val match = PRAGMA_PARAM_REGEX.matchEntire(rawLine) ?: continue
            val name = match.groupValues[1].trim()
            val label = match.groupValues[2].trim().ifEmpty { name }
            val defaultVal = parseFloatLiteral(match.groupValues[3]) ?: continue
            val minVal = parseFloatLiteral(match.groupValues[4]) ?: continue
            val maxVal = parseFloatLiteral(match.groupValues[5]) ?: continue
            val rawStep = match.groupValues.getOrNull(6)?.takeIf { it.isNotBlank() }
            val step = (rawStep?.let { parseFloatLiteral(it) } ?: ((maxVal - minVal) / 100f))
                .let { if (it <= 0f) 0.01f else it }
            if (!seen.containsKey(name)) {
                seen[name] = ShaderParamDef(
                    name = name,
                    label = label,
                    defaultVal = defaultVal,
                    minVal = minVal,
                    maxVal = maxVal.coerceAtLeast(minVal),
                    step = step,
                )
            }
        }
        return seen.values.toList()
    }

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

    fun findCompanionSlang(glslFile: File): File? {
        if (!glslFile.exists()) return null
        val baseName = glslFile.nameWithoutExtension
        val parent = glslFile.parentFile ?: return null
        val sameDirSlang = File(parent, "$baseName.slang")
        if (sameDirSlang.exists() && sameDirSlang.isFile) return sameDirSlang
        val parentUp = parent.parentFile
        if (parentUp != null) {
            val upSlang = File(parentUp, "$baseName.slang")
            if (upSlang.exists() && upSlang.isFile) return upSlang
        }
        return null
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

    fun transpileGlslToSlang(glslText: String, fileName: String = "shader.glsl"): String {
        val normalized = glslText.replace("\r\n", "\n").replace("\r", "\n")
        val params = parseShaderParameters(normalized)
        val paramNames = params.map { it.name }.toSet()

        val commonLines = mutableListOf<String>()
        val vertexLines = mutableListOf<String>()
        val fragmentLines = mutableListOf<String>()

        var stage = 0 // 0=common, 1=vertex, 2=fragment
        var stageNestDepth = 0

        for (rawLine in normalized.lines()) {
            val trimmed = rawLine.trim()
            if (PRAGMA_PARAM_REGEX.matches(trimmed)) {
                continue
            }
            if (trimmed.startsWith("#version")) {
                continue
            }
            if (stage == 0) {
                if (isVertexIfDirective(trimmed)) {
                    stage = 1
                    stageNestDepth = 1
                    continue
                }
                if (isFragmentIfDirective(trimmed)) {
                    stage = 2
                    stageNestDepth = 1
                    continue
                }
                commonLines.add(rawLine)
            } else {
                if (isAnyIfDirective(trimmed)) {
                    stageNestDepth++
                    if (stage == 1) vertexLines.add(rawLine) else fragmentLines.add(rawLine)
                    continue
                }
                if (stageNestDepth == 1 && isFragmentElifOrElse(trimmed, currentStage = stage)) {
                    stage = 2
                    continue
                }
                if (isEndifDirective(trimmed)) {
                    stageNestDepth--
                    if (stageNestDepth <= 0) {
                        stage = 0
                        stageNestDepth = 0
                        continue
                    }
                    if (stage == 1) vertexLines.add(rawLine) else fragmentLines.add(rawLine)
                    continue
                }
                if (stage == 1) vertexLines.add(rawLine) else fragmentLines.add(rawLine)
            }
        }

        val cleanedCommon = stripCompatBlocks(commonLines, paramNames)
        val cleanedVertexRaw = stripCompatBlocks(vertexLines, paramNames)
        val cleanedFragmentRaw = stripCompatBlocks(fragmentLines, paramNames)

        val hasExplicitVertex = cleanedVertexRaw.any { it.trim().isNotEmpty() && !it.trim().startsWith("//") }
        val fragmentOnly = !hasExplicitVertex

        val vertexBodyLines = mutableListOf<String>()
        val fragmentBodyLines = mutableListOf<String>()

        val varyings = LinkedHashMap<String, VaryingDecl>()
        var hasColorAttr = false
        var hasTexCoordAttr = false
        var vertexCoordName = "VertexCoord"
        var texCoordName = "TexCoord"

        if (!fragmentOnly) {
            for (line in cleanedVertexRaw) {
                val t = line.trim()
                val attrMatch = ATTR_DECL_REGEX.matchEntire(t)
                if (attrMatch != null) {
                    val declNames = splitDeclaratorNames(attrMatch.groupValues[2])
                    for (name in declNames) {
                        when {
                            name == "VertexCoord" || name == "Position" || name == "a_position" -> {
                                vertexCoordName = name
                            }
                            name == "TexCoord" || name == "a_texCoord" -> {
                                texCoordName = name
                                hasTexCoordAttr = true
                            }
                            name == "COLOR" || name == "Color" -> {
                                hasColorAttr = true
                            }
                        }
                    }
                    continue
                }
                val varMatch = VARYING_DECL_REGEX.matchEntire(t)
                if (varMatch != null) {
                    val vType = varMatch.groupValues[1]
                    for (vName in splitDeclaratorNames(varMatch.groupValues[2])) {
                        val mapped = if (vName == "TEX0") "vTexCoord" else vName
                        varyings.putIfAbsent(vName, VaryingDecl(vType, vName, mapped))
                    }
                    continue
                }
                if (isRedundantUniformOrOutputLine(t, paramNames)) continue
                vertexBodyLines.add(line)
            }
        }

        for (line in cleanedFragmentRaw) {
            val t = line.trim()
            val varMatch = VARYING_DECL_REGEX.matchEntire(t)
            if (varMatch != null) {
                val vType = varMatch.groupValues[1]
                for (vName in splitDeclaratorNames(varMatch.groupValues[2])) {
                    val mapped = if (vName == "TEX0") "vTexCoord" else vName
                    varyings.putIfAbsent(vName, VaryingDecl(vType, vName, mapped))
                }
                continue
            }
            if (isRedundantUniformOrOutputLine(t, paramNames)) continue
            fragmentBodyLines.add(line)
        }

        // If fragment-only shader referenced vTexCoord or TEX0, ensure vTexCoord varying exists
        if (fragmentOnly) {
            if (!varyings.containsKey("TEX0") && !varyings.containsKey("vTexCoord")) {
                varyings["vTexCoord"] = VaryingDecl("vec2", "vTexCoord", "vTexCoord")
            }
        }

        // Refine TEX0 -> vTexCoord type: use vec2 unless .z / .w / .zw / .pq is accessed
        val allTextCombined = (vertexBodyLines + fragmentBodyLines).joinToString("\n")
        val tex0Decl = varyings["TEX0"]
        if (tex0Decl != null) {
            val usesZw = Regex("""\b(?:TEX0|vTexCoord)\.[xyzwrgba]*[zwba]""").containsMatchIn(allTextCombined)
            if (!usesZw && tex0Decl.type == "vec4") {
                varyings["TEX0"] = tex0Decl.copy(type = "vec2")
            }
        }

        val usesPushForParams = params.size in 1..30
        val paramPrefix = if (usesPushForParams) "params" else "global"

        val usesOrigTexture = Regex("""\bOrigTexture\b|\bOriginal\b""").containsMatchIn(allTextCombined)
        val usesPrevTexture = Regex("""\bPrevTexture\b|\bOriginalHistory1\b""").containsMatchIn(allTextCombined)

        val transformedCommon = cleanedCommon.map {
            rewriteGlslLineToSlang(
                line = it,
                paramNames = paramNames,
                paramPrefix = paramPrefix,
                varyings = varyings,
                hasColorAttr = false,
                vertexCoordName = vertexCoordName,
                texCoordName = texCoordName,
                isVertex = false,
            )
        }
        val transformedVertex = vertexBodyLines.map {
            rewriteGlslLineToSlang(
                line = it,
                paramNames = paramNames,
                paramPrefix = paramPrefix,
                varyings = varyings,
                hasColorAttr = hasColorAttr,
                vertexCoordName = vertexCoordName,
                texCoordName = texCoordName,
                isVertex = true,
            )
        }
        val transformedFragment = fragmentBodyLines.map {
            rewriteGlslLineToSlang(
                line = it,
                paramNames = paramNames,
                paramPrefix = paramPrefix,
                varyings = varyings,
                hasColorAttr = false,
                vertexCoordName = vertexCoordName,
                texCoordName = texCoordName,
                isVertex = false,
            )
        }

        val sb = StringBuilder()
        sb.appendLine("#version 450")
        sb.appendLine("// Transpiled from $fileName by STORM GRAFX RetroArchShaderConverter")
        sb.appendLine()
        for (p in params) {
            sb.appendLine("""#pragma parameter ${p.name} "${p.label}" ${p.defaultVal} ${p.minVal} ${p.maxVal} ${p.step}""")
        }
        if (params.isNotEmpty()) sb.appendLine()

        sb.appendLine("layout(std140, set = 0, binding = 0) uniform UBO")
        sb.appendLine("{")
        sb.appendLine("    mat4 MVP;")
        sb.appendLine("    vec4 OutputSize;")
        sb.appendLine("    vec4 OriginalSize;")
        sb.appendLine("    vec4 SourceSize;")
        sb.appendLine("    uint FrameCount;")
        sb.appendLine("    int FrameDirection;")
        if (!usesPushForParams && params.isNotEmpty()) {
            for (p in params) {
                sb.appendLine("    float ${p.name};")
            }
        }
        sb.appendLine("} global;")
        sb.appendLine()

        if (usesPushForParams) {
            sb.appendLine("layout(push_constant) uniform Push")
            sb.appendLine("{")
            for (p in params) {
                sb.appendLine("    float ${p.name};")
            }
            sb.appendLine("} params;")
            sb.appendLine()
        }

        val trimmedCommon = trimBlankEdges(transformedCommon)
        if (trimmedCommon.isNotEmpty()) {
            trimmedCommon.forEach { sb.appendLine(it) }
            sb.appendLine()
        }

        // Vertex stage
        sb.appendLine("#pragma stage vertex")
        sb.appendLine("layout(location = 0) in vec4 Position;")
        if (hasTexCoordAttr || fragmentOnly || varyings.isNotEmpty()) {
            sb.appendLine("layout(location = 1) in vec2 TexCoord;")
        }
        val varyingList = varyings.values.toList()
        varyingList.forEachIndexed { idx, v ->
            sb.appendLine("layout(location = $idx) out ${v.type} ${v.slangName};")
        }
        sb.appendLine()
        if (fragmentOnly) {
            sb.appendLine("void main()")
            sb.appendLine("{")
            sb.appendLine("    gl_Position = global.MVP * Position;")
            val targetTex = varyings["TEX0"]?.slangName ?: varyings["vTexCoord"]?.slangName ?: "vTexCoord"
            val targetType = varyings["TEX0"]?.type ?: varyings["vTexCoord"]?.type ?: "vec2"
            if (targetType == "vec4") {
                sb.appendLine("    $targetTex = vec4(TexCoord, 0.0, 1.0);")
            } else {
                sb.appendLine("    $targetTex = TexCoord;")
            }
            sb.appendLine("}")
        } else {
            trimBlankEdges(transformedVertex).forEach { sb.appendLine(it) }
        }
        sb.appendLine()

        // Fragment stage
        sb.appendLine("#pragma stage fragment")
        varyingList.forEachIndexed { idx, v ->
            sb.appendLine("layout(location = $idx) in ${v.type} ${v.slangName};")
        }
        sb.appendLine("layout(location = 0) out vec4 FragColor;")
        sb.appendLine("layout(set = 0, binding = 2) uniform sampler2D Source;")
        if (usesOrigTexture) {
            sb.appendLine("layout(set = 0, binding = 3) uniform sampler2D Original;")
        }
        if (usesPrevTexture) {
            sb.appendLine("layout(set = 0, binding = 4) uniform sampler2D OriginalHistory1;")
        }
        sb.appendLine()
        trimBlankEdges(transformedFragment).forEach { sb.appendLine(it) }

        return sb.toString()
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

    private fun transpileFileToCache(glslFile: File, transpiledDir: File): File {
        val hash = shortHash(glslFile.absolutePath)
        val outSlang = File(transpiledDir, "${hash}_${glslFile.nameWithoutExtension}.slang")
        val glslText = glslFile.readText()
        val slangText = transpileGlslToSlang(glslText, glslFile.name)
        if (!outSlang.exists() || outSlang.readText() != slangText) {
            outSlang.writeText(slangText)
        }
        return outSlang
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

    private fun stripCompatBlocks(lines: List<String>, paramNames: Set<String>): List<String> {
        val out = mutableListOf<String>()
        var skipDepth = 0
        var skippingMode = 0 // 0=none, 1=skip entire block, 2=skip then-branch keep else-branch
        var i = 0
        while (i < lines.size) {
            val raw = lines[i]
            val t = raw.trim()

            if (skipDepth > 0) {
                if (isAnyIfDirective(t)) {
                    skipDepth++
                } else if (skipDepth == 1 && (t.startsWith("#else") || t.startsWith("#elif"))) {
                    if (skippingMode == 2) {
                        skippingMode = 3 // keeping else-branch until matching #endif
                    }
                } else if (isEndifDirective(t)) {
                    skipDepth--
                    if (skipDepth == 0) skippingMode = 0
                } else if (skippingMode == 3) {
                    if (!isCompatDefineLine(t, paramNames)) {
                        out.add(raw)
                    }
                }
                i++
                continue
            }

            when {
                t.startsWith("#if __VERSION__") || t.startsWith("#if defined(GL_ES)") || t.startsWith("#ifdef GL_ES") -> {
                    skipDepth = 1
                    skippingMode = 1
                }
                t.startsWith("#ifdef PARAMETER_UNIFORM") || t.startsWith("#if defined(PARAMETER_UNIFORM)") -> {
                    skipDepth = 1
                    skippingMode = 1
                }
                t.startsWith("#ifndef PARAMETER_UNIFORM") || t.startsWith("#if !defined(PARAMETER_UNIFORM)") -> {
                    skipDepth = 1
                    skippingMode = 2
                }
                isCompatDefineLine(t, paramNames) -> {
                    // drop compatibility macro
                }
                else -> out.add(raw)
            }
            i++
        }
        return out
    }

    private fun isCompatDefineLine(trimmed: String, paramNames: Set<String>): Boolean {
        if (!trimmed.startsWith("#define ")) return false
        val rest = trimmed.removePrefix("#define ").trim()
        val macroName = rest.substringBefore(' ').substringBefore('(').trim()
        if (macroName in setOf("COMPAT_VARYING", "COMPAT_ATTRIBUTE", "COMPAT_TEXTURE", "COMPAT_PRECISION", "FragColor", "Source")) {
            return true
        }
        if (macroName in paramNames && !rest.contains("(")) {
            return true
        }
        return false
    }

    private fun isRedundantUniformOrOutputLine(trimmed: String, paramNames: Set<String>): Boolean {
        if (trimmed.startsWith("out vec4 FragColor") || trimmed.startsWith("out highp vec4 FragColor") || trimmed.startsWith("out mediump vec4 FragColor")) {
            return true
        }
        val uMatch = UNIFORM_DECL_REGEX.matchEntire(trimmed) ?: return false
        val names = splitDeclaratorNames(uMatch.groupValues[2])
        return names.all { it in BUILTIN_UNIFORMS || it in paramNames }
    }

    private fun rewriteGlslLineToSlang(
        line: String,
        paramNames: Set<String>,
        paramPrefix: String,
        varyings: Map<String, VaryingDecl>,
        hasColorAttr: Boolean,
        vertexCoordName: String,
        texCoordName: String,
        isVertex: Boolean,
    ): String {
        val commentIdx = line.indexOf("//")
        val codePart = if (commentIdx >= 0) line.substring(0, commentIdx) else line
        val commentPart = if (commentIdx >= 0) line.substring(commentIdx) else ""
        if (codePart.isBlank()) return line

        var s = codePart
        s = s.replace("COMPAT_PRECISION ", "").replace("COMPAT_PRECISION", "")
        s = s.replace("COMPAT_TEXTURE(", "texture(")
        s = s.replace("texture2D(", "texture(")
        s = s.replace("texture2DLod(", "textureLod(")
        s = s.replace("texture2DProj(", "textureProj(")
        s = s.replace(Regex("""\bgl_FragColor\b"""), "FragColor")
        s = s.replace(Regex("""\bMVPMatrix\b"""), "global.MVP")

        if (isVertex) {
            if (vertexCoordName != "Position") {
                s = s.replace(Regex("""\b${Regex.escape(vertexCoordName)}\b"""), "Position")
            }
            if (texCoordName != "TexCoord") {
                s = s.replace(Regex("""\b${Regex.escape(texCoordName)}\b"""), "TexCoord")
            }
            if (hasColorAttr) {
                s = s.replace(Regex("""\bCOLOR\b"""), "vec4(1.0)")
            }
        }

        // Map TEX0 -> vTexCoord if declared
        val tex0 = varyings["TEX0"]
        if (tex0 != null && tex0.slangName != "TEX0") {
            s = s.replace(Regex("""\bTEX0\b"""), tex0.slangName)
        }

        // Handle TexCoord assigned directly to a vec4 varying
        if (isVertex && tex0 != null && tex0.type == "vec4") {
            s = s.replace(Regex("""=\s*TexCoord\s*;"""), "= vec4(TexCoord, 0.0, 1.0);")
        }

        // Size uniforms -> global.<SlangSize> (preserving existing swizzles if present)
        s = replaceSizeUniform(s, "OrigTextureSize", "global.OriginalSize")
        s = replaceSizeUniform(s, "OrigInputSize", "global.OriginalSize")
        s = replaceSizeUniform(s, "OriginalSize", "global.OriginalSize")
        s = replaceSizeUniform(s, "TextureSize", "global.SourceSize")
        s = replaceSizeUniform(s, "InputSize", "global.SourceSize")
        s = replaceSizeUniform(s, "OutputSize", "global.OutputSize")
        s = replaceSizeUniform(s, "SourceSize", "global.SourceSize")

        s = s.replace(Regex("""(?<![.\w])FrameCount\b"""), "int(global.FrameCount)")
        s = s.replace(Regex("""(?<![.\w])FrameDirection\b"""), "global.FrameDirection")
        s = s.replace(Regex("""(?<![.\w])Texture\b"""), "Source")
        s = s.replace(Regex("""(?<![.\w])OrigTexture\b"""), "Original")
        s = s.replace(Regex("""(?<![.\w])PrevTexture\b"""), "OriginalHistory1")

        // Replace #pragma parameter identifiers with params.<name> or global.<name>
        for (pName in paramNames) {
            s = s.replace(Regex("""(?<![.\w])${Regex.escape(pName)}\b"""), "$paramPrefix.$pName")
        }

        return s + commentPart
    }

    private fun replaceSizeUniform(line: String, glslName: String, slangExpr: String): String {
        val withSwizzle = Regex("""(?<![.\w])${Regex.escape(glslName)}(?=\s*\.)""")
        val bare = Regex("""(?<![.\w])${Regex.escape(glslName)}\b(?!\s*\.)""")
        var out = line.replace(withSwizzle, slangExpr)
        out = out.replace(bare, "$slangExpr.xy")
        return out
    }

    private fun splitDeclaratorNames(declList: String): List<String> {
        return declList.split(',')
            .map { part ->
                part.trim()
                    .substringBefore('=')
                    .substringBefore('[')
                    .trim()
            }
            .filter { it.isNotEmpty() }
    }

    private fun isVertexIfDirective(trimmed: String): Boolean {
        return Regex("""^#if\s+defined\(\s*VERTEX\s*\)|^#ifdef\s+VERTEX\b""").containsMatchIn(trimmed)
    }

    private fun isFragmentIfDirective(trimmed: String): Boolean {
        return Regex("""^#if\s+defined\(\s*FRAGMENT\s*\)|^#ifdef\s+FRAGMENT\b""").containsMatchIn(trimmed)
    }

    private fun isFragmentElifOrElse(trimmed: String, currentStage: Int): Boolean {
        if (Regex("""^#elif\s+defined\(\s*FRAGMENT\s*\)""").containsMatchIn(trimmed)) return true
        if (currentStage == 1 && trimmed.startsWith("#else")) return true
        return false
    }

    private fun isAnyIfDirective(trimmed: String): Boolean {
        return trimmed.startsWith("#if ") || trimmed.startsWith("#ifdef ") || trimmed.startsWith("#ifndef ") || trimmed.startsWith("#if(")
    }

    private fun isEndifDirective(trimmed: String): Boolean {
        return trimmed.startsWith("#endif")
    }

    private fun trimBlankEdges(lines: List<String>): List<String> {
        var start = 0
        var end = lines.size
        while (start < end && lines[start].isBlank()) start++
        while (end > start && lines[end - 1].isBlank()) end--
        return lines.subList(start, end)
    }

    private fun parseFloatLiteral(raw: String): Float? {
        return raw.trim().removeSuffix("f").removeSuffix("F").toFloatOrNull()
    }

    private fun parseBoolOpt(raw: String?): Boolean? {
        return when (raw?.trim()?.lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> null
        }
    }

    private fun unquote(value: String): String {
        val t = value.trim()
        return if (t.length >= 2 && ((t.startsWith('"') && t.endsWith('"')) || (t.startsWith('\'') && t.endsWith('\'')))) {
            t.substring(1, t.length - 1)
        } else {
            t
        }
    }

    private fun stripIniComment(line: String): String {
        var inQuote = false
        var quoteChar = '"'
        for (idx in line.indices) {
            val c = line[idx]
            if (!inQuote && (c == '"' || c == '\'')) {
                inQuote = true
                quoteChar = c
            } else if (inQuote && c == quoteChar) {
                inQuote = false
            } else if (!inQuote && (c == '#' || (c == '/' && idx + 1 < line.length && line[idx + 1] == '/'))) {
                return line.substring(0, idx)
            }
        }
        return line
    }

    private fun resolveRelativeFile(baseDir: File, pathStr: String): File {
        val cleaned = pathStr.replace('\\', File.separatorChar).replace('/', File.separatorChar)
        val f = File(cleaned)
        val candidate = if (f.isAbsolute) f else File(baseDir, cleaned)
        return runCatching { candidate.canonicalFile }.getOrDefault(candidate.absoluteFile)
    }

    private fun relativeOrAbsolutePath(fromDir: File, target: File): String {
        return runCatching {
            val fromPath = fromDir.canonicalFile.toPath()
            val targetPath = target.canonicalFile.toPath()
            if (fromPath.root == targetPath.root) {
                fromPath.relativize(targetPath).toString().replace('\\', '/')
            } else {
                target.absolutePath.replace('\\', '/')
            }
        }.getOrElse {
            target.absolutePath.replace('\\', '/')
        }
    }

    private fun shortHash(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(4).joinToString("") { "%02x".format(it) }
    }
}
