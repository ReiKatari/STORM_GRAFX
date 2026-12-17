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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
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
