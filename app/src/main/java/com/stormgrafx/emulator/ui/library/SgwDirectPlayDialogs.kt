package com.stormgrafx.emulator.ui.library

import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon

@Composable
internal fun RomDeleteConfirmDialog(
    rom: RomEntry,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = watermelon
    val cfg = GrafxPrefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.rom_delete_confirm_title),
        subtitle = title,
        icon = Icons.Filled.Delete,
        maxWidth = 480.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = false,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.rom_delete_confirm_message, title, rom.fileName),
                color = colors.text2,
                fontFamily = Manrope,
                fontSize = 13.sp,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.red)
                        .clickable(onClick = onConfirm)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.rom_action_delete),
                        color = Color.White,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SgwStreamDownloadDialog(
    title: String,
    downloadedBytes: Long,
    totalBytes: Long,
    statusText: String,
    onCancel: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val dlText = Formatter.formatShortFileSize(context, downloadedBytes.coerceAtLeast(0L))
    val totText = if (totalBytes > 0L) {
        " / ${Formatter.formatShortFileSize(context, totalBytes)}"
    } else {
        ""
    }
    val fraction = if (totalBytes > 0L) {
        (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }

    StormDsDialogScaffold(
        onDismiss = onCancel,
        title = stringResource(R.string.sgw_stream_launching_title),
        subtitle = title,
        icon = Icons.Filled.CloudDownload,
        maxWidth = 460.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = false,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = statusText.ifBlank { stringResource(R.string.sgw_stream_preparing) },
                color = colors.text2,
                fontFamily = Manrope,
                fontSize = 12.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (fraction != null) {
                LinearProgressIndicator(
                    progress = fraction,
                    color = colors.green,
                    backgroundColor = colors.surface2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            } else {
                LinearProgressIndicator(
                    color = colors.green,
                    backgroundColor = colors.surface2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$dlText$totText",
                    color = colors.text3,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                )
                if (fraction != null) {
                    Text(
                        text = "${(fraction * 100f).toInt()}%",
                        color = colors.green,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .clickable(onClick = onCancel)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.cancel),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
internal fun TopCenterToastBanner(
    message: String?,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = modifier.padding(top = 12.dp, start = 16.dp, end = 16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface2.copy(alpha = 0.96f))
                .border(1.dp, colors.green.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.green),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = message.orEmpty(),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
