package com.stormgrafx.emulator.ui.emulator

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.UnifiedBackButton
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormIsLandscape
import com.stormgrafx.emulator.ui.common.bouncingClickable
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class GrafxQuickSlotModel(
    val slot: Int,
    val exists: Boolean,
    val lastModifiedMs: Long?,
    val thumbPath: String?,
)

@Composable
fun QuickSlotCarouselOverlay(
    rom: RomEntry,
    activeQuickSlot: Int,
    raHardcoreActive: Boolean,
    onHardcoreBlocked: (String) -> Unit,
    onSelectActiveSlot: (Int) -> Unit,
    onSaveToSlot: (Int) -> Unit,
    onLoadFromSlot: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    val firstSlotFocusRequester = remember { FocusRequester() }
    var refreshTick by remember { mutableIntStateOf(0) }

    val carouselSlots = remember(rom, refreshTick) {
        (1..10).map { slotNum ->
            val file = RomRepository.getStateFile(context, rom, slotNum)
            val thumb = RomRepository.getStateThumbFile(context, rom, slotNum)
            val exists = file.exists() && file.length() > 0L
            GrafxQuickSlotModel(
                slot = slotNum,
                exists = exists,
                lastModifiedMs = if (exists) file.lastModified() else null,
                thumbPath = if (thumb.exists() && thumb.length() > 0L) thumb.absolutePath else null,
            )
        }
    }

    val isLandscape = stormIsLandscape()
    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.85f else 0.70f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.ButtonB || event.key == Key.Back || event.key == Key.Escape)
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
                .fillMaxWidth(0.96f)
                .let { if (isLandscape) it.fillMaxHeight() else it }
                .stormHorizontalSafePadding()
                .navigationBarsPadding()
                .padding(vertical = if (isLandscape) 4.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = isLandscape)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { /* consume clicks inside modal */ }
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = if (isLandscape) 10.dp else 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.quick_slot_carousel_title),
                        color = colors.text,
                        fontFamily = Manrope,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.quick_slot_active_slot_header, activeQuickSlot.coerceIn(1, 10)),
                        color = colors.text2,
                        fontFamily = Manrope,
                        fontSize = 12.sp,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.surface2)
                        .border(1.dp, colors.line, CircleShape)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cancel),
                        tint = colors.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Horizontal Carousel of Slots 1..10
            // storm:media-carousel (horizontal media thumbnail shelf)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(carouselSlots, key = { it.slot }) { slot ->
                    val isActive = slot.slot == activeQuickSlot
                    val dateText = slot.lastModifiedMs?.let { dateFormat.format(Date(it)) }
                        ?: stringResource(R.string.empty_slot)

                    QuickSlotCard(
                        slot = slot,
                        isActive = isActive,
                        raHardcoreActive = raHardcoreActive,
                        dateText = dateText,
                        refreshTick = refreshTick,
                        focusRequester = if (slot.slot == carouselSlots.firstOrNull()?.slot) firstSlotFocusRequester else null,
                        onSelect = { onSelectActiveSlot(slot.slot) },
                        onSave = {
                            onSelectActiveSlot(slot.slot)
                            onSaveToSlot(slot.slot)
                            refreshTick++
                        },
                        onLoad = {
                            if (raHardcoreActive) {
                                onHardcoreBlocked(context.getString(R.string.ra_hardcore_blocked_load_state))
                            } else {
                                onSelectActiveSlot(slot.slot)
                                onLoadFromSlot(slot.slot)
                            }
                        },
                    )
                }
            }
            }
            Spacer(Modifier.height(if (isLandscape) 4.dp else 6.dp))
            UnifiedBackButton(onClick = onDismiss)
        }

        RequestInitialFocus(firstSlotFocusRequester)
    }
}

@Composable
private fun QuickSlotCard(
    slot: GrafxQuickSlotModel,
    isActive: Boolean,
    raHardcoreActive: Boolean,
    dateText: String,
    refreshTick: Int,
    focusRequester: FocusRequester?,
    onSelect: () -> Unit,
    onSave: () -> Unit,
    onLoad: () -> Unit,
) {
    val colors = watermelon
    val borderColor = if (isActive) colors.green else colors.line
    val cardBackground = if (isActive) colors.surface2 else colors.surface

    Column(
        modifier = Modifier
            .width(180.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(cardBackground)
            .border(if (isActive) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top slot label & active badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.quick_slot_slot_format, slot.slot),
                color = if (isActive) colors.green else colors.text,
                fontFamily = Manrope,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )

            if (isActive) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.greenDim)
                        .border(1.dp, colors.green, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.quick_slot_active_badge),
                        color = colors.green,
                        fontFamily = Manrope,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Screenshot Preview Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (colors.isDark) colors.bg else colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val thumbPath = slot.thumbPath
            val decodedThumb by produceState<ImageBitmap?>(initialValue = null, key1 = thumbPath, key2 = refreshTick) {
                value = if (thumbPath.isNullOrBlank()) {
                    null
                } else {
                    withContext(Dispatchers.IO) {
                        val thumbFile = File(thumbPath)
                        if (!thumbFile.exists() || thumbFile.length() <= 0L) return@withContext null
                        val opts = BitmapFactory.Options().apply {
                            inPreferredConfig = Bitmap.Config.RGB_565
                            inSampleSize = 2
                        }
                        BitmapFactory.decodeFile(thumbPath, opts)?.asImageBitmap()
                    }
                }
            }
            val bmp = decodedThumb
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text(
                    text = stringResource(R.string.empty_slot),
                    color = colors.text3,
                    fontFamily = Manrope,
                    fontSize = 11.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Date text
        Text(
            text = dateText,
            color = if (slot.exists) colors.text2 else colors.text3,
            fontFamily = Manrope,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Action Buttons Row: Select / Save / Load
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isActive) colors.greenDim else colors.surface2)
                    .border(1.dp, if (isActive) colors.green else colors.line, RoundedCornerShape(6.dp))
                    .bouncingClickable { onSelect() }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isActive) "✓" else stringResource(R.string.quick_slot_btn_select),
                    color = if (isActive) colors.green else colors.text,
                    fontFamily = Manrope,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green, RoundedCornerShape(6.dp))
                    .bouncingClickable { onSave() }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.quick_slot_btn_save),
                    color = colors.green,
                    fontFamily = Manrope,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }

            val loadEnabled = slot.exists
            val loadColor = when {
                !loadEnabled -> colors.text3
                raHardcoreActive -> Color(0xFFFACC15)
                else -> colors.text
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (loadEnabled) colors.surface3 else colors.surface2.copy(alpha = 0.4f))
                    .border(
                        1.dp,
                        when {
                            !loadEnabled -> colors.line.copy(alpha = 0.2f)
                            raHardcoreActive -> Color(0xFFFACC15).copy(alpha = 0.55f)
                            else -> colors.line
                        },
                        RoundedCornerShape(6.dp),
                    )
                    .bouncingClickable(enabled = loadEnabled) { onLoad() }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (raHardcoreActive && loadEnabled) "HC" else stringResource(R.string.quick_slot_btn_load),
                    color = loadColor,
                    fontFamily = Manrope,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}
