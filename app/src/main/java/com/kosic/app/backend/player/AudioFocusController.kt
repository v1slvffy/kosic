package com.kosic.app.backend.player

import android.content.Context
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler

/**
 * Manages a single unified Android AudioFocus session for dual-ExoPlayer crossfading
 * so outgoing and incoming decks never steal focus from each other.
 */
internal class AudioFocusController(
    context: Context,
    private val mainHandler: Handler,
    private val onPauseRequested: () -> Unit,
    private val onResumeRequested: () -> Unit,
    private val onDuckMultiplierChanged: (Float) -> Unit,
    private val isActivePlaying: () -> Boolean,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus: Boolean = false
    private var resumeOnFocusGain: Boolean = false

    var duckMultiplier: Float = 1f
        private set

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                resumeOnFocusGain = false
                duckMultiplier = 1f
                onPauseRequested()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                resumeOnFocusGain = isActivePlaying()
                onPauseRequested()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                duckMultiplier = 0.28f
                onDuckMultiplierChanged(duckMultiplier)
            }

            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                duckMultiplier = 1f
                onDuckMultiplierChanged(1f)
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    onResumeRequested()
                }
            }
        }
    }

    fun requestFocus() {
        if (hasAudioFocus) return
        val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                PlatformAudioAttributes.Builder()
                    .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                    .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusChangeListener, mainHandler)
            .build()
            .also { audioFocusRequest = it }
        val res = audioManager.requestAudioFocus(req)
        hasAudioFocus = res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    fun abandonFocus() {
        audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        hasAudioFocus = false
    }
}
