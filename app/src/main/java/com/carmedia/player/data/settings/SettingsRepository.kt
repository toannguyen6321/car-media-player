package com.carmedia.player.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.carmedia.player.data.theme.DEFAULT_THEME_ID
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { DARK, LIGHT, AUTO }
/** LAST = reopen exactly as left (mode, screen, full-screen player); PLAYER = the song list. */
enum class StartupScreen { LAST, PLAYER, HOME, LIBRARY }

/** Player mode = song list + full-screen now playing; MANAGE = the rail/top-bar management UI. */
enum class UiMode { PLAYER, MANAGE }

/** Player-mode song list: normal rows, large thumbnails, a grid of large thumbnails, titles only. */
enum class PlayerListStyle { LIST, LARGE, GRID, TITLE }

/**
 * Song-list order in player mode (2026-12-26, user request). NAME = A→Z as before; ADDED_* =
 * when the app first saw the file (media_items.created_at — Android gives no real file creation
 * time); MOST_PLAYED / RECENTLY_PLAYED come from play_history; SHORTEST / LONGEST = duration.
 */
enum class PlayerListSort { NAME, ADDED_NEWEST, ADDED_OLDEST, MOST_PLAYED, RECENTLY_PLAYED, SHORTEST, LONGEST }
enum class PlayerLayout { SPLIT, MINI }

/** A4 (P1): typography scale of the whole app. */
// 2026-12-12 (car test): the old Normal (1.0) and Small (0.9) were both too big on the head unit.
enum class FontSize(val scale: Float) { SMALL(0.72f), MEDIUM(0.82f), LARGE(0.95f) }

/** PB-20: never stretch. FIT is the default; ZOOM crops without distortion. */
enum class VideoScale { FIT, ZOOM }

/**
 * UI preferences (docs/02 "Settings defaults"). Language is NOT here: it is owned by
 * AppCompatDelegate per-app locales. The playback queue never lives in DataStore (docs/04).
 */
data class AppSettings(
    val theme: ThemeMode = ThemeMode.DARK,
    /** 2026-12-28: built-in or imported theme (docs/10); Dark/Light/Auto picks its variant. */
    val themeId: String = DEFAULT_THEME_ID,
    val startupScreen: StartupScreen = StartupScreen.LAST,
    val playerLayout: PlayerLayout = PlayerLayout.SPLIT,
    val liveMiniVideo: Boolean = true,
    val exactResume: Boolean = true,
    /** On by default since 2026-12-11 (user decision, replaces A7): resume only if it was playing. */
    val autoPlayOnStart: Boolean = true,
    val autoScan: Boolean = true,
    val skipErrors: Boolean = true,
    val duckForNavigation: Boolean = true,
    val gesturesEnabled: Boolean = true,
    val autoBoot: Boolean = false,
    val drivingModeOnStart: Boolean = false,
    /** P05-05: minutes without a touch before the black screen saver; 0 = off (default). */
    val screenSaverMinutes: Int = 0,
    /** P05-05 (A6): remind to rest after this many hours of continuous use; 0 = off. */
    val restReminderHours: Int = 2,
    val thumbnailCacheMb: Int = 256,
    val videoScale: VideoScale = VideoScale.FIT,
    val fontSize: FontSize = FontSize.MEDIUM,
    /** A4: brightness of the app window only, 10..100 %; [BRIGHTNESS_SYSTEM] = follow the device. */
    val brightness: Int = BRIGHTNESS_SYSTEM,
    /** Rail route shown last, for startup = LAST (docs/02 "startup last"). */
    val lastRoute: String? = null,
    /** Last UI mode and whether the full-screen player was open, for startup = LAST. */
    val lastMode: UiMode = UiMode.PLAYER,
    val lastNowPlayingOpen: Boolean = false,
    val playerListStyle: PlayerListStyle = PlayerListStyle.LIST,
    val playerListSort: PlayerListSort = PlayerListSort.NAME,
    /**
     * Car test 2026-12-15: the song list's tab + opened folder/playlist/artist, so after a restart
     * the list (and its search) is still scoped to what was chosen. Encoded by PlayerModeViewModel.
     */
    val lastPlayerScope: String? = null,
) {
    companion object {
        const val BRIGHTNESS_SYSTEM = -1
    }
}

