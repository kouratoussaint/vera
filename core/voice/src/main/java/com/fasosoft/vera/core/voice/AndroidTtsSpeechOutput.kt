package com.fasosoft.vera.core.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Synthèse vocale hors ligne avec le moteur TTS installé sur l'appareil.
 *
 * - Baisse la musique pendant que Vera parle, puis la remet.
 * - Une phrase [SpeechOutput.Priority.URGENT] coupe celle en cours ; une phrase normale
 *   attend la fin d'une alerte urgente.
 * - Réessaie l'initialisation : au démarrage de l'autoradio, le moteur n'est pas toujours prêt.
 *
 * À créer et utiliser depuis le fil principal.
 */
class AndroidTtsSpeechOutput(context: Context, private val onStatus: (VoiceStatus) -> Unit = {}) : SpeechOutput {
    private val appContext = context.applicationContext
    private val audio = appContext.getSystemService(AudioManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .build()

    private var engine: TextToSpeech? = null
    private var ready = false
    private var attempts = 0
    private var urgentInProgress = false
    private val pending = ArrayDeque<Pair<String, SpeechOutput.Priority>>()

    var status: VoiceStatus = VoiceStatus.STARTING
        private set

    /** Prévenu quand Vera commence (`true`) ou finit (`false`) de parler. */
    var speakingListener: ((Boolean) -> Unit)? = null

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) {
            mainHandler.post { onUtteranceFinished(utteranceId) }
        }

        @Deprecated("Remplacée par onError(String, Int) à partir de l'API 21")
        override fun onError(utteranceId: String?) {
            mainHandler.post { onUtteranceFinished(utteranceId) }
        }
    }

    init {
        startEngine()
    }

    override fun speak(text: String, priority: SpeechOutput.Priority) {
        val tts = engine
        if (!ready || tts == null) {
            if (priority == SpeechOutput.Priority.URGENT) pending.clear()
            pending.addLast(text to priority)
            return
        }
        val queueMode = when {
            priority == SpeechOutput.Priority.URGENT -> TextToSpeech.QUEUE_FLUSH
            urgentInProgress -> TextToSpeech.QUEUE_ADD
            else -> TextToSpeech.QUEUE_FLUSH
        }
        if (priority == SpeechOutput.Priority.URGENT) urgentInProgress = true
        audio.requestAudioFocus(focusRequest)
        tts.speak(text, queueMode, null, "${priority.name}-${System.nanoTime()}")
        speakingListener?.invoke(true)
    }

    override fun stop() {
        pending.clear()
        urgentInProgress = false
        engine?.stop()
        audio.abandonAudioFocusRequest(focusRequest)
        speakingListener?.invoke(false)
    }

    /** Libère le moteur ; l'objet n'est plus utilisable ensuite. */
    fun shutdown() {
        mainHandler.removeCallbacksAndMessages(null)
        stop()
        engine?.shutdown()
        engine = null
        ready = false
    }

    private fun startEngine() {
        attempts++
        engine = TextToSpeech(appContext) { result -> mainHandler.post { onEngineReady(result) } }
    }

    private fun onEngineReady(result: Int) {
        val tts = engine
        when {
            tts == null -> Unit
            result != TextToSpeech.SUCCESS -> retryOrGiveUp()
            !selectFrench(tts) -> publish(VoiceStatus.MISSING_FRENCH_VOICE)
            else -> configure(tts)
        }
    }

    private fun configure(tts: TextToSpeech) {
        tts.setAudioAttributes(attributes)
        tts.setSpeechRate(SPEECH_RATE)
        tts.setOnUtteranceProgressListener(progressListener)
        ready = true
        publish(VoiceStatus.READY)
        while (pending.isNotEmpty()) {
            val (text, priority) = pending.removeFirst()
            speak(text, priority)
        }
    }

    private fun selectFrench(tts: TextToSpeech): Boolean = listOf(Locale.FRANCE, Locale.FRENCH).any { locale ->
        val result = tts.setLanguage(locale)
        result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
    }

    private fun retryOrGiveUp() {
        engine?.shutdown()
        engine = null
        if (attempts < MAX_ATTEMPTS) {
            mainHandler.postDelayed({ startEngine() }, RETRY_DELAY_MS)
        } else {
            publish(VoiceStatus.NO_ENGINE)
        }
    }

    private fun publish(newStatus: VoiceStatus) {
        status = newStatus
        onStatus(newStatus)
    }

    private fun onUtteranceFinished(utteranceId: String?) {
        if (utteranceId?.startsWith(SpeechOutput.Priority.URGENT.name) == true) urgentInProgress = false
        if (engine?.isSpeaking != true) {
            audio.abandonAudioFocusRequest(focusRequest)
            speakingListener?.invoke(false)
        }
    }

    private companion object {
        const val MAX_ATTEMPTS = 4
        const val RETRY_DELAY_MS = 5_000L
        const val SPEECH_RATE = 0.95f
    }
}
