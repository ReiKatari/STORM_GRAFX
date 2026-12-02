package com.stormgrafx.emulator.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RetroArchShaderConverterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parseDotGlslParameters_returnsAllFourUniforms() {
        val dotFile = resolveRepoDotGlsl()
        val params = RetroArchShaderConverter.parseShaderParameters(dotFile.readText())
        assertEquals(4, params.size)
        assertEquals("gamma", params[0].name)
        assertEquals("Dot Gamma", params[0].label)
        assertEquals(2.4f, params[0].defaultVal, 0.001f)
        assertEquals("shine", params[1].name)
        assertEquals("blend", params[2].name)
        assertEquals("soft", params[3].name)
    }

    @Test
    fun transpileDotGlslToSlang_producesValidLibrashaderSlang() {
        val dotFile = resolveRepoDotGlsl()
        val slang = RetroArchShaderConverter.transpileGlslToSlang(dotFile.readText(), "dot.glsl")

        assertTrue(slang.contains("#version 450"))
        assertTrue(slang.contains("#pragma parameter gamma \"Dot Gamma\""))
        assertTrue(slang.contains("#pragma parameter shine \"Dot Shine\""))
        assertTrue(slang.contains("#pragma parameter blend \"Dot Blend\""))
        assertTrue(slang.contains("#pragma parameter soft \"Dot Soft\""))
        assertTrue(slang.contains("layout(std140, set = 0, binding = 0) uniform UBO"))
        assertTrue(slang.contains("layout(push_constant) uniform Push"))
        assertTrue(slang.contains("#pragma stage vertex"))
        assertTrue(slang.contains("#pragma stage fragment"))
        assertTrue(slang.contains("vTexCoord"))
        assertTrue(slang.contains("c00_10"))
        assertTrue(slang.contains("c00_01"))
        assertTrue(slang.contains("c20_01"))
        assertTrue(slang.contains("c21_02"))
        assertTrue(slang.contains("params.gamma"))
        assertTrue(slang.contains("params.shine"))
        assertTrue(slang.contains("params.blend"))
        assertTrue(slang.contains("params.soft"))
        assertTrue(slang.contains("texture(Source, coord).rgb"))

        assertFalse(slang.contains("COMPAT_TEXTURE"))
        assertFalse(slang.contains("COMPAT_VARYING"))
        assertFalse(slang.contains("COMPAT_ATTRIBUTE"))
        assertFalse(slang.contains("MVPMatrix"))
        assertFalse(slang.contains("VertexCoord"))
        assertFalse(slang.contains("PARAMETER_UNIFORM"))
    }

    @Test
    fun preparePresetForLibrashader_prefersCompanionDotSlangpAndHandlesCustomGlsl() {
        val cacheDir = tempFolder.newFolder("cache")
        val dotFile = resolveRepoDotGlsl()
        val companionResult = RetroArchShaderConverter.preparePresetForLibrashader(
            sourcePath = dotFile.absolutePath,
            cacheRoot = cacheDir,
        )
        assertTrue(companionResult.endsWith("handheld${File.separator}dot.slangp") || companionResult.endsWith("handheld/dot.slangp"))

        // Standalone custom .glsl without companion .slang -> transpiles to .slang + .slangp
        val standaloneDir = tempFolder.newFolder("custom")
        val customGlsl = File(standaloneDir, "custom_dot.glsl")
        customGlsl.writeText(dotFile.readText())
        val transpiledPresetPath = RetroArchShaderConverter.preparePresetForLibrashader(
            sourcePath = customGlsl.absolutePath,
            cacheRoot = cacheDir,
            paramOverrides = mapOf("gamma" to 2.1f),
        )
        val generatedPreset = File(transpiledPresetPath)
        assertTrue(generatedPreset.exists())
        val presetText = generatedPreset.readText()
        assertTrue(presetText.contains("shaders = \"1\""))
        assertTrue(presetText.contains("custom_dot.slang"))
        assertTrue(presetText.contains("gamma = \"2.1\""))
    }

    @Test
    fun preparePresetForLibrashader_buildsCustomMultiPassChainAndConvertsGlslp() {
        val cacheDir = tempFolder.newFolder("cache_chain")
        val customDir = tempFolder.newFolder("glslp_src")
        val dotFile = resolveRepoDotGlsl()
        val pass0Glsl = File(customDir, "pass0.glsl").apply { writeText(dotFile.readText()) }
        val lutFile = File(customDir, "lut.png").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val glslpFile = File(customDir, "multi.glslp").apply {
            writeText(
                """
                shaders = "1"
                shader0 = "pass0.glsl"
                filter_linear0 = "false"
                scale_type0 = "source"
                scale0 = "2.0"
                textures = "SamplerLUT"
                SamplerLUT = "lut.png"
                SamplerLUT_linear = "true"
                """.trimIndent()
            )
        }

        val convertedPath = RetroArchShaderConverter.preparePresetForLibrashader(
            sourcePath = glslpFile.absolutePath,
            cacheRoot = cacheDir,
        )
        val convertedText = File(convertedPath).readText()
        assertTrue(convertedText.contains("pass0.slang"))
        assertTrue(convertedText.contains("filter_linear0 = \"false\""))
        assertTrue(convertedText.contains("scale_type0 = \"source\""))
        assertTrue(convertedText.contains("textures = \"SamplerLUT\""))
        assertTrue(convertedText.contains("SamplerLUT_linear = \"true\""))

        // Custom chain passes (0..8)
        assertEquals("", RetroArchShaderConverter.preparePresetForLibrashader("", cacheDir, customPasses = emptyList()))

        val chainPath = RetroArchShaderConverter.preparePresetForLibrashader(
            sourcePath = "",
            cacheRoot = cacheDir,
            customPasses = listOf(
                ShaderPassConfig(pass0Glsl.absolutePath, filterMode = 1, scaleMode = 3),
                ShaderPassConfig(pass0Glsl.absolutePath, filterMode = 2, scaleMode = 6),
            ),
            paramOverrides = mapOf("blend" to 0.75f),
        )
        val chainText = File(chainPath).readText()
        assertTrue(chainPath.endsWith("custom_chain.slangp"))
        assertTrue(chainText.contains("shaders = \"2\""))
        assertTrue(chainText.contains("filter_linear0 = \"false\""))
        assertTrue(chainText.contains("scale_type0 = \"source\""))
        assertTrue(chainText.contains("scale0 = \"3.0\""))
        assertTrue(chainText.contains("filter_linear1 = \"true\""))
        assertTrue(chainText.contains("scale_type1 = \"viewport\""))
        assertTrue(chainText.contains("blend = \"0.75\""))
    }

    private fun resolveRepoDotGlsl(): File {
        val candidates = listOf(
            File("src/main/assets/shaders/handheld/shaders/dot.glsl"),
            File("app/src/main/assets/shaders/handheld/shaders/dot.glsl"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not find dot.glsl from working dir ${File(".").absolutePath}")
    }
}
