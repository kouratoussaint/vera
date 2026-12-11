package com.fasosoft.vera.core.voice

import android.content.Context
import java.io.IOException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService

/**
 * Reconnaissance vocale hors ligne avec Vosk et le petit modèle français (`vosk-model-small-fr-0.22`).
 *
 * Le modèle est livré dans les assets (`model-fr`, préparé par la tâche Gradle `prepareVoskModel`),
 * recopié une seule fois dans le stockage interne, puis gardé en mémoire.
 * À utiliser depuis le fil principal ; les rappels y arrivent aussi.
 */
class VoskSpeechInput(context: Context) : SpeechInput {
    private val appContext = context.applicationContext
    private var model: Model? = null
    private var preparing = false
    private val waiting = mutableListOf<(Boolean) -> Unit>()
    private var service: SpeechService? = null
    private var recognizer: Recognizer? = null
    private var echo: android.media.audiofx.AcousticEchoCanceler? = null

    override val echoCancellation: Boolean get() = EchoCanceller.available

    override fun prepare(onReady: (Boolean) -> Unit) {
        if (model != null) {
            onReady(true)
            return
        }
        waiting += onReady
        if (preparing) return
        preparing = true
        StorageService.unpack(
            appContext,
            ASSET_DIR,
            STORAGE_DIR,
            { loaded -> finishPreparing(loaded) },
            { _ -> finishPreparing(null) },
        )
    }

    override fun listen(grammar: List<String>, listener: SpeechInput.Listener) {
        cancel()
        val loaded = model
        if (loaded == null) {
            listener.onError()
            return
        }
        try {
            val newRecognizer = Recognizer(loaded, SAMPLE_RATE, JSONArray(grammar + UNKNOWN_WORD).toString())
            recognizer = newRecognizer
            service = SpeechService(newRecognizer, SAMPLE_RATE).also {
                it.startListening(VoskListener(listener), LISTEN_TIMEOUT_MS)
            }
        } catch (_: IOException) {
            release()
            listener.onError()
        }
    }

    override fun listenForKeyword(
        grammar: List<String>,
        isDetected: (String) -> Boolean,
        onDetected: () -> Unit,
        onError: () -> Unit,
        echoCancel: Boolean,
    ) {
        cancel()
        val loaded = model
        if (loaded == null) {
            onError()
            return
        }
        try {
            val newRecognizer = Recognizer(loaded, SAMPLE_RATE, JSONArray(grammar + UNKNOWN_WORD).toString())
            newRecognizer.setWords(true)
            recognizer = newRecognizer
            service = SpeechService(newRecognizer, SAMPLE_RATE).also {
                if (echoCancel) echo = EchoCanceller.attach(it)
                it.startListening(KeywordListener(isDetected, onDetected, onError))
            }
        } catch (_: IOException) {
            release()
            onError()
        }
    }

    override fun cancel() {
        service?.stop()
        release()
    }

    private fun finishPreparing(loaded: Model?) {
        model = loaded
        preparing = false
        val callbacks = waiting.toList()
        waiting.clear()
        callbacks.forEach { it(loaded != null) }
    }

    private fun release() {
        echo?.release()
        echo = null
        service?.shutdown()
        service = null
        recognizer?.close()
        recognizer = null
    }

    private inner class VoskListener(private val listener: SpeechInput.Listener) : RecognitionListener {
        override fun onPartialResult(hypothesis: String?) {
            textOf(hypothesis, "partial").takeIf { it.isNotEmpty() }?.let(listener::onPartial)
        }

        override fun onResult(hypothesis: String?) {
            // Un résultat vide ou seulement inconnu : on continue d'écouter jusqu'au délai
            val text = textOf(hypothesis, "text")
            if (text.isEmpty()) return
            cancel()
            listener.onResult(text)
        }

        override fun onFinalResult(hypothesis: String?) = Unit

        override fun onError(exception: Exception?) {
            cancel()
            listener.onError()
        }

        override fun onTimeout() {
            cancel()
            listener.onSilence()
        }
    }

    private inner class KeywordListener(
        private val isDetected: (String) -> Boolean,
        private val onDetected: () -> Unit,
        private val onFailure: () -> Unit,
    ) : RecognitionListener {
        override fun onPartialResult(hypothesis: String?) = Unit

        override fun onResult(hypothesis: String?) {
            if (hypothesis == null || !isDetected(hypothesis)) return
            cancel()
            onDetected()
        }

        override fun onFinalResult(hypothesis: String?) = Unit

        override fun onError(exception: Exception?) {
            cancel()
            onFailure()
        }

        override fun onTimeout() = Unit
    }

    private companion object {
        const val ASSET_DIR = "model-fr"
        const val STORAGE_DIR = "vosk-model"
        const val SAMPLE_RATE = 16_000f
        const val LISTEN_TIMEOUT_MS = 7_000
        const val UNKNOWN_WORD = "[unk]"

        /** Lit le texte d'une réponse JSON de Vosk, sans les mots inconnus. */
        fun textOf(hypothesis: String?, key: String): String = try {
            JSONObject(hypothesis.orEmpty()).optString(key)
                .split(' ')
                .filter { it.isNotBlank() && it != UNKNOWN_WORD }
                .joinToString(" ")
        } catch (_: JSONException) {
            ""
        }
    }
}
