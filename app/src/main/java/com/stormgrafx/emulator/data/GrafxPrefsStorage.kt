package com.stormgrafx.emulator.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.documentfile.provider.DocumentFile
import com.stormgrafx.emulator.model.CheatItem
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.model.PhysicalAction
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.model.RomFilter
import com.stormgrafx.emulator.model.RomModFilter
import com.stormgrafx.emulator.model.RomSortMode
import com.stormgrafx.emulator.model.RomViewMode
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.sgw.SgwInstalledMeta
import com.stormgrafx.emulator.vulkandriver.InstalledVulkanDriver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

abstract class GrafxPrefsStorageBase {
    protected val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    protected lateinit var prefs: SharedPreferences
    protected val isPrefsInitialized: Boolean get() = ::prefs.isInitialized
    protected val romCacheLock = Any()
    protected val cachedRomsHydrated = AtomicBoolean(false)
    protected val sgwMetaHydrated = AtomicBoolean(false)
    protected val vulkanDriversHydrated = AtomicBoolean(false)

    protected val _cachedRomsFlow = MutableStateFlow<List<RomEntry>>(emptyList())
    val cachedRomsFlow: StateFlow<List<RomEntry>> = _cachedRomsFlow.asStateFlow()
    protected val _sgwInstalledMetaFlow = MutableStateFlow<Map<String, SgwInstalledMeta>>(emptyMap())
    val sgwInstalledMetaFlow: StateFlow<Map<String, SgwInstalledMeta>> = _sgwInstalledMetaFlow.asStateFlow()

    val coreConfigState = mutableStateOf(GrafxCoreConfig())
    val skinStates: Map<ConsoleSystem, MutableState<String>> by lazy {
        ConsoleSystem.entries.associateWith { mutableStateOf(defaultSkinFor(it)) }
    }
    val skinDimmingStates: Map<ConsoleSystem, MutableIntState> by lazy {
        ConsoleSystem.entries.associateWith { mutableIntStateOf(100) }
    }
    val overlayStates: Map<ConsoleSystem, MutableState<SystemOverlayProfile>> by lazy {
        ConsoleSystem.entries.associateWith { mutableStateOf(defaultOverlayFor(it)) }
    }

    val romFoldersState = mutableStateOf<List<String>>(emptyList())
    val raHardcoreState = mutableStateOf(false)
    val installedVulkanDriversState = mutableStateOf<List<InstalledVulkanDriver>>(emptyList())
    val coverCacheGenState = mutableStateOf(0)
    val shaderParamsState = mutableStateOf<Map<String, Float>>(emptyMap())
    val activeQuickSlotState = mutableIntStateOf(1)
    val keyMapRevisionState = mutableIntStateOf(0)
    val raStateRevision = mutableIntStateOf(0)
    val autoSkinBezelState = mutableStateOf(false)
    protected val preferred3dSkinStates: Map<ConsoleSystem, MutableState<String>> by lazy {
        ConsoleSystem.entries.associateWith { mutableStateOf(defaultSkinFor(it)) }
    }
    protected val preferredBezelStates: Map<ConsoleSystem, MutableState<String>> by lazy {
        ConsoleSystem.entries.associateWith { mutableStateOf("") }
    }
    protected var romFoldersDirty: Boolean = false

    abstract fun defaultSkinFor(system: ConsoleSystem): String
    abstract fun defaultOverlayFor(system: ConsoleSystem): SystemOverlayProfile
    abstract fun setSkinKey(system: ConsoleSystem, key: String)
    abstract fun setSkinDimming(system: ConsoleSystem, percent: Int)
    abstract fun updateOverlayProfile(system: ConsoleSystem, transform: (SystemOverlayProfile) -> SystemOverlayProfile)

    fun consumeRomFoldersDirty(): Boolean {
        val d = romFoldersDirty
        romFoldersDirty = false
        return d
    }

    fun getLastUpdateCheckEpochMs(): Long =
        if (::prefs.isInitialized) prefs.getLong("last_update_check_epoch_ms", 0L) else 0L

    fun setLastUpdateCheckEpochMs(ms: Long) {
        if (::prefs.isInitialized) prefs.edit().putLong("last_update_check_epoch_ms", ms).apply()
    }

