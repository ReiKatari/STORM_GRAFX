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
import androidx.compose.ui.unit.IntOffset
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

    data class Skin3DCutout(
        val left: Float = 0.0597f,
        val top: Float = 0.1125f,
        val right: Float = 0.9403f,
        val bottom: Float = 0.41f,
    )

    private data class ManifestEntry(
        val portraitAsset: String,
        val landscapeAsset: String,
        val portraitCutout: Skin3DCutout,
        val landscapeCutout: Skin3DCutout,
    )

    private val skinCache = object : LruCache<String, ImageBitmap>(18 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width * value.height * 4).coerceAtLeast(1)
    }

    @Volatile
    private var manifestEntries: Map<String, ManifestEntry>? = null

    private fun parseCutout(arr: org.json.JSONArray?, dl: Double, dt: Double, dr: Double, db: Double): Skin3DCutout {
        val c0 = if (arr != null && arr.length() > 0) arr.optJSONObject(0) else null
        return Skin3DCutout(
            left = (c0?.optDouble("left", dl) ?: dl).toFloat().coerceIn(0.01f, 0.45f),
            top = (c0?.optDouble("top", dt) ?: dt).toFloat().coerceIn(0.01f, 0.45f),
            right = (c0?.optDouble("right", dr) ?: dr).toFloat().coerceIn(0.55f, 0.99f),
            bottom = (c0?.optDouble("bottom", db) ?: db).toFloat().coerceIn(0.25f, 0.98f),
        )
    }

    private fun getManifestEntries(context: Context): Map<String, ManifestEntry> {
        manifestEntries?.let { return it }
        synchronized(this) {
            manifestEntries?.let { return it }
            val parsed = runCatching {
                val raw = context.assets.open("skins3d/skins3d_manifest.json").bufferedReader().use { it.readText() }
                val root = JSONObject(raw)
                val arr = root.optJSONArray("skins") ?: return@runCatching emptyMap()
                val map = HashMap<String, ManifestEntry>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val plat = obj.optString("platform").trim().lowercase()
                    val style = obj.optString("style").trim().lowercase()
                    if (plat.isEmpty() || style.isEmpty()) continue
                    val portraitFile = obj.optString("portraitAssetFile", obj.optString("portraitFile", "$plat/$style.webp")).trim()
                    val landscapeFile = obj.optString("landscapeAssetFile", obj.optString("file", "${plat}/${style}_landscape.webp")).trim()
                    map["${plat}__${style}"] = ManifestEntry(
                        portraitAsset = "skins3d/$portraitFile",
                        landscapeAsset = "skins3d/$landscapeFile",
                        portraitCutout = parseCutout(obj.optJSONArray("cutouts"), 0.0597, 0.1125, 0.9403, 0.41),
                        landscapeCutout = parseCutout(obj.optJSONArray("landscapeCutouts"), 0.185, 0.08, 0.815, 0.92),
                    )
                }
                map.toMap()
            }.getOrDefault(emptyMap())
            manifestEntries = parsed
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

    fun getCutout(context: Context, system: ConsoleSystem?, skinId: GrafxSkinId, isLandscape: Boolean = false): Skin3DCutout {
        val targetSys = skinId.system ?: system ?: ConsoleSystem.TG16
        val entry = getManifestEntries(context)["${targetSys.name.lowercase()}__${resolveStyleKey(skinId)}"]
        return if (isLandscape) {
            entry?.landscapeCutout ?: Skin3DCutout(0.185f, 0.08f, 0.815f, 0.92f)
        } else {
            entry?.portraitCutout ?: Skin3DCutout()
        }
    }

    fun loadPortrait3DSkinBitmap(
        context: Context,
        system: ConsoleSystem?,
        skinId: GrafxSkinId,
        maxW: Int,
        maxH: Int,
        isLandscape: Boolean = false,
    ): ImageBitmap? {
        if (skinId == GrafxSkinId.NONE) return null
        val targetSys = skinId.system ?: system ?: ConsoleSystem.TG16
        val platKey = targetSys.name.lowercase()
        val styleKey = resolveStyleKey(skinId)
        val orient = if (isLandscape) "L" else "P"
        val cacheKey = "${platKey}_${styleKey}_${orient}_${maxW.coerceAtLeast(64)}x${maxH.coerceAtLeast(64)}"
        skinCache.get(cacheKey)?.let { return it }

        val entry = getManifestEntries(context)["${platKey}__${styleKey}"]
        val candidates = if (isLandscape) {
            listOfNotNull(
                entry?.landscapeAsset,
                "skins3d/${platKey}/${styleKey}_landscape.webp",
                entry?.portraitAsset,
                "skins3d/${platKey}/${styleKey}.webp",
            ).distinct()
        } else {
            listOfNotNull(
                entry?.portraitAsset,
                "skins3d/${platKey}/${styleKey}.webp",
            ).distinct()
        }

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

        val isLandscape = wInt > hInt
        val portrait3dBmp by produceState<Pair<ImageBitmap?, Skin3DRepository.Skin3DCutout>?>(
            initialValue = null,
            wInt, hInt, skinId, system, isLandscape,
        ) {
            value = if (!isArtisticBezel && skinId != GrafxSkinId.NONE) {
                withContext(Dispatchers.IO) {
                    val bmp = Skin3DRepository.loadPortrait3DSkinBitmap(context, system, skinId, wInt, hInt, isLandscape)
                    val cut = Skin3DRepository.getCutout(context, system, skinId, isLandscape)
                    bmp to cut
                }
            } else {
                null
            }
        }

        val ready3dWebp = portrait3dBmp?.first
        val ready3dCutout = portrait3dBmp?.second ?: Skin3DRepository.Skin3DCutout()
        if (ready3dWebp != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val holePath = Path().apply {
                    addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                }
                clipPath(holePath, clipOp = ClipOp.Difference) {
                    drawSkin3DWebpFrame(ready3dWebp, wInt, hInt, screenRect, ready3dCutout)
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

private fun DrawScope.drawSkin3DWebpFrame(
    bmp: ImageBitmap,
    cw: Int,
    ch: Int,
    screenRect: Rect,
    cutout: Skin3DRepository.Skin3DCutout,
) {
    val bw = bmp.width.coerceAtLeast(4)
    val bh = bmp.height.coerceAtLeast(4)
    val cutL = cutout.left.coerceIn(0.01f, 0.45f)
    val cutR = cutout.right.coerceIn(0.55f, 0.99f)
    val cutT = cutout.top.coerceIn(0.01f, 0.45f)
    val cutB = cutout.bottom.coerceIn(0.25f, 0.98f)
    val srcCutL = (bw * cutL).roundToInt().coerceIn(4, bw / 2 - 4)
    val srcCutR = (bw * cutR).roundToInt().coerceIn(bw / 2 + 4, bw - 4)
    val srcCutT = (bh * cutT).roundToInt().coerceIn(4, bh / 2)
    val srcCutB = (bh * cutB).roundToInt().coerceIn(srcCutT + 4, bh - 4)
    val dstL = screenRect.left.roundToInt().coerceIn(0, cw)
    val dstR = screenRect.right.roundToInt().coerceIn(dstL, cw)
    val dstT = screenRect.top.roundToInt().coerceIn(0, ch)
    val dstB = screenRect.bottom.roundToInt().coerceIn(dstT, ch)
    val dstRW = (cw - dstR).coerceAtLeast(0)
    val dstBH = (ch - dstB).coerceAtLeast(0)
    val midDW = (dstR - dstL).coerceAtLeast(0)
    val midSW = (srcCutR - srcCutL).coerceAtLeast(1)
    val midDH = (dstB - dstT).coerceAtLeast(0)
    val midSH = (srcCutB - srcCutT).coerceAtLeast(1)
    drawRect(color = Color(0xFF06080E), size = Size(cw.toFloat(), ch.toFloat()))
    if (dstL > 0 && dstT > 0) drawImage(bmp, IntOffset.Zero, IntSize(srcCutL, srcCutT), IntOffset.Zero, IntSize(dstL, dstT))
    if (midDW > 0 && dstT > 0) drawImage(bmp, IntOffset(srcCutL, 0), IntSize(midSW, srcCutT), IntOffset(dstL, 0), IntSize(midDW, dstT))
    if (dstRW > 0 && dstT > 0) drawImage(bmp, IntOffset(srcCutR, 0), IntSize((bw - srcCutR).coerceAtLeast(1), srcCutT), IntOffset(dstR, 0), IntSize(dstRW, dstT))
    if (dstL > 0 && midDH > 0) drawImage(bmp, IntOffset(0, srcCutT), IntSize(srcCutL, midSH), IntOffset(0, dstT), IntSize(dstL, midDH))
    if (dstRW > 0 && midDH > 0) drawImage(bmp, IntOffset(srcCutR, srcCutT), IntSize((bw - srcCutR).coerceAtLeast(1), midSH), IntOffset(dstR, dstT), IntSize(dstRW, midDH))
    if (dstL > 0 && dstBH > 0) drawImage(bmp, IntOffset(0, srcCutB), IntSize(srcCutL, (bh - srcCutB).coerceAtLeast(1)), IntOffset(0, dstB), IntSize(dstL, dstBH))
    if (midDW > 0 && dstBH > 0) drawImage(bmp, IntOffset(srcCutL, srcCutB), IntSize(midSW, (bh - srcCutB).coerceAtLeast(1)), IntOffset(dstL, dstB), IntSize(midDW, dstBH))
    if (dstRW > 0 && dstBH > 0) drawImage(bmp, IntOffset(srcCutR, srcCutB), IntSize((bw - srcCutR).coerceAtLeast(1), (bh - srcCutB).coerceAtLeast(1)), IntOffset(dstR, dstB), IntSize(dstRW, dstBH))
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
