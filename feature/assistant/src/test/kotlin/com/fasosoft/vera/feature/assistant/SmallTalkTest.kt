package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.36 : conversation de tous les jours. */
class SmallTalkTest {
    private val assistant = Assistant.french()
    private fun context(second: Int = 0) = AssistantContext(
        now = LocalDateTime.of(2026, 12, 10, 21, 0, second),
        firstName = "Awa",
        speedKmh = 0,
        speedSettings = SpeedSettings.defaults(SpeedPhrases.loadFrench()),
        lastSpoken = null,
        followUp = FollowUp(),
    )

    private fun say(heard: String, second: Int = 0) = assistant.respond(heard, context(second)).text.orEmpty()

    @Test
    fun `jokes and proverbs vary`() {
        assertNotEquals(say("raconte-moi une blague", 0), say("raconte-moi une blague", 1))
        assertEquals("Petit à petit, l'oiseau fait son nid.", say("dis-moi un proverbe", 0))
    }

    @Test
    fun `everyday sentences are understood`() {
        listOf(
            "bonne nuit", "je m'ennuie", "j'ai faim", "il fait chaud", "il y a des bouchons", "quel âge as-tu",
            "tu es gentille", "excuse-moi", "bonne année", "la météo", "je suis stressé", "quelle musique tu aimes",
        ).forEach { heard ->
            val reply = assistant.respond(heard, context())
            assertTrue(heard, reply.understood && reply.text?.isNotBlank() == true)
        }
    }

    @Test
    fun `local greetings`() {
        assertTrue(say("dis bonjour en mooré").startsWith("Ne y windiga"))
        assertTrue(say("salue en dioula").startsWith("I ni tile"))
    }

    @Test
    fun `existing commands keep their meaning`() {
        assertEquals(
            AssistantReply.Action.ChangeSetting("lent"),
            assistant.respond("parle plus lentement", context()).action,
        )
        assertEquals(AssistantReply.Action.EndConversation, assistant.respond("au revoir", context()).action)
    }
}
