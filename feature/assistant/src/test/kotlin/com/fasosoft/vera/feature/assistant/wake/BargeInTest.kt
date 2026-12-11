package com.fasosoft.vera.feature.assistant.wake

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.42 : interrompre Vera à la voix (essai). */
class BargeInTest {
    private fun result(vararg words: Pair<String, Double>) =
        """{"result":[${words.joinToString(",") { (w, c) -> """{"word":"$w","conf":$c}""" }}],"text":""}"""

    @Test
    fun `stop sûr interrompt`() {
        assertTrue(BargeIn.detectedIn(result("stop" to 0.95)))
        assertTrue(BargeIn.detectedIn(result("vera" to 0.8, "tais-toi" to 0.9)))
        assertTrue(BargeIn.detectedIn(result("chut" to 0.7)))
    }

    @Test
    fun `un mot peu sûr ou un autre mot n'interrompt pas`() {
        assertFalse(BargeIn.detectedIn(result("stop" to 0.5)))
        assertFalse(BargeIn.detectedIn(result("oui" to 1.0, "la" to 1.0)))
        assertFalse(BargeIn.detectedIn(""))
        assertFalse(BargeIn.detectedIn(null))
        assertFalse(BargeIn.detectedIn("pas du json"))
    }
}
