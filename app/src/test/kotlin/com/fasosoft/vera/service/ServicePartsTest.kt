package com.fasosoft.vera.service

import android.os.Looper
import com.fasosoft.vera.core.voice.SpeechOutput
import com.fasosoft.vera.data.VeraPreferences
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
        val greeter = Greeter(preferences, scope, voice, signals)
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
}
