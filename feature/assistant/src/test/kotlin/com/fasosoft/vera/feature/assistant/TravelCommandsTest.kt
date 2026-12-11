package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.feature.assistant.AssistantReply.Action
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** v0.34 : téléphone et navigation à la voix. */
class TravelCommandsTest {
    private val assistant = Assistant.french()
    private val context = AssistantContext(
        now = LocalDateTime.of(2026, 12, 10, 21, 0),
        firstName = "Awa",
        speedKmh = 0,
        speedSettings = SpeedSettings.defaults(SpeedPhrases.loadFrench()),
        lastSpoken = null,
        followUp = FollowUp(),
    )

    private fun action(heard: String) = assistant.respond(heard, context).action

    @Test
    fun `calls by name or by number`() {
        assertEquals(Action.Phone("appeler", name = "moussa"), action("Vera appelle Moussa"))
        assertEquals(Action.Phone("appeler", name = "maman"), action("appelle maman"))
        assertEquals(Action.Phone("appeler", name = "awa ouedraogo"), action("téléphone à Awa Ouédraogo"))
        assertEquals(
            Action.Phone("composer", number = "70123456"),
            action("compose le soixante-dix douze trente-quatre cinquante-six"),
        )
        assertEquals(Action.Phone("appeler", number = "70123456"), action("appelle le 70 12 34 56"))
    }

    @Test
    fun `call controls`() {
        assertEquals(Action.Phone("rappeler"), action("rappelle"))
        assertEquals(Action.Phone("decrocher"), action("décroche"))
        assertEquals(Action.Phone("raccrocher"), action("raccroche"))
        assertEquals(Action.Phone("refuser"), action("refuse l'appel"))
        assertEquals(Action.Phone("repertoire"), action("mets à jour le répertoire"))
        assertEquals(Action.OpenApp("PHONE"), action("ouvre le téléphone"))
    }

    @Test
    fun `call without a name asks who`() {
        assertEquals(DeviceSpeech.french.say("appelQui"), assistant.respond("compose le numéro", context).text)
    }

    @Test
    fun `destinations`() {
        assertEquals(
            Action.Navigate("Bobo-Dioulasso, Burkina Faso", "Bobo-Dioulasso", nearby = false),
            action("emmène-moi à Bobo-Dioulasso"),
        )
        assertEquals(
            Action.Navigate("Fada N'Gourma, Burkina Faso", "Fada N'Gourma", nearby = false),
            action("conduis-moi à Fada N'Gourma"),
        )
        assertEquals(Action.Navigate("Maison", "Maison", nearby = false), action("emmène-moi à la maison"))
        assertEquals(
            Action.Navigate("Ouaga 2000", "Ouaga 2000", nearby = false),
            action("emmène-moi à Ouaga deux mille"),
        )
        assertEquals(Action.Navigate("Abidjan", "Abidjan", nearby = false), action("itinéraire vers Abidjan"))
        assertEquals(Action.OpenApp("NAVIGATION"), action("ouvre la navigation"))
    }

    @Test
    fun `nearby services`() {
        assertEquals(
            Action.Navigate("station-service", "une station-service", nearby = true),
            action("la station la plus proche"),
        )
        assertEquals(
            Action.Navigate("vulcanisateur", "un vulcanisateur", nearby = true),
            action("trouve un vulcanisateur"),
        )
        assertEquals(Action.Navigate("pharmacie", "une pharmacie", nearby = true), action("une pharmacie"))
        assertEquals(
            Action.Navigate("distributeur de billets", "un distributeur", nearby = true),
            action("un distributeur"),
        )
    }

    @Test
    fun `spoken number in pairs`() {
        assertEquals("70 12 34 56", PhoneCommands.spoken("70123456"))
    }

    @Test
    fun `call announcement setting and hush`() {
        assertEquals(Action.ChangeSetting("appels-off"), action("coupe l'annonce des appels"))
        assertEquals(Action.ChangeSetting("appels-off"), action("n'annonce plus les appels"))
        assertEquals(Action.ChangeSetting("appels-on"), action("annonce les appels"))
        assertEquals(Action.ChangeSetting("clim-on"), action("annonce la clim"))
        assertEquals(Action.ChangeSetting("clim-on"), action("annonce les changements de la clim"))
        assertEquals(Action.ChangeSetting("clim-off"), action("n'annonce plus la clim"))
        assertEquals(Action.ChangeSetting("clim-off"), action("coupe l'annonce de la clim"))
        assertEquals(Action.Phone("raccrocher"), action("coupe l'appel"))
        assertEquals(Action.Stop, action("arrête de parler"))
        assertEquals(Action.Stop, action("chut"))
    }
}
