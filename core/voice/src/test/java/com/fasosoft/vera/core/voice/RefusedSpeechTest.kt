package com.fasosoft.vera.core.voice

import android.os.Bundle
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.time.Duration
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowTextToSpeech

/** Moteur dont le service a été arrêté par Android : il refuse les [refusing] prochaines phrases. */
@Implements(TextToSpeech::class)
class RefusingTextToSpeech : ShadowTextToSpeech() {
    @Implementation
    override fun speak(text: CharSequence, queueMode: Int, params: Bundle?, utteranceId: String): Int {
        if (refusing > 0) {
            refusing--
            return TextToSpeech.ERROR
        }
        return super.speak(text, queueMode, params, utteranceId)
    }

    companion object {
        var refusing = 0
    }
}

/** v0.82.1 : phrase refusée par un moteur déconnecté (réveil de l'autoradio), moteur simulé. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [RefusingTextToSpeech::class])
class RefusedSpeechTest {
    private val refusals = mutableListOf<Int>()
    private val stalls = mutableListOf<Int>()
    private lateinit var output: AndroidTtsSpeechOutput

    @Before
    fun setUp() {
        ShadowTextToSpeech.reset()
        ShadowTextToSpeech.addLanguageAvailability(Locale.FRANCE)
        ShadowTextToSpeech.addLanguageAvailability(Locale.FRENCH)
        output = AndroidTtsSpeechOutput(RuntimeEnvironment.getApplication())
        output.refusedListener = { refusals += it }
        output.stallListener = { stalls += it }
    }

    @After
    fun tearDown() = output.shutdown()

    private val engine: TextToSpeech get() = ShadowTextToSpeech.getLastTextToSpeechInstance()

    private fun ready() {
        shadowOf(engine).onInitListener.onInit(TextToSpeech.SUCCESS)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ZERO)
    }

    @Test
    fun `une phrase refusée relance le moteur et part avec le nouveau`() {
        RefusingTextToSpeech.refusing = 1
        ready()
        val first = engine
        output.speak("Bonjour Toussaint", SpeechOutput.Priority.NORMAL)
        assertEquals(listOf(1), refusals)
        assertNotSame(first, engine)
        ready()
        assertEquals(listOf("Bonjour Toussaint"), shadowOf(engine).spokenTextList)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(20))
        assertTrue(stalls.isEmpty())
    }

    @Test
    fun `une phrase refusée trop souvent est abandonnée, sans boucle`() {
        RefusingTextToSpeech.refusing = 10
        ready()
        val engines = mutableSetOf(engine)
        output.speak("Bonjour", SpeechOutput.Priority.NORMAL)
        repeat(4) {
            engines += engine
            ready()
        }
        assertEquals(listOf(1, 2, 3), refusals)
        assertEquals(3, engines.size)
        assertTrue(shadowOf(engine).spokenTextList.isEmpty())
    }
}
