package com.carmedia.player.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { DARK, LIGHT, AUTO }
enum class StartupScreen { LAST, HOME, LIBRARY }
enum class PlayerLayout { SPLIT, MINI }

/** PB-20: never stretch. FIT is the default; ZOOM crops without distortion. */
enum class VideoScale { FIT, ZOOM }

/**
 * UI preferences (docs/02 "Settings defaults"). Language is NOT here: it is owned by
 * AppCompatDelegate per-app locales. The playback queue never lives in DataStore (docs/04).
 */
data class AppSettings(
    val theme: ThemeMode = ThemeMode.DARK,
    val startupScreen: StartupScreen = StartupScreen.LAST,
    val playerLayout: PlayerLayout = PlayerLayout.SPLIT,
    val liveMiniVideo: Boolean = true,
    val exactResume: Boolean = true,
    val autoPlayOnStart: Boolean = false,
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
)

@Singleton
class SettingsRepository @Inject constructor(
    private val store: DataStore<Preferences>,
) {
    val settings: Flow<AppSettings> = store.data.map { it.toSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[K.theme] = next.theme.name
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
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            theme = enumOr(this[K.theme], d.theme),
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
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default

    private object K {
        val theme = stringPreferencesKey("theme")
        val startup = stringPreferencesKey("startup_screen")
        val layout = stringPreferencesKey("player_layout")
        val liveMini = booleanPreferencesKey("live_mini_video")
        val exactResume = booleanPreferencesKey("exact_resume")
        val autoPlay = booleanPreferencesKey("auto_play_on_start")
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
    }
}
