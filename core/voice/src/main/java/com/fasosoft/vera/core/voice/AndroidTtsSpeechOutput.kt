package com.fasosoft.vera.core.voice

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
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

    private var focusRequest = focusFor(AudioChannel.DEFAULT)

    private var engine: TextToSpeech? = null
    private var ready = false
    private var attempts = 0
    private var urgentInProgress = false
    private val pending = ArrayDeque<Pair<String, SpeechOutput.Priority>>()

    /**
     * Phrases envoyées au moteur et pas encore finies. Certains moteurs (Google TTS sur
     * l'autoradio) disent encore « isSpeaking » juste après la fin d'une phrase : sans ce compte,
     * Vera restait « en train de parler » et la conversation ne reprenait jamais l'écoute (v0.21).
     */
    private val outstanding = mutableSetOf<String>()

    /** Garde-fou : si le moteur ne signale jamais la fin, Vera est considérée muette après ce délai. */
    /** Phrases restées sans fin signalée, de suite ; au bout de deux, le moteur est relancé (v0.40). */
    private var stalls = 0

    /** v1.1.0 : temps de plus pour la première phrase d'un moteur neuf, qui démarre lentement. */
    private var grace = 0L

    /** Refus de suite du moteur (v0.82.1). */
    private var refusals = 0

    /** v0.76 : phrases dont le moteur a signalé le début. */
    private val started = mutableSetOf<String>()

    /** v0.76 : le délai de garde a déjà été prolongé une fois pour les phrases en cours. */
    private var extended = false

    /**
     * Chien de garde : une phrase qui ne finit jamais libère la parole ; deux de suite, et le moteur
     * de synthèse, sans doute bloqué, est arrêté et relancé.
     *
     * v0.76 (rapport d'essai du 13 déc. : moteur relancé après presque chaque réponse, 5 à 30 s sans
     * voix) : une phrase **commencée** dont la fin n'est pas signalée n'est pas un moteur bloqué. Le
     * délai est prolongé une fois, puis la parole est libérée sans relancer le moteur. Seule une phrase
     * qui n'a jamais commencé compte comme bloquée.
     */
    private val silenceWatchdog: Runnable = Runnable {
        val began = outstanding.any { it in started }
        if (began && !extended) {
            extended = true
            mainHandler.postDelayed(silenceWatchdog, WATCHDOG_BASE_MS)
            return@Runnable
        }
        if (began) {
            stalls = 0
            endMissedListener?.invoke()
            finishAll()
            return@Runnable
        }
        stalls++
        stallListener?.invoke(stalls)
        finishAll()
        if (stalls >= STALLS_BEFORE_RESTART) {
            stalls = 0
            retryOrGiveUp(restart = true)
        }
    }

    /** v0.82.1 : prévenu quand le moteur refuse une phrase (nombre de refus de suite), pour le journal. */
    var refusedListener: ((Int) -> Unit)? = null

    /** Prévenu quand une phrase ne finit pas (nombre de phrases bloquées de suite), pour le journal. */
    var stallListener: ((Int) -> Unit)? = null

    /** v0.76 : prévenu quand une phrase commencée n'a pas signalé sa fin (moteur pas relancé), pour le journal. */
    var endMissedListener: (() -> Unit)? = null

    var status: VoiceStatus = VoiceStatus.STARTING
        private set

    /** Canal de sortie ; un changement vaut pour la phrase suivante. */
    var channel: AudioChannel = AudioChannel.DEFAULT
        set(value) {
            if (value == field) return
            audio.abandonAudioFocusRequest(focusRequest)
            field = value
            focusRequest = focusFor(value)
            if (ready) engine?.setAudioAttributes(value.attributes())
        }

    /** Paquet du moteur de synthèse utilisé, connu une fois le moteur démarré. */
    val engineName: String?
        get() = engine?.defaultEngine

    /** Prévenu quand Vera commence (`true`) ou finit (`false`) de parler. */
    var speakingListener: ((Boolean) -> Unit)? = null

    /** Prévenu à chaque mot prononcé, quand le moteur le signale (sur le fil principal). */
    var wordListener: (() -> Unit)? = null

    /** Volume de la phrase suivante (0 à 1), plus doux la nuit si demandé. */
    var volumeProvider: () -> Float = { 1f }

    /** v0.79.1 : gain de la voix seule (millibels, 0 = aucun), sans toucher au volume de l'appareil. */
    var gainProvider: () -> Int = { 0 }

    /** v0.79.1 : prévenu une fois si l'appareil refuse d'amplifier la voix, pour le journal. */
    var gainRefusedListener: (() -> Unit)? = null

    private val gain = VoiceGain(audio)

    /** Vitesse de parole (0,9 à 1,2) ; vaut pour la phrase suivante. */
    var speechRate: Float = SPEECH_RATE
        set(value) {
            field = value
            if (ready) engine?.setSpeechRate(value)
        }

    /** Nom de la voix française choisie par le conducteur, ou null pour le meilleur choix automatique. */
    var preferredVoice: String? = null
        set(value) {
            if (value == field) return
            field = value
            engine?.takeIf { ready }?.let(::selectFrench)
        }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            mainHandler.post {
                refusals = 0
                if (utteranceId != null) started += utteranceId
            }
        }

        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
            mainHandler.post { wordListener?.invoke() }
        }

        override fun onDone(utteranceId: String?) {
            mainHandler.post { onUtteranceFinished(utteranceId) }
        }

        /** Phrase coupée (« tais-toi », alerte prioritaire) : elle compte comme finie. */
        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            mainHandler.post { onUtteranceFinished(utteranceId) }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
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
        // Le flux et le volume sont aussi passés à l'ancienne : certains moteurs d'Android 8 ignorent les attributs
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, channel.stream)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volumeProvider().coerceIn(0f, 1f))
            gain.sessionFor(gainProvider())?.let { putInt(TextToSpeech.Engine.KEY_PARAM_SESSION_ID, it) }
        }
        if (gain.takeRefusal()) gainRefusedListener?.invoke()
        val id = "${priority.name}-${System.nanoTime()}"
        if (queueMode == TextToSpeech.QUEUE_FLUSH) {
            outstanding.clear()
            started.clear()
        }
        outstanding += id
        extended = false
        // v0.82.1 (rapport d'essai du 21 déc. : phrase sans fin à chaque réveil de l'autoradio). Cause
        // probable : pendant la veille, Android arrête le service du moteur de synthèse ; `speak` refuse
        // alors la phrase sur-le-champ, sans aucun signal, et le chien de garde la comptait comme bloquée.
        // Le refus est maintenant vu tout de suite : le moteur est relancé et la phrase, jamais dite,
        // repart une fois qu'il est prêt. Au-delà de [MAX_REFUSALS] refus de suite, elle est abandonnée.
        // Les autres phrases sans fin restent traitées par le chien de garde.
        if (tts.speak(text, queueMode, params, id) == TextToSpeech.SUCCESS) {
            mainHandler.removeCallbacks(silenceWatchdog)
            // v1.1.0 (rapport du 28 déc.) : la première phrase d'un moteur neuf démarre lentement
            mainHandler.postDelayed(silenceWatchdog, WATCHDOG_BASE_MS + text.length * WATCHDOG_PER_CHAR_MS + grace)
            grace = 0L
            speakingListener?.invoke(true)
        } else {
            outstanding -= id
            refusals++
            refusedListener?.invoke(refusals)
            finishAll()
            if (refusals > MAX_REFUSALS) {
                refusals = 0
            } else {
                retryOrGiveUp(restart = true)
                speak(text, priority) // moteur pas encore prêt : la phrase attend le nouveau
            }
        }
    }

    override fun stop() {
        pending.clear()
        engine?.stop()
        finishAll()
    }

    /** Libère le moteur ; l'objet n'est plus utilisable ensuite. */
    fun shutdown() {
        mainHandler.removeCallbacksAndMessages(null)
        stop()
        engine?.shutdown()
        engine = null
        ready = false
        gain.release()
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
        tts.setAudioAttributes(channel.attributes())
        tts.setSpeechRate(speechRate)
        tts.setOnUtteranceProgressListener(progressListener)
        ready = true
        grace = FRESH_ENGINE_MS
        publish(VoiceStatus.READY)
        // v0.82.1 : arrêt si une phrase refusée a relancé le moteur (les suivantes attendent le nouveau)
        while (pending.isNotEmpty() && ready) {
            val (text, priority) = pending.removeFirst()
            speak(text, priority)
        }
    }

    /** Voix françaises installées et utilisables sans internet (noms du moteur), pour le choix du conducteur. */
    fun frenchVoices(): List<String> = offlineFrench(engine ?: return emptyList()).map { it.name }.sorted()

    /**
     * Choisit une voix française installée et utilisable sans internet : celle du conducteur si
     * elle est là, sinon la meilleure. Certains moteurs acceptent le français alors que la voix
     * n'est pas téléchargée : ils le signalent sur chaque voix (« non installée », « réseau
     * requis »). Les moteurs sans liste de voix (anciens) sont jugés sur la réponse à la langue.
     */
    private fun selectFrench(tts: TextToSpeech): Boolean {
        val languageOk = listOf(Locale.FRANCE, Locale.FRENCH).any { locale ->
            val result = tts.setLanguage(locale)
            result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        }
        val french = runCatching { tts.voices }.getOrNull().orEmpty().filter {
            it.locale.language ==
                Locale.FRENCH.language
        }
        if (french.isEmpty()) return languageOk
        val offline = offlineFrench(tts)
        val best = offline.firstOrNull { it.name == preferredVoice }
            ?: offline.maxWithOrNull(compareBy({ it.locale.country == Locale.FRANCE.country }, { it.quality }))
        return best != null && tts.setVoice(best) == TextToSpeech.SUCCESS
    }

    /** Nouvel essai de démarrage du moteur ; [restart] : moteur relancé tout de suite, compteur remis à zéro. */
    private fun retryOrGiveUp(restart: Boolean = false) {
        engine?.shutdown()
        engine = null
        ready = false
        if (restart) {
            attempts = 0
            publish(VoiceStatus.STARTING)
            startEngine()
        } else if (attempts < MAX_ATTEMPTS) {
            // v0.24 : nouvel essai rapide d'abord (1 s, 2 s, 3 s…), le moteur se lance souvent tard au démarrage
            mainHandler.postDelayed({ startEngine() }, RETRY_DELAY_MS * attempts)
        } else {
            publish(VoiceStatus.NO_ENGINE)
        }
    }

    private fun publish(newStatus: VoiceStatus) {
        status = newStatus
        onStatus(newStatus)
    }

    private fun onUtteranceFinished(utteranceId: String?) {
        stalls = 0
        refusals = 0
        if (utteranceId?.startsWith(SpeechOutput.Priority.URGENT.name) == true) urgentInProgress = false
        if (utteranceId != null) outstanding -= utteranceId
        if (outstanding.isEmpty()) finishAll()
    }

    /** Plus rien à dire : la musique revient et la conversation peut reprendre l'écoute. */
    private fun finishAll() {
        mainHandler.removeCallbacks(silenceWatchdog)
        outstanding.clear()
        started.clear()
        urgentInProgress = false
        audio.abandonAudioFocusRequest(focusRequest)
        speakingListener?.invoke(false)
    }

    private companion object {
        const val WATCHDOG_BASE_MS = 4_000L
        const val STALLS_BEFORE_RESTART = 2
        const val MAX_REFUSALS = 2
        const val FRESH_ENGINE_MS = 20_000L
        const val WATCHDOG_PER_CHAR_MS = 120L
        const val MAX_ATTEMPTS = 6
        const val RETRY_DELAY_MS = 1_000L
        const val SPEECH_RATE = 0.95f
    }
}

private fun focusFor(channel: AudioChannel) = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
    .setAudioAttributes(channel.attributes())
    .build()

/** Voix françaises installées et utilisables sans internet. */
private fun offlineFrench(tts: TextToSpeech): List<Voice> =
    runCatching { tts.voices }.getOrNull().orEmpty().filter { voice ->
        voice.locale.language == Locale.FRENCH.language &&
            !voice.isNetworkConnectionRequired &&
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in voice.features.orEmpty()
    }
