package com.stormgrafx.emulator.ui.library

import android.app.Activity
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormFolderPickerDialog
import com.stormgrafx.emulator.ui.common.StormPickerMode
import com.stormgrafx.emulator.ui.ra.GameAchievementsDialog
import com.stormgrafx.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.watermelon
import com.stormgrafx.emulator.update.DualMirrorUpdateBundle
import com.stormgrafx.emulator.update.StormUpdateDialog
import com.stormgrafx.emulator.update.StormUpdateInfoDialog
import com.stormgrafx.emulator.update.StormUpdateInfoMode
import com.stormgrafx.emulator.update.StormUpdateMirrorClient
import com.stormgrafx.emulator.update.StormUpdateProgressDialog
import com.stormgrafx.emulator.update.StormUpdateSession
import com.stormgrafx.emulator.update.UpdateDownloadState
import java.io.File

@Composable
internal fun MainActivityModals(
    activity: Activity,
    coreCfg: GrafxCoreConfig,
    pendingImportSaveConfirm: Pair<RomEntry, Uri>?,
    onDismissImportSave: () -> Unit,
    onConfirmImportSave: (RomEntry, Uri) -> Unit,
    showRaAccountDialog: Boolean,
    onDismissRaAccount: () -> Unit,
    raGameDialogRom: RomEntry?,
    raGameSession: RaGameSession?,
    raGameLoading: Boolean,
    onOpenRaLoginFromGame: () -> Unit,
    onDismissRaGame: () -> Unit,
    latestUpdate: DualMirrorUpdateBundle?,
    showUpdateDialog: Boolean,
    activeProgressVersion: String?,
    onSetActiveProgressVersion: (String?) -> Unit,
    onDismissUpdateDialog: () -> Unit,
    showFallbackFolderPicker: Boolean,
    onSelectFallbackFolder: (Uri) -> Unit,
    onOpenSystemFolderPicker: () -> Unit,
    onDismissFallbackFolderPicker: () -> Unit,
    updateInfoDialog: Pair<StormUpdateInfoMode, String?>?,
    onRetryManualUpdateCheck: () -> Unit,
    onDismissUpdateInfo: () -> Unit,
    sgwStreamState: Triple<String, Long, Long>? = null,
    sgwStreamStatus: String = "",
    onCancelSgwStream: () -> Unit = {},
) {
    pendingImportSaveConfirm?.let { (targetRom, importUri) ->
        val colors = watermelon
        val title = targetRom.formattedTitle(coreCfg.romDisplayNameMode == 1)
        StormDsDialogScaffold(
            onDismiss = onDismissImportSave,
            title = stringResource(R.string.rom_save_file_import_title),
            subtitle = title,
            icon = Icons.Filled.Save,
            maxWidth = 520.dp,
            maxHeightFraction = 0.85f,
            showBottomBackButton = true,
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.rom_save_file_import_message, title),
                    color = colors.text2,
                    fontFamily = Manrope,
                    fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface2)
                            .clickable(onClick = onDismissImportSave)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.cancel), color = colors.text2, fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.red)
                            .clickable { onConfirmImportSave(targetRom, importUri) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.ok), color = Color.White, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showRaAccountDialog) {
        RetroAchievementsAccountDialog(onDismiss = onDismissRaAccount)
    }

    raGameDialogRom?.let { rom ->
        GameAchievementsDialog(
            gameTitleFallback = rom.displayTitle,
            session = raGameSession,
            isLoading = raGameLoading,
            onOpenLogin = onOpenRaLoginFromGame,
            onDismiss = onDismissRaGame,
        )
    }

    val sessionDownloadState by StormUpdateSession.state.collectAsState()
    val sessionBackgrounded by StormUpdateSession.isBackgrounded.collectAsState()
    val showProgModal = activeProgressVersion != null &&
        !sessionBackgrounded &&
        sessionDownloadState !is UpdateDownloadState.Idle

    if (showProgModal) {
        StormUpdateProgressDialog(
            version = activeProgressVersion ?: latestUpdate?.primary?.version.orEmpty(),
            downloadState = sessionDownloadState,
            onMoveToBackground = { StormUpdateSession.moveToBackground() },
            onCancelDownload = {
                StormUpdateSession.cancelDownload()
                onSetActiveProgressVersion(null)
            },
            onInstallApk = { apk: File ->
                StormUpdateMirrorClient.installApkWithPermissionCheck(activity, apk)
            },
        )
    } else if (showUpdateDialog && latestUpdate != null) {
        StormUpdateDialog(
            release = latestUpdate.primary,
            stormRelease = latestUpdate.stormRelease,
            githubRelease = latestUpdate.githubRelease,
            preferredSource = GrafxPrefs.coreConfigState.value.updateSourcePref,
            downloadState = sessionDownloadState,
            onStartDownload = { selectedRel ->
                onSetActiveProgressVersion(selectedRel.version)
                onDismissUpdateDialog()
                StormUpdateSession.startDownload(activity, latestUpdate, selectedRel)
            },
            onInstallApk = { apk: File ->
                StormUpdateMirrorClient.installApkWithPermissionCheck(activity, apk)
            },
            onSkipVersion = {
                GrafxPrefs.setSkippedUpdateVersion(latestUpdate.primary.version)
                onDismissUpdateDialog()
            },
            onDismiss = onDismissUpdateDialog,
        )
    }

    if (showFallbackFolderPicker) {
        StormFolderPickerDialog(
            mode = StormPickerMode.FOLDER,
            onSelectUri = onSelectFallbackFolder,
            onOpenSystemPicker = onOpenSystemFolderPicker,
            onDismiss = onDismissFallbackFolderPicker,
        )
    }

    updateInfoDialog?.let { (infoMode, infoMsg) ->
        StormUpdateInfoDialog(
            mode = infoMode,
            message = infoMsg,
            onRetry = if (infoMode == StormUpdateInfoMode.ERROR) onRetryManualUpdateCheck else null,
            onDismiss = onDismissUpdateInfo,
        )
    }

    sgwStreamState?.let { (title, dlBytes, totalBytes) ->
        SgwStreamDownloadDialog(
            title = title,
            downloadedBytes = dlBytes,
            totalBytes = totalBytes,
            statusText = sgwStreamStatus,
            onCancel = onCancelSgwStream,
        )
    }
}
