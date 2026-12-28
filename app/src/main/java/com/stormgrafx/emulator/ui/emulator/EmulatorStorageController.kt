package com.stormgrafx.emulator.ui.emulator

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import androidx.compose.runtime.mutableStateOf
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.RomEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.grafx.NativeCore
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * IO-Offloaded Save States, Screenshots, Periodic Autosave, Soft-Patching, Media Swap & SRAM:
 * - Uses reusable pixel array + direct ByteBuffer copyPixelsFromBuffer (ZERO per-save IntArray swizzle: GRAFX-028).
 * - Performs all file I/O & PNG compression strictly on Dispatchers.IO (never on Dispatchers.Main).
 */
internal class EmulatorStorageController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val coreLock: ReentrantLock,
    private val getNativeHandle: () -> Long,
    private val getRom: () -> RomEntry?,
    private val isRunning: () -> Boolean,
    private val isPaused: () -> Boolean,
    private val isRaHardcore: () -> Boolean,
    private val hasRaSession: () -> Boolean,
    private val onRequestVideoRender: () -> Unit,
    private val onResumeFromPatch: () -> Unit,
    private val showToast: (String) -> Unit,
) {
    companion object {
        const val PERIODIC_AUTOSAVE_SLOT = 99
        private const val STORM_ERR_HARDCORE_BLOCKED = -11
    }

    val mediaSlotLabelsState = mutableStateOf<Map<Int, String>>(emptyMap())
    var sessionStartMs: Long = 0L

    private var periodicAutoSaveJob: Job? = null
    private var lastPeriodicAutoSaveMs: Long = 0L

    // Reusable buffers for zero-swizzle ByteBuffer frame capture (GRAFX-028)
    private val captureLock = Any()
    private val captureWh = IntArray(2)
    private var reusablePixels: IntArray = IntArray(0)
    private var reusableByteBuf: ByteBuffer? = null

    private fun captureCurrentFrameBitmapLocked(h: Long): Bitmap? {
        NativeCore.nativeGetVideoInfo(h, captureWh)
        val w = captureWh[0].coerceAtLeast(160)
        val height = captureWh[1].coerceAtLeast(144)
        val count = w * height
        synchronized(captureLock) {
            if (reusablePixels.size < count) {
                reusablePixels = IntArray(count)
            }
            if (NativeCore.nativeCopyFrame(h, reusablePixels, w, NativeCore.PIXEL_FORMAT_RGBA8888) != 0) {
                return null
            }
            val neededBytes = count * 4
            var buf = reusableByteBuf
            if (buf == null || buf.capacity() < neededBytes) {
                buf = ByteBuffer.allocateDirect(neededBytes).order(ByteOrder.nativeOrder())
                reusableByteBuf = buf
            }
            buf.clear()
            buf.asIntBuffer().put(reusablePixels, 0, count)
            buf.rewind()
            return Bitmap.createBitmap(w, height, Bitmap.Config.ARGB_8888).apply {
                copyPixelsFromBuffer(buf)
            }
        }
    }

    fun saveStateSlot(slot: Int, silent: Boolean = false) {
        val rom = getRom() ?: return
        scope.launch(Dispatchers.IO) {
            val file = RomRepository.getStateFile(context, rom, slot)
            val thumbFile = RomRepository.getStateThumbFile(context, rom, slot)
            var rc = -1
            var progBytes: ByteArray? = null
            var capturedBmp: Bitmap? = null
            val saveRaProg = hasRaSession()

            coreLock.withLock {
                val h = getNativeHandle()
                if (h == 0L) return@launch
                rc = NativeCore.nativeSaveStateFile(h, file.absolutePath)
                if (rc == 0) {
                    if (saveRaProg) {
                        progBytes = NativeCore.raSerializeProgress(h)
                    }
                    capturedBmp = captureCurrentFrameBitmapLocked(h)
                }
            }

            if (rc == 0) {
                if (saveRaProg) {
                    val progFile = File("${file.absolutePath}.raprog")
                    val bytes = progBytes
                    if (bytes != null && bytes.isNotEmpty()) {
                        runCatching { progFile.writeBytes(bytes) }
                    } else if (progFile.exists()) {
                        progFile.delete()
                    }
                }
                capturedBmp?.let { bmp ->
                    runCatching {
                        FileOutputStream(thumbFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
                    }
                    bmp.recycle()
                }
                if (!silent) {
                    val msg = if (slot == 0) {
                        context.getString(R.string.toast_quicksave_ok)
                    } else {
                        context.getString(R.string.toast_slot_saved_fmt, slot)
                    }
                    showToast(msg)
                }
            }
        }
    }

    fun loadStateSlot(slot: Int) {
        if (isRaHardcore()) {
            showToast(context.getString(R.string.ra_hardcore_blocked_load_state))
            return
        }
        val rom = getRom() ?: return
        scope.launch(Dispatchers.IO) {
            val file = RomRepository.getStateFile(context, rom, slot)
            if (!file.exists()) {
                showToast(context.getString(R.string.toast_slot_empty_fmt, slot))
                return@launch
            }
            val progFile = File("${file.absolutePath}.raprog")
            val progBytes = if (progFile.exists() && hasRaSession()) {
                runCatching { progFile.readBytes() }.getOrNull()
            } else {
                null
            }
            val rc = coreLock.withLock {
                val h = getNativeHandle()
                if (h == 0L) return@launch
                val res = NativeCore.nativeLoadStateFile(h, file.absolutePath)
                if (res == 0 && progBytes != null && progBytes.isNotEmpty()) {
                    NativeCore.raDeserializeProgress(h, progBytes)
                }
                res
            }
            if (rc == STORM_ERR_HARDCORE_BLOCKED) {
                showToast(context.getString(R.string.ra_hardcore_blocked_load_state))
            } else if (rc == 0) {
                onRequestVideoRender()
                val msg = if (slot == 0) {
                    context.getString(R.string.toast_quickload_ok)
                } else {
                    context.getString(R.string.toast_slot_loaded_fmt, slot)
                }
                showToast(msg)
            }
        }
    }

    fun loadPeriodicAutosave() {
        if (isRaHardcore()) {
            showToast(context.getString(R.string.ra_hardcore_blocked_load_state))
            return
        }
        val rom = getRom() ?: return
        val file = RomRepository.getStateFile(context, rom, PERIODIC_AUTOSAVE_SLOT)
        if (!file.exists()) {
            showToast("${context.getString(R.string.save_periodic_title)}: ${context.getString(R.string.empty_slot)}")
            return
        }
        loadStateSlot(PERIODIC_AUTOSAVE_SLOT)
    }

    fun startPeriodicAutoSaveLoop() {
        periodicAutoSaveJob?.cancel()
        lastPeriodicAutoSaveMs = System.currentTimeMillis()
        periodicAutoSaveJob = scope.launch(Dispatchers.IO) {
            while (isActive && isRunning()) {
                delay(15_000L)
                val intervalMin = GrafxPrefs.coreConfigState.value.periodicAutoSaveMin
                if (intervalMin <= 0 || isPaused() || isRaHardcore() || getNativeHandle() == 0L) continue
                val now = System.currentTimeMillis()
                if (now - lastPeriodicAutoSaveMs >= intervalMin * 60_000L) {
                    lastPeriodicAutoSaveMs = now
                    // GRAFX-028: runs strictly on Dispatchers.IO without bouncing to Dispatchers.Main!
                    saveStateSlot(PERIODIC_AUTOSAVE_SLOT, silent = true)
                }
            }
        }
    }

    fun stopPeriodicAutoSaveLoop() {
        periodicAutoSaveJob?.cancel()
        periodicAutoSaveJob = null
    }

    fun captureAndSaveScreenshot() {
        val rom = getRom() ?: return
        scope.launch(Dispatchers.IO) {
            val bmp = coreLock.withLock {
                val h = getNativeHandle()
                if (h == 0L) null else captureCurrentFrameBitmapLocked(h)
            } ?: return@launch
            val dir = com.stormgrafx.emulator.data.StormUserStorage.resolveSubdir(context, "screenshots")
            val safeTitle = rom.displayTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "shot" }
            val outFile = File(dir, "${safeTitle}_${System.currentTimeMillis()}.png")
            val saved = runCatching {
                FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                true
            }.getOrDefault(false)
            bmp.recycle()
            showToast(
                if (saved) context.getString(R.string.toast_screenshot_saved_fmt, outFile.name)
                else context.getString(R.string.toast_screenshot_fail),
            )
        }
    }

    fun applySoftPatchFromUri(uri: Uri) {
        if (isRaHardcore()) {
            showToast(context.getString(R.string.ra_hardcore_blocked_patch))
            return
        }
        val rom = getRom() ?: return
        scope.launch(Dispatchers.IO) {
            val baseRom = RomRepository.materializeRomToCache(context, rom)
            val cachePatch = File(context.cacheDir, "active_soft_patch_${System.currentTimeMillis()}.patch")
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(cachePatch).use { output -> input.copyTo(output) }
                }
                cachePatch.exists() && cachePatch.length() > 4L
            }.getOrDefault(false)

            if (baseRom == null || !copied) {
                cachePatch.delete()
                showToast(context.getString(R.string.toast_patch_read_fail))
                return@launch
            }
            val patchedDir = File(context.cacheDir, "patched_roms").apply { mkdirs() }
            val patchedOut = File(patchedDir, "${RomRepository.getRomStorageKey(rom)}_live_${baseRom.name}")
            val patchRc = NativeCore.nativeApplyPatchFile(baseRom.absolutePath, cachePatch.absolutePath, patchedOut.absolutePath)
            cachePatch.delete()

            if (patchRc == 0 && patchedOut.isFile && patchedOut.length() > 0L) {
                val loadRc = coreLock.withLock {
                    val h = getNativeHandle()
                    if (h == 0L) -1 else {
                        val rc = NativeCore.nativeLoadRomFile(h, patchedOut.absolutePath)
                        if (rc == 0) NativeCore.nativeReset(h)
                        rc
                    }
                }
                withContext(Dispatchers.Main) {
                    if (loadRc == 0) {
                        onResumeFromPatch()
                        onRequestVideoRender()
                        showToast(context.getString(R.string.toast_patch_applied))
                    } else {
                        showToast(context.getString(R.string.toast_patch_incompatible))
                    }
                }
            } else {
                patchedOut.delete()
                showToast(context.getString(R.string.toast_patch_incompatible))
            }
        }
    }

    fun cleanMediaDisplayTitle(rawName: String, fallbackTitle: String = ""): String {
        val candidate = rawName.ifBlank { fallbackTitle }.substringAfterLast('/').substringAfterLast('\\').trim()
        if (candidate.isEmpty()) return ""
        return candidate
            .replace(Regex("""\.[A-Za-z0-9]{1,5}$"""), "")
            .replace('_', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifBlank { candidate }
    }

    fun swapMediaFromUri(slot: Int, uri: Uri) {
        scope.launch(Dispatchers.IO) {
            val origName = RomRepository.resolveFileName(context, uri)
            val mediaFile = RomRepository.materializeUriToCache(context, uri, "media_swap")
            if (mediaFile == null || !mediaFile.isFile) {
                showToast(context.getString(R.string.toast_media_swap_fail))
                return@launch
            }
            val rc = coreLock.withLock {
                val h = getNativeHandle()
                if (h != 0L) NativeCore.nativeSwapMedia(h, slot, mediaFile.absolutePath) else -1
            }
            val cleanLabel = cleanMediaDisplayTitle(origName, mediaFile.name)
            withContext(Dispatchers.Main) {
                if (rc == 0) {
                    mediaSlotLabelsState.value = mediaSlotLabelsState.value + (slot to cleanLabel)
                    showToast(context.getString(R.string.toast_media_swapped_fmt, slot + 1, cleanLabel))
                } else {
                    showToast(context.getString(R.string.toast_media_swap_fail))
                }
            }
        }
    }

    fun ejectMediaSlot(slot: Int) {
        val rc = coreLock.withLock {
            val h = getNativeHandle()
            if (h != 0L) NativeCore.nativeSwapMedia(h, slot, null) else -1
        }
        if (rc == 0) {
            mediaSlotLabelsState.value = mediaSlotLabelsState.value - slot
            showToast(context.getString(R.string.toast_media_ejected_fmt, slot + 1))
        } else {
            showToast(context.getString(R.string.toast_media_swap_fail))
        }
    }

    fun flushSramIfDirty() {
        val rom = getRom() ?: return
        coreLock.withLock {
            val h = getNativeHandle()
            if (h != 0L && NativeCore.nativeIsSramDirty(h)) {
                val sramFile = RomRepository.getSramFile(context, rom)
                NativeCore.nativeSaveSramFile(h, sramFile.absolutePath)
            }
        }
    }

    fun saveAutoStateOnExit(isHardcore: Boolean) {
        val rom = getRom() ?: return
        if (isHardcore || !GrafxPrefs.coreConfigState.value.autoSaveOnExit) return
        val file = RomRepository.getStateFile(context, rom, 0)
        coreLock.withLock {
            val h = getNativeHandle()
            if (h != 0L) runCatching { NativeCore.nativeSaveStateFile(h, file.absolutePath) }
        }
    }

    fun flushSramAndPlaytime() {
        val rom = getRom() ?: return
        coreLock.withLock {
            val h = getNativeHandle()
            if (h != 0L) {
                val sramFile = RomRepository.getSramFile(context, rom)
                NativeCore.nativeSaveSramFile(h, sramFile.absolutePath)
            }
        }
        if (sessionStartMs > 0L) {
            val deltaSec = ((System.currentTimeMillis() - sessionStartMs) / 1000L).coerceAtLeast(0L)
            sessionStartMs = System.currentTimeMillis()
            val list = GrafxPrefs.getCachedRoms().map {
                if (it.uriString == rom.uriString) {
                    it.copy(lastPlayedEpochMs = System.currentTimeMillis(), totalPlaySeconds = it.totalPlaySeconds + deltaSec)
                } else it
            }
            GrafxPrefs.saveCachedRoms(list)
        }
    }
}
