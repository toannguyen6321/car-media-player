package com.carmedia.player

import android.os.Bundle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import android.view.WindowManager
import com.carmedia.player.data.settings.AppSettings
import com.carmedia.player.data.settings.FontSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.data.settings.SettingsRepository
import com.carmedia.player.data.theme.BuiltInThemes
import com.carmedia.player.data.theme.ThemeResolver
import com.carmedia.player.data.theme.ThemeStore
import com.carmedia.player.ui.theme.CarPalette
import com.carmedia.player.ui.theme.DarkPalette
import com.carmedia.player.ui.theme.ThemeImages
import androidx.compose.runtime.remember
import com.carmedia.player.ui.theme.ThemeRules
import kotlinx.coroutines.delay
import java.time.LocalTime
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import com.carmedia.player.diagnostics.DiagnosticEvents
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.ui.scaffold.AppScaffold
import com.carmedia.player.ui.theme.CarMediaTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Single activity. AppCompatActivity (not ComponentActivity) so per-app language works on
 * Android 9–12 via AppCompatDelegate (D3: VI/EN).
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var playback: PlaybackStateHolder
    @Inject lateinit var settingsRepo: SettingsRepository
    @Inject lateinit var themes: ThemeStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // P05-04 (CAR-10): Dark / Light / Auto (system night mode or outside 06:00–18:00).
            val settings by settingsRepo.settings.collectAsStateWithLifecycle(initialValue = null)
            val systemNight = isSystemInDarkTheme()
            val hour by produceState(LocalTime.now().hour) {
                while (true) {
                    value = LocalTime.now().hour
                    delay(60_000L - System.currentTimeMillis() % 60_000L)
                }
            }
            val light = settings?.let { ThemeRules.isLight(it.theme, systemNight, hour) } ?: false
            // 2026-12-28 (docs/10): an imported theme; unknown / deleted / unreadable → built-in.
            val installed by themes.installed.collectAsStateWithLifecycle()
            val id = settings?.themeId
            // An imported theme with a built-in id overrides that built-in (2026-12-29).
            val imported = id?.let { i -> installed.firstOrNull { it.spec.id == i } }
            val builtIn = id?.let { BuiltInThemes.find(it) }
            val spec = imported?.spec ?: builtIn?.spec
            val palette = remember(spec, light) { spec?.let { ThemeResolver.palette(it, light) } ?: DarkPalette }
            val images = remember(imported, builtIn, light) {
                when {
                    imported != null -> ThemeResolver.images(imported.spec, light, imported.dir)
                    builtIn != null -> BuiltInThemes.images(builtIn, light)
                    else -> ThemeImages.None
                }
            }
            SideEffect { applySystemBars(palette) }
            val brightness = settings?.brightness
            LaunchedEffect(brightness) { if (brightness != null) applyBrightness(brightness) }
            CarMediaTheme(palette = palette, images = images, lightMode = light, fontScale = (settings?.fontSize ?: FontSize.MEDIUM).scale) {
                AppScaffold()
            }
        }
    }

    /** A4: window brightness only, the system setting is never changed. */
    private fun applyBrightness(percent: Int) {
        val attrs = window.attributes
        attrs.screenBrightness = if (percent == AppSettings.BRIGHTNESS_SYSTEM) {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        } else {
            percent.coerceIn(10, 100) / 100f
        }
        window.attributes = attrs
    }

    private fun applySystemBars(palette: CarPalette) {
        val light = palette.isLight
        val bg = palette.background.toArgb()
        @Suppress("DEPRECATION")
        window.statusBarColor = bg
        @Suppress("DEPRECATION")
        window.navigationBarColor = bg
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }

    override fun onStart() {
        super.onStart()
        // Binding starts PlaybackService, which restores the last queue/position (AR-06).
        playback.connect()
    }

    /** P00-09: record every hardware key (steering wheel, media keys) without consuming it. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            DiagnosticEvents.key(
                "Activity ${KeyEvent.keyCodeToString(event.keyCode)} (${event.keyCode}) " +
                    "scan=${event.scanCode} source=0x${Integer.toHexString(event.source)} " +
                    "device=${event.device?.name ?: event.deviceId}",
            )
        }
        return super.dispatchKeyEvent(event)
    }
}
