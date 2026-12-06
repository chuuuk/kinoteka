package ua.kinoteka.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import ua.kinoteka.app.data.model.BuiltInTabs
import ua.kinoteka.app.data.model.ColorPalette
import ua.kinoteka.app.data.model.FirebaseCustomConfig
import ua.kinoteka.app.data.model.ListDensity
import ua.kinoteka.app.data.model.ThemeMode
import ua.kinoteka.app.data.model.ViewMode
import ua.kinoteka.app.util.NotificationHelper

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kinoteka_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val CUSTOM_ACCENT_COLOR = longPreferencesKey("custom_accent_color_argb")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SHELF_COLUMNS = intPreferencesKey("shelf_columns")
        val LIST_DENSITY = stringPreferencesKey("list_density")
        val TMDB_API_KEY = stringPreferencesKey("tmdb_api_key_override")
        val OMDB_API_KEY = stringPreferencesKey("omdb_api_key_override")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key_override")
        val FIREBASE_CONFIG_B64 = stringPreferencesKey("custom_firebase_config_b64")
        val TAB_ORDER = stringPreferencesKey("tab_order_json")
        val MAIN_TAB_ID = stringPreferencesKey("main_tab_id")
        val HIDDEN_BUILTIN_TABS = stringPreferencesKey("hidden_builtin_tabs_json")
        val BUILTIN_TAB_TITLES = stringPreferencesKey("builtin_tab_titles_json")
        val SHOW_WHERE_TO_WATCH = booleanPreferencesKey("show_where_to_watch_button")
        val IS_TV_SYNC_ENABLED = booleanPreferencesKey("is_tv_sync_enabled")
        val PAIRED_TV_DEVICE_ID = stringPreferencesKey("paired_tv_device_id")
        val DND_ENABLED = booleanPreferencesKey("dnd_enabled")
        val DND_START_HOUR = intPreferencesKey("dnd_start_hour")
        val DND_START_MINUTE = intPreferencesKey("dnd_start_minute")
        val DND_END_HOUR = intPreferencesKey("dnd_end_hour")
        val DND_END_MINUTE = intPreferencesKey("dnd_end_minute")
        val DND_SILENT_NOTIFICATIONS = booleanPreferencesKey("dnd_silent_notifications")
        val RELEASE_NOTIFICATIONS_ENABLED = booleanPreferencesKey("release_notifications_enabled")
        val SHOW_GEMINI_TAB_BUTTON = booleanPreferencesKey("show_gemini_tab_button")
        val NOTIFIED_EPISODE_KEYS = stringSetPreferencesKey("notified_episode_keys")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val fbBase64 = prefs[Keys.FIREBASE_CONFIG_B64].orEmpty()
        val fbConfig = if (fbBase64.isNotBlank()) {
            FirebaseCustomConfig.fromBase64OrJson(fbBase64).getOrNull()
        } else null

        val tabOrderRaw = prefs[Keys.TAB_ORDER]
        val tabOrder = if (!tabOrderRaw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(tabOrderRaw)
                List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
            }.getOrDefault(BuiltInTabs.defaultOrder)
        } else {
            BuiltInTabs.defaultOrder
        }

        val hiddenBuiltInRaw = prefs[Keys.HIDDEN_BUILTIN_TABS]
        val hiddenBuiltInTabs = if (!hiddenBuiltInRaw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(hiddenBuiltInRaw)
                (0 until arr.length())
                    .map { arr.optString(it) }
                    .filter { BuiltInTabs.isBuiltIn(it) }
                    .toSet()
            }.getOrDefault(emptySet())
        } else {
            emptySet()
        }

        val builtInTitlesRaw = prefs[Keys.BUILTIN_TAB_TITLES]
        val builtInTabTitles = if (!builtInTitlesRaw.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(builtInTitlesRaw)
                val map = linkedMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k).trim()
                    if (BuiltInTabs.isBuiltIn(k) && v.isNotBlank()) {
                        map[k] = v
                    }
                }
                map
            }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }

        val resolved = UserPreferences(
            displayName = prefs[Keys.DISPLAY_NAME] ?: "",
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            colorPalette = ColorPalette.fromKey(prefs[Keys.COLOR_PALETTE]),
            customAccentColorArgb = prefs[Keys.CUSTOM_ACCENT_COLOR] ?: UserPreferences.DEFAULT_ACCENT_COLOR_ARGB,
            viewMode = ViewMode.fromKey(prefs[Keys.VIEW_MODE]),
            shelfColumns = (prefs[Keys.SHELF_COLUMNS] ?: UserPreferences.DEFAULT_SHELF_COLUMNS).coerceIn(2, 4),
            listDensity = ListDensity.fromKey(prefs[Keys.LIST_DENSITY]),
            tmdbApiKeyOverride = prefs[Keys.TMDB_API_KEY] ?: "",
            omdbApiKeyOverride = prefs[Keys.OMDB_API_KEY] ?: "",
            geminiApiKeyOverride = prefs[Keys.GEMINI_API_KEY] ?: "",
            customFirebaseConfig = fbConfig,
            tabOrder = tabOrder,
            mainTabId = prefs[Keys.MAIN_TAB_ID]?.takeIf { it.isNotBlank() } ?: BuiltInTabs.WATCHLIST_ID,
            hiddenBuiltInTabs = hiddenBuiltInTabs,
            builtInTabTitles = builtInTabTitles,
            showWhereToWatchButton = prefs[Keys.SHOW_WHERE_TO_WATCH] ?: false,
            isTvSyncEnabled = prefs[Keys.IS_TV_SYNC_ENABLED] ?: false,
            pairedTvDeviceId = prefs[Keys.PAIRED_TV_DEVICE_ID] ?: "",
            dndEnabled = prefs[Keys.DND_ENABLED] ?: false,
            dndStartHour = (prefs[Keys.DND_START_HOUR] ?: UserPreferences.DEFAULT_DND_START_HOUR).coerceIn(0, 23),
            dndStartMinute = (prefs[Keys.DND_START_MINUTE] ?: UserPreferences.DEFAULT_DND_START_MINUTE).coerceIn(0, 59),
            dndEndHour = (prefs[Keys.DND_END_HOUR] ?: UserPreferences.DEFAULT_DND_END_HOUR).coerceIn(0, 23),
            dndEndMinute = (prefs[Keys.DND_END_MINUTE] ?: UserPreferences.DEFAULT_DND_END_MINUTE).coerceIn(0, 59),
            dndSilentNotifications = prefs[Keys.DND_SILENT_NOTIFICATIONS] ?: true,
            releaseNotificationsEnabled = prefs[Keys.RELEASE_NOTIFICATIONS_ENABLED] ?: true,
            showGeminiTabButton = prefs[Keys.SHOW_GEMINI_TAB_BUTTON] ?: true
        )
        NotificationHelper.saveDndConfig(context, resolved)
        resolved
    }

    suspend fun getPreferencesOnce(): UserPreferences = preferencesFlow.first()

    suspend fun setDisplayName(name: String) {
        context.dataStore.edit { it[Keys.DISPLAY_NAME] = name.trim() }
    }

    suspend fun setViewMode(mode: ViewMode) {
        context.dataStore.edit { it[Keys.VIEW_MODE] = mode.key }
    }

    suspend fun setTmdbApiKey(key: String) {
        context.dataStore.edit { it[Keys.TMDB_API_KEY] = key.trim() }
    }

    suspend fun setOmdbApiKey(key: String) {
        context.dataStore.edit { it[Keys.OMDB_API_KEY] = key.trim() }
    }

    suspend fun setGeminiApiKey(key: String) {
        context.dataStore.edit { it[Keys.GEMINI_API_KEY] = key.trim() }
    }

    suspend fun setCustomFirebaseConfig(config: FirebaseCustomConfig?) {
        context.dataStore.edit {
            if (config == null) {
                it.remove(Keys.FIREBASE_CONFIG_B64)
            } else {
                it[Keys.FIREBASE_CONFIG_B64] = config.toBase64()
            }
        }
    }

    suspend fun setTabOrder(order: List<String>) {
        val arr = JSONArray()
        order.forEach { arr.put(it) }
        context.dataStore.edit { it[Keys.TAB_ORDER] = arr.toString() }
    }

    suspend fun setMainTabId(tabId: String) {
        context.dataStore.edit { it[Keys.MAIN_TAB_ID] = tabId.trim() }
    }

    suspend fun setHiddenBuiltInTabs(hidden: Set<String>) {
        val arr = JSONArray()
        hidden.filter { BuiltInTabs.isBuiltIn(it) }.forEach { arr.put(it) }
        context.dataStore.edit { it[Keys.HIDDEN_BUILTIN_TABS] = arr.toString() }
    }

    suspend fun setBuiltInTabTitle(tabId: String, newTitle: String) {
        if (!BuiltInTabs.isBuiltIn(tabId)) return
        val trimmed = newTitle.trim()
        context.dataStore.edit { prefs ->
            val currentObj = runCatching {
                JSONObject(prefs[Keys.BUILTIN_TAB_TITLES] ?: "{}")
            }.getOrDefault(JSONObject())
            if (trimmed.isBlank() || trimmed == BuiltInTabs.labelFor(tabId)) {
                currentObj.remove(tabId)
            } else {
                currentObj.put(tabId, trimmed)
            }
            prefs[Keys.BUILTIN_TAB_TITLES] = currentObj.toString()
        }
    }

    suspend fun setShowWhereToWatchButton(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_WHERE_TO_WATCH] = enabled }
    }

    suspend fun setTvSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IS_TV_SYNC_ENABLED] = enabled }
    }

    suspend fun setPairedTvDeviceId(deviceId: String) {
        context.dataStore.edit { it[Keys.PAIRED_TV_DEVICE_ID] = deviceId.trim() }
    }

    suspend fun setCustomAccentColorImmediate(argb: Long) {
        context.dataStore.edit {
            it[Keys.COLOR_PALETTE] = ColorPalette.CUSTOM.key
            it[Keys.CUSTOM_ACCENT_COLOR] = argb
        }
    }

    suspend fun setDndEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DND_ENABLED] = enabled }
        NotificationHelper.saveDndConfig(context, getPreferencesOnce())
    }

    suspend fun setDndStartTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.DND_START_HOUR] = hour.coerceIn(0, 23)
            it[Keys.DND_START_MINUTE] = minute.coerceIn(0, 59)
        }
        NotificationHelper.saveDndConfig(context, getPreferencesOnce())
    }

    suspend fun setDndEndTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.DND_END_HOUR] = hour.coerceIn(0, 23)
            it[Keys.DND_END_MINUTE] = minute.coerceIn(0, 59)
        }
        NotificationHelper.saveDndConfig(context, getPreferencesOnce())
    }

    suspend fun setDndSilentNotifications(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DND_SILENT_NOTIFICATIONS] = enabled }
        NotificationHelper.saveDndConfig(context, getPreferencesOnce())
    }

    suspend fun setReleaseNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RELEASE_NOTIFICATIONS_ENABLED] = enabled }
        NotificationHelper.saveDndConfig(context, getPreferencesOnce())
    }

    suspend fun setShowGeminiTabButton(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_GEMINI_TAB_BUTTON] = enabled }
    }

    suspend fun getNotifiedEpisodeKeysOnce(): Set<String> =
        context.dataStore.data.map { it[Keys.NOTIFIED_EPISODE_KEYS] ?: emptySet() }.first()

    suspend fun addNotifiedEpisodeKey(key: String) {
        val clean = key.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.NOTIFIED_EPISODE_KEYS] ?: emptySet()).toMutableSet()
            current.add(clean)
            val trimmed = if (current.size > 500) current.toList().takeLast(350).toSet() else current
            prefs[Keys.NOTIFIED_EPISODE_KEYS] = trimmed
        }
    }

    suspend fun commitEditableSettings(draft: UserPreferences) {
        context.dataStore.edit {
            it[Keys.DISPLAY_NAME] = draft.displayName.trim()
            it[Keys.THEME_MODE] = draft.themeMode.key
            it[Keys.COLOR_PALETTE] = draft.colorPalette.key
            it[Keys.CUSTOM_ACCENT_COLOR] = draft.customAccentColorArgb
            it[Keys.SHELF_COLUMNS] = draft.shelfColumns.coerceIn(2, 4)
            it[Keys.LIST_DENSITY] = draft.listDensity.key
            it[Keys.TMDB_API_KEY] = draft.tmdbApiKeyOverride.trim()
            it[Keys.OMDB_API_KEY] = draft.omdbApiKeyOverride.trim()
            it[Keys.GEMINI_API_KEY] = draft.geminiApiKeyOverride.trim()
        }
    }

    suspend fun resetAllLocalSettingsToDefaults() {
        val defaultTabArr = JSONArray()
        BuiltInTabs.defaultOrder.forEach { defaultTabArr.put(it) }
        context.dataStore.edit {
            it[Keys.THEME_MODE] = ThemeMode.SYSTEM.key
            it[Keys.COLOR_PALETTE] = ColorPalette.SKY_BLUE.key
            it[Keys.CUSTOM_ACCENT_COLOR] = UserPreferences.DEFAULT_ACCENT_COLOR_ARGB
            it[Keys.VIEW_MODE] = ViewMode.LIST.key
            it[Keys.SHELF_COLUMNS] = UserPreferences.DEFAULT_SHELF_COLUMNS
            it[Keys.LIST_DENSITY] = ListDensity.NORMAL.key
            it[Keys.TAB_ORDER] = defaultTabArr.toString()
            it[Keys.MAIN_TAB_ID] = BuiltInTabs.WATCHLIST_ID
            it[Keys.HIDDEN_BUILTIN_TABS] = "[]"
            it[Keys.BUILTIN_TAB_TITLES] = "{}"
            it[Keys.SHOW_WHERE_TO_WATCH] = false
            it[Keys.IS_TV_SYNC_ENABLED] = false
            it[Keys.PAIRED_TV_DEVICE_ID] = ""
            it[Keys.DND_ENABLED] = false
            it[Keys.DND_START_HOUR] = UserPreferences.DEFAULT_DND_START_HOUR
            it[Keys.DND_START_MINUTE] = UserPreferences.DEFAULT_DND_START_MINUTE
            it[Keys.DND_END_HOUR] = UserPreferences.DEFAULT_DND_END_HOUR
            it[Keys.DND_END_MINUTE] = UserPreferences.DEFAULT_DND_END_MINUTE
            it[Keys.DND_SILENT_NOTIFICATIONS] = true
            it[Keys.RELEASE_NOTIFICATIONS_ENABLED] = true
            it[Keys.SHOW_GEMINI_TAB_BUTTON] = true
        }
        NotificationHelper.saveDndConfig(context, getPreferencesOnce())
    }
}
