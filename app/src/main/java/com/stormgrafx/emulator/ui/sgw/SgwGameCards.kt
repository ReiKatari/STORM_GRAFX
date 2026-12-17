package com.stormgrafx.emulator.ui.sgw

import android.text.format.Formatter
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.sgw.SgwDownloadProgress
import com.stormgrafx.emulator.sgw.SgwEntryStatus
import com.stormgrafx.emulator.sgw.SgwGameEntry
import com.stormgrafx.emulator.sgw.SgwUpdateCandidate
import com.stormgrafx.emulator.sgw.SgwVersionMatcher
import com.stormgrafx.emulator.ui.common.StormBoxArtAspectRatio
import com.stormgrafx.emulator.ui.common.StormColorPill
import com.stormgrafx.emulator.ui.common.StormPillPalette
import com.stormgrafx.emulator.ui.common.bouncingClickable
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SgwSelectedDetailsCard(
    item: SgwDisplayItem,
    isBusy: Boolean,
    downloadProgress: SgwDownloadProgress?,
    pills: StormPillPalette,
    imageLoader: ImageLoader,
    coverFile: File?,
    onResolveCover: () -> Unit,
    showCloseButton: Boolean,
    onClose: () -> Unit,
    onDownloadEntry: (SgwGameEntry) -> Unit,
    onUpdateRom: (SgwUpdateCandidate) -> Unit,
    onCancelDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val entry = item.entry
    val scrollState = rememberScrollState()

    var copiedId by remember(entry.id, entry.serialId) { mutableStateOf(false) }
    LaunchedEffect(copiedId) {
        if (copiedId) {
            delay(1600L)
            copiedId = false
        }
    }

    val cleanVersion = (entry.gameVersion ?: entry.version).let(SgwVersionMatcher::stripVersionPrefix).ifBlank { "1.0" }
    val isTranslatedEntry = SgwVersionMatcher.isTranslatedCatalogEntry(entry)
    val cleanTransVer = entry.translationVersion
        ?.let(SgwVersionMatcher::stripVersionPrefix)
        ?.takeIf { it.isNotBlank() }
        ?: if (isTranslatedEntry) "1.0" else ""
    val copyTarget = entry.serialId?.takeIf { it.isNotBlank() }
        ?: entry.codeName?.takeIf { it.isNotBlank() }
    val (_, platAccent) = platformShortBadge(entry.platform, pills)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.5.dp, colors.green, RoundedCornerShape(12.dp))
            .verticalScroll(scrollState)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header Row: Region-Matched Cover + Title + Pills (STORM DS exact style)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            SgwEntryCoverBox(
                entry = entry,
                imageLoader = imageLoader,
                coverFile = coverFile,
                onResolveCover = onResolveCover,
                isUpdate = item.installStatus == SgwEntryStatus.UPDATE_AVAILABLE,
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(StormBoxArtAspectRatio),
            )

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = entry.title,
                        color = colors.text,
                        fontFamily = Manrope,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (showCloseButton) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = colors.text3,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onClose() },
                        )
                    }
                }

                // Badges Row 1
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StormColorPill(
                        text = "${stringResource(R.string.sgw_meta_version)}: $cleanVersion",
                        bg = pills.cyanBg,
                        textColor = pills.cyanText,
                        fontSize = 10.sp,
                    )
                    if (!entry.codeName.isNullOrBlank()) {
                        StormColorPill(
                            text = entry.codeName,
                            bg = pills.purpleBg,
                            textColor = pills.purpleText,
                            fontSize = 10.sp,
                            mono = true,
                        )
                    }
                    if (entry.fileSizeBytes > 0L) {
                        StormColorPill(
                            text = Formatter.formatShortFileSize(context, entry.fileSizeBytes),
                            bg = pills.amberBg,
                            textColor = pills.amberText,
                            fontSize = 10.sp,
                        )
                    }
                }

                // Badges Row 2
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (entry.regions.isNotEmpty()) {
                        StormColorPill(
                            text = entry.regions.map { RomRepository.localizedRegion(it) }.joinToString(", "),
                            bg = pills.blueBg,
                            textColor = pills.blueText,
                            fontSize = 10.sp,
                        )
                    }
                    if (!entry.translatorTeam.isNullOrBlank()) {
                        StormColorPill(
                            text = entry.translatorTeam,
                            bg = pills.emeraldBg,
                            textColor = if (entry.isStormTeam) pills.stormTeamText else pills.emeraldText,
                            fontSize = 10.sp,
                        )
                    }
                    val typeStr = entry.translationType?.takeIf { it.isNotBlank() }?.let { formatTranslationType(it) }
                    val progStr = entry.translationProgress?.let { "$it%" }
                    val typeAndProg = listOfNotNull(typeStr, progStr).joinToString(" ")
                    val verStr = cleanTransVer.takeIf { it.isNotBlank() }?.let { stringResource(R.string.sgw_translation_ver_short, it) }
                    val label = listOfNotNull(verStr, typeAndProg.takeIf { it.isNotBlank() }).joinToString(" ")
                    if (label.isNotBlank()) {
                        StormColorPill(
                            text = label,
                            bg = pills.purpleBg,
                            textColor = pills.purpleText,
                            fontSize = 10.sp,
                        )
                    }
                }

                // Platform + Copyable Title ID
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StormColorPill(
                        text = entry.platform.label,
                        bg = platAccent.copy(alpha = 0.16f),
                        textColor = platAccent,
                        fontSize = 9.5.sp,
                    )
                    if (copyTarget != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(colors.surface2)
                                .border(0.8.dp, colors.line, RoundedCornerShape(5.dp))
                                .clickable {
                                    clipboard.setText(AnnotatedString(copyTarget))
                                    copiedId = true
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "ID: $copyTarget",
                                color = pills.blueText,
                                fontFamily = WatermelonMono,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Icon(
                                imageVector = if (copiedId) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                contentDescription = stringResource(R.string.sgw_copy_id),
                                tint = if (copiedId) pills.emeraldText else colors.text3,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = stringResource(if (copiedId) R.string.sgw_copied else R.string.sgw_copy_id),
                                color = if (copiedId) pills.emeraldText else colors.text2,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        // Update Diff / Save Migration Hint
        item.updateCandidate?.let { upd ->
            val localVer = upd.localVersion?.let(SgwVersionMatcher::stripVersionPrefix)?.ifBlank { null } ?: "1.0"
            val remoteVer = SgwVersionMatcher.effectiveVersion(entry).ifBlank { "1.0" }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(pills.emeraldBg)
                    .border(0.8.dp, pills.emeraldText.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "$localVer -> $remoteVer",
                    color = pills.emeraldText,
                    fontFamily = WatermelonMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                )
                Text(
                    text = stringResource(R.string.sgw_save_preserve_hint),
                    color = colors.text2,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                )
            }
        }

        // Description / Translation Notes (STORM DS exact style)
        val notes = entry.translationNotes?.trim().orEmpty()
        if (notes.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.sgw_details_description_title),
                    color = colors.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                )
                Text(
                    text = notes,
                    color = colors.text2,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
        }

        // Action Button or Live Progress Bar for Selected Entry
        val isDownloadingThis = downloadProgress != null && downloadProgress.entryId == entry.id
        if (isDownloadingThis && downloadProgress != null) {
            SgwInlineDownloadProgress(
                downloadProgress = downloadProgress,
                onCancelDownload = onCancelDownload,
            )
        } else {
            when (item.installStatus) {
                SgwEntryStatus.UPDATE_AVAILABLE -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isBusy) colors.surface3 else colors.green)
                            .bouncingClickable(enabled = !isBusy) {
                                item.updateCandidate?.let(onUpdateRom)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.sgw_update_replace_action),
                            color = Color(0xFF07131A),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
                SgwEntryStatus.INSTALLED -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(pills.emeraldBg)
                            .border(1.dp, pills.emeraldText.copy(alpha = 0.65f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.sgw_status_installed),
                            color = pills.emeraldText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
                SgwEntryStatus.NOT_INSTALLED -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isBusy) colors.surface3 else colors.red)
                            .bouncingClickable(enabled = !isBusy) {
                                onDownloadEntry(entry)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.sgw_download_action),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SgwDetailsPlaceholderCard(modifier: Modifier = Modifier) {
    val colors = watermelon
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.CloudDownload,
            contentDescription = null,
            tint = colors.green.copy(alpha = 0.7f),
            modifier = Modifier.size(34.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.sgw_select_game_hint),
            color = colors.text2,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun SgwFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    @DrawableRes iconRes: Int? = null,
) {
    val colors = watermelon
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.greenDim else colors.surface2)
            .border(
                1.dp,
                if (selected) colors.green else colors.line,
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
            Text(
                text = label,
                color = if (selected) colors.green else colors.text2,
                fontFamily = Manrope,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.5.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun SgwGlobalDownloadBar(
    downloadProgress: SgwDownloadProgress,
    onCancelDownload: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val dlStr = Formatter.formatShortFileSize(context, downloadProgress.downloadedBytes)
    val totStr = if (downloadProgress.totalBytes > 0L) {
        " / ${Formatter.formatShortFileSize(context, downloadProgress.totalBytes)}"
    } else ""
    val frac = if (downloadProgress.totalBytes > 0L) {
        (downloadProgress.downloadedBytes.toFloat() / downloadProgress.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface2)
            .border(1.dp, colors.green, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${downloadProgress.statusText}: ${downloadProgress.title}",
                color = colors.text,
                fontFamily = Manrope,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(android.R.string.cancel),
                color = colors.red,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                modifier = Modifier.clickable(onClick = onCancelDownload),
            )
        }
        if (frac != null) {
            LinearProgressIndicator(
                progress = frac,
                color = colors.green,
                backgroundColor = colors.surface3,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        } else {
            LinearProgressIndicator(
                color = colors.green,
                backgroundColor = colors.surface3,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        }
        Text(
            text = "$dlStr$totStr",
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
        )
    }
}
