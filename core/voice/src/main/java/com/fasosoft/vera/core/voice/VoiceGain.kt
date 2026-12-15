package com.fasosoft.vera.core.voice

import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer

/**
 * v0.79.1 : voix de Vera plus forte que la musique **sans toucher au volume de l'autoradio**
 * (sinon la barre de volume du firmware s'affiche à chaque phrase). Les phrases sont jouées dans une
 * séance audio à elles, amplifiée par un [LoudnessEnhancer] d'Android : seule la voix monte, la
 * musique et le volume ne bougent pas. Si l'appareil refuse l'effet, la voix reste normale.
 */
internal class VoiceGain(private val audio: AudioManager) {
    private var session: Int? = null
    private var enhancer: LoudnessEnhancer? = null
    private var refused = false

    /** Séance audio à donner à la phrase pour ce gain (millibels), ou null : voix normale. */
    fun sessionFor(gainMb: Int): Int? {
        val effect = if (gainMb > 0) enhancer ?: create() else enhancer
        effect?.runCatching {
            setTargetGain(gainMb.coerceAtLeast(0))
            enabled = gainMb > 0
        }
        return session.takeIf { gainMb > 0 && effect != null }
    }

    /** Vrai une fois si l'effet a été refusé (pour une ligne au journal). */
    fun takeRefusal(): Boolean = refused.also { refused = false }

    fun release() {
        enhancer?.runCatching { release() }
        enhancer = null
    }

    private fun create(): LoudnessEnhancer? {
        if (session == null) session = audio.generateAudioSessionId().takeIf { it > 0 }
        val id = session ?: return null.also { refused = true }
        return runCatching { LoudnessEnhancer(id) }
            .onFailure {
                session = null
                refused = true
            }.getOrNull()
            .also { enhancer = it }
    }
}
