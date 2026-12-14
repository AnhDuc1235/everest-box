package com.everest.box.core

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Resolution cap for the mirrored image (longest side, in pixels). */
enum class StreamQuality(val maxSide: Int, val label: String) {
    HD(1280, "720p"),
    FHD(1920, "1080p"),
    NATIVE(Int.MAX_VALUE, "Gốc"),
}

/** Observable preference backed by SharedPreferences. */
class Pref<T> internal constructor(
    private val sp: SharedPreferences,
    private val key: String,
    initial: T,
    private val write: SharedPreferences.Editor.(String, T) -> Unit,
) {
    private val state = MutableStateFlow(initial)
    val flow: StateFlow<T> = state.asStateFlow()
    val value: T get() = state.value

    fun set(value: T) {
        if (state.value == value) return
        state.value = value
        sp.edit { write(key, value) }
    }
}

object Prefs {
    private lateinit var sp: SharedPreferences

    lateinit var keepScreenOn: Pref<Boolean>; private set
    lateinit var forceLandscape: Pref<Boolean>; private set
    lateinit var invertScroll: Pref<Boolean>; private set
    lateinit var roundedCorners: Pref<Boolean>; private set
    lateinit var autoOpenOnCarConnect: Pref<Boolean>; private set
    lateinit var firstLaunchPermissionsAsked: Pref<Boolean>; private set
    lateinit var quality: Pref<StreamQuality>; private set

    /** Background customization: preset id, custom ARGB color, custom wallpaper file path, dim & manual crop/zoom. */
    lateinit var bgThemeId: Pref<String>; private set
    lateinit var bgCustomColor: Pref<Int>; private set
    lateinit var bgWallpaperPath: Pref<String>; private set
    lateinit var bgWallpaperDim: Pref<Float>; private set
    lateinit var bgWallpaperScaleMode: Pref<String>; private set
    lateinit var bgWallpaperZoom: Pref<Float>; private set
    lateinit var bgWallpaperOffsetX: Pref<Float>; private set
    lateinit var bgWallpaperOffsetY: Pref<Float>; private set

    /** Dedicated Google Maps navigation voice guidance volume (0f..1f). */
    lateinit var navVoiceVolume: Pref<Float>; private set

    /** Widget box appearance customization: preset id, custom tint ARGB & glass opacity. */
    lateinit var cardThemeId: Pref<String>; private set
    lateinit var cardCustomColor: Pref<Int>; private set
    lateinit var cardOpacity: Pref<Float>; private set

    /** User-added custom installed app package names pinned to the car app grid. */
    lateinit var pinnedPackages: Pref<List<String>>; private set

    /** Multi-window split-screen layout count (2, 3, or 4) and 4 user-arranged slot package names. */
    lateinit var splitModeCount: Pref<Int>; private set
    lateinit var splitSlotPackages: Pref<List<String>>; private set

    /** Map base type (night/default/satellite/terrain) + multi-select combinable map detail overlays. */
    lateinit var mapBaseType: Pref<String>; private set
    lateinit var mapDetails: Pref<Set<String>>; private set

