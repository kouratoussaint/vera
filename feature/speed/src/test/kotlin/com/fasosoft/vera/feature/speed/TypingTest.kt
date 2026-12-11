package com.fasosoft.vera.feature.speed

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingTest {
    @Test
    fun `typing only at a stop or below ten`() {
        assertTrue(Typing.allowed(null))
        assertTrue(Typing.allowed(0))
        assertTrue(Typing.allowed(10))
        assertFalse(Typing.allowed(11))
        assertFalse(Typing.allowed(90))
    }
}
