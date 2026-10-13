package com.resonance.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager

enum class FocusEvent { DUCK, PAUSE, RESUME, LOST }

/** Wraps audio focus so interruptions can duck or pause practice audio. */
class AudioFocusController(context: Context, private val onEvent: (FocusEvent) -> Unit) {
    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var request: AudioFocusRequest? = null

    private val listener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> onEvent(FocusEvent.RESUME)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> onEvent(FocusEvent.DUCK)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> onEvent(FocusEvent.PAUSE)
            AudioManager.AUDIOFOCUS_LOSS -> onEvent(FocusEvent.LOST)
        }
    }

    fun acquire() {
        if (request != null) return
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(listener)
            .build()
        request = req
        am.requestAudioFocus(req)
    }

    fun release() {
        request?.let { am.abandonAudioFocusRequest(it) }
        request = null
    }
}
