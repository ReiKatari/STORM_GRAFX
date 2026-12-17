package com.stormgrafx.emulator.ui.common

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.RetroArchShaderPreset
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin


@Composable
fun ShaderLiveSplitPreviewCard(
    preset: RetroArchShaderPreset?,
    splitRatio: Float,
    onSplitRatioChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val previewKind = remember(preset) { resolvePreviewKind(preset) }
    var animTick by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(33L)
            animTick = (animTick + 0.045f) % 62.8318f
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF05070B))
            .border(1.2.dp, colors.line, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onSplitRatioChange(offset.x / size.width.toFloat())
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        onSplitRatioChange(change.position.x / size.width.toFloat())
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val splitX = (size.width * splitRatio).coerceIn(12f, size.width - 12f)

            // Left side: BEFORE (raw crisp NEC / PC-Engine pixels)
            clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                drawGrafxDemoScene(animTick = animTick, kind = ShaderPreviewKind.OFF)
            }

            // Right side: AFTER (live dynamic shader effect)
            clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                drawGrafxDemoScene(animTick = animTick, kind = previewKind)
                drawShaderOverlayPass(kind = previewKind, animTick = animTick)
            }

            // Split divider line + circular handle
            drawLine(
                color = colors.green,
                start = Offset(splitX, 0f),
                end = Offset(splitX, size.height),
                strokeWidth = 3f,
            )
            val cy = size.height * 0.5f
            drawCircle(
                color = colors.surface,
                radius = 16f,
                center = Offset(splitX, cy),
            )
            drawCircle(
                color = colors.green,
                radius = 16f,
                center = Offset(splitX, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f),
            )
            // Left / right arrows inside handle
            drawLine(
                color = colors.green,
                start = Offset(splitX - 7f, cy),
                end = Offset(splitX + 7f, cy),
                strokeWidth = 2.2f,
            )
        }

        // Top-left BEFORE badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp),
        ) {
            Text(
                text = stringResource(R.string.shader_preview_before),
                color = Color.White,
                fontFamily = WatermelonMono,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        // Top-right AFTER badge
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .border(1.dp, colors.green.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp),
        ) {
            Text(
                text = "${stringResource(R.string.shader_preview_after)} - ${preset?.localizedName() ?: stringResource(R.string.shader_off_name)}",
                color = colors.green,
                fontFamily = WatermelonMono,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun DrawScope.drawGrafxDemoScene(animTick: Float, kind: ShaderPreviewKind) {
    val w = size.width
    val h = size.height
    if (w <= 4f || h <= 4f) return
    val border = 14f

    // Classic NEC PC-Engine border + starfield background
    val paperTint = if (kind == ShaderPreviewKind.ANALOG) Color(0xFF0A1424) else Color(0xFF000018)
    drawRect(color = Color(0xFF001C36), size = size)
    drawRect(
        color = paperTint,
        topLeft = Offset(border, border),
        size = Size(w - border * 2f, h - border * 2f),
    )

    // Classic NEC PC-Engine diagonal 4-color rainbow stripe in corner
    val stripeColors = listOf(
        Color(0xFFFF1E1E),
        Color(0xFFFFFF00),
        Color(0xFF00FF3B),
        Color(0xFF00E5FF),
    )
    val stripeWidth = 18f
    stripeColors.forEachIndexed { idx, c ->
        val sx = w - border - 130f + idx * stripeWidth
        val path = Path().apply {
            moveTo(sx, border)
            lineTo(sx + stripeWidth, border)
            lineTo(sx + stripeWidth - 46f, h - border)
            lineTo(sx - 46f, h - border)
            close()
        }
        val adjColor = when (kind) {
            ShaderPreviewKind.ANALOG -> Color(
                red = (c.red * 0.95f + 0.05f).coerceIn(0f, 1f),
                green = c.green * 0.88f,
                blue = (c.blue * 1.05f).coerceIn(0f, 1f),
            )
            ShaderPreviewKind.CRT -> Color(
                red = (c.red * 1.05f).coerceIn(0f, 1f),
                green = c.green,
                blue = (c.blue * 1.05f).coerceIn(0f, 1f),
            )
            else -> c
        }
        drawPath(path = path, color = adjColor)
    }

    // Animated starfield pixels
    val px = 4f
    for (i in 0 until 24) {
        val sx = ((i * 53f + animTick * (14f + (i % 3) * 8f)) % (w - border * 2f)) + border
        val sy = ((i * 29f) % (h - border * 2f)) + border
        val alpha = 0.45f + 0.45f * sin(animTick * 2f + i).toFloat()
        drawRect(
            color = Color.White.copy(alpha = alpha.coerceIn(0.2f, 1f)),
            topLeft = Offset(sx, sy),
            size = Size(px, px),
        )
    }

    // Pixel-art castle / attribute tile blocks along bottom
    val tile = 12f
    val floorY = h - border - tile * 2f
    val cols = ((w - border * 2f) / tile).toInt()
    for (col in 0 until cols) {
        val brickColor = if (col % 2 == 0) Color(0xFFD7263D) else Color(0xFFFFB703)
        drawRect(
            color = brickColor,
            topLeft = Offset(border + col * tile, floorY + tile),
            size = Size(tile - 1f, tile - 1f),
        )
        if (col % 4 == 0) {
            drawRect(
                color = Color(0xFF00E5FF),
                topLeft = Offset(border + col * tile, floorY),
                size = Size(tile - 1f, tile - 1f),
            )
        }
    }

    // Animated ZX pixel spaceship sprite (diagonal & curved edges to showcase upscalers/CRT/LCD)
    val shipX = w * 0.24f + sin(animTick.toDouble()).toFloat() * (w * 0.14f)
    val shipY = h * 0.42f + sin(animTick * 1.7).toFloat() * 14f
    val shipGrid = arrayOf(
        "00011000",
        "00122100",
        "01233210",
        "12344321",
        "11222211",
        "01011010",
    )
    val cell = if (kind == ShaderPreviewKind.UPSCALE) 6.5f else 6.5f
    shipGrid.forEachIndexed { r, row ->
        row.forEachIndexed { cIdx, ch ->
            if (ch != '0') {
                val col = when (ch) {
                    '1' -> Color(0xFFE2E8F0)
                    '2' -> Color(0xFF00E5FF)
                    '3' -> Color(0xFFFF2E55)
                    else -> Color(0xFFFFD23F)
                }
                val x = shipX + cIdx * cell
                val y = shipY + r * cell
                if (kind == ShaderPreviewKind.UPSCALE) {
                    drawCircle(color = col, radius = cell * 0.56f, center = Offset(x + cell * 0.5f, y + cell * 0.5f))
                } else {
                    drawRect(color = col, topLeft = Offset(x, y), size = Size(cell, cell))
                }
            }
        }
    }

    // Moving laser pulse
    val pulseX = ((animTick * 90f) % (w - border * 3f)) + border
    drawRect(
        color = Color(0xFF00FF66),
        topLeft = Offset(pulseX, shipY + 18f),
        size = Size(18f, 4f),
    )
}

internal fun DrawScope.drawShaderOverlayPass(kind: ShaderPreviewKind, animTick: Float) {
    val w = size.width
    val h = size.height
    when (kind) {
        ShaderPreviewKind.CRT -> {
            // Horizontal CRT scanlines + RGB aperture grille + soft vignette
            var y = 0f
            while (y < h) {
                drawLine(
                    color = Color.Black.copy(alpha = 0.42f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.6f,
                )
                y += 4f
            }
            var x = 0f
            while (x < w) {
                drawLine(color = Color(0x1AFF0040), start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 1f)
                drawLine(color = Color(0x1A00FF66), start = Offset(x + 2f, 0f), end = Offset(x + 2f, h), strokeWidth = 1f)
                drawLine(color = Color(0x1A00A8FF), start = Offset(x + 4f, 0f), end = Offset(x + 4f, h), strokeWidth = 1f)
                x += 6f
            }
            drawRect(color = Color(0x1200E5FF), size = size)
        }
        ShaderPreviewKind.LCD -> {
            // Handheld dot-matrix / LCD grid lines
            val step = 5f
            var y = 0f
            while (y < h) {
                drawLine(color = Color.Black.copy(alpha = 0.36f), start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
                y += step
            }
            var x = 0f
            while (x < w) {
                drawLine(color = Color.Black.copy(alpha = 0.30f), start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 1f)
                x += step
            }
            drawRect(color = Color(0x149BBC0F), size = size)
        }
        ShaderPreviewKind.PIXEL -> {
            // Crisp pixel-edge micro-grid contrast & subtle edge outline
            val step = 6f
            var y = 0f
            while (y < h) {
                drawLine(color = Color.Black.copy(alpha = 0.22f), start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
                y += step
            }
            var x = 0f
            while (x < w) {
                drawLine(color = Color.Black.copy(alpha = 0.14f), start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 0.8f)
                x += step
            }
            drawRect(color = Color.White.copy(alpha = 0.05f), size = size)
        }
        ShaderPreviewKind.UPSCALE -> {
            // Crisp RCAS edge clarity highlight + smooth anti-aliased sheen
            drawRect(color = Color(0x1400E5FF), size = size)
            var y = 0f
            while (y < h) {
                drawLine(
                    color = Color.White.copy(alpha = 0.09f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f,
                )
                y += 8f
            }
        }
        ShaderPreviewKind.ANALOG -> {
            // NTSC chroma scan jitter + warm composite tint
            val drift = abs(sin((animTick * 1.4f).toDouble())).toFloat()
            var y = 0f
            while (y < h) {
                val shift = sin((y * 0.18f + animTick * 3f).toDouble()).toFloat() * 0.08f
                drawLine(
                    color = Color(0xFFAA44FF).copy(alpha = (0.12f + abs(shift) * drift).coerceIn(0.05f, 0.25f)),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.5f,
                )
                y += 5f
            }
            drawRect(color = Color(0x14FF8800), size = size)
        }
        ShaderPreviewKind.CUSTOM -> {
            val shimmer = 0.08f + 0.05f * sin((animTick * (PI / 2.0)).toDouble()).toFloat()
            var y = 0f
            while (y < h) {
                drawLine(color = Color.Black.copy(alpha = 0.24f), start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
                y += 5f
            }
            drawRect(color = Color(0xFF00E5FF).copy(alpha = shimmer.coerceIn(0.04f, 0.18f)), size = size)
        }
        ShaderPreviewKind.OFF -> Unit
    }
}
