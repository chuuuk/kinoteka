package ua.kinoteka.app.data.preferences

import ua.kinoteka.app.data.model.AiRoutingConfig
import ua.kinoteka.app.data.model.BuiltInTabs
import ua.kinoteka.app.data.model.ColorPalette
import ua.kinoteka.app.data.model.FirebaseCustomConfig
import ua.kinoteka.app.data.model.ListDensity
import ua.kinoteka.app.data.model.SeriesAccordionBlock
import ua.kinoteka.app.data.model.ThemeMode
import ua.kinoteka.app.data.model.ViewMode
import ua.kinoteka.app.data.model.WatchTargetMode
import java.util.Locale

data class UserPreferences(
    val displayName: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorPalette: ColorPalette = ColorPalette.SKY_BLUE,
    val customAccentColorArgb: Long = DEFAULT_ACCENT_COLOR_ARGB,
    val viewMode: ViewMode = ViewMode.LIST,
    val shelfColumns: Int = DEFAULT_SHELF_COLUMNS,
    val listDensity: ListDensity = ListDensity.NORMAL,
    val tmdbApiKeyOverride: String = "",
    val omdbApiKeyOverride: String = "",
    val geminiApiKeyOverride: String = "",
    val aiRoutingConfig: AiRoutingConfig = AiRoutingConfig(),
    val customFirebaseConfig: FirebaseCustomConfig? = null,
    val tabOrder: List<String> = BuiltInTabs.defaultOrder,
    val mainTabId: String = BuiltInTabs.WATCHLIST_ID,
    val hiddenBuiltInTabs: Set<String> = emptySet(),
    val builtInTabTitles: Map<String, String> = emptyMap(),
    val showWhereToWatchButton: Boolean = false,
    val watchTargetMode: WatchTargetMode = WatchTargetMode.AUTO,
    val localAdbEnabled: Boolean = false,
    val localAdbPort: Int = DEFAULT_LOCAL_ADB_PORT,
    val isTvSyncEnabled: Boolean = false,
    val pairedTvDeviceId: String = "",
    val showSpecialEpisodes: Boolean = true,
    val showThemedEpisodes: Boolean = false,
    val showSimilarFilms: Boolean = true,
    val seriesBlockOrder: List<SeriesAccordionBlock> = SeriesAccordionBlock.defaultOrder,
    val watchedSpecialEpisodes: Set<String> = emptySet(),
    val dndEnabled: Boolean = false,
    val dndStartHour: Int = DEFAULT_DND_START_HOUR,
    val dndStartMinute: Int = DEFAULT_DND_START_MINUTE,
    val dndEndHour: Int = DEFAULT_DND_END_HOUR,
    val dndEndMinute: Int = DEFAULT_DND_END_MINUTE,
    val dndSilentNotifications: Boolean = true,
    val releaseNotificationsEnabled: Boolean = true,
    val showGeminiTabButton: Boolean = true
) {
    val hasNonDefaultAppearanceSettings: Boolean
        get() = themeMode != ThemeMode.SYSTEM ||
            colorPalette != ColorPalette.SKY_BLUE ||
            customAccentColorArgb != DEFAULT_ACCENT_COLOR_ARGB ||
            shelfColumns != DEFAULT_SHELF_COLUMNS ||
            listDensity != ListDensity.NORMAL

    val hasNonDefaultLocalSettings: Boolean
        get() = hasNonDefaultAppearanceSettings ||
            viewMode != ViewMode.LIST ||
            showWhereToWatchButton ||
            watchTargetMode != WatchTargetMode.AUTO ||
            localAdbEnabled ||
            localAdbPort != DEFAULT_LOCAL_ADB_PORT ||
            isTvSyncEnabled ||
            pairedTvDeviceId.isNotBlank() ||
            !showSpecialEpisodes ||
            showThemedEpisodes ||
            !showSimilarFilms ||
            seriesBlockOrder != SeriesAccordionBlock.defaultOrder ||
            mainTabId != BuiltInTabs.WATCHLIST_ID ||
            hiddenBuiltInTabs.isNotEmpty() ||
            builtInTabTitles.isNotEmpty() ||
            tabOrder != BuiltInTabs.defaultOrder ||
            dndEnabled ||
            !releaseNotificationsEnabled ||
            !showGeminiTabButton

    val dndStartFormatted: String
        get() = String.format(Locale.US, "%02d:%02d", dndStartHour.coerceIn(0, 23), dndStartMinute.coerceIn(0, 59))

    val dndEndFormatted: String
        get() = String.format(Locale.US, "%02d:%02d", dndEndHour.coerceIn(0, 23), dndEndMinute.coerceIn(0, 59))

    companion object {
        const val DEFAULT_ACCENT_COLOR_ARGB = 0xFF1B64D8L
        const val DEFAULT_SHELF_COLUMNS = 3
        const val DEFAULT_DND_START_HOUR = 23
        const val DEFAULT_DND_START_MINUTE = 0
        const val DEFAULT_DND_END_HOUR = 7
        const val DEFAULT_DND_END_MINUTE = 0
        const val DEFAULT_LOCAL_ADB_PORT = 5555
    }
}
