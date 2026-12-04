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
fun WatermelonSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = watermelon
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.green else colors.switchOff,
        animationSpec = tween(180),
        label = "switch_track",
    )
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 19.dp else 0.dp,
        animationSpec = tween(180),
        label = "switch_knob",
    )
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 25.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(trackColor)
            .let {
                if (onCheckedChange != null && enabled) {
                    it.clickable { onCheckedChange(!checked) }
                } else {
                    it
                }
            }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobOffset)
                .size(19.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
fun WatermelonSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Text(
        text = text.uppercase(),
        color = colors.text3,
        fontFamily = WatermelonMono,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = modifier.padding(start = 2.dp, top = 20.dp, bottom = 9.dp),
    )
}

@Composable
fun StormSettingsSectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Text(
        text = text,
        color = colors.accent,
        fontFamily = SpaceGrotesk,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp,
        modifier = modifier.padding(start = 2.dp, top = 20.dp, bottom = 9.dp),
    )
}

@Composable
fun WatermelonCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(15.dp)),
        content = content,
    )
}

@Composable
fun WatermelonRowSeparator() {
    val colors = watermelon
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
}

data class GamepadHint(val button: String?, val label: String)

@Composable
fun GamepadHintsFooter(
    hints: List<GamepadHint>,
    modifier: Modifier = Modifier,
    showTopBorder: Boolean = true,
) {
    val colors = watermelon
    Column(modifier = modifier.fillMaxWidth()) {
        if (showTopBorder) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            hints.forEach { hint ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hint.button == null) {
                        Icon(
                            imageVector = Icons.Filled.SportsEsports,
                            contentDescription = null,
                            tint = colors.text3,
                            modifier = Modifier.size(15.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(17.dp)
                                .border(1.5.dp, colors.text3, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = hint.button,
                                color = colors.text3,
                                fontSize = 9.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Text(
                        text = hint.label,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun stormTopSystemBarInsets(): WindowInsets =
    WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.statusBars)
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))

@Composable
fun stormBottomSystemBarInsets(): WindowInsets = WindowInsets.navigationBars

@Composable
fun stormHorizontalSafeInsets(): WindowInsets =
    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)

@Composable
fun stormAllSystemBarsInsets(): WindowInsets =
    stormTopSystemBarInsets()
        .union(stormBottomSystemBarInsets())
        .union(stormHorizontalSafeInsets())

fun Modifier.stormTopSystemBarPadding(): Modifier = composed {
    this.windowInsetsPadding(stormTopSystemBarInsets())
}

fun Modifier.stormBottomSystemBarPadding(): Modifier = composed {
    this.windowInsetsPadding(stormBottomSystemBarInsets())
}

fun Modifier.stormHorizontalSafePadding(): Modifier = composed {
    this.windowInsetsPadding(stormHorizontalSafeInsets())
}

fun Modifier.stormAllSystemBarsPadding(): Modifier = composed {
    this.windowInsetsPadding(stormAllSystemBarsInsets())
}

val StormBackButtonSize: Dp = 44.dp
val StormBackButtonIconSize: Dp = 20.dp
val StormBackButtonTopPadding: Dp = 12.dp
val StormBackButtonBottomPadding: Dp = 16.dp
val StormModalBackBarReservedHeight: Dp = StormBackButtonSize + StormBackButtonBottomPadding + 16.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StormDialogImmersiveEffect() {
    val view = LocalView.current
    val context = LocalContext.current
    val dialogWindow = (view.parent as? DialogWindowProvider)?.window
    val hostActivity = remember(context) { context.findComponentActivity() }
    val applyNow = {
        if (dialogWindow != null) {
            AppThemeManager.applyDialogImmersiveFullscreen(dialogWindow)
        } else {
            AppThemeManager.applyViewImmersiveFullscreen(view)
        }
    }

    SideEffect { applyNow() }

    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(imeVisible, dialogWindow, view) {
        if (!imeVisible) {
            applyNow()
            (dialogWindow?.decorView ?: view).post { applyNow() }
        }
    }

    DisposableEffect(view, dialogWindow, hostActivity) {
        val decor = dialogWindow?.decorView ?: view
        val runnable = Runnable { applyNow() }
        val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (hasFocus) {
                runnable.run()
                decor.post(runnable)
            }
        }
        runnable.run()
        decor.post(runnable)
        decor.postDelayed(runnable, 50L)
        decor.postDelayed(runnable, 180L)
        decor.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)
        onDispose {
            decor.removeCallbacks(runnable)
            if (decor.viewTreeObserver.isAlive) {
                decor.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
            }
            hostActivity?.let { activity ->
                AppThemeManager.applyImmersiveFullscreen(activity)
                activity.window?.decorView?.post {
                    AppThemeManager.applyImmersiveFullscreen(activity)
                }
            }
        }
    }
}

@Composable
fun StormPopupImmersiveEffect() {
    val view = LocalView.current
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findComponentActivity() }

    SideEffect { AppThemeManager.applyViewImmersiveFullscreen(view) }

    DisposableEffect(view, hostActivity) {
        val runnable = Runnable { AppThemeManager.applyViewImmersiveFullscreen(view) }
        runnable.run()
        view.post(runnable)
        onDispose {
            view.removeCallbacks(runnable)
            hostActivity?.let { activity ->
                AppThemeManager.applyImmersiveFullscreen(activity)
                activity.window?.decorView?.post {
                    AppThemeManager.applyImmersiveFullscreen(activity)
                }
            }
        }
    }
}

