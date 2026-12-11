package com.fasosoft.vera.core.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.42 : « oui », « non », « annule », « le premier », et deux demandes à égalité. */
class DialogueWordsTest {
    private val matcher = IntentMatcher.loadFrench()

    @Test
    fun `réponses courtes`() {
        listOf("oui", "d'accord", "vas-y", "je confirme", "c'est bon").forEach {
            assertEquals(it, Intent.YES, matcher.match(it).intent)
        }
        listOf("non", "laisse tomber", "pas la peine", "non merci").forEach {
            assertEquals(it, Intent.NO, matcher.match(it).intent)
        }
        listOf("annule", "annule ça", "reviens en arrière", "remets comme avant").forEach {
            assertEquals(it, Intent.UNDO, matcher.match(it).intent)
        }
        assertEquals("1", matcher.match("le premier").argument)
        assertEquals("2", matcher.match("le deuxième").argument)
        assertEquals("2", matcher.match("l'autre").argument)
    }

    @Test
    fun `les anciennes demandes ne changent pas`() {
        assertEquals(Intent.TIME, matcher.match("quelle heure est-il").intent)
        assertEquals(Intent.STOP, matcher.match("tais-toi").intent)
        assertEquals("bluetooth-off", matcher.match("coupe le bluetooth").argument)
        assertEquals("quelle heure est-il", matcher.match("Vera quelle heure est-il").phrase)
    }

    @Test
    fun `deux demandes à égalité sont rendues pour que Vera demande laquelle`() {
        val catalog = IntentCatalog(
            "vera",
            listOf(
                IntentDefinition(Intent.TIME, null, listOf("affiche heure radio")),
                IntentDefinition(Intent.DATE, null, listOf("affiche heure ecran")),
            ),
        )
        val command = IntentMatcher(catalog).match("affiche heure")
        assertEquals(Intent.UNKNOWN, command.intent)
        assertEquals(listOf("affiche heure radio", "affiche heure ecran"), command.alternatives.map { it.phrase })
        assertEquals(listOf(Intent.TIME, Intent.DATE), command.alternatives.map { it.intent })
        assertTrue(IntentMatcher(catalog).match("affiche heure radio").alternatives.isEmpty())
    }
}
