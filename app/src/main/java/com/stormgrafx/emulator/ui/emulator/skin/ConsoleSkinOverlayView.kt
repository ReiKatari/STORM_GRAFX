package com.stormgrafx.emulator.ui.emulator.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntSize
import org.json.JSONObject
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import com.stormgrafx.emulator.data.BezelRepository
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.ScreenRectConfig
import com.stormgrafx.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Computes game viewport Rect via the unified PlayfieldLayoutSolver so 3D skins,
 * 4K bezels, Vulkan/GLES renderers, and virtual overlays share pixel-identical geometry.
 * Fixes Portrait bezel aspect lock (GRAFX-037) and landscape rail intrusion (GRAFX-059).
 */
/**
 * LRU-cached loader for photorealistic 3D Portrait WebP console skins under assets/skins3d/.
 * Gracefully falls back to null when an asset is missing so procedural shells render cleanly.
 */
internal object Skin3DRepository {
    private val STYLES = listOf(
        "classic_3d",
        "pearl_white_3d",
        "cobalt_matte_3d",
        "obsidian_3d",
        "atomic_smoke_3d",
    )

    private val skinCache = object : LruCache<String, ImageBitmap>(18 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width * value.height * 4).coerceAtLeast(1)
    }

    @Volatile
    private var manifestPaths: Map<String, String>? = null

    private fun getManifestPaths(context: Context): Map<String, String> {
        manifestPaths?.let { return it }
        synchronized(this) {
            manifestPaths?.let { return it }
            val parsed = runCatching {
                val raw = context.assets.open("skins3d/skins3d_manifest.json").bufferedReader().use { it.readText() }
                val root = JSONObject(raw)
                val arr = root.optJSONArray("skins") ?: return@runCatching emptyMap()
                val map = HashMap<String, String>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val plat = obj.optString("platform").trim().lowercase()
                    val style = obj.optString("style").trim().lowercase()
                    val assetFile = obj.optString("assetFile").trim()
                    if (plat.isNotEmpty() && style.isNotEmpty() && assetFile.isNotEmpty()) {
                        map["${plat}__${style}"] = "skins3d/$assetFile"
                    }
                }
                map.toMap()
            }.getOrDefault(emptyMap())
            manifestPaths = parsed
            return parsed
        }
    }

    fun resolveStyleKey(skinId: GrafxSkinId): String {
        val k = skinId.key.lowercase()
        return when {
            k.contains("white") || k.contains("pearl") || k.contains("silver") || k.contains("ivory") || k.contains("beige") -> "pearl_white_3d"
            k.contains("blue") || k.contains("cobalt") || k.contains("cyan") || k.contains("azure") || k.contains("ice") -> "cobalt_matte_3d"
            k.contains("black") || k.contains("obsidian") || k.contains("carbon") || k.contains("stealth") || k.contains("charcoal") || k.contains("dark") -> "obsidian_3d"
            k.contains("crystal") || k.contains("smoke") || k.contains("violet") || k.contains("neon") || k.contains("prism") || k.contains("plasma") || k.contains("aurora") -> "atomic_smoke_3d"
            else -> {
                val list = skinId.system?.let { GrafxSkinId.forSystem(it).filter { s -> s != GrafxSkinId.NONE } }.orEmpty()
                val idx = list.indexOf(skinId).coerceAtLeast(0)
                STYLES[idx % STYLES.size]
            }
        }
    }

    fun loadPortrait3DSkinBitmap(
        context: Context,
        system: ConsoleSystem?,
        skinId: GrafxSkinId,
        maxW: Int,
        maxH: Int,
    ): ImageBitmap? {
        if (skinId == GrafxSkinId.NONE) return null
        val targetSys = skinId.system ?: system ?: ConsoleSystem.TG16
        val platKey = targetSys.name.lowercase()
        val styleKey = resolveStyleKey(skinId)
        val cacheKey = "${platKey}_${styleKey}_${maxW.coerceAtLeast(64)}x${maxH.coerceAtLeast(64)}"
        skinCache.get(cacheKey)?.let { return it }

        val manifest = getManifestPaths(context)
        val candidates = listOfNotNull(
            manifest["${platKey}__${styleKey}"],
            "skins3d/${platKey}/${styleKey}.webp",
        ).distinct()

        for (rel in candidates) {
            val bmp = runCatching {
                context.assets.open(rel).use { stream ->
                    val bytes = stream.readBytes()
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val targetMax = maxOf(maxW, maxH).coerceIn(256, 2400)
                    var sample = 1
                    while ((bounds.outWidth / sample) > targetMax || (bounds.outHeight / sample) > targetMax) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                }
            }.getOrNull()
            if (bmp != null) {
                skinCache.put(cacheKey, bmp)
                return bmp
            }
        }
        return null
    }
}

fun computeGameViewportRect(
    containerW: Int,
    containerH: Int,
    system: ConsoleSystem,
    skinId: GrafxSkinId,
    aspectMode: Int,
    nativeW: Int = if (system.isComputer) 640 else 256,
    nativeH: Int = if (system.isComputer) 400 else 240,
    customScreen: ScreenRectConfig? = null,
    skinKey: String? = null,
    statusTopSafePx: Float = 0f,
    safeLeftPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    reserveLandscapeSideRails: Boolean = true,
    reserveTopHotkeyBar: Boolean = true,
    densityPx: Float = 2.75f,
): Rect = PlayfieldLayoutSolver.solve(
    containerW = containerW,
    containerH = containerH,
    system = system,
    skinId = skinId,
    aspectMode = aspectMode,
    nativeW = nativeW,
    nativeH = nativeH,
    customScreen = customScreen,
    hasArtisticBezel = BezelRepository.isImageBezelKey(skinKey),
    safeLeftPx = safeLeftPx,
    safeTopPx = statusTopSafePx,
    safeRightPx = safeRightPx,
    safeBottomPx = safeBottomPx,
    reserveLandscapeSideRails = reserveLandscapeSideRails,
    reserveTopHotkeyBar = reserveTopHotkeyBar,
    densityPx = densityPx,
).gameRect

