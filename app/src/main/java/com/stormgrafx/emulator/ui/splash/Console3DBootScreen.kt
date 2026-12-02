package com.stormgrafx.emulator.ui.splash

import com.stormgrafx.emulator.BuildConfig

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.delay

@Composable
fun Console3DBootScreen(
    system: ConsoleSystem,
    romTitle: String,
    onBootFinished: () -> Unit,
) {
    val colors = watermelon
    val progressAnim = remember { Animatable(0f) }
    val tiltAnim = remember { Animatable(-24f) }
    val infinite = rememberInfiniteTransition(label = "boot_pulse")
    val glowPulse by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing), RepeatMode.Reverse),
        label = "glow",
    )

    val (accentColor, hwBanner, specLine) = remember(system) {
        when (system) {
            ConsoleSystem.TG16 -> Triple(Color(0xFFFF6B35), "NEC TURBOGRAFX-16", "HuC6280 7.16 MHz + HuC6270 VDC")
            ConsoleSystem.TGCD -> Triple(Color(0xFF00E5FF), "SUPER CD-ROM2 SYSTEM", "HuC6280 + ADPCM + System Card")
            ConsoleSystem.SGFX -> Triple(Color(0xFFA855F7), "NEC SUPERGRAFX", "Dual HuC6270 + HuC6202 VPC")
            ConsoleSystem.TURBOEXPRESS -> Triple(Color(0xFF14B8A6), "NEC TURBOEXPRESS", "Active-Matrix Handheld HuCARD")
            ConsoleSystem.PCFX -> Triple(Color(0xFF818CF8), "NEC PC-FX 32-BIT", "V810 RISC + STORM JIT SUPERBLOCK")
            ConsoleSystem.PC6001, ConsoleSystem.PC6601 -> Triple(Color(0xFFF59E0B), system.fullName.uppercase(), "Z80A + MC6847 VDG + AY-3-8910")
            ConsoleSystem.PC8001, ConsoleSystem.PC8801 -> Triple(Color(0xFF10B981), system.fullName.uppercase(), "Z80H 8 MHz + YM2608 OPNA")
            ConsoleSystem.PC9801, ConsoleSystem.PC9821 -> Triple(Color(0xFF3B82F6), system.fullName.uppercase(), "IA32 / PEGC 256-Color + YM2608")
        }
    }

    LaunchedEffect(system, romTitle) {
        tiltAnim.animateTo(0f, animationSpec = tween(700, easing = FastOutSlowInEasing))
        progressAnim.animateTo(1f, animationSpec = tween(1050, easing = FastOutSlowInEasing))
        delay(120L)
        onBootFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF06070D), Color(0xFF0D1020), Color(0xFF06070D))))
            .clickable { onBootFinished() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xCC111528))
                .border(1.5.dp, accentColor.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(164.dp, 108.dp)
                    .graphicsLayer {
                        rotationY = tiltAnim.value
                        cameraDistance = 14f * density
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    drawRoundRect(
                        brush = Brush.linearGradient(listOf(Color(0xFF1E243C), Color(0xFF0F1324))),
                        topLeft = Offset(0f, 0f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(18f, 18f),
                    )
                    drawRoundRect(
                        color = accentColor.copy(alpha = glowPulse),
                        topLeft = Offset(2f, 2f),
                        size = Size(w - 4f, h - 4f),
                        cornerRadius = CornerRadius(18f, 18f),
                        style = Stroke(width = 3f),
                    )
                    if (system.isHuCardConsole && system != ConsoleSystem.TGCD) {
                        // HuCARD gold contact strips
                        for (i in 0 until 8) {
                            drawRoundRect(
                                color = Color(0xFFF59E0B).copy(alpha = 0.85f),
                                topLeft = Offset(w * 0.16f + i * (w * 0.09f), h * 0.76f),
                                size = Size(w * 0.055f, h * 0.14f),
                                cornerRadius = CornerRadius(3f, 3f),
                            )
                        }
                    } else if (system == ConsoleSystem.TGCD || system == ConsoleSystem.PCFX) {
                        // CD-ROM disc ring
                        drawCircle(
                            color = accentColor.copy(alpha = 0.55f * glowPulse),
                            radius = h * 0.34f,
                            center = Offset(w * 0.5f, h * 0.5f),
                            style = Stroke(width = 6f),
                        )
                        drawCircle(
                            color = Color(0xFF0B0E1A),
                            radius = h * 0.11f,
                            center = Offset(w * 0.5f, h * 0.5f),
                        )
                    } else {
                        // NEC PC Floppy / CRT phosphor scanframe
                        drawRoundRect(
                            color = accentColor.copy(alpha = 0.25f),
                            topLeft = Offset(w * 0.14f, h * 0.18f),
                            size = Size(w * 0.72f, h * 0.52f),
                            cornerRadius = CornerRadius(8f, 8f),
                        )
                    }
                }
                Text(
                    text = system.label,
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            Text(
                text = "STORM GRAFX",
                color = colors.green,
                fontFamily = WatermelonMono,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = hwBanner,
                color = Color.White,
                fontFamily = SpaceGrotesk,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = specLine,
                color = Color(0xFFCBD5E1),
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
            )
            Text(
                text = romTitle,
                color = accentColor,
                fontFamily = SpaceGrotesk,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )

            Spacer(Modifier.height(2.dp))
            LinearProgressIndicator(
                progress = progressAnim.value,
                color = accentColor,
                backgroundColor = Color(0xFF1F2937),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )

            Row(
                modifier = Modifier.fillMaxWidth().alpha(0.75f),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = BuildConfig.VERSION_NAME,
                    color = Color(0xFF94A3B8),
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                )
                Text(
                    text = stringResource(R.string.boot_tap_skip),
                    color = Color(0xFF94A3B8),
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                )
            }
        }
    }
}
