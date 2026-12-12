package com.fasosoft.vera.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import androidx.annotation.RawRes
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.SoundPolicy
import com.fasosoft.vera.core.support.VeraSound
import com.fasosoft.vera.core.voice.AudioChannel
import java.time.LocalTime

/**
 * Signaux de Vera (v0.16) : sons courts créés pour Vera, joués par SoundPool sur le canal choisi
 * pour la voix, selon le réglage (activés, discrets, coupés) et plus doux la nuit si demandé.
 * La musique est baissée le temps du signal (atténuation), jamais coupée.
 */
class VeraSounds(context: Context) {
    private val appContext = context.applicationContext
    private val audio = appContext.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var pool: SoundPool? = null
    private var poolChannel: AudioChannel? = null
    private val ids = mutableMapOf<VeraSound, Int>()
    private val loaded = mutableSetOf<Int>()
    private var waiting: Pair<Int, Float>? = null
    private var duck: AudioFocusRequest? = null
    private val restoreMusic = Runnable { duck?.let { audio.abandonAudioFocusRequest(it) } }

    init {
        poolFor(VeraState.audioChannel.value)
    }

    /**
     * Joue [sound] si le réglage le permet et renvoie sa durée en millisecondes (0 si rien n'est
     * joué). [duckMusic] : baisser la musique le temps du signal (inutile si elle est déjà en pause) ;
     * [always] : jouer même si les sons de Vera sont coupés.
     */
    fun play(sound: VeraSound, duckMusic: Boolean = true, always: Boolean = false): Long {
        val tuning = VoiceTuningState.current.value
        val channel = VeraState.audioChannel.value
        val soundPool = poolFor(channel)
        // v0.38 : le signal en boucle de l'alerte de vitesse sonne même sons coupés ([always])
        val id = ids[sound]?.takeIf { always || SoundPolicy.plays(sound, tuning.sounds) } ?: return 0
        val volume = SoundPolicy.signalVolume(sound, LocalTime.now().hour, tuning.nightSoft)
        if (duckMusic) duckFor(channel, sound.durationMs)
        if (id in loaded) {
            soundPool.play(id, volume, volume, 1, 0, 1f)
        } else {
            waiting = id to volume
        }
        return sound.durationMs
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        restoreMusic.run()
        pool?.release()
        pool = null
    }

    private fun duckFor(channel: AudioChannel, durationMs: Long) {
        handler.removeCallbacks(restoreMusic)
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(channel.attributes())
            .build()
        duck = request
        audio.requestAudioFocus(request)
        handler.postDelayed(restoreMusic, durationMs + DUCK_TAIL_MS)
    }

    /** Un SoundPool par canal : ses attributs audio sont fixés à la création. */
    private fun poolFor(channel: AudioChannel): SoundPool {
        pool?.takeIf { poolChannel == channel }?.let { return it }
        pool?.release()
        ids.clear()
        loaded.clear()
        val attributes = AudioAttributes.Builder()
            .setUsage(channel.usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setLegacyStreamType(channel.stream)
            .build()
        val created = SoundPool.Builder().setMaxStreams(MAX_STREAMS).setAudioAttributes(attributes).build()
        created.setOnLoadCompleteListener { soundPool, id, status ->
            if (status != 0) return@setOnLoadCompleteListener
            loaded += id
            waiting?.takeIf { it.first == id }?.let { (_, volume) ->
                waiting = null
                soundPool.play(id, volume, volume, 1, 0, 1f)
            }
        }
        VeraSound.entries.forEach { sound -> ids[sound] = created.load(appContext, raw(sound), 1) }
        pool = created
        poolChannel = channel
        return created
    }

    @RawRes
    private fun raw(sound: VeraSound): Int = when (sound) {
        VeraSound.OPENING -> R.raw.vera_ouverture
        VeraSound.YOUR_TURN -> R.raw.vera_a_toi
        VeraSound.NOT_UNDERSTOOD -> R.raw.vera_pas_compris
        VeraSound.END -> R.raw.vera_fin
        VeraSound.SPEED_ALERT -> R.raw.vera_alerte
        VeraSound.REMINDER -> R.raw.vera_rappel
        VeraSound.VEHICLE_PROBLEM -> R.raw.vera_probleme
        VeraSound.PAIRED -> R.raw.vera_associe
        VeraSound.PAIRING_REFUSED -> R.raw.vera_refus
        VeraSound.SHEET -> R.raw.vera_feuille
    }

    private companion object {
        const val MAX_STREAMS = 2
        const val DUCK_TAIL_MS = 150L
    }
}
