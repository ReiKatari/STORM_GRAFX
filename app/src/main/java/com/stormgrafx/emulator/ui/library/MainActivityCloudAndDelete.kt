package com.stormgrafx.emulator.ui.library

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.MutableState
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.data.RomDeleteResult
import com.stormgrafx.emulator.data.RomDeletionHelper
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.sgw.SgwDirectPlayManager
import com.stormgrafx.emulator.update.DualMirrorUpdateBundle
import com.stormgrafx.emulator.update.StormUpdateInfoMode
import com.stormgrafx.emulator.update.StormUpdateMirrorClient
import com.stormgrafx.emulator.update.UpdateCheckResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object MainActivityCloudAndDelete {

    fun openRomAchievements(
        scope: CoroutineScope,
        context: Context,
        rom: RomEntry,
        dialogRomState: MutableState<RomEntry?>,
        sessionState: MutableState<RaGameSession?>,
        loadingState: MutableState<Boolean>,
    ) {
        dialogRomState.value = rom
        sessionState.value = null
        if (GrafxPrefs.getRaUsername().isBlank() || GrafxPrefs.getRaToken().isBlank()) {
            loadingState.value = false
            return
        }
        loadingState.value = true
        scope.launch {
            val hash = MainActivityLibraryHelpers.computeRaHashForRom(context, rom)
            sessionState.value = RetroAchievementsClient.lookupGameSession(hash)
            loadingState.value = false
        }
    }

    fun runManualUpdateCheck(
        scope: CoroutineScope,
        latestUpdateState: MutableState<DualMirrorUpdateBundle?>,
        showUpdateDialogState: MutableState<Boolean>,
        updateInfoDialogState: MutableState<Pair<StormUpdateInfoMode, String?>?>,
    ) {
        scope.launch {
            val cfg = GrafxPrefs.coreConfigState.value
            when (
                val res = StormUpdateMirrorClient.checkLatestUpdateDetailed(
                    preferredSource = cfg.updateSourcePref,
                    updateChannel = "stable",
                )
            ) {
                is UpdateCheckResult.Available -> {
                    latestUpdateState.value = res.bundle
                    showUpdateDialogState.value = true
                }
                is UpdateCheckResult.UpToDate -> {
                    updateInfoDialogState.value = StormUpdateInfoMode.UP_TO_DATE to null
                }
                is UpdateCheckResult.Error -> {
                    updateInfoDialogState.value = StormUpdateInfoMode.ERROR to res.message
                }
            }
        }
    }

    fun checkUpdatesOnLaunch(
        scope: CoroutineScope,
        latestUpdateState: MutableState<DualMirrorUpdateBundle?>,
        showUpdateDialogState: MutableState<Boolean>,
    ) {
        val cfg = GrafxPrefs.coreConfigState.value
        if (!cfg.autoCheckUpdates) return
        scope.launch {
            val res = StormUpdateMirrorClient.checkLatestUpdate(
                preferredSource = cfg.updateSourcePref,
                updateChannel = "stable",
            )
            if (res != null && res.primary.version != GrafxPrefs.getSkippedUpdateVersion()) {
                latestUpdateState.value = res
                showUpdateDialogState.value = true
            }
        }
    }

    fun deleteLocalRom(
        context: Context,
        scope: CoroutineScope,
        rom: RomEntry,
        romsState: MutableState<List<RomEntry>>,
        boxArtMap: MutableMap<String, String>,
        installedMetaState: MutableState<Map<String, com.stormgrafx.emulator.sgw.SgwInstalledMeta>>,
        onShowTopToast: (String) -> Unit,
        onRecomputeUpdates: (List<RomEntry>) -> Unit,
    ) {
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                RomDeletionHelper.deleteLocalRom(context, rom)
            }
            when (res) {
                is RomDeleteResult.Deleted -> {
                    val remaining = GrafxPrefs.getCachedRoms()
                    romsState.value = remaining
                    boxArtMap.remove(rom.uriString)
                    installedMetaState.value = GrafxPrefs.getSgwInstalledMeta()
                    onRecomputeUpdates(remaining)
                    val title = rom.formattedTitle(GrafxPrefs.coreConfigState.value.romDisplayNameMode == 1)
                    onShowTopToast(context.getString(R.string.rom_delete_success, title))
                }
                RomDeleteResult.PermissionDenied -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.rom_delete_permission_denied),
                        Toast.LENGTH_LONG,
                    ).show()
                }
                is RomDeleteResult.Failed -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.rom_delete_failed, res.reason),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    fun launchCloudSgwRom(
        context: Context,
        scope: CoroutineScope,
        rom: RomEntry,
        streamProgressState: MutableState<Triple<String, Long, Long>?>,
        streamStatusState: MutableState<String>,
        activeJobSetter: (Job?) -> Unit,
        isCancelled: () -> Boolean,
        onReadyToLaunch: (RomEntry) -> Unit,
    ) {
        val title = rom.formattedTitle(GrafxPrefs.coreConfigState.value.romDisplayNameMode == 1)
        streamStatusState.value = context.getString(R.string.sgw_stream_preparing)
        streamProgressState.value = Triple(title, 0L, rom.sgwFileSizeBytes)
        val job = scope.launch {
            val res = SgwDirectPlayManager.streamAndPrepareRom(
                context = context,
                rom = rom,
                onProgress = { dl, total ->
                    streamStatusState.value = context.getString(R.string.sgw_stream_downloading)
                    streamProgressState.value = Triple(title, dl, total)
                },
                isCancelled = isCancelled,
            )
            streamProgressState.value = null
            activeJobSetter(null)
            res.onSuccess { playable ->
                onReadyToLaunch(rom.copy(stagedLocalPath = playable.absolutePath))
            }.onFailure { err ->
                if (!isCancelled()) {
                    Toast.makeText(
                        context,
                        err.message ?: context.getString(R.string.err_download_failed),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
        activeJobSetter(job)
    }

    fun showAutoDismissTopToast(
        scope: CoroutineScope,
        state: MutableState<String?>,
        previousJob: Job?,
        message: String,
    ): Job {
        previousJob?.cancel()
        state.value = message
        return scope.launch {
            delay(2500L)
            state.value = null
        }
    }
}
