package com.stormgrafx.emulator.ui.emulator

import android.content.Context
import androidx.annotation.StringRes
import androidx.preference.PreferenceManager
import com.stormgrafx.emulator.R

interface PauseOptionId {
    val key: String
    @get:StringRes
    val textResource: Int
}

enum class GrafxPauseMenuOption(
    override val key: String,
    @StringRes override val textResource: Int,
) : PauseOptionId {
    SAVE_STATE("save_state", R.string.pause_save_state),
    LOAD_STATE("load_state", R.string.pause_load_state),
    QUICK_SLOT_CAROUSEL("quick_slot_carousel", R.string.quick_slot_carousel_title),
    LOAD_PERIODIC_AUTOSAVE("load_periodic_autosave", R.string.load_periodic_auto_save),
    FAST_FORWARD("fast_forward", R.string.pause_fast_forward),
    SLOW_MOTION("slow_motion", R.string.slow_motion_toggle),
    FRAME_ADVANCE("frame_advance", R.string.frame_advance_step),
    REWIND("rewind", R.string.pause_rewind),
    KEYBOARD("keyboard", R.string.pause_keyboard),
    SWAP_MEDIA("swap_media", R.string.pause_swap_media),
    TAKE_SCREENSHOT("screenshot", R.string.pause_screenshot),
    SKINS("skins", R.string.skin_bezel_unified_title),
    OVERLAY("overlay", R.string.pause_overlay),
    SCREEN("screen", R.string.pause_screen),
    VIDEO("video", R.string.pause_video),
    AUDIO("audio", R.string.pause_audio),
    NEC_HARDWARE("nec_hardware", R.string.pause_nec_hardware),
    CHEATS("cheats", R.string.pause_cheats),
    RAM_FINDER("ram_finder", R.string.pause_ram_finder),
    PATCH("patch", R.string.pause_patch),
    VIEW_ACHIEVEMENTS("achievements", R.string.pause_achievements),
    SETTINGS("settings", R.string.settings),
    RESET("reset", R.string.pause_reset),
    EXIT("exit", R.string.pause_exit),
}

