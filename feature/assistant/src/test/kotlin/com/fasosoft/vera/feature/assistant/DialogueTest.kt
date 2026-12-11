package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.core.nlu.Command
import com.fasosoft.vera.core.nlu.Intent
import com.fasosoft.vera.feature.assistant.AssistantReply.Action
import com.fasosoft.vera.feature.assistant.trip.TalkPhrases
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.42 : dialogue à deux tours, confirmations, choix et « annule ». */
class DialogueTest {
    private val assistant = Assistant.french()
    private val dialogue = Dialogue(assistant)
    private val phrases = DialoguePhrases.loadFrench()
    private val start = LocalDateTime.of(2026, 12, 11, 8, 0, 0)

    private fun context(seconds: Long = 0) = AssistantContext(
        now = start.plusSeconds(seconds),
        firstName = "Awa",
        speedKmh = 40,
        speedSettings = SpeedSettings.defaults(SpeedPhrases.loadFrench()),
        lastSpoken = null,
    )

    private fun say(heard: String, seconds: Long = 0) = dialogue.respond(heard, context(seconds))

    @Test
    fun `appelle sans nom demande qui, puis appelle le nom dit`() {
        val asked = say("appelle")
        assertEquals(DeviceSpeech.french.say("appelQui"), asked.text)
        assertTrue(dialogue.waiting)
        assertEquals(Action.Phone(PhoneCommands.CALL, name = "maman"), say("maman", 5).action)
        assertFalse(dialogue.waiting)
    }

    @Test
    fun `la réponse peut être un numéro`() {
        say("appelle")
        assertEquals(
            Action.Phone(PhoneCommands.CALL, number = "70123456"),
            say("soixante-dix douze trente-quatre cinquante-six", 4).action,
        )
    }

    @Test
    fun `quel volume, puis le niveau`() {
        assertEquals(DeviceSpeech.french.say("volumeQuel"), say("volume à").text)
        assertEquals(Action.Device(DeviceCommands.VOLUME, 15.0), say("quinze", 3).action)
    }

    @Test
    fun `une autre demande pendant la question est comprise comme telle`() {
        say("appelle")
        val reply = say("quelle heure est-il", 2)
        assertTrue(reply.text!!.startsWith("Il est"))
        assertFalse(dialogue.waiting)
    }

    @Test
    fun `non abandonne la question`() {
        say("appelle")
        val reply = say("non", 2)
        assertEquals(phrases.say("abandon"), reply.text)
        assertEquals(Action.None, reply.action)
    }

    @Test
    fun `couper le Bluetooth demande confirmation`() {
        val asked = say("coupe le bluetooth")
        assertEquals(phrases.say("confirmeBluetooth"), asked.text)
        assertEquals(Action.None, asked.action)
        assertEquals(Action.Device("bluetooth-off"), say("oui", 3).action)
    }

    @Test
    fun `couper le Wi-Fi demande confirmation, non laisse tomber`() {
        assertEquals(phrases.say("confirmeWifi"), say("coupe le wifi").text)
        val reply = say("non", 3)
        assertEquals(Action.None, reply.action)
        assertEquals(phrases.say("abandon"), reply.text)
    }

    @Test
    fun `un volume très fort demande confirmation, un volume normal non`() {
        val loud = say("volume à trente-huit")
        assertEquals(phrases.say("confirmeVolume", "volume" to "38"), loud.text)
        assertEquals(Action.Device(DeviceCommands.VOLUME, 38.0), say("vas-y", 2).action)
        assertEquals(Action.Device(DeviceCommands.VOLUME, 20.0), say("volume à vingt", 10).action)
    }

    @Test
    fun `une réponse trop tardive est une nouvelle demande`() {
        say("coupe le bluetooth")
        val late = say("oui", Dialogue.ANSWER_SECONDS + 5)
        assertEquals(phrases.say("rienDemande"), late.text)
        assertEquals(Action.None, late.action)
    }

    @Test
    fun `oui sans question et annule`() {
        assertEquals(phrases.say("rienDemande"), say("oui").text)
        assertEquals(phrases.say("rienDemande"), say("le deuxième").text)
        assertEquals(Action.Undo, say("annule").action)
        assertNull(say("annule ça").text)
    }

    @Test
    fun `entre deux demandes à égalité Vera demande laquelle`() {
        val time = Command(Intent.TIME, null, "heure jour", "quelle heure est-il")
        val date = Command(Intent.DATE, null, "heure jour", "quel jour sommes-nous")
        val reply = assistant.respond(
            Command(Intent.UNKNOWN, null, "heure jour", alternatives = listOf(time, date)),
            context(),
        )
        assertEquals(phrases.say("choix", "a" to "quelle heure est-il", "b" to "quel jour sommes-nous"), reply.text)
        assertTrue(reply.understood)
        assertEquals(Question.Choose(listOf(time, date)), reply.question)

        dialogue.ask(Question.Choose(listOf(time, date)), start)
        assertTrue(say("le deuxième", 3).text!!.startsWith("Nous sommes"))
    }

    @Test
    fun `plusieurs contacts, un rang ou un mot du nom`() {
        val names = listOf("Moussa Ouédraogo", "Moussa Kaboré")
        dialogue.ask(Question.Contact(names), start)
        assertEquals(Action.Phone(PhoneCommands.CALL, name = "Moussa Kaboré"), say("kaboré", 2).action)
        dialogue.ask(Question.Contact(names), start)
        assertEquals(Action.Phone(PhoneCommands.CALL, name = "Moussa Ouédraogo"), say("le premier", 2).action)
    }

    @Test
    fun `seules certaines actions sont à risque`() {
        assertEquals("confirmeBluetooth", Dialogue.risk(Action.Device("bluetooth-off")))
        assertEquals("confirmeWifi", Dialogue.risk(Action.Device("wifi-off")))
        assertNull(Dialogue.risk(Action.Device("bluetooth-on")))
        assertNull(Dialogue.risk(Action.Device(DeviceCommands.VOLUME, 30.0)))
        assertEquals("confirmeVolume", Dialogue.risk(Action.Device(DeviceCommands.VOLUME, 40.0)))
        assertNull(Dialogue.risk(Action.Phone(PhoneCommands.CALL, name = "maman")))
    }

    @Test
    fun `l'humour reste réservé aux demandes`() {
        val causerie = TalkPhrases.loadFrench().causerie
        val jokes = causerie.getValue("blague").toSet()
        causerie.filterKeys { it != "blague" }.values.flatten().forEach { line ->
            assertFalse("Blague hors demande : $line", line in jokes)
        }
        // Aucune réponse de tous les jours ne glisse une blague
        listOf("quelle heure est-il", "merci", "bonjour", "j'ai faim", "je m'ennuie", "il fait chaud").forEach {
            assertFalse(say(it).text.orEmpty() in jokes)
        }
    }
}
