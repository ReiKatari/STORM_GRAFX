package com.stormgrafx.emulator.ui.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Icon
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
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
import com.stormgrafx.emulator.ui.common.StormModalDialog
import com.stormgrafx.emulator.ui.common.WatermelonMark
import com.stormgrafx.emulator.ui.common.WatermelonRowSeparator
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun ScanningLibraryCard() {
    val colors = watermelon
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface.copy(alpha = 0.88f))
                .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            androidx.compose.material.CircularProgressIndicator(
                color = colors.green,
                strokeWidth = 3.dp,
                modifier = Modifier.size(30.dp),
            )
            Text(
                text = stringResource(R.string.scanning_library),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun ConfiguredFolderEmptyCard(
    onRefresh: () -> Unit,
    onAddFolder: () -> Unit,
) {
    val colors = watermelon
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface.copy(alpha = 0.88f))
                .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            Text(
                text = stringResource(R.string.no_roms_found),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .clickable(onClick = onRefresh)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.refresh_library),
                        color = Color(0xFF05060A),
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .clickable(onClick = onAddFolder)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.add_rom_folder),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
internal fun EmptyLibraryOnboarding(
    isScanning: Boolean,
    onAddFolder: () -> Unit,
    onAddVolumePath: (String) -> Unit = {},
    onOpenSingleFile: () -> Unit,
    onOpenCatalog: () -> Unit,
) {
    if (isScanning) {
        ScanningLibraryCard()
        return
    }
    val colors = watermelon
    Box(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface.copy(alpha = 0.88f))
                .border(1.dp, colors.line, RoundedCornerShape(22.dp))
                .padding(horizontal = 22.dp, vertical = 24.dp),
        ) {
            WatermelonMark(height = 54.dp)
            Text(
                text = stringResource(R.string.empty_library_title),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.empty_library_desc),
                color = colors.text2,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .clickable(onClick = onAddFolder)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.add_rom_folder),
                        color = Color(0xFF05060A),
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenSingleFile)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.open_rom_file),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.green.copy(alpha = 0.14f))
                    .border(1.dp, colors.green.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenCatalog)
                    .padding(horizontal = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = colors.green, modifier = Modifier.size(17.dp))
                    Text(
                        text = stringResource(R.string.sgw_open_catalog_cta),
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val volumes = remember { com.stormgrafx.emulator.data.RemovableStorageHelper.listStorageVolumes(ctx, forceRefresh = true) }
            val volumeTreeLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
            ) { res ->
                val uri = res.data?.data
                if (res.resultCode == android.app.Activity.RESULT_OK && uri != null) {
                    com.stormgrafx.emulator.data.RemovableStorageHelper.takePersistableUriPermissionSafe(ctx.contentResolver, uri)
                    onAddVolumePath(uri.toString())
                }
            }
            if (volumes.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.storage_volumes_title),
                    color = colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    volumes.take(3).forEach { vol ->
                        val hasSaf = vol.openTreeIntent != null || vol.rootTreeUri != null
                        val p = vol.path
                        if (hasSaf || !p.isNullOrBlank()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surface2)
                                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (hasSaf) {
                                            val treeIntent = com.stormgrafx.emulator.data.RemovableStorageHelper
                                                .buildOpenDocumentTreeIntent(vol.rootTreeUri, vol.openTreeIntent)
                                            runCatching { volumeTreeLauncher.launch(treeIntent) }
                                                .onFailure { if (!p.isNullOrBlank()) onAddVolumePath(p) }
                                        } else if (!p.isNullOrBlank()) {
                                            onAddVolumePath(p)
                                        }
                                    }
                                    .padding(horizontal = 8.dp),
                            ) {
                                Text(
                                    text = vol.label,
                                    color = colors.text,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AlphabetIndexBar(
    alphabetIndex: Map<Char, Int>,
    activeLetter: Char?,
    onLetterTouched: (entriesIdx: Int, letter: Char) -> Unit,
    onHoverCharChanged: (Char?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (alphabetIndex.isEmpty()) return
    val colors = watermelon
    val letters = remember(alphabetIndex) { alphabetIndex.keys.toList() }
    val totalItems = letters.size

    var hoverChar by remember { mutableStateOf<Char?>(null) }
    var isTouching by remember { mutableStateOf(false) }
    var barHeightPx by remember { mutableIntStateOf(0) }

    fun updateHover(ch: Char?) {
        if (hoverChar != ch) {
            hoverChar = ch
            onHoverCharChanged(ch)
        }
    }

    fun handleDrag(yPx: Float) {
        if (barHeightPx <= 0 || totalItems == 0) return
        val itemHeight = barHeightPx.toFloat() / totalItems
        val rawIndex = (yPx / itemHeight).toInt()
        val clamped = rawIndex.coerceIn(0, totalItems - 1)
        val ch = letters.getOrNull(clamped) ?: return
        if (ch != hoverChar) {
            updateHover(ch)
            alphabetIndex[ch]?.let { idx -> onLetterTouched(idx, ch) }
        }
    }

    Box(
        modifier = modifier
            .width(28.dp)
            .fillMaxHeight()
            .focusProperties { canFocus = false }
            .onSizeChanged { barHeightPx = it.height }
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isTouching = true
                    handleDrag(down.position.y)
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        handleDrag(change.position.y)
                        change.consume()
                    }
                    isTouching = false
                    updateHover(null)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEach { ch ->
                val isHovered = hoverChar == ch
                val highlighted = isHovered || (hoverChar == null && !isTouching && activeLetter == ch)
                val scale by animateFloatAsState(
                    targetValue = if (isHovered) 1.7f else if (highlighted) 1.15f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "letter_scale",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .focusProperties { canFocus = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ch.toString(),
                        modifier = Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        },
                        fontFamily = WatermelonMono,
                        fontSize = 8.5.sp,
                        lineHeight = 11.sp,
                        color = if (highlighted) colors.green else colors.text3,
                        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

internal fun normalizeIndexBucketChar(title: String): Char {
    val trimmed = title.trimStart()
    if (trimmed.isEmpty()) return '#'
    val firstChar = trimmed[0]
    if (firstChar in '0'..'9') return firstChar
    if (firstChar == 'Ё' || firstChar == 'ё') return 'Е'
    if (firstChar in 'А'..'Я' || firstChar in 'а'..'я') return firstChar.uppercaseChar()

    val decomposed = Normalizer.normalize(firstChar.toString(), Normalizer.Form.NFKD)
        .replace(Regex("""\p{M}+"""), "")
    val base = decomposed.firstOrNull()?.uppercaseChar() ?: return '#'
    return when {
        base in '0'..'9' -> base
        base in 'A'..'Z' -> base
        base == 'Ё' -> 'Е'
        base in 'А'..'Я' -> base
        base.isLetter() -> base
        else -> '#'
    }
}

internal fun bucketOrderKey(ch: Char): Int = when {
    ch == '#' -> 0
    ch in '0'..'9' -> 100 + (ch - '0')
    ch in 'A'..'Z' -> 200 + (ch - 'A')
    ch in 'А'..'Я' -> 300 + (ch - 'А')
    else -> 400 + ch.code
}

internal fun buildAlphabetIndex(titles: List<String>, ascending: Boolean = true): LinkedHashMap<Char, Int> {
    val firstIndexByChar = HashMap<Char, Int>()
    titles.forEachIndexed { idx, title ->
        val ch = normalizeIndexBucketChar(title)
        if (!firstIndexByChar.containsKey(ch)) {
            firstIndexByChar[ch] = idx
        }
    }
    val sortedKeys = firstIndexByChar.keys.sortedBy(::bucketOrderKey).let {
        if (ascending) it else it.reversed()
    }
    val ordered = LinkedHashMap<Char, Int>(sortedKeys.size)
    sortedKeys.forEach { ch -> ordered[ch] = firstIndexByChar.getValue(ch) }
    return ordered
}

internal fun letterForIndex(alphabetIndex: Map<Char, Int>, currentIndex: Int): Char? {
    if (alphabetIndex.isEmpty()) return null
    val firstLetter = alphabetIndex.keys.firstOrNull() ?: '#'
    val firstIndex = alphabetIndex.values.firstOrNull() ?: 0
    if (currentIndex <= firstIndex) return firstLetter

    var match: Char? = null
    var matchIndex = -1
    alphabetIndex.forEach { (letter, startIndex) ->
        if (startIndex <= currentIndex && startIndex > matchIndex) {
            match = letter
            matchIndex = startIndex
        }
    }
    return match ?: firstLetter
}

@Composable
internal fun RomTechnicalInfoDialog(
    rom: RomEntry,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)

    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    val lastPlayedStr = remember(rom.lastPlayedEpochMs) {
        if (rom.lastPlayedEpochMs > 0L) dateFormat.format(Date(rom.lastPlayedEpochMs))
        else context.getString(R.string.rom_info_never_played)
    }
    val playTimeStr = remember(rom.totalPlaySeconds, hoursUnit, minutesUnit) {
        formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
    }
    val formattedSize = if (rom.romSize <= 0L) {
        "-"
    } else {
        val mb = rom.romSize / (1024.0 * 1024.0)
        if (mb >= 1.0) stringResource(R.string.unit_mb_bytes_fmt, mb, rom.romSize)
        else stringResource(R.string.unit_kb_bytes_fmt, rom.romSize / 1024.0, rom.romSize)
    }
    val crcHex = remember(rom.crc32) {
        if (rom.crc32 != 0L) rom.crc32.toString(16).uppercase(Locale.ROOT).padStart(8, '0') else "-"
    }
    val hwSummary = remember(rom.platform, rom.hwFlags) {
        buildList {
            if (rom.hasCdAudio) add("CD-ROM")
            if (rom.consoleSystem.isHuCardConsole && !rom.hasCdAudio) add("HuCard")
            if (rom.hasSixButton) add("6-BTN")
            if (rom.requiresBios) add("BIOS")
            if (rom.consoleSystem.isComputer) add("Keyboard")
        }.joinToString(", ").ifBlank { "-" }
    }
    val localizedReg = RomRepository.localizedRegion(rom.region)

    val copyToClipboard = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val sb = StringBuilder()
        sb.appendLine("STORM GRAFX - ${context.getString(R.string.rom_technical_info_title)}")
        sb.appendLine("========================================")
        sb.appendLine("${context.getString(R.string.info_name)}: ${rom.cleanTitleBeforeYear}")
        if (rom.internalTitle.isNotBlank() && rom.internalTitle != rom.cleanTitleBeforeYear) {
            sb.appendLine("${context.getString(R.string.info_rom_header)}: ${rom.internalTitle}")
        }
        sb.appendLine("${context.getString(R.string.info_filename)}: ${rom.fileName}")
        sb.appendLine("${context.getString(R.string.info_platform)}: ${rom.platformLabel}")
        sb.appendLine("${context.getString(R.string.info_code)}: ${rom.gameCode.ifBlank { "-" }}")
        sb.appendLine("${context.getString(R.string.info_region)}: $localizedReg")
        sb.appendLine("${context.getString(R.string.info_size)}: $formattedSize")
        sb.appendLine("CRC32: $crcHex")
        sb.appendLine("MD5: ${rom.md5.ifBlank { "-" }}")
        sb.appendLine("${context.getString(R.string.rom_info_play_time_label)}: $playTimeStr")
        sb.appendLine("${context.getString(R.string.rom_info_last_played_label)}: $lastPlayedStr")
        sb.appendLine("URI: ${rom.uriString}")
        sb.appendLine("========================================")
        clipboard?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.rom_tech_info_title), sb.toString()))
        Toast.makeText(context, context.getString(R.string.rom_technical_info_copied), Toast.LENGTH_SHORT).show()
    }

    StormModalDialog(
        onDismissRequest = onDismiss,
        showBottomBackButton = true,
        maxWidth = 420.dp,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            elevation = 22.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.line, RoundedCornerShape(18.dp)),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(colors.green),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.rom_technical_info_title),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(Modifier.height(14.dp))

                // 2-Column Hardware Badges Grid (100% STORM DS RomTechnicalInfoDialog parity)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HardwareBadgeCard(
                            label = stringResource(R.string.info_code),
                            value = rom.gameCode.ifBlank { "-" },
                            isAccent = true,
                        )
                        HardwareBadgeCard(
                            label = stringResource(R.string.info_size),
                            value = formattedSize.split(" (").first(),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HardwareBadgeCard(
                            label = stringResource(R.string.info_platform),
                            value = rom.platformLabel,
                        )
                        HardwareBadgeCard(
                            label = "CRC32",
                            value = crcHex,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                WatermelonRowSeparator()
                Spacer(Modifier.height(10.dp))

                TechInfoRow(stringResource(R.string.info_name), rom.cleanTitleBeforeYear)
                if (rom.internalTitle.isNotBlank() && rom.internalTitle != rom.cleanTitleBeforeYear) {
                    TechInfoRow(stringResource(R.string.info_rom_header), rom.internalTitle)
                }
                TechInfoRow(stringResource(R.string.info_filename), rom.fileName)
                TechInfoRow(stringResource(R.string.info_region), localizedReg)
                if (hwSummary != "-") {
                    TechInfoRow(stringResource(R.string.rom_info_hardware_label), hwSummary)
                }
                TechInfoRow(stringResource(R.string.rom_info_play_time_label), playTimeStr)
                TechInfoRow(stringResource(R.string.rom_info_last_played_label), lastPlayedStr)
                if (rom.md5.isNotBlank()) {
                    TechInfoRow("MD5", rom.md5.uppercase(Locale.ROOT), isMono = true)
                }
                TechInfoRow("URI", rom.uriString, isMono = true)

                Spacer(Modifier.height(14.dp))
                WatermelonRowSeparator()
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = copyToClipboard,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            backgroundColor = colors.surface2,
                            contentColor = colors.text,
                        ),
                        border = BorderStroke(1.dp, colors.green.copy(alpha = 0.5f)),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.padding(end = 6.dp).size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.rom_technical_info_copy),
                            fontSize = 12.5.sp,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HardwareBadgeCard(
    label: String,
    value: String,
    isAccent: Boolean = false,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isAccent) colors.green.copy(alpha = 0.12f) else colors.surface2)
            .border(
                width = 1.dp,
                color = if (isAccent) colors.green.copy(alpha = 0.5f) else colors.line,
                shape = RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label.uppercase(Locale.ROOT),
            color = if (isAccent) colors.green else colors.text3,
            fontFamily = SpaceGrotesk,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = if (isAccent) colors.green else colors.text,
            fontFamily = WatermelonMono,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun TechInfoRow(
    label: String,
    value: String,
    isMono: Boolean = false,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = label,
            color = colors.text3,
            fontFamily = SpaceGrotesk,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = value,
            color = colors.text,
            fontFamily = if (isMono) WatermelonMono else Manrope,
            fontSize = if (isMono) 11.sp else 12.5.sp,
            lineHeight = 16.sp,
        )
    }
}
