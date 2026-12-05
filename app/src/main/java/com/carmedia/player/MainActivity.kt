package com.carmedia.player

import android.os.Bundle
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CarMediaTheme {
                AppScaffold()
            }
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
