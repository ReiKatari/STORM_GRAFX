package com.stormgrafx.emulator.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon

@DrawableRes
fun consoleSystemIconRes(system: ConsoleSystem?): Int = when (system) {
    null -> R.drawable.ic_plat_all
    ConsoleSystem.TG16 -> R.drawable.ic_plat_tg16
    ConsoleSystem.PC_ENGINE -> R.drawable.ic_plat_pc_engine
    ConsoleSystem.TURBOEXPRESS -> R.drawable.ic_plat_turboexpress
    ConsoleSystem.TGCD -> R.drawable.ic_plat_tgcd
    ConsoleSystem.PC_ENGINE_CD -> R.drawable.ic_plat_pce_cd
    ConsoleSystem.SGFX -> R.drawable.ic_plat_supergrafx
    ConsoleSystem.PCFX -> R.drawable.ic_plat_pcfx
    ConsoleSystem.PC6001 -> R.drawable.ic_plat_pc6001
    ConsoleSystem.PC6601 -> R.drawable.ic_plat_pc6601
    ConsoleSystem.PC8001 -> R.drawable.ic_plat_pc8001
    ConsoleSystem.PC8801 -> R.drawable.ic_plat_pc8801
    ConsoleSystem.PC9801 -> R.drawable.ic_plat_pc9801
    ConsoleSystem.PC9821 -> R.drawable.ic_plat_pc9821
}

data class StormDropdownOption<T>(
    val key: T,
    val label: String,
    @DrawableRes val iconRes: Int? = null,
    val vectorIcon: ImageVector? = null,
    val countBadge: String? = null,
)

@Composable
fun StormPlatformDropdown(
    selectedSystem: ConsoleSystem,
    onSelectSystem: (ConsoleSystem) -> Unit,
    modifier: Modifier = Modifier,
    systems: List<ConsoleSystem> = ConsoleSystem.entries,
    counts: Map<ConsoleSystem, Int>? = null,
    prefixLabel: String? = null,
) {
    val options = remember(systems, counts) {
        systems.map { sys ->
            StormDropdownOption(
                key = sys,
                label = sys.fullName,
                iconRes = consoleSystemIconRes(sys),
                countBadge = counts?.get(sys)?.toString(),
            )
        }
    }
    val selectedOption = options.firstOrNull { it.key == selectedSystem } ?: options.first()
    val triggerText = if (prefixLabel.isNullOrBlank()) {
        selectedOption.label
    } else {
        "$prefixLabel: ${selectedOption.label}"
    }
    StormIconDropdown(
        selectedKey = selectedSystem,
        options = options,
        triggerLabel = triggerText,
        triggerIconRes = selectedOption.iconRes,
        triggerCountBadge = selectedOption.countBadge,
        highlighted = false,
        onSelect = onSelectSystem,
        modifier = modifier,
    )
}

@Composable
fun <T> StormIconDropdown(
    selectedKey: T,
    options: List<StormDropdownOption<T>>,
    triggerLabel: String,
    @DrawableRes triggerIconRes: Int? = null,
    triggerVectorIcon: ImageVector? = null,
    triggerCountBadge: String? = null,
    highlighted: Boolean = false,
    accentColor: Color = Color(AppThemeManager.getAccentColor()),
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val shape = RoundedCornerShape(12.dp)
    val bgColor = when {
        highlighted -> accentColor.copy(alpha = if (colors.isDark) 0.16f else 0.14f)
        isHovered -> colors.surface3
        colors.isDark -> colors.surface2
        else -> colors.surface3
    }
    val borderColor = when {
        isFocused -> Color(0xFF00E5FF)
        isHovered -> Color(0x6600E5FF)
        highlighted -> accentColor
        else -> colors.line
    }
    val borderWidth = when {
        isFocused -> 2.dp
        isHovered -> 1.5.dp
        highlighted -> 1.25.dp
        else -> 1.dp
    }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(shape)
                .background(bgColor)
                .border(borderWidth, borderColor, shape)
                .hoverable(interactionSource = interactionSource)
                .clickable(interactionSource = interactionSource, indication = null) { expanded = true }
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (triggerIconRes != null) {
                Image(
                    painter = painterResource(triggerIconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
                Spacer(Modifier.width(8.dp))
            } else if (triggerVectorIcon != null) {
                Icon(
                    imageVector = triggerVectorIcon,
                    contentDescription = null,
                    tint = if (highlighted) accentColor else colors.green,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = triggerLabel,
                color = if (highlighted) accentColor else colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 6.dp),
            )
            if (!triggerCountBadge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface3)
                        .border(0.8.dp, colors.line, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = triggerCountBadge,
                        color = if (highlighted) accentColor else colors.text2,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = if (highlighted) accentColor else colors.text2,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = if (expanded) 180f else 0f },
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(colors.surface)
                .heightIn(max = 380.dp),
        ) {
            StormPopupImmersiveEffect()
            options.forEach { opt ->
                val isSelected = opt.key == selectedKey
                DropdownMenuItem(
                    onClick = {
                        expanded = false
                        onSelect(opt.key)
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (opt.iconRes != null) {
                            Image(
                                painter = painterResource(opt.iconRes),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                            Spacer(Modifier.width(9.dp))
                        } else if (opt.vectorIcon != null) {
                            Icon(
                                imageVector = opt.vectorIcon,
                                contentDescription = null,
                                tint = if (isSelected) accentColor else colors.text2,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(9.dp))
                        }
                        Text(
                            text = opt.label,
                            color = if (isSelected) accentColor else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (!opt.countBadge.isNullOrBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.surface2)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = opt.countBadge,
                                    color = if (isSelected) accentColor else colors.text2,
                                    fontFamily = WatermelonMono,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        if (isSelected) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
