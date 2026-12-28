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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import com.stormgrafx.emulator.ui.common.StormDialogImmersiveEffect
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.common.UnifiedBackButton
import com.stormgrafx.emulator.ui.common.stormIsLandscape
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonColors
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone


@Composable
fun StormUpdateProgressDialog(
    version: String,
    downloadState: UpdateDownloadState,
    onMoveToBackground: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: (File) -> Unit,
) {
    val colors = watermelon
    val cleanVer = stripVersionPrefix(version)
    var autoTriggeredPath by remember(cleanVer) { mutableStateOf<String?>(null) }

    var lastSampleMs by remember(cleanVer) { mutableLongStateOf(0L) }
    var lastSampleBytes by remember(cleanVer) { mutableLongStateOf(0L) }
    var sampledSpeedMbPerSec by remember(cleanVer) { mutableDoubleStateOf(0.0) }

    LaunchedEffect(downloadState) {
        when (downloadState) {
            is UpdateDownloadState.Ready -> {
                val path = downloadState.apkFile.absolutePath
                if (autoTriggeredPath != path) {
                    autoTriggeredPath = path
                    onInstallApk(downloadState.apkFile)
                }
            }
            is UpdateDownloadState.Downloading -> {
                if (downloadState.speedBytesPerSec > 0L) {
                    sampledSpeedMbPerSec = downloadState.speedBytesPerSec / (1024.0 * 1024.0)
                } else {
                    val now = System.currentTimeMillis()
                    if (lastSampleMs > 0L) {
                        val dt = now - lastSampleMs
                        val db = downloadState.bytesRead - lastSampleBytes
                        if (dt >= 350L && db >= 0L) {
                            val instantSpeed = (db.toDouble() / (1024.0 * 1024.0)) / (dt.toDouble() / 1000.0)
                            sampledSpeedMbPerSec = if (sampledSpeedMbPerSec <= 0.01) {
                                instantSpeed
                            } else {
                                sampledSpeedMbPerSec * 0.65 + instantSpeed * 0.35
                            }
                            lastSampleMs = now
                            lastSampleBytes = downloadState.bytesRead
                        }
                    } else {
                        lastSampleMs = now
                        lastSampleBytes = downloadState.bytesRead
                    }
                }
            }
            else -> {}
        }
    }

    UpdateDialogCardShell(
        colors = colors,
        maxWidth = 520.dp,
        onDismissBackdrop = onMoveToBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                        text = stringResource(R.string.update_progress_title),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "STORM GRAFX $cleanVer",
                            color = colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                            .clickable(onClick = onMoveToBackground),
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

                when (downloadState) {
                    is UpdateDownloadState.Downloading -> {
                        val hasTotal = downloadState.totalBytes > 0L
                        val progress = if (hasTotal) {
                            (downloadState.bytesRead.toFloat() / downloadState.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val dlMb = downloadState.bytesRead / (1024.0 * 1024.0)
                        val totMb = downloadState.totalBytes / (1024.0 * 1024.0)
                        val effectiveSpeedMb = if (downloadState.speedBytesPerSec > 0L) {
                            downloadState.speedBytesPerSec / (1024.0 * 1024.0)
                        } else {
                            sampledSpeedMbPerSec
                        }

                        if (hasTotal) {
                            LinearProgressIndicator(
                                progress = progress,
                                color = colors.green,
                                backgroundColor = colors.surface3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                            )
                        } else {
                            LinearProgressIndicator(
                                color = colors.green,
                                backgroundColor = colors.surface3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    hasTotal -> String.format(
                                        Locale.US,
                                        "%.1f / %.1f %s",
                                        dlMb,
                                        totMb,
                                        stringResource(R.string.update_dialog_unit_mb),
                                    )
                                    downloadState.bytesRead > 0L -> stringResource(R.string.update_dialog_size_mb_fmt, dlMb)
                                    else -> stringResource(R.string.update_dialog_preparing)
                                },
                                color = colors.text2,
                                fontFamily = WatermelonMono,
                                fontSize = 11.5.sp,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (effectiveSpeedMb > 0.05) {
                                    Text(
                                        text = stringResource(R.string.update_dialog_speed_fmt, effectiveSpeedMb),
                                        color = colors.text2,
                                        fontFamily = WatermelonMono,
                                        fontSize = 11.5.sp,
                                    )
                                }
                                if (hasTotal) {
                                    Text(
                                        text = "${(progress * 100f).toInt()}%",
                                        color = colors.green,
                                        fontFamily = WatermelonMono,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        SecondaryActionButton(
                            text = stringResource(R.string.update_move_to_background),
                            colors = colors,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onMoveToBackground,
                        )
                    }

                    is UpdateDownloadState.Ready -> {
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
                    }

                    is UpdateDownloadState.Error -> {
                        Text(
                            text = stringResource(R.string.update_error_fmt, downloadState.message),
                            color = colors.red,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                        )
                        SecondaryActionButton(
                            text = stringResource(R.string.ok),
                            colors = colors,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onCancelDownload,
                        )
                    }

                    UpdateDownloadState.Idle -> {}
                }
        }
    }
}

@Composable
fun StormUpdateInfoDialog(
    mode: StormUpdateInfoMode,
    message: String? = null,
    onRetry: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val cleanVer = stripVersionPrefix(BuildConfig.VERSION_NAME)
    val isError = mode == StormUpdateInfoMode.ERROR
    val accent = if (isError) colors.red else colors.green

    UpdateDialogCardShell(
        colors = colors,
        maxWidth = 460.dp,
        onDismissBackdrop = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(if (isError) R.string.update_error_title else R.string.update_up_to_date_title),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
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

                if (!isError) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.green.copy(alpha = 0.14f))
                            .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "STORM GRAFX $cleanVer",
                            color = colors.green,
                            fontFamily = WatermelonMono,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                val bodyText = if (isError) {
                    message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.update_error_default)
                } else {
                    stringResource(R.string.update_up_to_date_msg, cleanVer)
                }
                Text(
                    text = bodyText,
                    color = colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isError && onRetry != null) {
                        SecondaryActionButton(
                            text = stringResource(R.string.update_dialog_retry),
                            colors = colors,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onDismiss()
                                onRetry()
                            },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.green)
                            .clickable(onClick = onDismiss)
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.ok),
                            color = Color(0xFF07131A),
                            fontFamily = SpaceGrotesk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
        }
    }
}

