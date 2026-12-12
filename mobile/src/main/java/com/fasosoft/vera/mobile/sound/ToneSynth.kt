package com.fasosoft.vera.mobile.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Synthèse des sons en PCM 16 bits mono, comme le prototype (Web Audio) : montée linéaire de
 * 12 ms jusqu'au volume, puis décroissance exponentielle jusqu'à presque rien à la fin de la note.
 * [loudness] rapproche le niveau d'un haut-parleur de téléphone de celui du prototype.
 */
object ToneSynth {
    const val SAMPLE_RATE = 44_100
    const val LOUDNESS = 4.0
    private const val ATTACK = 0.012
    private const val FLOOR = 0.0001
    private const val TAIL = 0.03

    fun render(sound: Sound, sampleRate: Int = SAMPLE_RATE, loudness: Double = LOUDNESS): ShortArray {
        val total = ((sound.seconds + TAIL) * sampleRate).roundToInt()
        val mix = DoubleArray(total)
        sound.tones.forEach { tone -> add(mix, tone, sampleRate) }
        return ShortArray(total) { i ->
            (mix[i] * loudness).coerceIn(-1.0, 1.0).times(Short.MAX_VALUE).toInt().toShort()
        }
    }

    /** Volume d'une note [t] secondes après son début. */
    fun envelope(tone: Tone, t: Double): Double = when {
        t < 0 || t > tone.duration -> 0.0
        t < ATTACK -> FLOOR + (tone.gain - FLOOR) * t / ATTACK
        else -> tone.gain * exp(ln(FLOOR / tone.gain) * (t - ATTACK) / (tone.duration - ATTACK))
    }

    fun wave(wave: Wave, phase: Double): Double = when (wave) {
        Wave.SINE -> sin(2 * PI * phase)
        Wave.TRIANGLE -> 2 / PI * asin(sin(2 * PI * phase))
    }

    private fun add(mix: DoubleArray, tone: Tone, sampleRate: Int) {
        val first = (tone.start * sampleRate).roundToInt()
        val count = (tone.duration * sampleRate).roundToInt()
        for (n in 0 until count) {
            val index = first + n
            if (index >= mix.size) break
            val t = n.toDouble() / sampleRate
            mix[index] += wave(tone.wave, tone.hz * t) * envelope(tone, t)
        }
    }

    /** Plus forte valeur absolue d'un son rendu (pour les tests). */
    fun peak(samples: ShortArray): Int = samples.maxOf { abs(it.toInt()) }
}
