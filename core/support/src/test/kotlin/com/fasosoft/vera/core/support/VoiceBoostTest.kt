package com.fasosoft.vera.core.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceBoostTest {
    @Test
    fun `la voix monte de 5 puis le volume revient`() {
        val boost = VoiceBoost()
        assertEquals(17, boost.begin(12, muted = false))
        assertNull(boost.begin(17, muted = false))
        assertEquals(12, boost.end(17))
        assertFalse(boost.active)
    }

    @Test
    fun `jamais au-delà de 40, rien en sourdine ni sans volume connu`() {
        assertEquals(40, VoiceBoost().begin(38, muted = false))
        assertNull(VoiceBoost().begin(40, muted = false))
        assertNull(VoiceBoost().begin(12, muted = true))
        assertNull(VoiceBoost().begin(null, muted = false))
    }

    @Test
    fun `un volume changé pendant la phrase est gardé`() {
        val boost = VoiceBoost()
        boost.begin(12, muted = false)
        assertNull(boost.end(20))
        assertFalse(boost.active)
    }
}