@Composable
fun ConsoleSkinOverlayView(
    skinId: GrafxSkinId,
    screenRect: Rect,
    dimmingPercent: Int = 100,
    modifier: Modifier = Modifier,
    skinKey: String? = null,
    system: ConsoleSystem? = null,
) {
    val context = LocalContext.current
    val skinKeySafe = skinKey ?: ""
    val isArtisticBezel = BezelRepository.isImageBezelKey(skinKeySafe)
    val bezelDef = remember(skinKeySafe, system) {
        if (isArtisticBezel) {
            BezelRepository.findByKey(skinKeySafe, context)
        } else {
            null
        }
    }
    if (!isArtisticBezel && skinId == GrafxSkinId.NONE) return

    val dimFactor = (dimmingPercent.coerceIn(30, 100) / 100f)
    val dimAlpha = (1f - dimFactor).coerceIn(0f, 0.70f)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth
        val hInt = constraints.maxHeight
        if (wInt <= 1 || hInt <= 1) return@BoxWithConstraints
        val isPortrait = wInt < hInt

        val bezelImg = remember(skinKeySafe, isPortrait) {
            if (isArtisticBezel && skinKeySafe.isNotEmpty()) {
                BezelRepository.loadBezelBitmapForOrientation(context, skinKeySafe, isPortrait)
                    ?.takeIf { !it.isRecycled }
                    ?.asImageBitmap()
            } else {
                null
            }
        }
        if (isArtisticBezel && (bezelDef == null || bezelImg == null) && skinId == GrafxSkinId.NONE) {
            return@BoxWithConstraints
        }

        val srL = screenRect.left.toInt()
        val srT = screenRect.top.toInt()
        val srR = screenRect.right.toInt()
        val srB = screenRect.bottom.toInt()

        // GPU direct path for image bezels (zero full-screen CPU bitmap allocation on recomposition!)
        if (isArtisticBezel && bezelDef != null && bezelImg != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val holePath = Path().apply {
                    addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                }
                clipPath(holePath, clipOp = ClipOp.Difference) {
                    drawArtisticBezelGpu(size.width, size.height, screenRect, bezelDef, bezelImg, dimAlpha)
                }
                drawViewportRecessedRim(screenRect, dimFactor)
            }
            return@BoxWithConstraints
        }

        val portrait3dBmp by produceState<ImageBitmap?>(
            initialValue = null,
            wInt, hInt, skinId, system, isPortrait,
        ) {
            value = if (isPortrait && !isArtisticBezel && skinId != GrafxSkinId.NONE) {
                withContext(Dispatchers.IO) {
                    Skin3DRepository.loadPortrait3DSkinBitmap(context, system, skinId, wInt, hInt)
                }
            } else {
                null
            }
        }

        val ready3dWebp = portrait3dBmp
        if (ready3dWebp != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val holePath = Path().apply {
                    addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                }
                clipPath(holePath, clipOp = ClipOp.Difference) {
                    drawImage(
                        image = ready3dWebp,
                        dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                    )
                    if (dimAlpha > 0.01f) {
                        drawRect(Color.Black.copy(alpha = dimAlpha * 0.72f))
                    }
                }
                drawViewportRecessedRim(screenRect, dimFactor)
            }
            return@BoxWithConstraints
        }

        // Procedural 3D Hardware Shell: cached without dimmingPercent so brightness slider is GPU-instant (GRAFX-037)
        val palette = remember(skinId) { resolveSkinPalette(skinId) }
        val cachedShellBitmap by produceState<ImageBitmap?>(
            initialValue = null,
            wInt, hInt, skinId, srL, srT, srR, srB,
        ) {
            delay(32L)
            val rendered = withContext(Dispatchers.Default) {
                val imageBitmap = ImageBitmap(wInt, hInt, ImageBitmapConfig.Argb8888)
                val offscreenCanvas = ComposeCanvas(imageBitmap)
                val drawScope = CanvasDrawScope()
                drawScope.draw(
                    density = density,
                    layoutDirection = layoutDirection,
                    canvas = offscreenCanvas,
                    size = Size(wInt.toFloat(), hInt.toFloat()),
                ) {
                    val holePath = Path().apply {
                        addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                    }
                    clipPath(holePath, clipOp = ClipOp.Difference) {
                        drawAuthenticNecHardwareChassis(size.width, size.height, screenRect, palette)
                    }
                }
                imageBitmap.prepareToDraw()
                imageBitmap
            }
            value = rendered
        }

        cachedShellBitmap?.let { bmp ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawImage(bmp)
                if (dimAlpha > 0.01f) {
                    val holePath = Path().apply {
                        addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                    }
                    clipPath(holePath, clipOp = ClipOp.Difference) {
                        drawRect(Color.Black.copy(alpha = dimAlpha * 0.72f))
                    }
                }
                drawViewportRecessedRim(screenRect, dimFactor)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawViewportRecessedRim(
    screenRect: Rect,
    dimFactor: Float,
) {
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.85f),
        topLeft = Offset(screenRect.left - 2.5f, screenRect.top - 2.5f),
        size = Size(screenRect.width + 5f, screenRect.height + 5f),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(width = 3.5f),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.14f * dimFactor),
        topLeft = Offset(screenRect.left - 4f, screenRect.top - 4f),
        size = Size(screenRect.width + 8f, screenRect.height + 8f),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 1.2f),
    )
}
