package com.fasosoft.vera.mobile

import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.sound.Tone
import com.fasosoft.vera.mobile.sound.ToneSynth
import com.fasosoft.vera.mobile.sound.Wave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les sons du cadrage (« Sons ») : notes, durées, et rendu sans saturation. */
class SoundsTest {
    @Test
    fun `les durees sont celles du cadrage`() {
        assertEquals(0.035, Sound.TAP.seconds, 1e-9)
        assertEquals(0.12, Sound.NAV.seconds, 1e-9)
        assertEquals(0.19, Sound.SHEET.seconds, 1e-9)
        assertEquals(0.32, Sound.SUCCESS.seconds, 1e-9)
        assertEquals(0.32, Sound.SYNC.seconds, 1e-9)
        assertEquals(0.6, Sound.PAIR.seconds, 1e-9)
        assertEquals(0.38, Sound.ERROR.seconds, 1e-9)
        assertEquals(listOf(523.0, 659.0, 784.0, 1047.0), Sound.PAIR.tones.map { it.hz })
        assertEquals(listOf(330.0, 262.0), Sound.ERROR.tones.map { it.hz })
        assertTrue(Sound.ERROR.tones.all { it.wave == Wave.TRIANGLE })
    }

    @Test
    fun `chaque son se rend sans saturer et finit en silence`() {
        Sound.entries.forEach { sound ->
            val samples = ToneSynth.render(sound)
            val expected = ((sound.seconds + 0.03) * ToneSynth.SAMPLE_RATE).toInt()
            assertTrue(sound.name, kotlin.math.abs(samples.size - expected) <= 1)
            val peak = ToneSynth.peak(samples)
            assertTrue("${sound.name} trop faible : $peak", peak > 1_000)
            assertTrue("${sound.name} sature : $peak", peak < Short.MAX_VALUE)
            assertEquals(0, samples.last().toInt())
        }
    }

    @Test
    fun `enveloppe et formes d'onde`() {
        val tone = Tone(440.0, 0.0, 0.2, Wave.SINE, 0.05)
        assertEquals(0.0, ToneSynth.envelope(tone, -0.01), 0.0)
        assertEquals(0.05, ToneSynth.envelope(tone, 0.012), 1e-6)
        assertEquals(0.0001, ToneSynth.envelope(tone, 0.2), 1e-6)
        assertEquals(0.0, ToneSynth.envelope(tone, 0.3), 0.0)
        assertEquals(1.0, ToneSynth.wave(Wave.SINE, 0.25), 1e-9)
        assertEquals(1.0, ToneSynth.wave(Wave.TRIANGLE, 0.25), 1e-9)
        assertEquals(-1.0 / 3, ToneSynth.wave(Wave.TRIANGLE, 0.5 + 1.0 / 12), 1e-9)
    }
}
