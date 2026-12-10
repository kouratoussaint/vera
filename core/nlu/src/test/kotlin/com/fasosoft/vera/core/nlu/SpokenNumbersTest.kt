package com.fasosoft.vera.core.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Nombres dictés pour le son et la radio (v0.33). */
class SpokenNumbersTest {
    @Test
    fun `radio frequency with a comma or a point`() {
        assertEquals(96.4, SpokenValues.decimal("mets la radio quatre-vingt-seize virgule quatre")!!, 1e-9)
        assertEquals(101.5, SpokenValues.decimal("mets la radio sur cent un point cinq")!!, 1e-9)
        assertEquals(88.0, SpokenValues.decimal("fréquence quatre vingt huit")!!, 1e-9)
        assertEquals(96.4, SpokenValues.decimal("mets la radio 96.4")!!, 1e-9)
        assertNull(SpokenValues.decimal("mets la radio"))
    }

    @Test
    fun `first number of the sentence`() {
        assertEquals(20L, SpokenValues.firstNumber("mets le volume à vingt"))
        assertEquals(15L, SpokenValues.firstNumber("volume à quinze s'il te plaît"))
        assertNull(SpokenValues.firstNumber("monte le son"))
    }
}
