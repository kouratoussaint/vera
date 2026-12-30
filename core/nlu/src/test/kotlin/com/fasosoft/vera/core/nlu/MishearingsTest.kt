package com.fasosoft.vera.core.nlu

import org.junit.Assert.assertEquals
import org.junit.Test

class MishearingsTest {
    private val matcher = IntentMatcher.loadFrench()

    @Test
    fun `heard in the report of december 11`() {
        assertEquals("emmène-moi à ouaga", Mishearings.fix("ahmed mois à ouaga"))
        assertEquals("emmène-moi à ouaga", Mishearings.fix("ahmed moins à ouaga"))
        assertEquals("combien font quinze fois trois", Mishearings.fix("combien font quinze voix droits"))
        assertEquals(Intent.NAVIGATE, matcher.match("ahmed mois à ouaga").intent)
    }

    @Test
    fun `heard in the report of december 13`() {
        assertEquals("thème synapse", Mishearings.fix("thème support"))
        assertEquals(Intent.THEME, matcher.match("thème support").intent)
        assertEquals("synapse", matcher.match("thème support").argument)
        assertEquals(Intent.OBD, matcher.match("le moteur").intent)
        assertEquals("bilan", matcher.match("est le moteur").argument)
    }

    @Test
    fun `other sentences are left alone`() {
        assertEquals("appelle Ahmed", Mishearings.fix("appelle Ahmed"))
        assertEquals("parle plus fort", Mishearings.fix("parle plus fort"))
        assertEquals("monte la voix", Mishearings.fix("monte la voix"))
        assertEquals("un support de téléphone", Mishearings.fix("un support de téléphone"))
    }

    /** v1.1.0 : « emmène-moi à Ouaga » entendu « à le mois ouaga » (rapport du 28 déc.). */
    @Test
    fun `take me to heard as a le mois`() {
        assertEquals("emmène-moi à ouaga", Mishearings.fix("à le mois ouaga"))
        assertEquals("emmène-moi à ouaga", Mishearings.fix("à le mois à ouaga"))
        assertEquals(Intent.NAVIGATE, matcher.match("à le mois ouaga").intent)
        assertEquals("tu vas à le mois prochain", Mishearings.fix("tu vas à le mois prochain"))
    }
}
