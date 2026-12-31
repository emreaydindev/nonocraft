package com.neilb.nonocraft.presentation.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import androidx.compose.runtime.staticCompositionLocalOf
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.SoundEffect

/**
 * Sound effects and the ambient loop (D§17). Effects go through [SoundPool] and never take audio
 * focus; the loop is a [MediaPlayer] that asks for focus, pauses on a loss or a call, ducks when
 * asked, and only plays during a puzzle, while the Music setting is on and the app is in the foreground. It doesn't
 * start over the player's own music (another app already playing).
 */
class AppAudio(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val musicAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attributes).build()
    private val soundIds = mutableMapOf<SoundEffect, Int>()
    private val loaded = mutableSetOf<Int>()

    private var effectsOn = true
    private var musicOn = false
    private var foreground = false
    /** The games on screen. While one level follows another there are two for a moment. */
    private val puzzles = mutableSetOf<Any>()
    private var hasFocus = false
    private var music: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasFocus = true
                music?.setVolume(MUSIC_VOLUME, MUSIC_VOLUME)
                updateMusic()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> music?.setVolume(DUCK_VOLUME, DUCK_VOLUME)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> music?.takeIf { it.isPlaying }?.pause()
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasFocus = false
                music?.takeIf { it.isPlaying }?.pause()
            }
        }
    }

    init {
        pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) loaded += id }
        SoundEffect.entries.forEach { effect -> soundIds[effect] = pool.load(appContext, effect.rawRes(), 1) }
    }

    fun play(effect: SoundEffect) {
        if (!effectsOn) return
        val id = soundIds[effect]?.takeIf { it in loaded } ?: return
        pool.play(id, EFFECT_VOLUME, EFFECT_VOLUME, 1, 0, 1f)
    }

    /** From the Settings switches ("Sound effects", "Music"). */
    fun applySettings(soundEffects: Boolean, music: Boolean) {
        effectsOn = soundEffects
        musicOn = music
        updateMusic()
    }

    /** The activity's onStart / onStop: music pauses in the background. */
    fun setForeground(isForeground: Boolean) {
        foreground = isForeground
        updateMusic()
    }

    /** The loop belongs to solving: menus, Explore and Settings are quiet (D§17). */
    fun setInPuzzle(isInPuzzle: Boolean, owner: Any) {
        if (isInPuzzle) puzzles += owner else puzzles -= owner
        updateMusic()
    }

    private fun updateMusic() {
        if (musicOn && foreground && puzzles.isNotEmpty()) startMusic() else stopMusic()
    }

    private fun startMusic() {
        val player = music ?: run {
            // Leave the player's own music alone; the loop starts the next time the app comes back.
            if (audioManager.isMusicActive && !hasFocus) return
            MediaPlayer.create(appContext, R.raw.music_ambient, musicAttributes, audioManager.generateAudioSessionId())?.apply {
                isLooping = true
                setVolume(MUSIC_VOLUME, MUSIC_VOLUME)
            }?.also { music = it } ?: return
        }
        if (!hasFocus && !requestFocus()) return
        if (!player.isPlaying) player.start()
    }

    private fun stopMusic() {
        music?.let {
            if (it.isPlaying) it.pause()
            // Off in Settings: free the player; backgrounded: keep it to resume where it was.
            if (!musicOn) {
                it.release()
                music = null
            }
        }
        abandonFocus()
    }

    private fun requestFocus(): Boolean {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(musicAttributes)
                .setOnAudioFocusChangeListener(focusListener)
                .setWillPauseWhenDucked(false)
                .build()
            focusRequest = request
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
        hasFocus = granted == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasFocus
    }

    private fun abandonFocus() {
        if (!hasFocus) return
        hasFocus = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let(audioManager::abandonAudioFocusRequest)
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusListener)
        }
    }

    private companion object {
        const val EFFECT_VOLUME = 0.8f
        const val MUSIC_VOLUME = 0.45f
        const val DUCK_VOLUME = 0.12f
    }
}

/** `res/raw/<fileName>.ogg`, written out so resource shrinking keeps every file. */
private fun SoundEffect.rawRes(): Int = when (this) {
    SoundEffect.FILL -> R.raw.sfx_fill
    SoundEffect.CROSS -> R.raw.sfx_cross
    SoundEffect.MISTAKE -> R.raw.sfx_mistake
    SoundEffect.LINE_COMPLETE -> R.raw.sfx_line_complete
    SoundEffect.PUZZLE_COMPLETE -> R.raw.sfx_puzzle_complete
    SoundEffect.STAR -> R.raw.sfx_star
    SoundEffect.HINT -> R.raw.sfx_hint
    SoundEffect.TAP -> R.raw.sfx_tap
    SoundEffect.REVIVE -> R.raw.sfx_revive
    SoundEffect.CHAPTER_UNLOCK -> R.raw.sfx_chapter_unlock
}

/** Provided by MainActivity; null in previews and tests, which then stay silent. */
val LocalAppAudio = staticCompositionLocalOf<AppAudio?> { null }
