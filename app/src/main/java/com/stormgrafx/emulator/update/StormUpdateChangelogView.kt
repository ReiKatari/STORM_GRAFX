@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.stormgrafx.emulator.update

import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormgrafx.emulator.BuildConfig
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonColors
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone


@Composable
fun StormUpdateDialog(
    release: UpdateReleaseInfo,
    stormRelease: UpdateReleaseInfo? = null,
    githubRelease: UpdateReleaseInfo? = null,
    preferredSource: String = "ask",
    downloadState: UpdateDownloadState,
    onStartDownload: (UpdateReleaseInfo) -> Unit,
    onInstallApk: (File) -> Unit,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit,
    onPreferredSourceChanged: ((UpdateDownloadSource) -> Unit)? = null,
) {
    val colors = watermelon
    val context = LocalContext.current
    val stormAvailable = stormRelease != null || (githubRelease == null && release.sourceLabel != "GitHub")
    val githubAvailable = githubRelease != null || (stormRelease == null && release.sourceLabel == "GitHub")

    var selectedSource by remember(release.version, preferredSource, stormRelease, githubRelease) {
        val initial = UpdateDownloadSource.fromPreference(preferredSource)
        mutableStateOf(
            when (initial) {
                UpdateDownloadSource.GITHUB -> if (githubAvailable) UpdateDownloadSource.GITHUB else UpdateDownloadSource.STORM_GAMES_WORLD
                UpdateDownloadSource.STORM_GAMES_WORLD -> if (stormAvailable) UpdateDownloadSource.STORM_GAMES_WORLD else UpdateDownloadSource.GITHUB
                UpdateDownloadSource.ASK -> if (release.sourceLabel.equals("GitHub", ignoreCase = true) && githubAvailable) {
                    UpdateDownloadSource.GITHUB
                } else if (stormAvailable) {
                    UpdateDownloadSource.STORM_GAMES_WORLD
                } else {
                    UpdateDownloadSource.GITHUB
                }
            },
        )
    }

    val activeRelease = when (selectedSource) {
        UpdateDownloadSource.GITHUB -> githubRelease ?: release
        UpdateDownloadSource.STORM_GAMES_WORLD -> stormRelease ?: release
        UpdateDownloadSource.ASK -> stormRelease ?: githubRelease ?: release
    }

    val cleanCur = stripVersionPrefix(BuildConfig.VERSION_NAME)
    val cleanNew = stripVersionPrefix(activeRelease.version)
    val sizeMb = (activeRelease.apkAsset?.sizeBytes ?: 0L) / (1024.0 * 1024.0)
    val sizeLabel = if (sizeMb > 0.0) stringResource(R.string.update_dialog_size_mb_fmt, sizeMb) else ""
    val dateLabel = remember(activeRelease.publishedAt) { formatPublishedDate(activeRelease.publishedAt) }
    val activePageUrl = remember(selectedSource, activeRelease.releasePageUrl, activeRelease.sourceLabel) {
        val raw = activeRelease.releasePageUrl.trim()
        if (raw.isNotBlank()) {
            raw
        } else if (selectedSource == UpdateDownloadSource.GITHUB || activeRelease.sourceLabel.equals("GitHub", ignoreCase = true)) {
            GITHUB_REPO_URL
        } else {
            SGW_PROGRAMS_URL
        }
    }

    val activeLocale = remember(context) {
        AppCompatDelegate.getApplicationLocales()[0]
            ?: context.resources.configuration.locales.let {
                if (!it.isEmpty) it[0] else Locale.getDefault()
            }
    }
    val parsedBlocks = remember(activeRelease.changelogMd, cleanNew, activeLocale) {
        val localized = selectLocalizedReleaseNotes(
            raw = activeRelease.changelogMd.ifBlank { "STORM GRAFX $cleanNew" },
            locale = activeLocale,
        ).ifBlank { "STORM GRAFX $cleanNew" }
        parseReleaseNotes(localized)
    }

    UpdateDialogCardShell(
        colors = colors,
        maxWidth = 560.dp,
        onDismissBackdrop = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.green.copy(alpha = 0.14f))
                            .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.update_dialog_title),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "STORM GRAFX",
                            color = colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = colors.text2,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1. Version Transition Card: Current -> New (zero 'v' prefix)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        VersionBadgeColumn(
                            label = stringResource(R.string.update_dialog_current_label),
                            version = cleanCur,
                            accent = false,
                            colors = colors,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.green.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        VersionBadgeColumn(
                            label = stringResource(R.string.update_dialog_new_label),
                            version = cleanNew,
                            accent = true,
                            colors = colors,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // 2. Metadata Chips: Source, Size, Date in horizontally scrollable Row (1:1 STORM DS)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp),) {
                        MetadataChip(Icons.Filled.Public, activeRelease.sourceLabel, colors, highlighted = true)
                        if (sizeLabel.isNotBlank()) {
                            MetadataChip(Icons.Filled.Storage, sizeLabel, colors)
                        }
                        if (dateLabel.isNotBlank()) {
                            MetadataChip(Icons.Filled.CalendarToday, dateLabel, colors)
                        }
                    }

                    // 3. Changelog Section Label
                    Text(
                        text = stringResource(R.string.update_dialog_whats_new).uppercase(activeLocale),
                        color = colors.text2,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                    )

                    // 4. Scrollable Structured Localized Changelog Card (min = 100.dp, max = 220.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 100.dp, max = 220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.bg)
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        parsedBlocks.forEach { block ->
                            when (block) {
                                is ReleaseNoteBlock.Divider -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                            .height(1.dp)
                                            .background(colors.line),
                                    )
                                }
                                is ReleaseNoteBlock.Heading -> {
                                    val topPad = if (block.level <= 2) 4.dp else 2.dp
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = topPad),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(14.dp)
                                                .clip(RoundedCornerShape(1.5.dp))
                                                .background(colors.green),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = buildInlineStyledText(block.text, colors.text, colors.text, colors.green),
                                            color = colors.text,
                                            fontFamily = SpaceGrotesk,
                                            fontSize = if (block.level <= 2) 13.5.sp else 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                is ReleaseNoteBlock.Bullet -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 4.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Text(
                                            text = "-",
                                            color = colors.green,
                                            fontFamily = WatermelonMono,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(end = 7.dp),
                                        )
                                        Text(
                                            text = buildInlineStyledText(block.text, colors.text2, colors.text, colors.green),
                                            fontFamily = SpaceGrotesk,
                                            fontSize = 12.5.sp,
                                            lineHeight = 17.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                is ReleaseNoteBlock.TableRow -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.surface2.copy(alpha = 0.65f))
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = block.cells.joinToString(" | "),
                                            color = colors.text2,
                                            fontFamily = WatermelonMono,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                is ReleaseNoteBlock.Paragraph -> {
                                    Text(
                                        text = buildInlineStyledText(block.text, colors.text2, colors.text, colors.green),
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 12.5.sp,
                                        lineHeight = 17.sp,
                                    )
                                }
                            }
                        }
                    }

                    // 5. UpdateDownloadSource Selector Pills BELOW Changelog Card (GitHub vs STORM GAMES WORLD - 1:1 STORM DS)
                    val controlsEnabled = downloadState !is UpdateDownloadState.Downloading
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.update_source_label).uppercase(activeLocale),
                            color = colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            UpdateSourcePill(
                                label = "GitHub",
                                selected = selectedSource == UpdateDownloadSource.GITHUB,
                                enabled = githubAvailable && controlsEnabled,
                                colors = colors,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    selectedSource = UpdateDownloadSource.GITHUB
                                    onPreferredSourceChanged?.invoke(UpdateDownloadSource.GITHUB)
                                },
                            )
                            UpdateSourcePill(
                                label = "STORM GAMES WORLD",
                                selected = selectedSource == UpdateDownloadSource.STORM_GAMES_WORLD,
                                enabled = stormAvailable && controlsEnabled,
                                colors = colors,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    selectedSource = UpdateDownloadSource.STORM_GAMES_WORLD
                                    onPreferredSourceChanged?.invoke(UpdateDownloadSource.STORM_GAMES_WORLD)
                                },
                            )
                        }
                    }

                    if (downloadState is UpdateDownloadState.Error) {
                        Text(
                            text = stringResource(R.string.update_error_fmt, downloadState.message),
                            color = colors.red,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.sp,
                        )
                    }

                    if (downloadState is UpdateDownloadState.Ready) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(colors.green)
                                .clickable { onInstallApk(downloadState.apkFile) }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.update_install),
                                color = Color(0xFF07131A),
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        // 6. Primary Update CTA (1:1 STORM DS: Update Now)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(colors.green)
                                .clickable(
                                    enabled = downloadState !is UpdateDownloadState.Downloading,
                                    onClick = { onStartDownload(activeRelease) },
                                )
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudDownload,
                                    contentDescription = null,
                                    tint = Color(0xFF07131A),
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.update_dialog_update_now),
                                    color = Color(0xFF07131A),
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        // 7. Secondary Actions: Remind Later + Skip Version
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SecondaryActionButton(
                                text = stringResource(R.string.update_dialog_remind_later),
                                colors = colors,
                                modifier = Modifier.weight(1f),
                                onClick = onDismiss,
                            )
                            SecondaryActionButton(
                                text = stringResource(R.string.update_dialog_skip_version),
                                colors = colors,
                                modifier = Modifier.weight(1f),
                                onClick = onSkipVersion,
                            )
                        }
                    }

                    // 8. Footer Link to Open Release Page
                    if (activePageUrl.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(activePageUrl))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(R.string.update_dialog_open_page),
                                color = colors.green,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
        }
    }
}
