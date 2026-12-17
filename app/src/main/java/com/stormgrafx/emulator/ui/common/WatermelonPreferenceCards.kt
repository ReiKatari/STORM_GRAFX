package com.stormgrafx.emulator.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import android.view.ViewTreeObserver
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.findComponentActivity
import com.stormgrafx.emulator.ui.theme.watermelon


@Composable
fun StormDsSeekBarPreferenceCard(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChangeFinished: (Float) -> Unit,
    formatValue: (Float) -> String = { it.toInt().toString() },
    steps: Int = 0,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    horizontalPadding: Dp = 16.dp,
    summary: String? = null,
) {
    val colors = watermelon
    var showDialog by remember { mutableStateOf(false) }
    var inlineSliderValue by remember(value) {
        mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive))
    }
    val shape = RoundedCornerShape(13.dp)
    val contentAlpha = if (enabled) 1f else 0.38f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 4.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface2)
                .border(1.dp, colors.line, shape)
                .clickable(enabled = enabled) { showDialog = true }
                .padding(start = 15.dp, end = 12.dp, top = 10.dp, bottom = 8.dp)
                .alpha(contentAlpha),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.green,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!summary.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = summary,
                            color = colors.text2,
                            fontFamily = Manrope,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
            ) {
                Slider(
                    value = inlineSliderValue,
                    onValueChange = { inlineSliderValue = it },
                    onValueChangeFinished = {
                        if (enabled) onValueChangeFinished(inlineSliderValue)
                    },
                    valueRange = valueRange,
                    steps = steps,
                    enabled = enabled,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.green,
                        activeTrackColor = colors.green,
                        inactiveTrackColor = colors.switchOff,
                    ),
                    modifier = Modifier.weight(1f).height(28.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = formatValue(inlineSliderValue),
                    color = colors.text2,
                    fontFamily = WatermelonMono,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                )
            }
        }
    }

    if (showDialog) {
        var sliderValue by remember(value) {
            mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive))
        }
        val onAccentColor = if (colors.green.luminance() > 0.5f) Color(0xFF0A0A0F) else Color.White
        StormDsDialogScaffold(
            onDismiss = { showDialog = false },
            title = title,
            subtitle = valueText,
            icon = icon ?: Icons.Filled.Tune,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = formatValue(sliderValue),
                    color = colors.green,
                    fontFamily = SpaceGrotesk,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    valueRange = valueRange,
                    steps = steps,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.green,
                        activeTrackColor = colors.green,
                        inactiveTrackColor = colors.line,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .clickable {
                            inlineSliderValue = sliderValue
                            onValueChangeFinished(sliderValue)
                            showDialog = false
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.ok),
                        color = onAccentColor,
                        fontFamily = SpaceGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
fun StormDsDialogScaffold(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    maxWidth: Dp = 760.dp,
    maxHeightFraction: Float = 0.85f,
    showBottomBackButton: Boolean = true,
    fullScreen: Boolean = false,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = watermelon
    val isLandscape = stormIsLandscape()
    val backVerticalPad = if (isLandscape) StormBackButtonLandscapeVerticalPadding else StormBackButtonBottomPadding
    val fullScreenReservedBottom = if (showBottomBackButton) {
        if (isLandscape) StormBackButtonLandscapeSize + backVerticalPad * 2 else StormModalBackBarReservedHeight
    } else {
        0.dp
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
        if (fullScreen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bg)
                    .stormTopSystemBarPadding()
                    .stormBottomSystemBarPadding()
                    .stormHorizontalSafePadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = fullScreenReservedBottom),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = if (isLandscape) 6.dp else 10.dp,
                                bottom = if (isLandscape) 6.dp else 8.dp,
                            ),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface2)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon ?: Icons.Filled.Tune,
                                contentDescription = null,
                                tint = iconTint ?: colors.green,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Bold,
                                softWrap = true,
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = subtitle,
                                    color = colors.text2,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    softWrap = true,
                                )
                            }
                        }
                        if (headerAction != null) {
                            Spacer(Modifier.width(8.dp))
                            headerAction()
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.line),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        content = content,
                    )
                }
                if (showBottomBackButton) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(top = backVerticalPad, bottom = backVerticalPad),
                        contentAlignment = Alignment.Center,
                    ) {
                        UnifiedBackButton(onClick = onDismiss)
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (colors.isDark) 0.82f else 0.65f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .widthIn(max = maxWidth)
                        .fillMaxWidth()
                        .let { if (isLandscape) it.fillMaxHeight() else it }
                        .stormTopSystemBarPadding()
                        .stormBottomSystemBarPadding()
                        .stormHorizontalSafePadding()
                        .padding(
                            top = if (isLandscape) 4.dp else 0.dp,
                            bottom = backVerticalPad,
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = isLandscape)
                            .let { if (isLandscape) it else it.fillMaxHeight(maxHeightFraction) }
                            .padding(
                                start = if (isLandscape) 12.dp else 14.dp,
                                end = if (isLandscape) 12.dp else 14.dp,
                                top = if (isLandscape) 4.dp else 12.dp,
                                bottom = if (isLandscape) 4.dp else 6.dp,
                            )
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surface)
                            .border(1.2.dp, colors.line, RoundedCornerShape(20.dp)),
                    ) {
                        Column(
                            modifier = if (isLandscape) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = if (isLandscape) 8.dp else 12.dp,
                                        bottom = if (isLandscape) 8.dp else 10.dp,
                                    ),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surface2)
                                        .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = icon ?: Icons.Filled.Tune,
                                        contentDescription = null,
                                        tint = iconTint ?: colors.green,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        color = colors.text,
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 16.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        softWrap = true,
                                    )
                                    if (!subtitle.isNullOrBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = subtitle,
                                            color = colors.text2,
                                            fontFamily = SpaceGrotesk,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            softWrap = true,
                                        )
                                    }
                                }
                                if (headerAction != null) {
                                    Spacer(Modifier.width(8.dp))
                                    headerAction()
                                }
                            }

                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(colors.line),
                            )

                            content()
                        }
                    }

                    if (showBottomBackButton) {
                        Box(
                            modifier = Modifier.padding(top = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            UnifiedBackButton(onClick = onDismiss)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StormDsHomePreferenceCard(
    title: String,
    summary: String? = null,
    icon: ImageVector,
    horizontalPadding: Dp = 16.dp,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(13.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val bgColor = if (isFocused || isPressed) colors.surface3 else colors.surface2
    val borderWidth = if (isFocused) 2.dp else 1.dp
    val borderColor = if (isFocused) colors.green else colors.line

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 5.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .clip(shape)
                .background(bgColor)
                .border(borderWidth, borderColor, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                )
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, end = 8.dp),
            ) {
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!summary.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = summary,
                        color = colors.text2,
                        fontFamily = Manrope,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = colors.text2,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

fun formatSafFolderLabel(
    uriString: String,
    internalLabel: String,
    sdLabel: String,
): Pair<String, String> {
    val decoded = android.net.Uri.decode(uriString)
    val afterTree = decoded.substringAfter("/tree/", decoded).substringBefore("/document/")
    val colonIdx = afterTree.indexOf(':')
    if (colonIdx >= 0) {
        val volume = afterTree.substring(0, colonIdx)
        val relPath = afterTree.substring(colonIdx + 1).trim('/')
        val storageLabel = if (volume.equals("primary", ignoreCase = true)) internalLabel else sdLabel
        if (relPath.isEmpty()) {
            return storageLabel to storageLabel
        }
        val segments = relPath.split('/').filter { it.isNotBlank() }
        val title = segments.lastOrNull() ?: storageLabel
        val fullPath = (listOf(storageLabel) + segments).joinToString(" / ")
        return title to fullPath
    }
    val fallback = afterTree.substringAfterLast('/').ifBlank { decoded }
    return fallback to afterTree
}
