package com.fasosoft.vera.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Texte des mises à jour du service FYT (v0.37). */
class SyuTextTest {
    @Test
    fun `plain and indexed strings`() {
        assertEquals("Yafa", Syu.text(arrayOf("Yafa")))
        assertEquals("70123456", Syu.text(arrayOf("0", "70123456")))
        assertNull(Syu.text(arrayOf("  ")))
        assertNull(Syu.text(null))
    }
}
