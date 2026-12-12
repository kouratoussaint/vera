package com.fasosoft.vera.service

import android.os.Looper
import com.fasosoft.vera.core.voice.SpeechOutput
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.device.Autoradio
import com.fasosoft.vera.device.SimulatedAutoradio
import com.fasosoft.vera.device.Syu
import com.fasosoft.vera.device.SyuToolkit
import com.fasosoft.vera.device.start
import com.fasosoft.vera.feature.assistant.DialoguePhrases
import com.fasosoft.vera.support.UnderstandingRecord
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Parties du service (v0.41) : commandes vocales et salutation, avec une voix simulée. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ServicePartsTest {
    private class FakeSpeech : SpeechOutput {
        val spoken = mutableListOf<String>()
        var stops = 0

        override fun speak(text: String, priority: SpeechOutput.Priority) {
            spoken += text
        }

        override fun stop() {
            stops++
        }
    }

    private val context = RuntimeEnvironment.getApplication()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val fake = FakeSpeech()
    private val voice = RememberingSpeech(fake)
    private val signals = SignalledSpeech(voice, VeraSounds(context))
    private var ended = 0
    private val commands = CommandRouter(context, scope, voice, signals, Driving(context, scope, voice, signals)) {
        ended++
    }

    @After
    fun tearDown() = scope.cancel()

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))

    @Test
    fun `tais-toi arrête la voix sans rien dire`() {
        commands.handle("tais-toi")
        assertEquals(1, fake.stops)
        assertTrue(fake.spoken.isEmpty())
    }

    @Test
    fun `répète redit la dernière phrase`() {
        voice.speak("Bonjour Toussaint")
        commands.handle("répète")
        assertEquals(listOf("Bonjour Toussaint", "Bonjour Toussaint"), fake.spoken)
    }

    @Test
    fun `change de thème passe au thème suivant et le dit`() {
        val before = VeraState.theme.value
        commands.handle("change de thème")
        assertNotEquals(before, VeraState.theme.value)
        assertEquals(1, fake.spoken.size)
        VeraState.updateTheme(before)
    }

    @Test
    fun `au revoir termine la conversation après la phrase d'adieu`() {
        commands.handle("au revoir")
        idle()
        assertEquals(1, ended)
        assertEquals(1, fake.spoken.size)
    }

    @Test
    fun `une phrase inconnue est signalée puis Vera dit qu'elle n'a pas compris`() {
        commands.handle("zigouli tralala")
        idle()
        assertNotNull(ConversationState.reply.value)
        assertEquals(listOf(ConversationState.reply.value), fake.spoken)
    }

    @Test
    fun `la salutation part tout de suite et une seule fois`() {
        val preferences = VeraPreferences(context)
        preferences.lastGreeting = Instant.EPOCH
        val greeter = Greeter(context, preferences, scope, voice, signals)
        greeter.greetIfDue()
        assertEquals(1, fake.spoken.size)
        assertNotEquals(Instant.EPOCH, preferences.lastGreeting)
        idle()
        // Rappels et score de santé suivent peut-être ; une seconde salutation, non
        val afterReminders = fake.spoken.size
        greeter.greetIfDue()
        idle()
        assertEquals(afterReminders, fake.spoken.size)
    }

    private val dialogue = DialoguePhrases.loadFrench()

    @Test
    fun `annule remet le thème d'avant dans les 10 secondes`() {
        val before = VeraState.theme.value
        commands.handle("change de thème")
        commands.handle("annule")
        assertEquals(before, VeraState.theme.value)
        assertEquals(dialogue.say("annule"), fake.spoken.last())
    }

    @Test
    fun `annule sans action ou trop tard`() {
        commands.handle("annule")
        assertEquals(dialogue.say("rienAAnnuler"), fake.spoken.last())
        val before = VeraState.theme.value
        commands.handle("change de thème")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11))
        commands.handle("annule")
        assertEquals(dialogue.say("tropTard"), fake.spoken.last())
        assertNotEquals(before, VeraState.theme.value)
        VeraState.updateTheme(before)
    }

    @Test
    fun `couper le Bluetooth demande d'abord, non laisse tomber`() {
        commands.handle("coupe le bluetooth")
        assertEquals(dialogue.say("confirmeBluetooth"), fake.spoken.last())
        commands.handle("non")
        assertEquals(dialogue.say("abandon"), fake.spoken.last())
    }

    @Test
    fun `chaque phrase est comptée, le texte seulement sur option`() {
        commands.handle("quelle heure est-il")
        commands.handle("zigouli tralala")
        idle()
        val counted = UnderstandingRecord.current(context)
        assertEquals(2, counted.heard)
        assertEquals(1, counted.missed)
        assertTrue(counted.recent.isEmpty())

        UnderstandingRecord.setKeepMissed(context, true)
        commands.handle("zigouli tralala")
        assertEquals(listOf("zigouli tralala"), UnderstandingRecord.current(context).recent)
        UnderstandingRecord.setKeepMissed(context, false)
        assertTrue(UnderstandingRecord.current(context).recent.isEmpty())
    }

    @Test
    fun `deux contacts au même nom, Vera demande lequel`() {
        val radio = SimulatedAutoradio()
        Autoradio.current = radio
        radio.start(context)
        try {
            radio.push(Autoradio.BT, Syu.U_PHONE_STATE, intArrayOf(2))
            radio.push(Autoradio.BT, Syu.U_BOOK, strings = arrayOf("Moussa Ouédraogo", "70111111"))
            radio.push(Autoradio.BT, Syu.U_BOOK, strings = arrayOf("Moussa Kaboré", "70222222"))
            commands.handle("appelle moussa")
            assertEquals(
                dialogue.say("contactChoix", "liste" to "Moussa Kaboré, Moussa Ouédraogo"),
                fake.spoken.last(),
            )
            assertTrue(radio.commands.none { it.code == Syu.C_DIAL })
            commands.handle("kaboré")
            assertEquals(listOf("70222222"), radio.commands.last { it.code == Syu.C_DIAL }.strings)
        } finally {
            radio.push(Autoradio.BT, Syu.U_PHONE_STATE, intArrayOf(0))
            Autoradio.current = SyuToolkit
        }
    }
}