    protected fun loadRomFolders(): List<String> {
        val raw = prefs.getString("rom_folder_uris_json", null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
            if (parsed != null) {
                return parsed.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            }
        }
        val legacy = prefs.getStringSet("rom_folder_uris", null)
        if (!legacy.isNullOrEmpty()) {
            val migrated = legacy.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            saveRomFolders(migrated)
            return migrated
        }
        return emptyList()
    }

    protected fun saveRomFolders(list: List<String>) {
        val clean = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs.edit()
            .putString("rom_folder_uris_json", json.encodeToString(clean))
            .putStringSet("rom_folder_uris", HashSet(clean))
            .apply()
    }

    fun getRomFolders(): Set<String> = romFoldersState.value.toSet()

    fun getRomFoldersList(): List<String> = romFoldersState.value

    fun addRomFolder(uriString: String) {
        val trimmed = uriString.trim()
        if (trimmed.isBlank()) return
        val current = romFoldersState.value
        if (trimmed in current) return
        val next = current + trimmed
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    fun removeRomFolder(uriString: String) {
        val current = romFoldersState.value
        if (uriString !in current) return
        val next = current.filterNot { it == uriString }
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    protected fun decodeCachedRomsFromDisk(): List<RomEntry> {
        if (!::prefs.isInitialized) return emptyList()
        val raw = prefs.getString("cached_roms_json", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<RomEntry>>(raw) }.getOrDefault(emptyList())
    }

    fun getCachedRoms(): List<RomEntry> {
        if (!::prefs.isInitialized) return emptyList()
        if (cachedRomsHydrated.get()) return _cachedRomsFlow.value
        synchronized(romCacheLock) {
            if (cachedRomsHydrated.get()) return _cachedRomsFlow.value
            val loaded = decodeCachedRomsFromDisk()
            _cachedRomsFlow.value = loaded
            cachedRomsHydrated.set(true)
            return loaded
        }
    }

    fun saveCachedRoms(roms: List<RomEntry>) {
        if (!::prefs.isInitialized) return
        val localOnly = roms.filter { !it.isCloudSgw }
        synchronized(romCacheLock) {
            prefs.edit().putString("cached_roms_json", json.encodeToString(localOnly)).apply()
            _cachedRomsFlow.value = localOnly
            cachedRomsHydrated.set(true)
        }
    }

    fun pruneMissingCachedRoms(context: Context): List<RomEntry> {
        if (!::prefs.isInitialized) return emptyList()
        val cached = getCachedRoms()
        val meta = getSgwInstalledMeta()
        val unreachable = RemovableStorageHelper.findUnreachableFolderPrefixes(context, getRomFoldersList())
        val existingRoms = cached.filter { rom ->
            RemovableStorageHelper.isUriUnderUnreachableFolder(rom.uriString, unreachable) ||
                doesRomExistOnDisk(context, rom.uriString)
        }
        if (existingRoms.size != cached.size) {
            saveCachedRoms(existingRoms)
        }
        val existingUris = existingRoms.mapTo(HashSet(existingRoms.size)) { it.uriString }
        val staleMetaKeys = meta.keys.filter { key ->
            key !in existingUris &&
                !RemovableStorageHelper.isUriUnderUnreachableFolder(key, unreachable) &&
                !doesRomExistOnDisk(context, key)
        }
        if (staleMetaKeys.isNotEmpty()) {
            val cleaned = meta.toMutableMap()
            staleMetaKeys.forEach { cleaned.remove(it) }
            saveSgwInstalledMetaMap(cleaned)
        }
        return existingRoms
    }

    private fun doesRomExistOnDisk(context: Context, uriStr: String): Boolean {
        if (uriStr.isBlank()) return false
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        val scheme = uri.scheme
        if (scheme == null || scheme == "file") {
            val path = uri.path ?: uriStr
            val f = File(path)
            return f.exists() && f.isFile && f.length() > 0L
        }
        val docExists = runCatching {
            DocumentFile.fromSingleUri(context, uri)?.let { it.exists() && it.isFile }
        }.getOrNull()
        if (docExists == true) return true
        val fdExists = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize > 0L } ?: false
        }.getOrDefault(false)
        if (fdExists) return true
        if (scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (docId != null && docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                val f = File("/storage/emulated/0", rel)
                return f.exists() && f.isFile && f.length() > 0L
            }
        }
        return false
    }

