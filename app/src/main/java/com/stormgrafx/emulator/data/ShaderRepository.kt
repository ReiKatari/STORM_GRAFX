package com.stormgrafx.emulator.data

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class RetroArchShaderPreset(
    val id: String,
    val name: String,
    val description: String,
    val path: String,
    val isBuiltIn: Boolean = true,
    @StringRes val displayNameRes: Int = 0,
    @StringRes val descriptionRes: Int = 0,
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

    fun ensureBuiltInShaders(context: Context): File {
        val dir = File(context.filesDir, "shaders").apply { mkdirs() }
        runCatching {
            val assetList = context.assets.list("shaders") ?: emptyArray()
            for (name in assetList) {
                val out = File(dir, name)
                if (!out.exists()) {
                    context.assets.open("shaders/$name").use { inp ->
                        FileOutputStream(out).use { outp -> inp.copyTo(outp) }
                    }
                }
            }
        }
        return dir
    }

    fun getCustomShadersDir(context: Context): File =
        File(context.filesDir, "custom_shaders").apply { mkdirs() }

    fun listPresets(context: Context): List<RetroArchShaderPreset> {
        val builtInDir = ensureBuiltInShaders(context)
        val result = mutableListOf<RetroArchShaderPreset>()
        for (def in BUILT_INS) {
            val file = File(builtInDir, def.file)
            if (file.exists()) {
                result.add(
                    RetroArchShaderPreset(
                        id = def.file,
                        name = def.file,
                        description = "",
                        path = file.absolutePath,
                        isBuiltIn = true,
                        displayNameRes = def.displayNameRes,
                        descriptionRes = def.descRes,
                    )
                )
            }
        }
        val customDir = getCustomShadersDir(context)
        customDir.listFiles()?.filter { it.isFile && (it.extension.equals("slangp", true) || it.extension.equals("slang", true)) }
            ?.sortedBy { it.name.lowercase() }
            ?.forEach { f ->
                result.add(
                    RetroArchShaderPreset(
                        id = f.name,
                        name = f.nameWithoutExtension,
                        description = f.absolutePath,
                        path = f.absolutePath,
                        isBuiltIn = false,
                    )
                )
            }
        return result
    }

    suspend fun importCustomShader(context: Context, uri: Uri, displayName: String?): RetroArchShaderPreset? = withContext(Dispatchers.IO) {
        val rawName = displayName?.takeIf { it.isNotBlank() } ?: (uri.lastPathSegment?.substringAfterLast('/') ?: "custom.slangp")
        val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = File(getCustomShadersDir(context), safeName)
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { inp ->
                FileOutputStream(outFile).use { out -> inp.copyTo(out) }
            } ?: return@withContext null
            RetroArchShaderPreset(
                id = outFile.name,
                name = outFile.nameWithoutExtension,
                description = outFile.absolutePath,
                path = outFile.absolutePath,
                isBuiltIn = false,
            )
        }.getOrNull()
    }
}
