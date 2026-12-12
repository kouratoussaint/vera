package com.fasosoft.vera.mobile.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import com.fasosoft.vera.mobile.AppPrefs
import java.util.EnumMap

/**
 * Joue les sons de Vera Mobile. Silencieux si l'utilisateur les a coupés (Réglages › Sons de
 * l'appli) ou si le téléphone est en mode silencieux ou vibreur. Chaque son est rendu une fois,
 * puis gardé en mémoire.
 */
internal class SoundPlayer(context: Context) {
    private val context = context.applicationContext
    private val audio = this.context.getSystemService(AudioManager::class.java)
    private val cache = EnumMap<Sound, ShortArray>(Sound::class.java)
    private val main = Handler(Looper.getMainLooper())

    fun play(sound: Sound) {
        if (!AppPrefs(context).sound || audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val samples = cache.getOrPut(sound) { ToneSynth.render(sound) }
        val track = runCatching { track(samples) }.getOrNull() ?: return
        runCatching { track.play() }
        main.postDelayed({ runCatching { track.release() } }, (sound.seconds * MS + RELEASE_MS).toLong())
    }

    private fun track(samples: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(ToneSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        track.write(samples, 0, samples.size)
        return track
    }

    private companion object {
        const val MS = 1000
        const val RELEASE_MS = 200
    }
}
