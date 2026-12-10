package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.feature.assistant.AssistantReply.Action
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** v0.33 : son, radio, source, écran, Wi-Fi et Bluetooth de l'autoradio à la voix. */
class DeviceCommandsTest {
    private val assistant = Assistant.french()
    private val context = AssistantContext(
        now = LocalDateTime.of(2026, 12, 10, 21, 0),
        firstName = "Awa",
        speedKmh = 0,
        speedSettings = SpeedSettings.defaults(SpeedPhrases.loadFrench()),
        lastSpoken = null,
        followUp = FollowUp(odometer = Odometer(147_000, LocalDate.of(2026, 12, 10))),
    )

    private fun action(heard: String) = assistant.respond(heard, context).action

    @Test
    fun `sound commands`() {
        assertEquals(Action.Device("volume-plus"), action("Vera monte le son"))
        assertEquals(Action.Device("volume-plus"), action("plus fort"))
        assertEquals(Action.Device("volume-moins"), action("baisse le volume"))
        assertEquals(Action.Device("muet"), action("coupe le son"))
        assertEquals(Action.Device("son-on"), action("remets le son"))
        assertEquals(Action.Device("volume", 15.0), action("mets le volume à quinze"))
    }

    @Test
    fun `vera sounds and music keep their own commands`() {
        assertEquals(Action.ChangeSetting("sons-off"), action("coupe les sons"))
        assertEquals(Action.Media("pause"), action("coupe la musique"))
        assertEquals(Action.OpenApp("RADIO"), action("mets la radio"))
    }

    @Test
    fun `volume without a level is asked again`() {
        val reply = assistant.respond("volume à", context)
        assertEquals(Action.None, reply.action)
        assertEquals(DeviceSpeech.french.say("volumeQuel"), reply.text)
    }

    @Test
    fun `radio frequency`() {
        assertEquals(Action.Device("radio-frequence", 96.4), action("mets la radio quatre-vingt-seize virgule quatre"))
        assertEquals(Action.Device("radio-frequence", 101.5), action("mets la radio sur cent un virgule cinq"))
        assertEquals(Action.Device("radio-frequence", 88.0), action("fréquence quatre-vingt-huit"))
        assertEquals(Action.None, action("fréquence douze"))
        assertEquals(Action.Device("station-suivante"), action("station suivante"))
        assertEquals(Action.Device("recherche-stations"), action("cherche les stations"))
    }

    @Test
    fun `sources screen and radios`() {
        assertEquals(Action.Device("source-bluetooth"), action("mets la musique du téléphone"))
        assertEquals(Action.Device("source-musique"), action("passe sur la clé usb"))
        assertEquals(Action.Device("source-radio"), action("passe sur la radio"))
        assertEquals(Action.Device("luminosite-moins"), action("baisse la luminosité"))
        assertEquals(Action.Device("luminosite-max"), action("luminosité au maximum"))
        assertEquals(Action.Device("wifi-off"), action("coupe le wifi"))
        assertEquals(Action.Device("wifi-on"), action("allume le wifi"))
        assertEquals(Action.Device("bluetooth-on"), action("active le bluetooth"))
        assertEquals(Action.Device("bluetooth-off"), action("arrête le bluetooth"))
    }

    @Test
    fun `spoken confirmations`() {
        val speech = DeviceSpeech.french
        assertEquals("Radio sur 96,4.", speech.say("radio-frequence", "f" to speech.frequency(96.4)))
        assertEquals("Radio sur 88.", speech.say("radio-frequence", "f" to speech.frequency(88.0)))
        assertEquals("Volume à 15.", speech.say("volume", "n" to "15"))
    }
}