    fun getCachedRaGameIds(): MutableMap<String, Int> {
        val raw = prefs.getString("ra_hash_gameid_cache_v1", null) ?: return mutableMapOf()
        return runCatching { json.decodeFromString<Map<String, Int>>(raw).toMutableMap() }.getOrDefault(mutableMapOf())
    }

    fun saveCachedRaGameIds(map: Map<String, Int>) {
        prefs.edit().putString("ra_hash_gameid_cache_v1", json.encodeToString(map)).apply()
    }

    fun getCheatsForRom(romKey: String): List<CheatItem> {
        val raw = prefs.getString("cheats_$romKey", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<CheatItem>>(raw) }.getOrDefault(emptyList())
    }

    fun saveCheatsForRom(romKey: String, cheats: List<CheatItem>) {
        prefs.edit().putString("cheats_$romKey", json.encodeToString(cheats)).apply()
    }

    fun getRomFilter(): RomFilter {
        val name = prefs.getString("rom_filter", RomFilter.ALL.name) ?: RomFilter.ALL.name
        return runCatching { RomFilter.valueOf(name) }.getOrDefault(RomFilter.ALL)
    }

    fun setRomFilter(filter: RomFilter) {
        prefs.edit().putString("rom_filter", filter.name).apply()
    }

    fun getPlatformFilter(): ConsoleSystem? {
        val name = prefs.getString("rom_platform_filter", "") ?: ""
        if (name.isBlank()) return null
        return runCatching { ConsoleSystem.valueOf(name) }.getOrNull()
    }

    fun setPlatformFilter(system: ConsoleSystem?) {
        prefs.edit().putString("rom_platform_filter", system?.name ?: "").apply()
    }

    fun getRomModFilter(): RomModFilter {
        val key = prefs.getString("rom_mod_filter", "none") ?: "none"
        return when {
            key == "none" -> RomModFilter.NONE
            key == "any_mod" -> RomModFilter.ANY_MOD
            key.startsWith("tag:") -> RomModFilter.SPECIFIC(key.removePrefix("tag:"))
            else -> RomModFilter.NONE
        }
    }

    fun setRomModFilter(filter: RomModFilter) {
        val key = when (filter) {
            RomModFilter.NONE -> "none"
            RomModFilter.ANY_MOD -> "any_mod"
            is RomModFilter.SPECIFIC -> "tag:${filter.tag}"
        }
        prefs.edit().putString("rom_mod_filter", key).apply()
    }

    fun getRomSortMode(): RomSortMode {
        val name = prefs.getString("rom_sort_mode", RomSortMode.TITLE.name) ?: RomSortMode.TITLE.name
        return runCatching { RomSortMode.valueOf(name) }.getOrDefault(RomSortMode.TITLE)
    }

    fun setRomSortMode(mode: RomSortMode) {
        prefs.edit().putString("rom_sort_mode", mode.name).apply()
    }

    fun getRomViewMode(): RomViewMode {
        val name = prefs.getString("rom_view_mode", RomViewMode.LIST.name) ?: RomViewMode.LIST.name
        return runCatching { RomViewMode.valueOf(name) }.getOrDefault(RomViewMode.LIST)
    }

    fun setRomViewMode(mode: RomViewMode) {
        prefs.edit().putString("rom_view_mode", mode.name).apply()
    }

    private fun keyMapPrefKey(playerPort: Int, action: PhysicalAction): String =
        if (playerPort == 1) "key_map_p2_${action.name}" else "key_map_${action.name}"

    fun getKeyCodeForAction(action: PhysicalAction): Int = getKeyCodeForAction(0, action)

    fun getKeyCodeForAction(playerPort: Int, action: PhysicalAction): Int {
        keyMapRevisionState.intValue
        val def = if (playerPort == 1 && action.coreKeyMask == 0) 0 else action.defaultKeyCode
        return prefs.getInt(keyMapPrefKey(playerPort, action), def)
    }

