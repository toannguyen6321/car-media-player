package com.carmedia.player.diagnostics

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/**
 * P05-01 / T12 probe: act like another app taking audio focus, so the player's reaction
 * (duck, pause + resume, pause for good) can be checked on the emulator and on the head unit
 * without a navigation app or a phone. Focus is per request, so this works from our own process.
 */
object FocusProbe {
    enum class Kind(val usage: Int, val gain: Int, val holdMs: Long) {
        /** A navigation prompt: the media must duck, then come back to full volume. */
        NAVIGATION(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK, 5_000),
        /** A call: the media must pause, then resume only if it was playing. */
        CALL(AudioAttributes.USAGE_VOICE_COMMUNICATION, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT, 10_000),
        /** Another media app: the media must pause and stay paused. */
        OTHER_MEDIA(AudioAttributes.USAGE_MEDIA, AudioManager.AUDIOFOCUS_GAIN, 3_000),
    }

    private val main = Handler(Looper.getMainLooper())

    fun run(context: Context, kind: Kind) {
        val am = context.getSystemService(AudioManager::class.java)
        val request = AudioFocusRequest.Builder(kind.gain)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(kind.usage).build())
            .setOnAudioFocusChangeListener { DiagnosticEvents.power("Focus probe ${kind.name}: change $it") }
            .build()
        val result = am.requestAudioFocus(request)
        DiagnosticEvents.power("Focus probe ${kind.name}: request -> $result, releasing in ${kind.holdMs / 1000}s")
        main.postDelayed({
            am.abandonAudioFocusRequest(request)
            DiagnosticEvents.power("Focus probe ${kind.name}: released")
        }, kind.holdMs)
    }
}
