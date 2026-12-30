package com.fasosoft.vera.core.voice

import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.time.Duration
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech

/** Synthèse vocale (v0.41) : file d'attente, priorité, garde-fou et relance du moteur, moteur simulé. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidTtsSpeechOutputTest {
    private val statuses = mutableListOf<VoiceStatus>()
    private val speaking = mutableListOf<Boolean>()
    private val stalls = mutableListOf<Int>()
    private lateinit var output: AndroidTtsSpeechOutput

    @Before
    fun setUp() {
        ShadowTextToSpeech.reset()
        ShadowTextToSpeech.addLanguageAvailability(Locale.FRANCE)
        ShadowTextToSpeech.addLanguageAvailability(Locale.FRENCH)
        output = AndroidTtsSpeechOutput(RuntimeEnvironment.getApplication()) { statuses += it }
        output.speakingListener = { speaking += it }
        output.stallListener = { stalls += it }
    }

    @After
    fun tearDown() = output.shutdown()

    private val engine: TextToSpeech get() = ShadowTextToSpeech.getLastTextToSpeechInstance()

    private fun ready(result: Int = TextToSpeech.SUCCESS) {
        shadowOf(engine).onInitListener.onInit(result)
        idle(Duration.ZERO)
    }

    /** Moteur bloqué : il ne signale plus la fin des phrases. */
    private fun stuck() = engine.setOnUtteranceProgressListener(null)

    private fun idle(duration: Duration) = shadowOf(Looper.getMainLooper()).idleFor(duration)

    @Test
    fun `les phrases dites avant que le moteur soit prêt partent ensuite, dans l'ordre`() {
        output.speak("Bonjour", SpeechOutput.Priority.NORMAL)
        output.speak("Il est huit heures", SpeechOutput.Priority.NORMAL)
        ready()
        assertEquals(VoiceStatus.READY, statuses.last())
        assertEquals(listOf("Bonjour", "Il est huit heures"), shadowOf(engine).spokenTextList)
    }

    @Test
    fun `une alerte urgente efface les phrases en attente`() {
        output.speak("Bonjour", SpeechOutput.Priority.NORMAL)
        output.speak("Tu roules trop vite", SpeechOutput.Priority.URGENT)
        ready()
        assertEquals(listOf("Tu roules trop vite"), shadowOf(engine).spokenTextList)
        assertEquals(TextToSpeech.QUEUE_FLUSH, shadowOf(engine).queueMode)
    }

    @Test
    fun `une phrase normale attend la fin d'une alerte urgente`() {
        ready()
        output.speak("Tu roules trop vite", SpeechOutput.Priority.URGENT)
        output.speak("Bonjour", SpeechOutput.Priority.NORMAL)
        assertEquals(TextToSpeech.QUEUE_ADD, shadowOf(engine).queueMode)
    }

    @Test
    fun `se taire libère la parole tout de suite`() {
        ready()
        output.speak("Une très longue réponse", SpeechOutput.Priority.NORMAL)
        output.stop()
        assertEquals(listOf(true, false), speaking)
        assertTrue(shadowOf(engine).isStopped)
    }

    @Test
    fun `une phrase finie libère la parole sans attendre le garde-fou`() {
        ready()
        output.speak("Bonjour", SpeechOutput.Priority.NORMAL)
        idle(Duration.ofMillis(100))
        assertEquals(listOf(true, false), speaking)
        idle(Duration.ofSeconds(10))
        assertTrue(stalls.isEmpty())
    }

    /** v1.1.0 : la première phrase d'un moteur neuf a [AndroidTtsSpeechOutput.FRESH_ENGINE_MS] de plus. */
    private fun firstPhraseSaid() {
        output.speak("Prêt", SpeechOutput.Priority.NORMAL)
        idle(Duration.ofMillis(100))
        speaking.clear()
    }

    @Test
    fun `la premiere phrase d'un moteur neuf a plus de temps`() {
        ready()
        stuck()
        output.speak("Bonjour", SpeechOutput.Priority.NORMAL)
        idle(Duration.ofSeconds(10))
        assertTrue(stalls.isEmpty())
        idle(Duration.ofSeconds(20))
        assertEquals(listOf(1), stalls)
    }

    @Test
    fun `une phrase sans fin libère la parole après le délai de garde`() {
        ready()
        firstPhraseSaid()
        stuck()
        output.speak("Bonjour", SpeechOutput.Priority.NORMAL)
        idle(Duration.ofSeconds(2))
        assertEquals(listOf(true), speaking)
        idle(Duration.ofSeconds(10))
        assertEquals(listOf(true, false), speaking)
        assertEquals(listOf(1), stalls)
        assertEquals(VoiceStatus.READY, statuses.last())
    }

    /** Moteur qui signale le début des phrases mais jamais leur fin (rapport d'essai du 13 déc.). */
    private fun startsOnly() {
        val real = checkNotNull(shadowOf(engine).utteranceProgressListener)
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = real.onStart(utteranceId)

                override fun onDone(utteranceId: String?) = Unit

                @Deprecated("API 21")
                override fun onError(utteranceId: String?) = Unit
            },
        )
    }

    @Test
    fun `une phrase commencée sans fin signalée libère la parole sans relancer le moteur`() {
        ready()
        firstPhraseSaid()
        startsOnly()
        var missed = 0
        output.endMissedListener = { missed++ }
        val first = engine
        repeat(3) {
            output.speak("Thème Aurore", SpeechOutput.Priority.NORMAL)
            idle(Duration.ofSeconds(20))
        }
        assertEquals(3, missed)
        assertTrue(stalls.isEmpty())
        assertSame(first, engine)
        assertEquals(listOf(true, false, true, false, true, false), speaking)
    }

    @Test
    fun `deux phrases sans fin de suite relancent le moteur`() {
        ready()
        firstPhraseSaid()
        stuck()
        val first = engine
        output.speak("Bonjour", SpeechOutput.Priority.NORMAL)
        idle(Duration.ofSeconds(10))
        output.speak("Bonjour encore", SpeechOutput.Priority.NORMAL)
        idle(Duration.ofSeconds(10))
        assertEquals(listOf(1, 2), stalls)
        assertEquals(VoiceStatus.STARTING, statuses.last())
        assertTrue(shadowOf(first).isShutdown)
        assertNotSame(first, engine)
        ready()
        assertEquals(VoiceStatus.READY, statuses.last())
    }

    @Test
    fun `un moteur qui échoue est réessayé puis déclaré absent`() {
        repeat(MAX_ATTEMPTS) { attempt ->
            ready(TextToSpeech.ERROR)
            idle(Duration.ofSeconds(attempt + 1L))
        }
        assertEquals(VoiceStatus.NO_ENGINE, statuses.last())
    }

    @Test
    fun `sans voix française le moteur le signale`() {
        ShadowTextToSpeech.reset()
        val bare = AndroidTtsSpeechOutput(RuntimeEnvironment.getApplication()) { statuses += it }
        shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).onInitListener.onInit(TextToSpeech.SUCCESS)
        idle(Duration.ZERO)
        assertEquals(VoiceStatus.MISSING_FRENCH_VOICE, statuses.last())
        bare.shutdown()
    }

    @Test
    fun `chaque canal a ses attributs de parole`() {
        AudioChannel.entries.forEach { channel ->
            val attributes = channel.attributes()
            // Le flux à l'ancienne, lu par les moteurs d'Android 8, décide du volume utilisé
            assertEquals(channel.stream, attributes.volumeControlStream)
        }
        assertEquals(AudioChannel.NAVIGATION, AudioChannel.fromName("inconnu"))
        assertEquals(AudioChannel.ALARM, AudioChannel.fromName("ALARM"))
    }

    private companion object {
        const val MAX_ATTEMPTS = 6
    }
}
