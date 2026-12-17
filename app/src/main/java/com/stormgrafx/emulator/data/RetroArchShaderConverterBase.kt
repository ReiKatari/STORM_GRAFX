package com.stormgrafx.emulator.data

import java.io.File

abstract class RetroArchShaderConverterBase : RetroArchShaderConverterCoreBase() {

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

    protected fun transpileFileToCache(glslFile: File, transpiledDir: File): File {
        val hash = shortHash(glslFile.absolutePath)
        val outSlang = File(transpiledDir, "${hash}_${glslFile.nameWithoutExtension}.slang")
        val glslText = glslFile.readText()
        val slangText = transpileGlslToSlang(glslText, glslFile.name)
        if (!outSlang.exists() || outSlang.readText() != slangText) {
            outSlang.writeText(slangText)
        }
        return outSlang
    }

    protected fun stripCompatBlocks(lines: List<String>, paramNames: Set<String>): List<String> {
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

    protected fun rewriteGlslLineToSlang(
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

    protected fun stripIniComment(line: String): String {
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

    protected fun relativeOrAbsolutePath(fromDir: File, target: File): String {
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
}