class PauseMenuCustomizationStore(
    private val context: Context,
    private val isFirmwareMode: Boolean = false,
) {
    private val prefs by lazy { PreferenceManager.getDefaultSharedPreferences(context) }
    private val keyPrefix: String = if (isFirmwareMode) "firmware_" else ""

    companion object {
        const val KEY_CUSTOM_ORDER = "pause_menu_custom_order"
        const val KEY_HIDDEN_ITEMS = "pause_menu_hidden_items"
        const val KEY_INDIVIDUALLY_PINNED = "pause_menu_individually_pinned"

        val DEFAULT_EXTENDED_OPTIONS: Set<GrafxPauseMenuOption> = setOf(
            GrafxPauseMenuOption.QUICK_SLOT_CAROUSEL,
            GrafxPauseMenuOption.LOAD_PERIODIC_AUTOSAVE,
            GrafxPauseMenuOption.SLOW_MOTION,
            GrafxPauseMenuOption.FRAME_ADVANCE,
            GrafxPauseMenuOption.TAKE_SCREENSHOT,
            GrafxPauseMenuOption.VIDEO,
            GrafxPauseMenuOption.AUDIO,
            GrafxPauseMenuOption.NEC_HARDWARE,
            GrafxPauseMenuOption.RAM_FINDER,
            GrafxPauseMenuOption.PATCH,
        )
    }

    data class CustomizationStats(
        val totalAvailable: Int,
        val visibleCount: Int,
        val hiddenCount: Int,
        val hasCustomOrder: Boolean,
    )

    private val customOrderKey: String get() = "${keyPrefix}$KEY_CUSTOM_ORDER"
    private val hiddenItemsKey: String get() = "${keyPrefix}$KEY_HIDDEN_ITEMS"
    private val individuallyPinnedKey: String get() = "${keyPrefix}$KEY_INDIVIDUALLY_PINNED"

    internal fun optionName(option: PauseOptionId): String {
        return (option as? Enum<*>)?.name ?: option.key
    }

    fun isProtectedOption(option: PauseOptionId): Boolean {
        return option == GrafxPauseMenuOption.SETTINGS
    }

    fun getCustomOrder(): List<String> {
        val raw = prefs.getString(customOrderKey, null) ?: return emptyList()
        return raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun saveCustomOrder(order: List<String>) {
        val csv = order.joinToString(",")
        prefs.edit().putString(customOrderKey, csv).apply()
    }

    fun getHiddenItems(): Set<String> {
        return prefs.getStringSet(hiddenItemsKey, emptySet())?.toSet() ?: emptySet()
    }

    fun saveHiddenItems(hidden: Set<String>) {
        // Enforce protection: SETTINGS can never be hidden
        val safeHidden = hidden.filterNot {
            it == GrafxPauseMenuOption.SETTINGS.name || it == GrafxPauseMenuOption.SETTINGS.key
        }.toSet()
        prefs.edit().putStringSet(hiddenItemsKey, safeHidden).apply()
    }

    fun getIndividuallyPinned(): Set<String> {
        return prefs.getStringSet(individuallyPinnedKey, emptySet())?.toSet() ?: emptySet()
    }

    fun saveIndividuallyPinned(pinned: Set<String>) {
        prefs.edit().putStringSet(individuallyPinnedKey, pinned.toSet()).apply()
    }

    fun resetToDefaults() {
        prefs.edit()
            .remove(customOrderKey)
            .remove(hiddenItemsKey)
            .remove(individuallyPinnedKey)
            .apply()
    }

    fun isExtendedOption(option: PauseOptionId): Boolean {
        return option in DEFAULT_EXTENDED_OPTIONS
    }

    fun isOptionVisible(option: PauseOptionId, isExtendedEnabled: Boolean): Boolean {
        return isOptionVisible(
            option = option,
            isExtendedEnabled = isExtendedEnabled,
            hiddenItems = getHiddenItems(),
            individuallyPinned = getIndividuallyPinned(),
        )
    }

    fun isOptionVisible(
        option: PauseOptionId,
        isExtendedEnabled: Boolean,
        hiddenItems: Set<String>,
        individuallyPinned: Set<String>,
    ): Boolean {
        val name = optionName(option)
        // Protection: SETTINGS is always visible
        if (isProtectedOption(option)) return true

        if (name in hiddenItems || option.key in hiddenItems) return false

        val isExt = isExtendedOption(option)
        if (!isExt) return true

        if (isExtendedEnabled) return true

        return name in individuallyPinned || option.key in individuallyPinned
    }

    fun <T : PauseOptionId> getVisibleOrderedOptions(
        availableOptions: List<T>,
        isExtendedEnabled: Boolean,
    ): List<T> {
        val customOrder = getCustomOrder()
        val orderMap = customOrder.mapIndexed { index, name -> name to index }.toMap()

        val sortedOptions = if (customOrder.isNotEmpty()) {
            availableOptions.sortedWith { a, b ->
                val nameA = optionName(a)
                val nameB = optionName(b)
                val idxA = orderMap[nameA] ?: orderMap[a.key] ?: Int.MAX_VALUE
                val idxB = orderMap[nameB] ?: orderMap[b.key] ?: Int.MAX_VALUE
                if (idxA != idxB) idxA.compareTo(idxB)
                else availableOptions.indexOf(a).compareTo(availableOptions.indexOf(b))
            }
        } else {
            availableOptions.sortedWith(compareBy<T> { stormPauseTileCanonicalRank(it.key) }.thenBy { availableOptions.indexOf(it) })
        }

        return sortedOptions.filter { isOptionVisible(it, isExtendedEnabled) }
    }

    fun getStats(availableOptions: List<PauseOptionId>, isExtendedEnabled: Boolean): CustomizationStats {
        val visible = getVisibleOrderedOptions(availableOptions, isExtendedEnabled)
        val hiddenCount = getHiddenItems().size
        val hasCustom = getCustomOrder().isNotEmpty()
        return CustomizationStats(
            totalAvailable = availableOptions.size,
            visibleCount = visible.size,
            hiddenCount = hiddenCount,
            hasCustomOrder = hasCustom,
        )
    }
}
