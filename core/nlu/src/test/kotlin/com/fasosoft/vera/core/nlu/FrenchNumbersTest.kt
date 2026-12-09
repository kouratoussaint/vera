package com.fasosoft.vera.core.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrenchNumbersTest {
    @Test
    fun `numbers said in french`() {
        val cases = mapOf(
            "cent quarante huit mille trois cent vingt" to 148_320L,
            "cent quarante-huit mille trois cent vingt" to 148_320L,
            "quatre vingt dix sept mille" to 97_000L,
            "soixante et onze" to 71L,
            "soixante dix" to 70L,
            "quatre vingts" to 80L,
            "quatre vingt deux" to 82L,
            "deux cents" to 200L,
            "mille deux cent" to 1_200L,
            "vingt et un mille cinq" to 21_005L,
            "deux cent cinquante mille" to 250_000L,
            "zéro" to 0L,
            "148 320" to 148_320L,
        )
        cases.forEach { (text, value) -> assertEquals(text, value, FrenchNumbers.parse(text)) }
    }

    @Test
    fun `no number`() {
        assertNull(FrenchNumbers.parse("le compteur affiche"))
        assertNull(FrenchNumbers.parse(""))
        assertEquals(148_320L, FrenchNumbers.parse("le compteur affiche cent quarante huit mille trois cent vingt"))
    }
}
