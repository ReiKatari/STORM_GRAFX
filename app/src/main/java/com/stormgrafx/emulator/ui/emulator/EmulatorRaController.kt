package com.stormgrafx.emulator.ui.emulator

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.data.RaAchievementBadge
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.ui.ra.RaMeasuredProgress
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.ui.ra.RaActiveLeaderboardData
import com.stormgrafx.emulator.ui.ra.RaUnlockToastData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.grafx.NativeCore
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

internal class EmulatorRaController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val coreLock: ReentrantLock,
    private val getNativeHandle: () -> Long,
    private val isRunning: () -> Boolean,
    private val isPaused: () -> Boolean,
    private val getRom: () -> RomEntry?,
    private val getActiveSystem: () -> ConsoleSystem,
    private val isFastForward: () -> Boolean,
    private val disableSlowMotion: () -> Unit,
    private val applyCoreConfigLocked: (Long, RomEntry) -> Unit,
    private val applyCheatsLocked: (Long, List<com.stormgrafx.emulator.model.CheatItem>) -> Unit,
    private val requestVideoRender: () -> Unit,
    private val showToast: (String) -> Unit,
) {
    companion object {
        private const val RA_EVT_ACH_TRIGGERED = 1
        private const val RA_EVT_ACH_PRIMED = 2
        private const val RA_EVT_ACH_UNPRIMED = 3
        private const val RA_EVT_ACH_MEASURED = 4
        private const val RA_EVT_LBOARD_STARTED = 5
        private const val RA_EVT_LBOARD_UPDATED = 6
        private const val RA_EVT_LBOARD_CANCELED = 7
        private const val RA_EVT_LBOARD_TRIGGERED = 8
        private const val RA_EVT_ACH_RESET = 9
    }

    val raSessionState = mutableStateOf<RaGameSession?>(null)
    val raHardcoreActive = AtomicBoolean(false)
    val raHardcoreActiveState = mutableStateOf(false)
    val showSwitchToHardcoreDialogState = mutableStateOf(false)
    val raStartupBannerState = mutableStateOf<Pair<RaGameSession, Boolean>?>(null)
    val raUnlockToastState = mutableStateOf<RaUnlockToastData?>(null)
    val raMeasuredPillState = mutableStateOf<String?>(null)
    val raActiveLeaderboardState = mutableStateOf<RaActiveLeaderboardData?>(null)
    val raPrimedMapState = mutableStateOf<Map<Int, RaAchievementBadge>>(emptyMap())
    val raMeasuredMapState = mutableStateOf<Map<Int, RaMeasuredProgress>>(emptyMap())
    val raRichPresenceState = mutableStateOf("")

    @Volatile private var activeRaHash: String = ""
    @Volatile var lastRaLoggedInState: Boolean = false
    private var raPollJob: Job? = null
    private var raPingJob: Job? = null
    private var raBannerJob: Job? = null
    private var raUnlockToastJob: Job? = null
    private var raMeasuredPillJob: Job? = null

    fun onCoreReset() {
        raPrimedMapState.value = emptyMap()
        raMeasuredMapState.value = emptyMap()
        raActiveLeaderboardState.value = null
    }

    fun startInitialSessionOnIo(effectiveRomFile: File) {
        lastRaLoggedInState = RetroAchievementsClient.isLoggedIn()
        if (!lastRaLoggedInState) return
        scope.launch(Dispatchers.IO) {
            val loadedHash = coreLock.withLock {
                val h = getNativeHandle()
                if (h != 0L) NativeCore.raGetLoadedRomHash(h) else null
            }
            val raHash = loadedHash?.takeIf { it.isNotBlank() }
                ?: NativeCore.nativeComputeRaHash(effectiveRomFile.absolutePath, getActiveSystem().platformId)
            if (raHash.isNullOrBlank()) return@launch
            activeRaHash = raHash
            val session = RetroAchievementsClient.lookupGameSession(raHash) ?: return@launch
            raSessionState.value = session
            val activeHc = raHardcoreActive.get()
            RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
            coreLock.withLock {
                val h = getNativeHandle()
                if (h != 0L) activateRaRuntimeLocked(h, session, activeHc)
            }
            showRaStartupBanner(session, activeHc)
            startRaLoops()
        }
    }

    fun refreshRaSessionAsync() {
        val rom = getRom() ?: return
        if (!RetroAchievementsClient.isLoggedIn()) {
            raPollJob?.cancel()
            raPingJob?.cancel()
            raSessionState.value = null
            if (raHardcoreActive.get()) {
                raHardcoreActive.set(false)
                raHardcoreActiveState.value = false
                coreLock.withLock {
                    val h = getNativeHandle()
                    if (h != 0L) {
                        NativeCore.setHardcoreMode(h, false)
                        NativeCore.raClearAll(h)
                    }
                }
            }
            return
        }
        scope.launch(Dispatchers.IO) {
            val loadedHash = coreLock.withLock {
                val h = getNativeHandle()
                if (h != 0L) NativeCore.raGetLoadedRomHash(h) else null
            }
            val raHash = loadedHash?.takeIf { it.isNotBlank() }
                ?: RomRepository.materializeRomToCache(context, rom)?.let { cachedRom ->
                    NativeCore.nativeComputeRaHash(cachedRom.absolutePath, getActiveSystem().platformId)
                }
                ?: return@launch
            activeRaHash = raHash
            val session = RetroAchievementsClient.lookupGameSession(raHash) ?: return@launch
            val wasNull = raSessionState.value == null
            raSessionState.value = session
            if (wasNull) {
                val activeHc = RetroAchievementsClient.isHardcore()
                raHardcoreActive.set(activeHc)
                raHardcoreActiveState.value = activeHc
                RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
                coreLock.withLock {
                    val h = getNativeHandle()
                    if (h != 0L) {
                        NativeCore.setHardcoreMode(h, activeHc)
                        applyCoreConfigLocked(h, rom)
                        if (activeHc) NativeCore.nativeCheatsClear(h)
                        activateRaRuntimeLocked(h, session, activeHc)
                    }
                }
                showRaStartupBanner(session, activeHc)
                startRaLoops()
            }
        }
    }

    fun syncOnResume() {
        if (getNativeHandle() == 0L || !isRunning()) return
        val isLoggedInNow = RetroAchievementsClient.isLoggedIn()
        val wantHardcore = isLoggedInNow && GrafxPrefs.isRaHardcore()
        val wasHardcore = raHardcoreActive.get()
        if (wantHardcore && !wasHardcore) {
            executeSwitchToHardcore()
        } else if (!wantHardcore && wasHardcore) {
            performSwitchToCasual(persistPref = false)
        } else if (!isLoggedInNow && raSessionState.value != null) {
            refreshRaSessionAsync()
        } else if (isLoggedInNow && !lastRaLoggedInState && raSessionState.value == null) {
            refreshRaSessionAsync()
        }
        lastRaLoggedInState = isLoggedInNow
    }

    fun activateRaRuntimeLocked(h: Long, session: RaGameSession, hardcore: Boolean) {
        NativeCore.raClearAll(h)
        for (ach in session.achievements) {
            val alreadyUnlocked = if (hardcore) ach.unlockedHardcore else ach.unlocked
            if (ach.flags == 3 && ach.memAddr.isNotBlank() && !alreadyUnlocked) {
                NativeCore.raActivateAchievement(h, ach.id, ach.memAddr)
            }
        }
        for (lb in session.leaderboards) {
            if (!lb.hidden && lb.mem.isNotBlank()) {
                NativeCore.raActivateLeaderboard(h, lb.id, lb.mem, lb.format.ifBlank { "VALUE" })
            }
        }
        if (session.richPresencePatch.isNotBlank() && (hardcore || GrafxPrefs.isRaRichPresence())) {
            NativeCore.raActivateRichPresence(h, session.richPresencePatch)
        }
    }

    fun requestRaModeSwitch(targetHardcore: Boolean) {
        if (targetHardcore == raHardcoreActive.get()) {
            GrafxPrefs.setRaHardcore(targetHardcore)
            return
        }
        if (!targetHardcore) {
            performSwitchToCasual(persistPref = true)
        } else {
            showSwitchToHardcoreDialogState.value = true
        }
    }

    fun performSwitchToCasual(persistPref: Boolean = true) {
        if (persistPref) GrafxPrefs.setRaHardcore(false)
        raHardcoreActive.set(false)
        raHardcoreActiveState.value = false
        coreLock.withLock {
            val h = getNativeHandle()
            if (h != 0L) {
                NativeCore.setHardcoreMode(h, false)
                getRom()?.let { rom ->
                    applyCoreConfigLocked(h, rom)
                    if (PerGameRuntimeOverrides.load(context, rom).areCheatsEnabled()) {
                        val cheats = GrafxPrefs.getCheatsForRom(RomRepository.getRomStorageKey(rom))
                        applyCheatsLocked(h, cheats)
                    } else {
                        NativeCore.nativeCheatsClear(h)
                    }
                }
                raSessionState.value?.let { activateRaRuntimeLocked(h, it, false) }
            }
        }
        showToast(context.getString(R.string.ra_switched_casual_toast))
        val sess = raSessionState.value
        if (RetroAchievementsClient.isLoggedIn() && sess != null) {
            showRaStartupBanner(sess, false)
            val hash = activeRaHash.ifBlank { sess.gameHash }
            if (hash.isNotBlank()) {
                scope.launch(Dispatchers.IO) { runCatching { RetroAchievementsClient.startSession(sess.gameId, hash, false) } }
            }
        } else {
            refreshRaSessionAsync()
        }
    }

    fun executeSwitchToHardcore() {
        GrafxPrefs.setRaHardcore(true)
        GrafxPrefs.setRaRichPresence(true)
        raHardcoreActive.set(true)
        raHardcoreActiveState.value = true
        disableSlowMotion()
        onCoreReset()

        coreLock.withLock {
            val h = getNativeHandle()
            if (h != 0L) {
                NativeCore.nativeCheatsClear(h)
                if (isFastForward()) {
                    val raw = GrafxPrefs.coreConfigState.value.fastForwardMultiplier
                    val clamped = if (raw <= 0f || raw >= 12f) 0.0f else raw.coerceAtLeast(1.0f)
                    NativeCore.nativeSetFastForward(h, clamped)
                }
                getRom()?.let { applyCoreConfigLocked(h, it) }
                NativeCore.setHardcoreMode(h, true)
                NativeCore.nativeReset(h)
                NativeCore.raReset(h)
                raSessionState.value?.let { activateRaRuntimeLocked(h, it, true) }
            }
        }
        requestVideoRender()
        showToast(context.getString(R.string.ra_switched_hardcore_toast))
        val sess = raSessionState.value
        if (sess != null) {
            showRaStartupBanner(sess, true)
            val hash = activeRaHash.ifBlank { sess.gameHash }
            if (hash.isNotBlank()) {
                scope.launch(Dispatchers.IO) { runCatching { RetroAchievementsClient.startSession(sess.gameId, hash, true) } }
            }
            startRaLoops()
        } else if (RetroAchievementsClient.isLoggedIn()) {
            refreshRaSessionAsync()
        }
    }

    fun shutdown() {
        raPollJob?.cancel()
        raPingJob?.cancel()
        raBannerJob?.cancel()
        raUnlockToastJob?.cancel()
        raMeasuredPillJob?.cancel()
        RetroAchievementsClient.currentCoreName = null
    }

    private fun showRaStartupBanner(session: RaGameSession, hardcore: Boolean) {
        raBannerJob?.cancel()
        raBannerJob = scope.launch(Dispatchers.Main) {
            raStartupBannerState.value = session to hardcore
            delay(4000L)
            raStartupBannerState.value = null
        }
    }

    private fun showRaUnlockToast(ach: RaAchievementBadge, hardcore: Boolean) {
        if (!GrafxPrefs.isRaNotifications()) return
        raUnlockToastJob?.cancel()
        raUnlockToastJob = scope.launch(Dispatchers.Main) {
            raUnlockToastState.value = RaUnlockToastData(ach, hardcore)
            delay(3600L)
            raUnlockToastState.value = null
        }
    }

    private fun showRaMeasuredPill(text: String) {
        if (!GrafxPrefs.isRaProgressIndicators()) return
        raMeasuredPillJob?.cancel()
        raMeasuredPillJob = scope.launch(Dispatchers.Main) {
            raMeasuredPillState.value = text
            delay(2800L)
            raMeasuredPillState.value = null
        }
    }

    private fun startRaLoops() {
        raPollJob?.cancel()
        raPingJob?.cancel()
        raPollJob = scope.launch(Dispatchers.Default) {
            while (isActive && isRunning()) {
                delay(100L)
                if (isPaused() || getNativeHandle() == 0L) continue
                val events = mutableListOf<String>()
                var rpText = ""
                coreLock.withLock {
                    val h = getNativeHandle()
                    if (h != 0L) {
                        while (true) {
                            val ev = NativeCore.raPollEvent(h) ?: break
                            events.add(ev)
                        }
                        rpText = NativeCore.raGetRichPresence(h).orEmpty()
                    }
                }
                if (rpText.isNotBlank() || events.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        if (rpText.isNotBlank()) raRichPresenceState.value = rpText
                        events.forEach { handleRaEvent(it) }
                    }
                }
            }
        }
        raPingJob = scope.launch(Dispatchers.IO) {
            delay(5_000L)
            while (isActive && isRunning()) {
                runCatching {
                val sess = withContext(Dispatchers.Main) { raSessionState.value }
                val hash = activeRaHash
                if (sess != null && hash.isNotBlank() && getNativeHandle() != 0L) {
                    val rp = coreLock.withLock {
                        val h = getNativeHandle()
                        if (h != 0L) NativeCore.raGetRichPresence(h).orEmpty() else ""
                    }
                    if (rp.isNotBlank()) withContext(Dispatchers.Main) { raRichPresenceState.value = rp }
                    RetroAchievementsClient.sendPing(sess.gameId, hash, rp, raHardcoreActive.get())
                }
                }
                delay(120_000L)
            }
        }
    }

    private fun handleRaEvent(rawEvent: String) {
        val parts = rawEvent.split('|', limit = 5)
        val type = parts.getOrNull(0)?.toIntOrNull() ?: return
        val id = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val value = parts.getOrNull(2)?.toLongOrNull() ?: 0L
        val target = parts.getOrNull(3)?.toLongOrNull() ?: 0L
        val formatted = parts.getOrNull(4) ?: ""
        val sess = raSessionState.value ?: return
        val isHc = raHardcoreActive.get()

        when (type) {
            RA_EVT_ACH_TRIGGERED -> {
                val ach = sess.achievements.firstOrNull { it.id == id } ?: return
                val updatedList = sess.achievements.map {
                    if (it.id == id) it.copy(unlocked = true, unlockedCasual = true, unlockedHardcore = it.unlockedHardcore || isHc) else it
                }
                raSessionState.value = sess.copy(achievements = updatedList)
                raPrimedMapState.value = raPrimedMapState.value - id
                raMeasuredMapState.value = raMeasuredMapState.value - id
                coreLock.withLock {
                    val h = getNativeHandle()
                    if (h != 0L) NativeCore.raDeactivateAchievement(h, id)
                }
                showRaUnlockToast(ach, isHc)
                val hash = activeRaHash.ifBlank { sess.gameHash }
                scope.launch(Dispatchers.IO) { runCatching { RetroAchievementsClient.awardAchievement(id, isHc, hash) } }
            }
            RA_EVT_ACH_PRIMED -> sess.achievements.firstOrNull { it.id == id }?.let { raPrimedMapState.value = raPrimedMapState.value + (id to it) }
            RA_EVT_ACH_UNPRIMED, RA_EVT_ACH_RESET -> raPrimedMapState.value = raPrimedMapState.value - id
            RA_EVT_ACH_MEASURED -> {
                val ach = sess.achievements.firstOrNull { it.id == id }
                raMeasuredMapState.value = raMeasuredMapState.value + (id to RaMeasuredProgress(value, target, formatted))
                val label = formatted.ifBlank { "$value/$target" }
                showRaMeasuredPill(if (ach != null) "${ach.title}: $label" else label)
            }
            RA_EVT_LBOARD_STARTED, RA_EVT_LBOARD_UPDATED -> {
                if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                    val lb = sess.leaderboards.firstOrNull { it.id == id }
                    val scoreLabel = formatted.ifBlank { value.toString() }
                    raActiveLeaderboardState.value = RaActiveLeaderboardData(
                        id = id,
                        title = lb?.title ?: context.getString(R.string.ra_leaderboard_fallback_fmt, id),
                        scoreText = scoreLabel,
                    )
                }
            }
            RA_EVT_LBOARD_CANCELED -> if (raActiveLeaderboardState.value?.id == id) raActiveLeaderboardState.value = null
            RA_EVT_LBOARD_TRIGGERED -> {
                if (raActiveLeaderboardState.value?.id == id) raActiveLeaderboardState.value = null
                val lb = sess.leaderboards.firstOrNull { it.id == id }
                val scoreLabel = formatted.ifBlank { value.toString() }
                if (isHc) {
                    val hash = activeRaHash.ifBlank { sess.gameHash }
                    scope.launch(Dispatchers.IO) { runCatching { RetroAchievementsClient.submitLeaderboard(id, value.toInt(), hash, true) } }
                    if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                        showToast(context.getString(R.string.ra_lb_submitted_fmt, lb?.title ?: context.getString(R.string.ra_leaderboard_fallback_fmt, id), scoreLabel))
                    }
                }
            }
        }
    }
}