@Singleton
class SettingsRepository @Inject constructor(
    private val store: DataStore<Preferences>,
) {
    val settings: Flow<AppSettings> = store.data.map { it.toSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[K.theme] = next.theme.name
            prefs[K.themeId] = next.themeId
            prefs[K.startup] = next.startupScreen.name
            prefs[K.layout] = next.playerLayout.name
            prefs[K.liveMini] = next.liveMiniVideo
            prefs[K.exactResume] = next.exactResume
            prefs[K.autoPlay] = next.autoPlayOnStart
            prefs[K.autoScan] = next.autoScan
            prefs[K.skipErrors] = next.skipErrors
            prefs[K.duck] = next.duckForNavigation
            prefs[K.gestures] = next.gesturesEnabled
            prefs[K.autoBoot] = next.autoBoot
            prefs[K.drivingOnStart] = next.drivingModeOnStart
            prefs[K.screenSaverMin] = next.screenSaverMinutes
            prefs[K.restHours] = next.restReminderHours
            prefs[K.cacheMb] = next.thumbnailCacheMb
            prefs[K.videoScale] = next.videoScale.name
            prefs[K.fontSize] = next.fontSize.name
            prefs[K.brightness] = next.brightness
            prefs[K.lastMode] = next.lastMode.name
            prefs[K.lastNowPlaying] = next.lastNowPlayingOpen
            prefs[K.playerListStyle] = next.playerListStyle.name
            prefs[K.playerListSort] = next.playerListSort.name
            if (next.lastRoute == null) prefs.remove(K.lastRoute) else prefs[K.lastRoute] = next.lastRoute
            if (next.lastPlayerScope == null) prefs.remove(K.lastPlayerScope) else prefs[K.lastPlayerScope] = next.lastPlayerScope
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            theme = enumOr(this[K.theme], d.theme),
            // Before themes existed the look was only Dark/Light: keep Light users on the Light theme.
            themeId = this[K.themeId] ?: if (enumOr(this[K.theme], d.theme) == ThemeMode.LIGHT) "light" else d.themeId,
            startupScreen = enumOr(this[K.startup], d.startupScreen),
            playerLayout = enumOr(this[K.layout], d.playerLayout),
            liveMiniVideo = this[K.liveMini] ?: d.liveMiniVideo,
            exactResume = this[K.exactResume] ?: d.exactResume,
            autoPlayOnStart = this[K.autoPlay] ?: d.autoPlayOnStart,
            autoScan = this[K.autoScan] ?: d.autoScan,
            skipErrors = this[K.skipErrors] ?: d.skipErrors,
            duckForNavigation = this[K.duck] ?: d.duckForNavigation,
            gesturesEnabled = this[K.gestures] ?: d.gesturesEnabled,
            autoBoot = this[K.autoBoot] ?: d.autoBoot,
            drivingModeOnStart = this[K.drivingOnStart] ?: d.drivingModeOnStart,
            screenSaverMinutes = this[K.screenSaverMin] ?: d.screenSaverMinutes,
            restReminderHours = this[K.restHours] ?: d.restReminderHours,
            thumbnailCacheMb = this[K.cacheMb] ?: d.thumbnailCacheMb,
            videoScale = enumOr(this[K.videoScale], d.videoScale),
            fontSize = enumOr(this[K.fontSize], d.fontSize),
            brightness = this[K.brightness] ?: d.brightness,
            lastRoute = this[K.lastRoute],
            lastMode = enumOr(this[K.lastMode], d.lastMode),
            lastNowPlayingOpen = this[K.lastNowPlaying] ?: d.lastNowPlayingOpen,
            playerListStyle = enumOr(this[K.playerListStyle], d.playerListStyle),
            playerListSort = enumOr(this[K.playerListSort], d.playerListSort),
            lastPlayerScope = this[K.lastPlayerScope],
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default

    private object K {
        val theme = stringPreferencesKey("theme")
        val themeId = stringPreferencesKey("theme_id")
        val startup = stringPreferencesKey("startup_screen")
        val layout = stringPreferencesKey("player_layout")
        val liveMini = booleanPreferencesKey("live_mini_video")
        val exactResume = booleanPreferencesKey("exact_resume")
        // New key 2026-12-11: the old one holds the former default (off) on every existing install,
        // and the user decided auto-resume is now on by default.
        val autoPlay = booleanPreferencesKey("resume_play_on_start")
        val autoScan = booleanPreferencesKey("auto_scan")
        val skipErrors = booleanPreferencesKey("skip_errors")
        val duck = booleanPreferencesKey("duck_navigation")
        val gestures = booleanPreferencesKey("gestures")
        val autoBoot = booleanPreferencesKey("auto_boot")
        val drivingOnStart = booleanPreferencesKey("driving_on_start")
        val screenSaverMin = intPreferencesKey("screen_saver_minutes")
        val restHours = intPreferencesKey("rest_reminder_hours")
        val cacheMb = intPreferencesKey("thumbnail_cache_mb")
        val videoScale = stringPreferencesKey("video_scale")
        val fontSize = stringPreferencesKey("font_size")
        val brightness = intPreferencesKey("brightness")
        val lastRoute = stringPreferencesKey("last_route")
        val lastMode = stringPreferencesKey("last_mode")
        val lastNowPlaying = booleanPreferencesKey("last_now_playing_open")
        val playerListStyle = stringPreferencesKey("player_list_style")
        val playerListSort = stringPreferencesKey("player_list_sort")
        val lastPlayerScope = stringPreferencesKey("last_player_scope")
    }
}