    fun init(context: Context) {
        sp = context.getSharedPreferences("everest_box", Context.MODE_PRIVATE)
        keepScreenOn = bool("keep_screen_on", true)
        forceLandscape = bool("force_landscape", false)
        invertScroll = bool("invert_scroll", false)
        roundedCorners = bool("rounded_corners", true)
        autoOpenOnCarConnect = bool("auto_open_on_car_connect", true)
        firstLaunchPermissionsAsked = bool("first_launch_perms_v2", false)

        val q = runCatching { StreamQuality.valueOf(sp.getString("quality", null) ?: "") }
            .getOrDefault(StreamQuality.FHD)
        quality = Pref(sp, "quality", q) { k, v -> putString(k, v.name) }

        bgThemeId = Pref(sp, "bg_theme_id", sp.getString("bg_theme_id", "everest") ?: "everest") { k, v ->
            putString(k, v)
        }
        bgCustomColor = Pref(sp, "bg_custom_color", sp.getInt("bg_custom_color", 0xFF0A2A5E.toInt())) { k, v ->
            putInt(k, v)
        }
        bgWallpaperPath = Pref(sp, "bg_wallpaper_path", sp.getString("bg_wallpaper_path", "") ?: "") { k, v ->
            putString(k, v)
        }
        bgWallpaperDim = Pref(sp, "bg_wallpaper_dim", sp.getFloat("bg_wallpaper_dim", 0.45f)) { k, v ->
            putFloat(k, v)
        }
        bgWallpaperScaleMode = Pref(sp, "bg_wallpaper_scale_mode", sp.getString("bg_wallpaper_scale_mode", "crop") ?: "crop") { k, v ->
            putString(k, v)
        }
        bgWallpaperZoom = Pref(sp, "bg_wallpaper_zoom", sp.getFloat("bg_wallpaper_zoom", 1.0f).coerceIn(1.0f, 3.0f)) { k, v ->
            putFloat(k, v.coerceIn(1.0f, 3.0f))
        }
        bgWallpaperOffsetX = Pref(sp, "bg_wallpaper_offset_x", sp.getFloat("bg_wallpaper_offset_x", 0f).coerceIn(-1f, 1f)) { k, v ->
            putFloat(k, v.coerceIn(-1f, 1f))
        }
        bgWallpaperOffsetY = Pref(sp, "bg_wallpaper_offset_y", sp.getFloat("bg_wallpaper_offset_y", 0f).coerceIn(-1f, 1f)) { k, v ->
            putFloat(k, v.coerceIn(-1f, 1f))
        }
        navVoiceVolume = Pref(sp, "nav_voice_volume", sp.getFloat("nav_voice_volume", 0.9f).coerceIn(0f, 1f)) { k, v ->
            putFloat(k, v.coerceIn(0f, 1f))
        }

        cardThemeId = Pref(sp, "card_theme_id", sp.getString("card_theme_id", "glass") ?: "glass") { k, v ->
            putString(k, v)
        }
        cardCustomColor = Pref(sp, "card_custom_color", sp.getInt("card_custom_color", 0xFF1A3A6E.toInt())) { k, v ->
            putInt(k, v)
        }
        cardOpacity = Pref(sp, "card_opacity", sp.getFloat("card_opacity", 0.16f)) { k, v ->
            putFloat(k, v)
        }

        val savedPinned = sp.getString("pinned_packages", "")
            .orEmpty()
            .split('|')
            .filter { it.isNotBlank() }
        pinnedPackages = Pref(sp, "pinned_packages", savedPinned) { k, v ->
            putString(k, v.distinct().joinToString("|"))
        }

        splitModeCount = Pref(
            sp,
            "split_mode_count",
            sp.getInt("split_mode_count", 2).coerceIn(2, 4),
        ) { k, v -> putInt(k, v.coerceIn(2, 4)) }

        val rawSlots = sp.getString("split_slot_packages", null)?.split('|').orEmpty()
        val initialSlots = List(4) { idx -> rawSlots.getOrElse(idx) { "" } }
        splitSlotPackages = Pref(sp, "split_slot_packages", initialSlots) { k, v ->
            val padded = List(4) { idx -> v.getOrElse(idx) { "" } }
            putString(k, padded.joinToString("|"))
        }

        mapBaseType = Pref(sp, "map_base_type", sp.getString("map_base_type", "night") ?: "night") { k, v ->
            putString(k, v)
        }
        val savedDetails = sp.getString("map_details", "labels3d")
            .orEmpty()
            .split('|')
            .filter { it.isNotBlank() }
            .toSet()
        mapDetails = Pref(sp, "map_details", savedDetails) { k, v ->
            putString(k, v.joinToString("|"))
        }
    }

    fun toggleMapDetail(detailId: String) {
        val cur = mapDetails.value
        mapDetails.set(if (detailId in cur) cur - detailId else cur + detailId)
    }

    fun setSplitSlot(index: Int, packageName: String) {
        if (index !in 0..3) return
        val next = splitSlotPackages.value.toMutableList()
        while (next.size < 4) next += ""
        next[index] = packageName
        splitSlotPackages.set(next)
    }

    fun swapSplitSlots(a: Int, b: Int) {
        if (a !in 0..3 || b !in 0..3 || a == b) return
        val next = splitSlotPackages.value.toMutableList()
        while (next.size < 4) next += ""
        val tmp = next[a]
        next[a] = next[b]
        next[b] = tmp
        splitSlotPackages.set(next)
    }

    fun addPinnedPackage(pkg: String) {
        if (pkg.isBlank()) return
        val cur = pinnedPackages.value
        if (pkg !in cur) pinnedPackages.set(cur + pkg)
    }

    fun removePinnedPackage(pkg: String) {
        val cur = pinnedPackages.value
        if (pkg in cur) pinnedPackages.set(cur - pkg)
    }

    private fun bool(key: String, default: Boolean) =
        Pref(sp, key, sp.getBoolean(key, default)) { k, v -> putBoolean(k, v) }
}
