package com.carmedia.player.data.backup

import com.carmedia.player.data.settings.AppSettings

/**
 * P06-02: [AppSettings] ↔ flat string map for the backup file. Unknown or invalid values fall back
 * to the defaults instead of failing the restore; the last screen is device state, not a setting.
 */
object SettingsBackup {
    fun toMap(s: AppSettings): Map<String, String> = linkedMapOf(
        "theme" to s.theme.name,
        // Only which theme is chosen (user decision 2026-12-28): the theme files are not backed up.
        "themeId" to s.themeId,
        "startupScreen" to s.startupScreen.name,
        "playerLayout" to s.playerLayout.name,
        "liveMiniVideo" to s.liveMiniVideo.toString(),
        "exactResume" to s.exactResume.toString(),
        "autoPlayOnStart" to s.autoPlayOnStart.toString(),
        "autoScan" to s.autoScan.toString(),
        "skipErrors" to s.skipErrors.toString(),
        "duckForNavigation" to s.duckForNavigation.toString(),
        "gesturesEnabled" to s.gesturesEnabled.toString(),
        "autoBoot" to s.autoBoot.toString(),
        "drivingModeOnStart" to s.drivingModeOnStart.toString(),
        "screenSaverMinutes" to s.screenSaverMinutes.toString(),
        "restReminderHours" to s.restReminderHours.toString(),
        "thumbnailCacheMb" to s.thumbnailCacheMb.toString(),
        "videoScale" to s.videoScale.name,
        "fontSize" to s.fontSize.name,
        "brightness" to s.brightness.toString(),
    )

    fun fromMap(m: Map<String, String>, base: AppSettings = AppSettings()): AppSettings {
        val d = AppSettings()
        fun bool(k: String, def: Boolean) = when (m[k]) { "true" -> true; "false" -> false; else -> def }
        fun int(k: String, def: Int, range: IntRange) = m[k]?.toIntOrNull()?.takeIf { it in range } ?: def
        return base.copy(
            theme = enumOr(m["theme"], d.theme),
            // Restored even if the theme is not installed here: the app then shows the default.
            themeId = m["themeId"]?.takeIf { THEME_ID.matches(it) } ?: d.themeId,
            startupScreen = enumOr(m["startupScreen"], d.startupScreen),
            playerLayout = enumOr(m["playerLayout"], d.playerLayout),
            liveMiniVideo = bool("liveMiniVideo", d.liveMiniVideo),
            exactResume = bool("exactResume", d.exactResume),
            autoPlayOnStart = bool("autoPlayOnStart", d.autoPlayOnStart),
            autoScan = bool("autoScan", d.autoScan),
            skipErrors = bool("skipErrors", d.skipErrors),
            duckForNavigation = bool("duckForNavigation", d.duckForNavigation),
            gesturesEnabled = bool("gesturesEnabled", d.gesturesEnabled),
            autoBoot = bool("autoBoot", d.autoBoot),
            drivingModeOnStart = bool("drivingModeOnStart", d.drivingModeOnStart),
            screenSaverMinutes = int("screenSaverMinutes", d.screenSaverMinutes, 0..120),
            restReminderHours = int("restReminderHours", d.restReminderHours, 0..12),
            thumbnailCacheMb = int("thumbnailCacheMb", d.thumbnailCacheMb, 32..2048),
            videoScale = enumOr(m["videoScale"], d.videoScale),
            fontSize = enumOr(m["fontSize"], d.fontSize),
            brightness = m["brightness"]?.toIntOrNull()
                ?.takeIf { it == AppSettings.BRIGHTNESS_SYSTEM || it in 10..100 } ?: d.brightness,
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    private val THEME_ID = Regex("[a-z0-9-]{3,40}")
}
