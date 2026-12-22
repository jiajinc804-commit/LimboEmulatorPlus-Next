package com.limbo.emu.plus.next.core.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.limbo.emu.plus.next.core.model.DisplayBackend
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.limboDataStore by preferencesDataStore(name = "limbo_next_settings")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light"),
}

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true,
    val defaultDisplayBackend: DisplayBackend = DisplayBackend.SDL,
    val storageTreeUri: String = "",
    val overlayOpacity: Float = 0.72f,
    val hapticFeedback: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val updateChannel: String = "Stable",
    val enableQmpByDefault: Boolean = true,
    val keepScreenOn: Boolean = true,
)

class AppSettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val DEFAULT_BACKEND = stringPreferencesKey("default_backend")
        val STORAGE_TREE_URI = stringPreferencesKey("storage_tree_uri")
        val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val UPDATE_CHANNEL = stringPreferencesKey("update_channel")
        val ENABLE_QMP = booleanPreferencesKey("enable_qmp_default")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    }

    val preferences: Flow<AppPreferences> = context.limboDataStore.data.map { prefs ->
        AppPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            defaultDisplayBackend = prefs[Keys.DEFAULT_BACKEND]?.let { runCatching { DisplayBackend.valueOf(it) }.getOrNull() }
                ?: DisplayBackend.SDL,
            storageTreeUri = prefs[Keys.STORAGE_TREE_URI] ?: "",
            overlayOpacity = prefs[Keys.OVERLAY_OPACITY] ?: 0.72f,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            updateChannel = prefs[Keys.UPDATE_CHANNEL] ?: "Stable",
            enableQmpByDefault = prefs[Keys.ENABLE_QMP] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.limboDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.limboDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setDefaultBackend(backend: DisplayBackend) {
        context.limboDataStore.edit { it[Keys.DEFAULT_BACKEND] = backend.name }
    }

    suspend fun setStorageTreeUri(uri: String) {
        context.limboDataStore.edit { it[Keys.STORAGE_TREE_URI] = uri }
    }

    suspend fun setOverlayOpacity(opacity: Float) {
        context.limboDataStore.edit { it[Keys.OVERLAY_OPACITY] = opacity.coerceIn(0.25f, 1.0f) }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.limboDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.limboDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setUpdateChannel(channel: String) {
        context.limboDataStore.edit { it[Keys.UPDATE_CHANNEL] = channel }
    }

    suspend fun setEnableQmpByDefault(enabled: Boolean) {
        context.limboDataStore.edit { it[Keys.ENABLE_QMP] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.limboDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }
}
