package com.stormgrafx.emulator.data

import java.io.File
import java.security.MessageDigest

abstract class RetroArchShaderConverterCoreBase {

    protected val PRAGMA_PARAM_REGEX = Regex(
        """^\s*#pragma\s+parameter\s+([A-Za-z_][A-Za-z0-9_]*)\s+"([^"]*)"\s+([+-]?(?:\d+\.?\d*|\.\d+)[fF]?)\s+([+-]?(?:\d+\.?\d*|\.\d+)[fF]?)\s+([+-]?(?:\d+\.?\d*|\.\d+)[fF]?)(?:\s+([+-]?(?:\d+\.?\d*|\.\d+)[fF]?))?.*$"""
    )

    protected val INCLUDE_REGEX = Regex("""^\s*#include\s+"([^"]+)"\s*$""")

    protected val KEY_VAL_REGEX = Regex("""^\s*([A-Za-z0-9_]+)\s*=\s*(.+?)\s*$""")

    protected val VARYING_DECL_REGEX = Regex(
        """^\s*(?:COMPAT_VARYING|varying|out|in)\s+(?:(?:COMPAT_PRECISION|highp|mediump|lowp)\s+)*([A-Za-z_][A-Za-z0-9_]*)\s+([^;]+);.*$"""
    )

    protected val ATTR_DECL_REGEX = Regex(
        """^\s*(?:COMPAT_ATTRIBUTE|attribute|in)\s+(?:(?:COMPAT_PRECISION|highp|mediump|lowp)\s+)*([A-Za-z_][A-Za-z0-9_]*)\s+([^;]+);.*$"""
    )

    protected val UNIFORM_DECL_REGEX = Regex(
        """^\s*uniform\s+(?:(?:COMPAT_PRECISION|highp|mediump|lowp)\s+)*([A-Za-z_][A-Za-z0-9_]*)\s+([^;]+);.*$"""
    )

    protected val BUILTIN_UNIFORMS = setOf(
        "MVPMatrix", "MVP",
        "FrameDirection", "FrameCount",
        "OrigTextureSize", "OrigInputSize", "OriginalSize",
        "TextureSize", "InputSize", "OutputSize", "SourceSize",
        "Texture", "Source", "OrigTexture", "Original",
        "PrevTexture", "Prev1Texture", "Prev2Texture", "Prev3Texture",
        "PassPrev0Texture", "PassPrev1Texture", "PassPrev2Texture",
    )

    protected data class VaryingDecl(
        val type: String,
        val originalName: String,
        val slangName: String,
    )

    protected fun isCompatDefineLine(trimmed: String, paramNames: Set<String>): Boolean {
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

    protected fun isRedundantUniformOrOutputLine(trimmed: String, paramNames: Set<String>): Boolean {
        if (trimmed.startsWith("out vec4 FragColor") || trimmed.startsWith("out highp vec4 FragColor") || trimmed.startsWith("out mediump vec4 FragColor")) {
            return true
        }
        val uMatch = UNIFORM_DECL_REGEX.matchEntire(trimmed) ?: return false
        val names = splitDeclaratorNames(uMatch.groupValues[2])
        return names.all { it in BUILTIN_UNIFORMS || it in paramNames }
    }

    protected fun replaceSizeUniform(line: String, glslName: String, slangExpr: String): String {
        val withSwizzle = Regex("""(?<![.\w])${Regex.escape(glslName)}(?=\s*\.)""")
        val bare = Regex("""(?<![.\w])${Regex.escape(glslName)}\b(?!\s*\.)""")
        var out = line.replace(withSwizzle, slangExpr)
        out = out.replace(bare, "$slangExpr.xy")
        return out
    }

    protected fun splitDeclaratorNames(declList: String): List<String> {
        return declList.split(',')
            .map { part ->
                part.trim()
                    .substringBefore('=')
                    .substringBefore('[')
                    .trim()
            }
            .filter { it.isNotEmpty() }
    }

    protected fun isVertexIfDirective(trimmed: String): Boolean {
        return Regex("""^#if\s+defined\(\s*VERTEX\s*\)|^#ifdef\s+VERTEX\b""").containsMatchIn(trimmed)
    }

    protected fun isFragmentIfDirective(trimmed: String): Boolean {
        return Regex("""^#if\s+defined\(\s*FRAGMENT\s*\)|^#ifdef\s+FRAGMENT\b""").containsMatchIn(trimmed)
    }

    protected fun isFragmentElifOrElse(trimmed: String, currentStage: Int): Boolean {
        if (Regex("""^#elif\s+defined\(\s*FRAGMENT\s*\)""").containsMatchIn(trimmed)) return true
        if (currentStage == 1 && trimmed.startsWith("#else")) return true
        return false
    }

    protected fun isAnyIfDirective(trimmed: String): Boolean {
        return trimmed.startsWith("#if ") || trimmed.startsWith("#ifdef ") || trimmed.startsWith("#ifndef ") || trimmed.startsWith("#if(")
    }

    protected fun isEndifDirective(trimmed: String): Boolean {
        return trimmed.startsWith("#endif")
    }

    protected fun trimBlankEdges(lines: List<String>): List<String> {
        var start = 0
        var end = lines.size
        while (start < end && lines[start].isBlank()) start++
        while (end > start && lines[end - 1].isBlank()) end--
        return lines.subList(start, end)
    }

    protected fun parseFloatLiteral(raw: String): Float? {
        return raw.trim().removeSuffix("f").removeSuffix("F").toFloatOrNull()
    }

    protected fun parseBoolOpt(raw: String?): Boolean? {
        return when (raw?.trim()?.lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> null
        }
    }

    protected fun unquote(value: String): String {
        val t = value.trim()
        return if (t.length >= 2 && ((t.startsWith('"') && t.endsWith('"')) || (t.startsWith('\'') && t.endsWith('\'')))) {
            t.substring(1, t.length - 1)
        } else {
            t
        }
    }

    protected fun resolveRelativeFile(baseDir: File, pathStr: String): File {
        val cleaned = pathStr.replace('\\', File.separatorChar).replace('/', File.separatorChar)
        val f = File(cleaned)
        val candidate = if (f.isAbsolute) f else File(baseDir, cleaned)
        return runCatching { candidate.canonicalFile }.getOrDefault(candidate.absoluteFile)
    }

    protected fun shortHash(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(4).joinToString("") { "%02x".format(it) }
    }
}