    fun setKeyCodeForAction(action: PhysicalAction, keyCode: Int) = setKeyCodeForAction(0, action, keyCode)

    fun setKeyCodeForAction(playerPort: Int, action: PhysicalAction, keyCode: Int) {
        prefs.edit().putInt(keyMapPrefKey(playerPort, action), keyCode).apply()
        keyMapRevisionState.intValue++
    }

    fun clearKeyCodeForAction(action: PhysicalAction) = clearKeyCodeForAction(0, action)

    fun clearKeyCodeForAction(playerPort: Int, action: PhysicalAction) {
        prefs.edit().putInt(keyMapPrefKey(playerPort, action), 0).apply()
        keyMapRevisionState.intValue++
    }

    fun clearAllKeyMappings(playerPort: Int = 0) {
        val edit = prefs.edit()
        PhysicalAction.entries.forEach { edit.putInt(keyMapPrefKey(playerPort, it), 0) }
        edit.apply()
        keyMapRevisionState.intValue++
    }

    fun resetKeyMappings(playerPort: Int = 0) {
        val edit = prefs.edit()
        PhysicalAction.entries.forEach { edit.remove(keyMapPrefKey(playerPort, it)) }
        edit.apply()
        keyMapRevisionState.intValue++
    }

    fun getGamepadDeadzonePercent(playerPort: Int): Int {
        keyMapRevisionState.intValue
        if (!::prefs.isInitialized) return 18
        val key = if (playerPort == 1) "gamepad_deadzone_p2" else "gamepad_deadzone_p1"
        return prefs.getInt(key, 18).coerceIn(5, 50)
    }

    fun setGamepadDeadzonePercent(playerPort: Int, percent: Int) {
        if (!::prefs.isInitialized) return
        val key = if (playerPort == 1) "gamepad_deadzone_p2" else "gamepad_deadzone_p1"
        prefs.edit().putInt(key, percent.coerceIn(5, 50)).apply()
        keyMapRevisionState.intValue++
    }

    // --- Pause Menu Tile Customization ---
    fun getHiddenPauseTiles(): Set<String> = prefs.getStringSet("pause_menu_hidden_tiles", emptySet()) ?: emptySet()
    fun setHiddenPauseTiles(keys: Set<String>) {
        prefs.edit().putStringSet("pause_menu_hidden_tiles", keys).apply()
    }

    fun getActiveQuickSlot(): Int = if (::prefs.isInitialized) activeQuickSlotState.intValue else 1
    fun setActiveQuickSlot(slot: Int) {
        val clamped = slot.coerceIn(1, 10)
        activeQuickSlotState.intValue = clamped
        if (::prefs.isInitialized) prefs.edit().putInt("active_quick_slot", clamped).apply()
    }

