package com.fasosoft.vera.feature.assistant.wake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordTest {
    private fun result(vararg words: Pair<String, Double>) = words.joinToString(
        prefix = """{"result":[""",
        postfix = """],"text":"${words.joinToString(" ") { it.first }}"}""",
    ) { (word, conf) -> """{"conf":$conf,"end":1.2,"start":0.8,"word":"$word"}""" }

    @Test
    fun `vera reconnu avec assez de confiance`() {
        assertTrue(WakeWord.detectedIn(result("vera" to 0.92)))
    }

    @Test
    fun `vera trop incertain ignore`() {
        assertFalse(WakeWord.detectedIn(result("vera" to 0.41)))
    }

    @Test
    fun `vera ou vera avec accent, entendu verra, en debut de phrase`() {
        assertTrue(WakeWord.detectedIn(result("verra" to 0.8)))
        assertTrue(WakeWord.detectedIn(result("hé" to 0.9, "verra" to 0.7, "[unk]" to 0.9)))
        assertTrue(WakeWord.detectedIn(result("vera" to 0.7, "[unk]" to 1.0)))
    }

    @Test
    fun `verra apres un autre mot ignore`() {
        assertFalse(WakeWord.detectedIn(result("on" to 1.0, "verra" to 0.95)))
        assertFalse(WakeWord.detectedIn(result("dis" to 0.6, "verra" to 0.95)))
        assertFalse(WakeWord.detectedIn(result("[unk]" to 0.9, "vera" to 0.9)))
        assertFalse(WakeWord.detectedIn(result("vrai" to 0.88)))
    }

    @Test
    fun `sensibilite`() {
        val heard = result("vera" to 0.5)
        assertTrue(WakeWord.detectedIn(heard, WakeSensitivity.HIGH.minConfidence))
        assertFalse(WakeWord.detectedIn(heard, WakeSensitivity.NORMAL.minConfidence))
        assertFalse(WakeWord.detectedIn(heard, WakeSensitivity.LOW.minConfidence))
        assertEquals(WakeSensitivity.HIGH, WakeSensitivity.fromName("HIGH"))
        assertEquals(WakeSensitivity.NORMAL, WakeSensitivity.fromName(null))
    }

    @Test
    fun `resultat vide ou invalide`() {
        assertFalse(WakeWord.detectedIn("""{"text":""}"""))
        assertFalse(WakeWord.detectedIn("pas du json"))
        assertFalse(WakeWord.detectedIn(null))
    }

    @Test
    fun `grammaire avec le mot et ses leurres`() {
        assertEquals(listOf("vera", "verra"), WakeWord.grammar.take(2))
        assertTrue("on" in WakeWord.grammar)
    }

    private fun listen(
        enabled: Boolean = true,
        mic: Boolean = true,
        speaking: Boolean = false,
        command: Boolean = false,
    ) = WakeWordPolicy.shouldListen(enabled, mic, speaking, command)

    @Test
    fun `regle d'ecoute`() {
        assertTrue(listen())
        assertFalse(listen(enabled = false))
        assertFalse(listen(mic = false))
        assertFalse(listen(speaking = true))
        assertFalse(listen(command = true))
    }
}
