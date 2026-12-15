package com.fasosoft.vera.service

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.fasosoft.vera.core.support.VoiceBoost
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.device.Autoradio
import com.fasosoft.vera.device.Syu

/**
 * v0.79 : pendant que Vera parle, le volume de l'autoradio monte de 5 crans (0 à 40, service FYT),
 * puis revient une demi-seconde après la fin (deux phrases de suite ne le font pas monter et
 * descendre). Sans le service FYT : volume média d'Android, de la même part de sa course.
 * Réglage « Voix plus forte que la musique » (Réglages › Voix), actif par défaut.
 */
internal object VoiceVolume {
    private const val RESTORE_DELAY_MS = 600L
    private val handler = Handler(Looper.getMainLooper())
    private val boost = VoiceBoost()
    private var restore: Runnable? = null

    fun speaking(context: Context, on: Boolean) {
        val app = context.applicationContext
        restore?.let(handler::removeCallbacks)
        restore = null
        if (on) {
            if (!boost.active &&
                VeraPreferences(app).voiceBoost
            ) {
                boost.begin(current(app), muted())?.let { set(app, it) }
            }
        } else if (boost.active) {
            restore =
                Runnable {
                    boost.end(current(app))?.let { set(app, it) }
                }.also { handler.postDelayed(it, RESTORE_DELAY_MS) }
        }
    }

    /** Avant une commande de volume : le volume revient d'abord, la commande part de la vraie valeur. */
    fun settle(context: Context) {
        restore?.let(handler::removeCallbacks)
        restore = null
        if (boost.active) boost.end(current(context.applicationContext))?.let { set(context.applicationContext, it) }
    }

    private fun muted() = Autoradio.current.value(Autoradio.SOUND, Syu.U_SOUND_MUTE) == 1

    /** Volume sur l'échelle 0 à 40 : celui du service FYT, sinon celui d'Android ramené à cette échelle. */
    private fun current(context: Context): Int? = Autoradio.current.value(Autoradio.SOUND, Syu.U_SOUND_VOL)
        ?: context.getSystemService(AudioManager::class.java)?.let { audio ->
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).takeIf { it > 0 } ?: return null
            audio.getStreamVolume(AudioManager.STREAM_MUSIC) * VoiceBoost.MAX / max
        }

    private fun set(context: Context, level: Int) {
        if (Autoradio.current.value(Autoradio.SOUND, Syu.U_SOUND_VOL) != null) {
            Autoradio.current.cmd(Autoradio.SOUND, Syu.C_SOUND_VOL, intArrayOf(level))
            return
        }
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (level * max / VoiceBoost.MAX).coerceIn(0, max), 0)
    }
}
