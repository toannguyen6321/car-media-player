package com.carmedia.player.ui.driving

import com.carmedia.player.data.settings.SettingsRepository
import com.carmedia.player.playback.session.PlaybackStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * P05-02 (CAR-09, D2): Driving Mode is switched by hand — there is no speed signal. It can be
 * turned on automatically when the app starts ([com.carmedia.player.data.settings.AppSettings.drivingModeOnStart]).
 * While on, the UI is the Driving screen only and video plays as audio (video track disabled).
 * The flag lives for the process; it is not a persisted preference.
 */
@Singleton
class DrivingMode @Inject constructor(
    private val settings: SettingsRepository,
    private val playback: PlaybackStateHolder,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()
    private var started = false

    /** Once per process (CarMediaApp.onCreate). */
    fun start() {
        if (started) return
        started = true
        scope.launch {
            if (settings.settings.first().drivingModeOnStart) _active.value = true
        }
        // Re-applied for every new controller: the service player may have been recreated.
        scope.launch {
            combine(_active, playback.player) { on, player -> on to player }.collect { (on, player) ->
                if (player != null) playback.setVideoTrackEnabled(!on)
            }
        }
    }

    fun set(on: Boolean) { _active.value = on }
}
