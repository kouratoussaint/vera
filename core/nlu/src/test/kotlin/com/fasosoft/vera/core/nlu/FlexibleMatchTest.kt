package com.fasosoft.vera.core.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Compréhension souple (v0.23) : ordre libre, un mot raté, garde-fous. */
class FlexibleMatchTest {
    private val matcher = IntentMatcher.loadFrench()

    private fun understood(heard: String) = matcher.match(heard).let { it.intent to it.argument }

    @Test
    fun `les mots-cles dans un autre ordre`() {
        assertEquals(Intent.TIME to null, understood("l'heure il est quelle maintenant"))
        assertEquals(Intent.MEDIA to "next", understood("la chanson passe à la suivante"))
        assertEquals(Intent.MEDIA to "pause", understood("la musique mets-la en pause"))
        assertEquals(Intent.PROFILE to "autoroute", understood("autoroute passe en mode"))
        assertEquals(Intent.OBD to "temperature", understood("la température du moteur c'est combien"))
    }

    @Test
    fun `la formulation qui couvre le plus de mots-cles l'emporte`() {
        assertEquals(Intent.DATE to "demain", understood("demain c'est quel jour"))
        assertEquals(Intent.TRIPS to "semaine", understood("cette semaine combien de kilomètres"))
    }

    @Test
    fun `un mot rate est tolere a partir de trois mots-cles`() {
        // « filtre » mal reconnu
        assertEquals(Intent.MAINTENANCE_DONE to "filtre-air", understood("j'ai changé le [unk] à air"))
        // « courroie » mal reconnue, accord différent
        assertEquals(Intent.MAINTENANCE_DONE to "courroie", understood("[unk] de distribution changés"))
    }

    @Test
    fun `accords et pluriels se valent`() {
        assertEquals(Intent.MAINTENANCE_DONE to "plaquettes", understood("les plaquettes de frein sont changés"))
        assertEquals(Intent.MEDIA to "previous", understood("reviens à la chanson précédent"))
    }

    @Test
    fun `pas de comprehension souple pour un seul mot-cle`() {
        // « ça va » n'a qu'un mot-clé : il faut l'entendre tel quel
        assertEquals(Intent.UNKNOWN to null, understood("il va pleuvoir"))
    }

    @Test
    fun `une phrase negative n'est pas comprise de facon souple`() {
        assertEquals(Intent.UNKNOWN to null, understood("ne mets pas la musique"))
        assertEquals(Intent.UNKNOWN to null, understood("je n'ai pas changé les pneus"))
    }

    @Test
    fun `deux mots-cles ne suffisent pas avec un mot rate`() {
        assertEquals(Intent.UNKNOWN to null, understood("quelle [unk]"))
        assertEquals(Intent.UNKNOWN to null, understood("vera chante une chanson"))
    }

    @Test
    fun `formes simples`() {
        assertEquals(KeywordMatcher.stem("change"), KeywordMatcher.stem("changee"))
        assertEquals(KeywordMatcher.stem("change"), KeywordMatcher.stem("changes"))
        assertEquals("pneu", KeywordMatcher.stem("pneus"))
        assertEquals("gps", KeywordMatcher.stem("gps"))
        assertTrue(
            KeywordMatcher.keywords("est ce que tu peux me dire l heure").containsAll(setOf("peux", "dir", "heur")),
        )
    }

    @Test
    fun `la grammaire contient aussi chaque mot seul`() {
        val grammar = matcher.grammar()
        assertTrue("heure" in grammar)
        assertTrue("quelle" in grammar)
        assertEquals(grammar.size, grammar.distinct().size)
    }
}