@Composable
fun UnifiedBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = StormBackButtonSize,
    iconSize: Dp = StormBackButtonIconSize,
) {
    val colors = watermelon
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.surface2)
            .border(1.5.dp, colors.green, CircleShape)
            .bouncingClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.back),
            tint = colors.text,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun StormBottomBackBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = watermelon.bg,
    showDivider: Boolean = false,
    applyNavigationBarPadding: Boolean = true,
    size: Dp = StormBackButtonSize,
    iconSize: Dp = StormBackButtonIconSize,
) {
    Column(modifier = modifier.fillMaxWidth().background(backgroundColor)) {
        if (showDivider) {
            WatermelonRowSeparator()
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .let { if (applyNavigationBarPadding) it.stormBottomSystemBarPadding() else it }
                .padding(top = StormBackButtonTopPadding, bottom = StormBackButtonBottomPadding),
            contentAlignment = Alignment.Center,
        ) {
            UnifiedBackButton(onClick = onBack, size = size, iconSize = iconSize)
        }
    }
}

@Composable
fun StormModalDialog(
    onDismissRequest: () -> Unit,
    showBottomBackButton: Boolean = true,
    maxWidth: Dp = 560.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = watermelon
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.72f else 0.54f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = if (showBottomBackButton) StormModalBackBarReservedHeight else StormBackButtonBottomPadding,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = maxWidth)
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    contentAlignment = Alignment.Center,
                    content = content,
                )
            }
            if (showBottomBackButton) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .stormHorizontalSafePadding()
                        .padding(bottom = StormBackButtonBottomPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    UnifiedBackButton(onClick = onDismissRequest)
                }
            }
        }
    }
}

fun Modifier.bouncingClickable(
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    hapticType: HapticFeedbackType = HapticFeedbackType.TextHandleMove,
    onClick: () -> Unit,
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val currentInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by currentInteractionSource.collectIsPressedAsState()
    val isFocused by currentInteractionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else if (isFocused) 1.02f else 1f,
        animationSpec = spring(
            stiffness = Spring.StiffnessMedium,
            dampingRatio = Spring.DampingRatioMediumBouncy,
        ),
        label = "bouncing_scale",
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = currentInteractionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                haptic.performHapticFeedback(hapticType)
                onClick()
            },
        )
}

data class StormChoiceOption(
    val title: String,
    val subtitle: String? = null,
    val enabled: Boolean = true,
    val swatchColor: Color? = null,
)

@Composable
fun StormPreferenceCardRow(
    title: String,
    summary: String? = null,
    valuePill: String? = null,
    leadingIcon: ImageVector? = null,
    accentBorder: Color? = null,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val borderCol = accentBorder ?: colors.line
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surface2)
            .border(1.dp, borderCol, RoundedCornerShape(13.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.surface3)
                    .border(1.dp, colors.line, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (!summary.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    color = colors.text2,
                    fontSize = 12.5.sp,
                )
            }
        }
        if (!valuePill.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = valuePill,
                    color = colors.green,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showChevron) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = colors.text2,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun StormSettingsChoiceDialog(
    title: String,
    subtitle: String? = null,
    icon: ImageVector = Icons.Filled.Tune,
    options: List<StormChoiceOption>,
    selectedIndex: Int,
    dismissOnSelect: Boolean = true,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = title,
        subtitle = subtitle,
        icon = icon,
        maxWidth = 760.dp,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEachIndexed { idx, opt ->
                val selected = idx == selectedIndex
                val shape = RoundedCornerShape(12.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .alpha(if (opt.enabled) 1f else 0.45f)
                        .clip(shape)
                        .background(if (selected) colors.greenDim else colors.surface2)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) colors.green.copy(alpha = 0.75f) else colors.line,
                            shape = shape,
                        )
                        .clickable(enabled = opt.enabled) {
                            onSelect(idx)
                            if (dismissOnSelect) onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (opt.swatchColor != null) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(opt.swatchColor)
                                .border(1.dp, colors.line, CircleShape),
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = opt.title,
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            softWrap = true,
                        )
                        if (!opt.subtitle.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = opt.subtitle,
                                color = colors.text2,
                                fontSize = 11.5.sp,
                            )
                        }
                    }
                    if (selected) {
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StormDsSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.green.copy(alpha = 0.45f) else colors.switchOff,
        animationSpec = tween(180),
        label = "ds_switch_track",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colors.green else colors.text3,
        animationSpec = tween(180),
        label = "ds_switch_thumb",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 0.dp,
        animationSpec = tween(180),
        label = "ds_switch_offset",
    )
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 22.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .let { base ->
                if (onCheckedChange != null && enabled) {
                    base.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onCheckedChange(!checked) }
                } else {
                    base
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(trackColor),
        )
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

