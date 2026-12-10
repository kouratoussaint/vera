package com.fasosoft.vera.core.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundsTest {
    @Test
    fun `discreet mode keeps only opening, end and speed alert`() {
        val kept = VeraSound.entries.filter { SoundPolicy.plays(it, SoundMode.DISCREET) }
        assertEquals(listOf(VeraSound.OPENING, VeraSound.END, VeraSound.SPEED_ALERT), kept)
        assertTrue(VeraSound.entries.all { SoundPolicy.plays(it, SoundMode.ON) })
        assertTrue(VeraSound.entries.none { SoundPolicy.plays(it, SoundMode.OFF) })
    }

    @Test
    fun `signals sit under the voice except the speed alert`() {
        VeraSound.entries.filter { it != VeraSound.SPEED_ALERT }.forEach {
            assertTrue(it.name, SoundPolicy.signalVolume(it, 12, nightSoft = true) < SoundPolicy.voiceVolume(12, true))
        }
        assertEquals(1f, SoundPolicy.signalVolume(VeraSound.SPEED_ALERT, 12, nightSoft = true), 0.001f)
    }

    @Test
    fun `everything is softer from 22 h to 6 h when asked`() {
        assertTrue(SoundPolicy.isNight(22))
        assertTrue(SoundPolicy.isNight(3))
        assertFalse(SoundPolicy.isNight(6))
        assertFalse(SoundPolicy.isNight(21))
        assertEquals(0.7f, SoundPolicy.voiceVolume(23, nightSoft = true), 0.001f)
        assertEquals(1f, SoundPolicy.voiceVolume(23, nightSoft = false), 0.001f)
        assertEquals(0.7f, SoundPolicy.signalVolume(VeraSound.SPEED_ALERT, 1, nightSoft = true), 0.001f)
        assertEquals(0.42f, SoundPolicy.signalVolume(VeraSound.OPENING, 1, nightSoft = true), 0.001f)
    }

    @Test
    fun `speech rate moves by steps between 0,9 and 1,2`() {
        var tuning = VoiceTuning()
        assertEquals(0.95f, tuning.rate, 0.001f)
        repeat(10) { tuning = tuning.faster() }
        assertEquals(1.2f, tuning.rate, 0.001f)
        repeat(10) { tuning = tuning.slower() }
        assertEquals(0.9f, tuning.rate, 0.001f)
        assertEquals(1f, VoiceTuning(rate = 0.95f).faster().rate, 0.001f)
        assertEquals(1.2f, VoiceTuning.rateOf(3f), 0.001f)
        assertEquals(0.95f, VoiceTuning.rateOf(Float.NaN), 0.001f)
    }

    @Test
    fun `sound files stay short`() {
        assertTrue(VeraSound.entries.all { it.durationMs in 50..400 })
        assertEquals(VeraSound.entries.size, VeraSound.entries.map { it.file }.toSet().size)
    }
}
