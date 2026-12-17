package com.stormgrafx.emulator.ui.emulator

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.common.UnifiedBackButton
import com.stormgrafx.emulator.ui.common.bouncingClickable
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormIsLandscape
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.watermelon

@Composable
fun PauseCustomizerDialog(
    availableOptions: List<GrafxPauseMenuOption>,
    store: PauseMenuCustomizationStore,
    isExtendedEnabled: Boolean = false,
    onDismiss: () -> Unit,
    onApplied: () -> Unit,
) {
    val colors = watermelon

    val initialOrder = remember(availableOptions) {
        val customOrder = store.getCustomOrder()
        val orderMap = customOrder.mapIndexed { index, name -> name to index }.toMap()
        if (customOrder.isNotEmpty()) {
            availableOptions.sortedWith { a, b ->
                val idxA = orderMap[a.name] ?: orderMap[a.key] ?: Int.MAX_VALUE
                val idxB = orderMap[b.name] ?: orderMap[b.key] ?: Int.MAX_VALUE
                if (idxA != idxB) idxA.compareTo(idxB)
                else availableOptions.indexOf(a).compareTo(availableOptions.indexOf(b))
            }
        } else {
            availableOptions.toList()
        }
    }

    var currentOptions by remember { mutableStateOf(initialOrder) }
    var hiddenItems by remember { mutableStateOf(store.getHiddenItems()) }
    var pinnedItems by remember { mutableStateOf(store.getIndividuallyPinned()) }
    var pendingReset by remember { mutableStateOf(false) }
    val doneFocusRequester = remember { FocusRequester() }

    fun persistCurrentState() {
        store.saveCustomOrder(currentOptions.map { it.name })
        store.saveHiddenItems(hiddenItems)
        store.saveIndividuallyPinned(pinnedItems)
        onApplied()
    }

    fun setOptionVisible(option: GrafxPauseMenuOption, targetChecked: Boolean) {
        if (store.isProtectedOption(option)) return
        val optName = option.name
        val isExt = store.isExtendedOption(option)
        pendingReset = false
        if (isExt) {
            if (targetChecked) {
                hiddenItems = hiddenItems - optName - option.key
                if (!isExtendedEnabled) {
                    pinnedItems = pinnedItems + optName
                }
            } else {
                pinnedItems = pinnedItems - optName - option.key
                if (isExtendedEnabled) {
                    hiddenItems = hiddenItems + optName
                }
            }
        } else {
            hiddenItems = if (targetChecked) {
                hiddenItems - optName - option.key
            } else {
                hiddenItems + optName
            }
        }
        persistCurrentState()
    }

    val isLandscape = stormIsLandscape()
    BackHandler { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.85f else 0.65f))
            .focusProperties { canFocus = false }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.Escape || event.key == Key.Back || event.key == Key.ButtonB)
                ) {
                    onDismiss()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .let { if (isLandscape) it.fillMaxHeight() else it }
                .stormHorizontalSafePadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = if (isLandscape) 4.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = isLandscape)
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(22.dp))
                    .focusProperties { canFocus = false }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { /* consume clicks */ }
                    .padding(
                        top = if (isLandscape) 10.dp else 16.dp,
                        bottom = if (isLandscape) 10.dp else 14.dp,
                        start = 16.dp,
                        end = 16.dp,
                    ),
            ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.v792_pause_customizer_title),
                            color = colors.text,
                            fontFamily = Manrope,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.v792_pause_customizer_subtitle),
                            color = colors.text2,
                            fontFamily = Manrope,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cancel),
                        tint = colors.text2,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Scrollable list of items
            LazyColumn(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(
                    items = currentOptions,
                    key = { _, item -> item.name },
                ) { index, option ->
                    val optName = option.name
                    val isProtected = store.isProtectedOption(option)
                    val isExtended = store.isExtendedOption(option)
                    val isVisible = store.isOptionVisible(option, isExtendedEnabled, hiddenItems, pinnedItems)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable(enabled = !isProtected) { setOptionVisible(option, !isVisible) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Position index badge
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.surface3),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${index + 1}",
                                color = colors.text2,
                                fontFamily = Manrope,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        // Option icon
                        Icon(
                            imageVector = pauseOptionIcon(option),
                            contentDescription = null,
                            tint = if (isVisible) colors.green else colors.text3,
                            modifier = Modifier.size(18.dp),
                        )

                        Spacer(Modifier.width(10.dp))

                        // Option name and category badge
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(option.textResource),
                                color = if (isVisible) colors.text else colors.text3,
                                fontFamily = Manrope,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isExtended) colors.surface3 else colors.greenDim)
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = when {
                                            isProtected -> stringResource(R.string.v792_pause_settings_protected)
                                            isExtended -> stringResource(R.string.v792_pause_badge_extended)
                                            else -> stringResource(R.string.v792_pause_badge_standard)
                                        },
                                        color = if (isProtected || !isExtended) colors.green else colors.text2,
                                        fontFamily = Manrope,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        // Reorder buttons (Move Up / Down)
                        IconButton(
                            onClick = {
                                if (index > 0) {
                                    val list = currentOptions.toMutableList()
                                    val temp = list[index]
                                    list[index] = list[index - 1]
                                    list[index - 1] = temp
                                    currentOptions = list
                                    pendingReset = false
                                    persistCurrentState()
                                }
                            },
                            enabled = index > 0,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowUp,
                                contentDescription = stringResource(R.string.v792_pause_move_up),
                                tint = if (index > 0) colors.text else colors.text3.copy(alpha = 0.4f),
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                if (index < currentOptions.size - 1) {
                                    val list = currentOptions.toMutableList()
                                    val temp = list[index]
                                    list[index] = list[index + 1]
                                    list[index + 1] = temp
                                    currentOptions = list
                                    pendingReset = false
                                    persistCurrentState()
                                }
                            },
                            enabled = index < currentOptions.size - 1,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.v792_pause_move_down),
                                tint = if (index < currentOptions.size - 1) colors.text else colors.text3.copy(alpha = 0.4f),
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Spacer(Modifier.width(4.dp))

                        // Visibility / Pin switch
                        Switch(
                            checked = isVisible,
                            enabled = !isProtected,
                            onCheckedChange = { checked -> setOptionVisible(option, checked) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.green,
                                checkedTrackColor = colors.greenDim,
                                uncheckedThumbColor = colors.surface3,
                                uncheckedTrackColor = colors.line,
                                disabledCheckedThumbColor = colors.green.copy(alpha = 0.6f),
                                disabledCheckedTrackColor = colors.greenDim.copy(alpha = 0.6f),
                            ),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Footer action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .bouncingClickable {
                            pendingReset = true
                            currentOptions = availableOptions.toList()
                            hiddenItems = emptySet()
                            pinnedItems = emptySet()
                            store.resetToDefaults()
                            onApplied()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            tint = colors.text2,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.v792_pause_reset_defaults),
                            color = colors.text,
                            fontFamily = Manrope,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .focusRequester(doneFocusRequester)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .bouncingClickable {
                            if (pendingReset && hiddenItems.isEmpty() && pinnedItems.isEmpty() && currentOptions == availableOptions) {
                                store.resetToDefaults()
                            } else {
                                val orderNames = currentOptions.map { it.name }
                                store.saveCustomOrder(orderNames)
                                store.saveHiddenItems(hiddenItems)
                                store.saveIndividuallyPinned(pinnedItems)
                            }
                            onApplied()
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.v792_pause_done),
                        color = Color.Black,
                        fontFamily = Manrope,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            }
            Spacer(Modifier.height(if (isLandscape) 4.dp else 6.dp))
            UnifiedBackButton(onClick = onDismiss)
        }

        RequestInitialFocus(doneFocusRequester)
    }
}
