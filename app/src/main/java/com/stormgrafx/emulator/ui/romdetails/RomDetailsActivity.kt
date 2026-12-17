package com.stormgrafx.emulator.ui.romdetails

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BoxArtRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.data.RomSaveFileManager
import com.stormgrafx.emulator.model.RomEntry
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.sgw.SgwDirectPlayManager
import com.stormgrafx.emulator.ui.emulator.EmulatorActivity
import com.stormgrafx.emulator.ui.library.MainActivityCloudAndDelete
import com.stormgrafx.emulator.ui.library.SgwStreamDownloadDialog
import com.stormgrafx.emulator.ui.ra.RetroAchievementsAccountDialog
import kotlinx.coroutines.Job
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.StormWatermelonTheme
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ru.stormgames.grafx.NativeCore

class RomDetailsActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_ROM_JSON = "extra_rom_json"
        const val EXTRA_INITIAL_TAB = "extra_initial_tab"

        fun createIntent(
            context: Context,
            rom: RomEntry,
            initialTab: RomDetailsTab = RomDetailsTab.OVERVIEW,
        ): Intent {
            val serializer = Json { encodeDefaults = true; ignoreUnknownKeys = true }
            return Intent(context, RomDetailsActivity::class.java).apply {
                putExtra(EXTRA_ROM_JSON, serializer.encodeToString(rom))
                putExtra(EXTRA_INITIAL_TAB, initialTab.name)
            }
        }
    }

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    private val romState = mutableStateOf<RomEntry?>(null)
    private val boxArtPathState = mutableStateOf<String?>(null)
    private val hasCustomCoverState = mutableStateOf(false)
    private val hasSaveFileState = mutableStateOf(false)
    private val raSessionState = mutableStateOf<RaGameSession?>(null)
    private val raLoadingState = mutableStateOf(false)
    private val showFullCoverState = mutableStateOf(false)
    private val showRaLoginState = mutableStateOf(false)
    private val pendingImportSaveUriState = mutableStateOf<Uri?>(null)
    private val sgwStreamState = mutableStateOf<Triple<String, Long, Long>?>(null)
    private val sgwStreamStatusState = mutableStateOf("")
    private var sgwStreamJob: Job? = null
    @Volatile private var sgwStreamCancelled = false

    private val patchPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = romState.value ?: return@registerForActivityResult
        if (uri != null) {
            com.stormgrafx.emulator.data.RemovableStorageHelper.takePersistableUriPermissionSafe(contentResolver, uri)
            updateCurrentRom { it.copy(softPatchUri = uri.toString()) }
            Toast.makeText(this, getString(R.string.toast_patch_linked), Toast.LENGTH_SHORT).show()
        }
    }

    private val coverPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = romState.value ?: return@registerForActivityResult
        if (uri != null) {
            lifecycleScope.launch {
                val saved = BoxArtRepository.saveCustomCover(this@RomDetailsActivity, rom, uri)
                if (saved != null) {
                    boxArtPathState.value = saved
                    hasCustomCoverState.value = true
                    Toast.makeText(this@RomDetailsActivity, getString(R.string.custom_cover_updated), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@RomDetailsActivity, getString(R.string.custom_cover_error), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val saveImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingImportSaveUriState.value = uri
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)

        val parsed = intent.getStringExtra(EXTRA_ROM_JSON)?.let { raw ->
            runCatching { json.decodeFromString<RomEntry>(raw) }.getOrNull()
        }
        if (parsed == null) {
            finish()
            return
        }

        // Pull latest cached copy in case it was updated elsewhere
        val latest = GrafxPrefs.getCachedRoms().firstOrNull { it.uriString == parsed.uriString } ?: parsed
        romState.value = latest

        val initialTab = intent.getStringExtra(EXTRA_INITIAL_TAB)?.let { name ->
            runCatching { RomDetailsTab.valueOf(name) }.getOrNull()
        } ?: RomDetailsTab.OVERVIEW

        refreshArtAndSaveState(latest)
        loadRaSession(latest)

        setContent {
            StormWatermelonTheme {
                val rom = romState.value ?: return@StormWatermelonTheme
                val installedMeta = remember(rom.uriString) {
                    GrafxPrefs.getSgwInstalledMeta()[rom.uriString]
                }
                val isRaLoggedIn = GrafxPrefs.getRaUsername().isNotBlank() && GrafxPrefs.getRaToken().isNotBlank()

                RomDetailsScreen(
                    rom = rom,
                    boxArtPath = boxArtPathState.value,
                    hasCustomCover = hasCustomCoverState.value,
                    hasSaveFile = hasSaveFileState.value,
                    installedMeta = installedMeta,
                    initialTab = initialTab,
                    isRaLoggedIn = isRaLoggedIn,
                    raSession = raSessionState.value,
                    raLoading = raLoadingState.value,
                    onNavigateBack = { finish() },
                    onLaunchRom = { launchRomOrStream(rom) },
                    onToggleFavorite = {
                        if (rom.isCloudSgw) {
                            GrafxPrefs.toggleSgwCloudFavorite(rom.uriString)
                            romState.value = rom.copy(isFavorite = !rom.isFavorite)
                        } else {
                            updateCurrentRom { it.copy(isFavorite = !it.isFavorite) }
                        }
                    },
                    onSetCustomName = { name -> updateCurrentRom { it.copy(customName = name) } },
                    onSetCoreOverride = { ov -> updateCurrentRom { it.copy(coreOverride = ov) } },
                    onPickSoftPatch = { patchPicker.launch(arrayOf("*/*")) },
                    onClearSoftPatch = { updateCurrentRom { it.copy(softPatchUri = "") } },
                    onPickCustomCover = { coverPicker.launch(arrayOf("image/*")) },
                    onRefreshAutoCover = { refreshAutoCover(rom) },
                    onResetCustomCover = { resetCustomCover(rom) },
                    onOpenFullScreenCover = { showFullCoverState.value = true },
                    onSendSaveFile = { RomSaveFileManager.shareSaveFile(this, rom) },
                    onImportSaveFile = { saveImportPicker.launch(arrayOf("*/*")) },
                    onResetPlayStats = {
                        updateCurrentRom { it.copy(lastPlayedEpochMs = 0L, totalPlaySeconds = 0L) }
                    },
                    onOpenRaLogin = { showRaLoginState.value = true },
                    onRetryRaLoad = { loadRaSession(rom) },
                )

                if (showFullCoverState.value) {
                    FullScreenCoverDialog(
                        rom = rom,
                        boxArtPath = boxArtPathState.value,
                        hasCustomCover = hasCustomCoverState.value,
                        onPickCustomCover = { coverPicker.launch(arrayOf("image/*")) },
                        onResetCustomCover = { resetCustomCover(rom) },
                        onDismiss = { showFullCoverState.value = false },
                    )
                }

                sgwStreamState.value?.let { (streamTitle, dlBytes, totBytes) ->
                    SgwStreamDownloadDialog(
                        title = streamTitle,
                        downloadedBytes = dlBytes,
                        totalBytes = totBytes,
                        statusText = sgwStreamStatusState.value,
                        onCancel = {
                            sgwStreamCancelled = true
                            sgwStreamJob?.cancel()
                            sgwStreamJob = null
                            sgwStreamState.value = null
                        },
                    )
                }

                if (showRaLoginState.value) {
                    RetroAchievementsAccountDialog(
                        onDismiss = {
                            showRaLoginState.value = false
                            romState.value?.let { loadRaSession(it) }
                        },
                    )
                }

                pendingImportSaveUriState.value?.let { importUri ->
                    val colors = watermelon
                    val title = rom.formattedTitle(GrafxPrefs.coreConfigState.value.romDisplayNameMode == 1)
                    StormDsDialogScaffold(
                        onDismiss = { pendingImportSaveUriState.value = null },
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
                                            .clickable { pendingImportSaveUriState.value = null }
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
                                            .clickable {
                                                pendingImportSaveUriState.value = null
                                                lifecycleScope.launch {
                                                    val res = RomSaveFileManager.validateAndImportSaveFile(this@RomDetailsActivity, rom, importUri)
                                                    val msgRes = when (res) {
                                                        RomSaveFileManager.ImportResult.SUCCESS -> {
                                                            hasSaveFileState.value = true
                                                            R.string.rom_save_file_import_success
                                                        }
                                                        RomSaveFileManager.ImportResult.INVALID_FILE -> R.string.rom_save_file_import_invalid
                                                        RomSaveFileManager.ImportResult.FAILED -> R.string.rom_save_file_import_failed
                                                    }
                                                    Toast.makeText(this@RomDetailsActivity, getString(msgRes), Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(stringResource(R.string.ok), color = Color.White, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        supportActionBar?.hide()
        AppThemeManager.applyImmersiveFullscreen(this)
        romState.value?.let { cur ->
            val refreshed = GrafxPrefs.getCachedRoms().firstOrNull { it.uriString == cur.uriString } ?: cur
            romState.value = refreshed
            refreshArtAndSaveState(refreshed)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            AppThemeManager.applyImmersiveFullscreen(this)
        }
    }

    private fun updateCurrentRom(transform: (RomEntry) -> RomEntry) {
        val current = romState.value ?: return
        val updatedEntry = transform(current)
        romState.value = updatedEntry
        RomRepository.updateRomInCache(current.uriString, transform)
    }

    private fun refreshArtAndSaveState(rom: RomEntry) {
        val cfg = GrafxPrefs.coreConfigState.value
        lifecycleScope.launch(Dispatchers.IO) {
            val custom = BoxArtRepository.hasCustomCover(this@RomDetailsActivity, rom)
            val saveExists = RomSaveFileManager.hasSaveFile(this@RomDetailsActivity, rom)
            val cached = BoxArtRepository.getCachedBoxArtPath(
                this@RomDetailsActivity,
                rom,
                allowLibretro = cfg.showLibretroCovers && !rom.isCloudSgw,
                allowRa = cfg.showRaCovers && !rom.isCloudSgw,
            ) ?: if (rom.isCloudSgw) {
                SgwDirectPlayManager.resolveOrFetchCloudCover(this@RomDetailsActivity, rom)
            } else {
                null
            }
            withContext(Dispatchers.Main) {
                hasCustomCoverState.value = custom
                hasSaveFileState.value = saveExists
                boxArtPathState.value = cached
            }
        }
    }

    private fun refreshAutoCover(rom: RomEntry) {
        lifecycleScope.launch {
            val path = BoxArtRepository.fetchOrGetBoxArt(
                this@RomDetailsActivity,
                rom,
                useLibretro = true,
                useRa = GrafxPrefs.coreConfigState.value.showRaCovers,
                forceRefresh = true,
            )
            if (path != null) {
                boxArtPathState.value = path
                Toast.makeText(this@RomDetailsActivity, getString(R.string.toast_cover_updated), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@RomDetailsActivity, getString(R.string.toast_cover_not_found), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun resetCustomCover(rom: RomEntry) {
        lifecycleScope.launch(Dispatchers.IO) {
            val removed = BoxArtRepository.clearCustomCover(this@RomDetailsActivity, rom)
            val cfg = GrafxPrefs.coreConfigState.value
            val fallback = BoxArtRepository.getCachedBoxArtPath(
                this@RomDetailsActivity,
                rom,
                allowLibretro = cfg.showLibretroCovers,
                allowRa = cfg.showRaCovers,
            )
            withContext(Dispatchers.Main) {
                hasCustomCoverState.value = false
                boxArtPathState.value = fallback
                if (removed) {
                    Toast.makeText(this@RomDetailsActivity, getString(R.string.custom_cover_removed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun loadRaSession(rom: RomEntry) {
        if (GrafxPrefs.getRaUsername().isBlank() || GrafxPrefs.getRaToken().isBlank()) {
            raSessionState.value = null
            raLoadingState.value = false
            return
        }
        raLoadingState.value = true
        lifecycleScope.launch {
            val hash = withContext(Dispatchers.IO) {
                if (rom.isCloudSgw) return@withContext rom.md5
                val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull() ?: return@withContext rom.md5
                val f = RomRepository.materializeUriToCache(this@RomDetailsActivity, uri, "ra_details")
                val computed = f?.let { NativeCore.nativeComputeRaHash(it.absolutePath, rom.platform) }
                f?.delete()
                computed ?: rom.md5
            }
            raSessionState.value = RetroAchievementsClient.lookupGameSession(hash)
            raLoadingState.value = false
        }
    }

    private fun launchRomOrStream(rom: RomEntry) {
        if (!rom.isCloudSgw) {
            launchRom(rom)
            return
        }
        sgwStreamCancelled = false
        MainActivityCloudAndDelete.launchCloudSgwRom(
            context = this,
            scope = lifecycleScope,
            rom = rom,
            streamProgressState = sgwStreamState,
            streamStatusState = sgwStreamStatusState,
            activeJobSetter = { sgwStreamJob = it },
            isCancelled = { sgwStreamCancelled },
            onReadyToLaunch = { staged -> launchRom(staged) },
        )
    }

    private fun launchRom(rom: RomEntry) {
        val intent = Intent(this, EmulatorActivity::class.java).apply {
            putExtra(EmulatorActivity.EXTRA_ROM_JSON, json.encodeToString(rom))
        }
        startActivity(intent)
    }
}