    // --- RetroAchievements settings ---
    fun getRaUsername(): String { raStateRevision.intValue; return prefs.getString("ra_username", "") ?: "" }
    fun getRaToken(): String { raStateRevision.intValue; return prefs.getString("ra_token", "") ?: "" }
    fun isRaEnabled(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_enabled", true) }
    fun isRaHardcore(): Boolean = raHardcoreState.value
    fun isRaRichPresence(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_rich_presence", true) }
    fun isRaEncore(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_encore", false) }
    fun isRaUnofficial(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_unofficial", false) }
    fun isRaNotifications(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_notifications", true) }
    fun isRaOfflineSoftcore(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_offline_softcore", true) }
    fun isRaChallengeIndicators(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_challenge_indicators", true) }
    fun isRaProgressIndicators(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_progress_indicators", true) }
    fun isRaLeaderboardIndicators(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_leaderboard_indicators", true) }
    fun isLeaderboardPopupsEnabled(): Boolean = isRaLeaderboardIndicators()
    fun getRaNotifPosition(): String { raStateRevision.intValue; return prefs.getString("ra_notif_position", "top") ?: "top" }
    fun getRaNotifStyle(): String { raStateRevision.intValue; return prefs.getString("ra_notif_style", "detailed") ?: "detailed" }
    fun getRaNotifSound(): String { raStateRevision.intValue; return prefs.getString("ra_notif_sound", "chime") ?: "chime" }

    fun getRaPendingQueueCount(): Int {
        val raw = getRaPendingQueueJson()
        return runCatching { org.json.JSONArray(raw).length() }.getOrDefault(0)
    }

    fun getRaPoints(): Int { raStateRevision.intValue; return prefs.getInt("ra_points", 0) }
    fun getRaSoftcorePoints(): Int { raStateRevision.intValue; return prefs.getInt("ra_softcore_points", 0) }
    fun getRaRank(): Int { raStateRevision.intValue; return prefs.getInt("ra_rank", 0) }
    fun getRaMotto(): String { raStateRevision.intValue; return prefs.getString("ra_motto", "") ?: "" }

    fun setRaCredentials(username: String, token: String) {
        prefs.edit().putString("ra_username", username).putString("ra_token", token).apply()
        raStateRevision.intValue++
    }

    fun setRaProfileStats(points: Int, softcorePoints: Int, rank: Int, motto: String) {
        prefs.edit()
            .putInt("ra_points", points)
            .putInt("ra_softcore_points", softcorePoints)
            .putInt("ra_rank", rank)
            .putString("ra_motto", motto)
            .apply()
        raStateRevision.intValue++
    }

    fun setRaEnabled(v: Boolean) { prefs.edit().putBoolean("ra_enabled", v).apply(); raStateRevision.intValue++ }
    fun setRaHardcore(v: Boolean) {
        raHardcoreState.value = v
        prefs.edit().putBoolean("ra_hardcore", v).apply()
        raStateRevision.intValue++
    }
    fun setRaRichPresence(v: Boolean) { prefs.edit().putBoolean("ra_rich_presence", v).apply(); raStateRevision.intValue++ }
    fun setRaEncore(v: Boolean) { prefs.edit().putBoolean("ra_encore", v).apply(); raStateRevision.intValue++ }
    fun setRaUnofficial(v: Boolean) { prefs.edit().putBoolean("ra_unofficial", v).apply(); raStateRevision.intValue++ }
    fun setRaNotifications(v: Boolean) { prefs.edit().putBoolean("ra_notifications", v).apply(); raStateRevision.intValue++ }
    fun setRaOfflineSoftcore(v: Boolean) { prefs.edit().putBoolean("ra_offline_softcore", v).apply(); raStateRevision.intValue++ }
    fun setRaChallengeIndicators(v: Boolean) { prefs.edit().putBoolean("ra_challenge_indicators", v).apply(); raStateRevision.intValue++ }
    fun setRaProgressIndicators(v: Boolean) { prefs.edit().putBoolean("ra_progress_indicators", v).apply(); raStateRevision.intValue++ }
    fun setRaLeaderboardIndicators(v: Boolean) { prefs.edit().putBoolean("ra_leaderboard_indicators", v).apply(); raStateRevision.intValue++ }
    fun setLeaderboardPopupsEnabled(v: Boolean) { setRaLeaderboardIndicators(v) }
    fun setRaNotifPosition(v: String) { prefs.edit().putString("ra_notif_position", v).apply(); raStateRevision.intValue++ }
    fun setRaNotifStyle(v: String) { prefs.edit().putString("ra_notif_style", v).apply(); raStateRevision.intValue++ }
    fun setRaNotifSound(v: String) { prefs.edit().putString("ra_notif_sound", v).apply(); raStateRevision.intValue++ }

    fun getRaPendingQueueJson(): String {
        raStateRevision.intValue
        return try {
            prefs.getString("ra_pending_queue", "[]")?.takeIf { it.isNotBlank() } ?: "[]"
        } catch (_: ClassCastException) {
            val legacy = runCatching { prefs.getStringSet("ra_pending_queue", emptySet()) }.getOrNull().orEmpty()
            val arr = org.json.JSONArray()
            for (item in legacy) {
                val id = item.toIntOrNull() ?: continue
                arr.put(org.json.JSONObject().apply {
                    put("kind", "achievement")
                    put("id", id)
                    put("hardcore", false)
                    put("score", 0)
                    put("hash", "")
                    put("timestamp", System.currentTimeMillis())
                })
            }
            val migrated = arr.toString()
            prefs.edit().remove("ra_pending_queue").putString("ra_pending_queue", migrated).apply()
            migrated
        }
    }

    fun saveRaPendingQueueJson(jsonArrayStr: String) {
        prefs.edit().putString("ra_pending_queue", jsonArrayStr).apply()
        raStateRevision.intValue++
    }

    fun clearRaPendingQueue() { prefs.edit().remove("ra_pending_queue").apply(); raStateRevision.intValue++ }

    fun clearRaAccount() {
        prefs.edit()
            .remove("ra_username")
            .remove("ra_token")
            .remove("ra_points")
            .remove("ra_softcore_points")
            .remove("ra_rank")
            .remove("ra_motto")
            .apply()
        raStateRevision.intValue++
    }

    fun getSkippedUpdateVersion(): String = prefs.getString("skipped_update_version", "") ?: ""
    fun setSkippedUpdateVersion(ver: String) {
        prefs.edit().putString("skipped_update_version", ver).apply()
    }

    protected fun decodeSgwMetaFromDisk(): Map<String, SgwInstalledMeta> {
        if (!::prefs.isInitialized) return emptyMap()
        val raw = prefs.getString("sgw_installed_meta_v1", null) ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, SgwInstalledMeta>>(raw) }.getOrDefault(emptyMap())
    }

    fun getSgwInstalledMeta(): Map<String, SgwInstalledMeta> {
        if (!::prefs.isInitialized) return emptyMap()
        if (sgwMetaHydrated.get()) return _sgwInstalledMetaFlow.value
        synchronized(romCacheLock) {
            if (sgwMetaHydrated.get()) return _sgwInstalledMetaFlow.value
            val loaded = decodeSgwMetaFromDisk()
            _sgwInstalledMetaFlow.value = loaded
            sgwMetaHydrated.set(true)
            return loaded
        }
    }

    fun putSgwInstalledMeta(meta: SgwInstalledMeta) {
        saveSgwInstalledMeta(meta)
    }

    fun saveSgwInstalledMeta(meta: SgwInstalledMeta) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val map = getSgwInstalledMeta().toMutableMap()
            map[meta.uriString] = meta
            prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(map)).apply()
            _sgwInstalledMetaFlow.value = map.toMap()
            sgwMetaHydrated.set(true)
        }
    }

    fun saveSgwInstalledMetaMap(map: Map<String, SgwInstalledMeta>) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val copy = map.toMap()
            prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(copy)).apply()
            _sgwInstalledMetaFlow.value = copy
            sgwMetaHydrated.set(true)
        }
    }

    fun removeSgwInstalledMeta(uriString: String) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val map = getSgwInstalledMeta().toMutableMap()
            if (map.remove(uriString) != null) {
                prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(map)).apply()
                _sgwInstalledMetaFlow.value = map.toMap()
                sgwMetaHydrated.set(true)
            }
        }
    }

    val sgwCloudFavoritesState = mutableStateOf<Set<String>>(emptySet())

    fun getSgwCloudFavorites(): Set<String> {
        if (!::prefs.isInitialized) return emptySet()
        val raw = prefs.getStringSet("sgw_cloud_favorites_v1", null) ?: emptySet()
        val set = raw.toSet()
        if (sgwCloudFavoritesState.value != set) sgwCloudFavoritesState.value = set
        return set
    }

    fun toggleSgwCloudFavorite(uriString: String) {
        if (!::prefs.isInitialized || uriString.isBlank()) return
        val next = getSgwCloudFavorites().toMutableSet()
        if (!next.add(uriString)) next.remove(uriString)
        prefs.edit().putStringSet("sgw_cloud_favorites_v1", next).apply()
        sgwCloudFavoritesState.value = next.toSet()
    }

    protected fun loadInstalledVulkanDrivers(): List<InstalledVulkanDriver> {
        if (!::prefs.isInitialized) return emptyList()
        val raw = prefs.getString("installed_vulkan_drivers", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<InstalledVulkanDriver>>(raw) }
            .getOrDefault(emptyList())
            .filter { File(it.soPath).isFile }
    }

    fun getInstalledVulkanDrivers(): List<InstalledVulkanDriver> {
        if (!::prefs.isInitialized) return emptyList()
        if (!vulkanDriversHydrated.get()) {
            val loaded = loadInstalledVulkanDrivers()
            installedVulkanDriversState.value = loaded
            vulkanDriversHydrated.set(true)
        }
        return installedVulkanDriversState.value
    }

    fun saveInstalledVulkanDrivers(drivers: List<InstalledVulkanDriver>) {
        installedVulkanDriversState.value = drivers
        vulkanDriversHydrated.set(true)
        prefs.edit().putString("installed_vulkan_drivers", json.encodeToString(drivers)).commit()
    }

    fun getFsrSharpness(): Int = coreConfigState.value.fsrSharpness.coerceIn(0, 100)
    fun getFsrQualityMode(): Int = coreConfigState.value.fsrQualityMode.coerceIn(0, 5)
    fun isFrameGenerationEnabled(): Boolean = coreConfigState.value.frameGenerationEnabled

    fun saveOverlayProfile(system: ConsoleSystem, profile: SystemOverlayProfile) {
        updateOverlayProfile(system) { profile }
    }

    protected fun loadShaderParams(): Map<String, Float> {
        if (!::prefs.isInitialized) return emptyMap()
        val raw = prefs.getString("retroarch_shader_params_v1", null) ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, Float>>(raw) }.getOrDefault(emptyMap())
    }

    fun getShaderParams(): Map<String, Float> = shaderParamsState.value

    fun setShaderParam(key: String, value: Float) {
        val trimmed = key.trim()
        if (trimmed.isEmpty() || !value.isFinite()) return
        val next = shaderParamsState.value.toMutableMap()
        next[trimmed] = value
        shaderParamsState.value = next
        if (::prefs.isInitialized) {
            prefs.edit().putString("retroarch_shader_params_v1", json.encodeToString(next)).apply()
        }
    }

    fun clearShaderParams() {
        shaderParamsState.value = emptyMap()
        if (::prefs.isInitialized) {
            prefs.edit().remove("retroarch_shader_params_v1").apply()
        }
    }

    fun getShaderChainConfigJson(): String {
        if (!::prefs.isInitialized) return ""
        return prefs.getString("retroarch_shader_chain_json", "") ?: ""
    }

    fun setShaderChainConfigJson(rawJson: String) {
        if (!::prefs.isInitialized) return
        prefs.edit().putString("retroarch_shader_chain_json", rawJson).apply()
    }

    fun resetAllSettings() {
        val defaultCfg = GrafxCoreConfig()
        prefs.edit().putString("core_config_json", json.encodeToString(defaultCfg)).apply()
        coreConfigState.value = defaultCfg
        ConsoleSystem.entries.forEach { sys ->
            setSkinKey(sys, defaultSkinFor(sys))
            setSkinDimming(sys, 100)
            updateOverlayProfile(sys) { defaultOverlayFor(sys) }
        }
        resetKeyMappings()
        clearShaderParams()
        setActiveQuickSlot(1)
        prefs.edit().remove("pause_menu_hidden_tiles").remove("retroarch_shader_chain_json").apply()
    }

    fun exportAllPrefsJson(): String {
        val skinsMap = ConsoleSystem.entries.associate { it.name.lowercase() to (skinStates[it]?.value ?: defaultSkinFor(it)) }
        val dimmingMap = ConsoleSystem.entries.associate { it.name.lowercase() to (skinDimmingStates[it]?.intValue ?: 100) }
        val overlaysMap = ConsoleSystem.entries.associate { it.name.lowercase() to (overlayStates[it]?.value ?: defaultOverlayFor(it)) }
        return buildString {
            appendLine("{")
            appendLine("  \"skins\": ${json.encodeToString(skinsMap)},")
            appendLine("  \"skinDimming\": ${json.encodeToString(dimmingMap)},")
            appendLine("  \"coreConfig\": ${json.encodeToString(coreConfigState.value)},")
            appendLine("  \"overlays\": ${json.encodeToString(overlaysMap)}")
            append("}")
        }
    }
}
