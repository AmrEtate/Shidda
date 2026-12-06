package com.shidda.app.service.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build

/**
 * Phase 5 modification (approved 2026-12-06, implemented as a utility
 * in Phase 0/1 so the rest-timer service can use it from day one).
 *
 * Audio Ducking for the rest-timer alarm: when the alarm rings, other
 * audio (Quran recitation, music, podcasts) is DUCKED — lowered
 * temporarily — instead of being stopped or cut off. When the alarm
 * ends, focus is abandoned and the other audio returns to full volume
 * by itself. No audio is ever paused by Shidda.
 *
 * How it works:
 *  * Request AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK on STREAM_ALARM /
 *    USAGE_ALARM just before playing the alarm sound.
 *  * The system lowers other players (they receive
 *    AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) for the duration.
 *  * Call [abandonDucking] as soon as the alarm stops; other audio
 *    regains focus immediately.
 *  * If focus is not granted, the alarm still plays — ducking is a
 *    courtesy, never a precondition for the timer alert.
 */
class AudioDuckingManager(context: Context) {

    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focusRequest: AudioFocusRequest? = null

    /** Request ducking. Returns true if the system granted focus. */
    fun requestDucking(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            @Suppress("DEPRECATION")
            val result = audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_ALARM,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
            )
            return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .setAcceptsDelayedFocusGain(false)
            .build()
        focusRequest = request
        return audioManager.requestAudioFocus(request) ==
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    /** Restore other audio to full volume. Always call after the alarm. */
    fun abandonDucking() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
    }
}
