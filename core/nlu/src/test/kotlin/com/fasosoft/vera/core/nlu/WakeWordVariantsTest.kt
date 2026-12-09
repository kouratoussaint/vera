package com.fasosoft.vera.core.nlu

import org.junit.Assert.assertEquals
import org.junit.Test

/** « Vera » et « Véra » sont retirés avant de chercher la commande. */
class WakeWordVariantsTest {
    private val matcher = IntentMatcher.loadFrench()

    @Test
    fun `vera avec ou sans accent`() {
        assertEquals(Intent.TIME, matcher.match("Véra, quelle heure est-il").intent)
        assertEquals(Intent.TIME, matcher.match("Vera quelle heure est-il").intent)
        assertEquals(Intent.PROFILE, matcher.match("véra mode ville").intent)
    }
}