@Composable
fun StormDsPreferenceCategory(
    title: String,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Text(
        text = title.uppercase(),
        color = colors.green,
        fontFamily = SpaceGrotesk,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.0.sp,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
fun StormDsPreferenceCard(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    enabled: Boolean = true,
    horizontalPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(13.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val bgColor = if (isFocused || isPressed) colors.surface3 else colors.surface2
    val borderWidth = if (isFocused) 2.dp else 1.dp
    val borderColor = if (isFocused) colors.green else colors.line
    val contentAlpha = if (enabled) 1f else 0.38f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .clip(shape)
                .background(bgColor)
                .border(borderWidth, borderColor, shape)
                .let { base ->
                    if (onClick != null) {
                        base.clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            enabled = enabled,
                            onClick = onClick,
                        )
                    } else {
                        base
                    }
                }
                .padding(start = 15.dp, end = 12.dp, top = 11.dp, bottom = 11.dp)
                .alpha(contentAlpha),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint ?: colors.green,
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
            if (trailing != null) {
                Spacer(Modifier.width(10.dp))
                trailing()
            }
        }
    }
}

@Composable
fun StormDsSwitchPreferenceCard(
    title: String,
    summary: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    enabled: Boolean = true,
    horizontalPadding: Dp = 16.dp,
) {
    StormDsPreferenceCard(
        title = title,
        summary = summary,
        icon = icon,
        iconTint = iconTint,
        enabled = enabled,
        horizontalPadding = horizontalPadding,
        onClick = { onCheckedChange(!checked) },
        trailing = {
            StormDsSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
            )
        },
    )
}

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
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = watermelon
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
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
                    .stormTopSystemBarPadding()
                    .stormBottomSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(bottom = 16.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .fillMaxHeight(maxHeightFraction)
                        .padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surface)
                        .border(1.2.dp, colors.line, RoundedCornerShape(20.dp)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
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
                                    Spacer(Modifier.height(4.dp))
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
                    UnifiedBackButton(onClick = onDismiss)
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

@Composable
fun StormDirectoryManagementDialog(
    directories: List<String>,
    onRemoveDirectory: (String) -> Unit,
    onAddDirectory: (android.net.Uri?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val internalStorageLabel = stringResource(R.string.set_storage_internal)
    val sdStorageLabel = stringResource(R.string.set_storage_sd)

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.rom_folders_section),
        subtitle = if (directories.isEmpty()) {
            stringResource(R.string.rom_folders_empty)
        } else {
            stringResource(R.string.rom_folders_count_fmt, directories.size)
        },
        icon = Icons.Filled.Folder,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            if (directories.isEmpty()) {
                Text(
                    text = stringResource(R.string.rom_folders_empty),
                    color = colors.text2,
                    fontFamily = Manrope,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                directories.forEach { uriStr ->
                    val (folderTitle, folderSubtitle) = remember(uriStr, internalStorageLabel, sdStorageLabel) {
                        formatSafFolderLabel(uriStr, internalStorageLabel, sdStorageLabel)
                    }
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .clip(shape)
                            .background(colors.surface2)
                            .border(1.dp, colors.line, shape)
                            .clickable { onRemoveDirectory(uriStr) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folderTitle,
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                softWrap = true,
                            )
                            if (folderSubtitle != folderTitle) {
                                Text(
                                    text = folderSubtitle,
                                    color = colors.text2,
                                    fontFamily = Manrope,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.remove_rom_folder),
                            tint = colors.red,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.green)
                    .clickable {
                        onDismiss()
                        val initialUri = directories.firstOrNull()?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
                        onAddDirectory(initialUri)
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.add_rom_folder),
                    color = colors.bg,
                    fontFamily = SpaceGrotesk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