@Composable
internal fun UpdateDialogCardShell(
    colors: WatermelonColors,
    maxWidth: Dp = 560.dp,
    onDismissBackdrop: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isLandscape = stormIsLandscape()
    Dialog(
        onDismissRequest = onDismissBackdrop,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.80f else 0.62f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onDismissBackdrop() },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .let { if (isLandscape) it.fillMaxHeight() else it }
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = if (isLandscape) 4.dp else 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surface)
                        .border(1.2.dp, colors.line, RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { },
                ) {
                    content()
                }
                Spacer(Modifier.height(if (isLandscape) 4.dp else 6.dp))
                UnifiedBackButton(onClick = onDismissBackdrop)
            }
        }
    }
}

@Composable
internal fun VersionBadgeColumn(
    label: String,
    version: String,
    accent: Boolean,
    colors: WatermelonColors,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (accent) colors.green.copy(alpha = 0.14f) else colors.bg)
            .border(
                1.dp,
                if (accent) colors.green.copy(alpha = 0.48f) else colors.line,
                RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = colors.text2,
            fontFamily = SpaceGrotesk,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = version,
            color = if (accent) colors.green else colors.text,
            fontFamily = WatermelonMono,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun MetadataChip(
    icon: ImageVector,
    label: String,
    colors: WatermelonColors,
    highlighted: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (highlighted) colors.green.copy(alpha = 0.12f) else colors.surface2)
            .border(
                1.dp,
                if (highlighted) colors.green.copy(alpha = 0.40f) else colors.line,
                RoundedCornerShape(9.dp),
            )
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) colors.green else colors.text2,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            color = if (highlighted) colors.text else colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}
