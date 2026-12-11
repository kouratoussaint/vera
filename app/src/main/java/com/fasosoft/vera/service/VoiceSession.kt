package com.fasosoft.vera.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.voice.SpeechInput
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.assistant.wake.WakeWord
import com.fasosoft.vera.feature.assistant.wake.WakeWordPolicy
import com.fasosoft.vera.listening.VoiceRecognition
import com.fasosoft.vera.support.DiagnosticLog

/** Tour d'écoute : ouverture d'une conversation, tour suivant après une réponse, ou reprise après un silence. */
enum class ListeningTurn { FIRST, NEXT, SILENT }

/**
 * Seul propriétaire du micro, dans le service :
 * - écoute en continu le mot de réveil « Vera » quand il est activé (F07) ;
 * - mène une conversation après « Vera », le bouton « Parler à Vera » ou la commande au volant
 *   (F04 à F06, v0.15) : après chaque réponse, l'écoute repart seule, jusqu'à « c'est terminé »,
 *   le bouton Terminer, ou [SILENCE_LIMIT_MS] sans aucune phrase reconnue ;
 * - se tait pendant que Vera parle, pour ne pas s'entendre elle-même ; v0.42, sur option (essai) :
 *   n'écoute alors que « stop », « tais-toi », « chut », avec l'annulation d'écho ([BargeIn]).
 *
 * Aucun son n'est enregistré : l'audio est analysé à la volée, sur l'appareil.
 */
class VoiceSession(
    context: Context,
    private val onWake: () -> Unit,
    private val onCommand: (String) -> Unit,
    private val onAsleep: () -> Unit,
    sounds: VeraSounds,
    /** v0.42 : « stop » entendu pendant que Vera parle (option « Interrompre Vera à la voix »). */
    onInterrupt: () -> Unit = {},
) {
    private enum class Mode { IDLE, WAKE, COMMAND }

    /** v0.24 : le chargement du modèle n'est noté qu'une fois au journal. */
    private var modelAnnounced = false

    private val appContext = context.applicationContext
    private val input = VoiceRecognition.get(appContext)
    private val cues = ListeningCues(appContext, sounds)
    private val interruption = Interruption(input, onInterrupt)
    private val handler = Handler(Looper.getMainLooper())
    private var mode = Mode.IDLE
    private var wakeEnabled = false
    private var microphoneForService = false
    private var speaking = false

    /** Conversation en cours : l'écoute reprend après chaque réponse. */
    private var conversation = false
    private var lastHeardAt = 0L
    private var errors = 0

    /** Signal de fin à jouer quand Vera aura fini de prendre congé. */
    private var endChimePending = false

    /** Tour suivant : quand Vera a fini de parler, l'écoute repart avec un signal discret. */
    private val nextTurn = Runnable {
        if (conversation && mode == Mode.IDLE && !speaking) startCommand(ListeningTurn.NEXT)
    }

    /** [microphoneForService] : le service a le droit d'utiliser le micro en arrière-plan. */
    fun configure(wakeEnabled: Boolean, microphoneForService: Boolean) {
        this.wakeEnabled = wakeEnabled
        this.microphoneForService = microphoneForService
        refreshWakeLoop()
    }

    fun onSpeakingChanged(value: Boolean) {
        speaking = value
        if (!value) interruption.stop()
        if (!value && endChimePending) {
            endChimePending = false
            cues.finish()
        }
        if (conversation) {
            handler.removeCallbacks(nextTurn)
            // Vera prend la parole (réponse, alerte de vitesse) : le micro se tait, puis reprend après elle
            if (value && mode == Mode.COMMAND) {
                input.cancel()
                mode = Mode.IDLE
            }
            if (!value) handler.postDelayed(nextTurn, AFTER_SPEECH_MS)
        }
        refreshWakeLoop()
        // v0.42 (essai) : pendant que Vera parle, « stop » la fait taire
        val canInterrupt = (microphoneForService || conversation) &&
            MicrophonePermission.granted(appContext) &&
            VeraPreferences(appContext).voiceInterrupt
        if (value && mode == Mode.IDLE && canInterrupt) interruption.start { speaking }
    }

    /**
     * Écoute une phrase. Appelé par le conducteur ([ListeningTurn.FIRST]), il ouvre une conversation
     * ou relance l'écoute si elle attendait.
     */
    fun startCommand(turn: ListeningTurn = ListeningTurn.FIRST) {
        if (mode == Mode.COMMAND) return
        interruption.stop()
        if (!MicrophonePermission.granted(appContext)) {
            VeraState.updateListening(ListeningState.NeedsMicrophone)
            return
        }
        if (turn == ListeningTurn.FIRST) {
            lastHeardAt = SystemClock.elapsedRealtime()
            errors = 0
        }
        conversation = true
        ConversationState.update(true)
        handler.removeCallbacks(nextTurn)
        stopWake()
        mode = Mode.COMMAND
        VeraState.updateListening(ListeningState.Preparing)
        input.prepare { ready ->
            when {
                mode != Mode.COMMAND -> Unit
                !ready -> {
                    endConversation()
                    finishCommand(ListeningState.Error)
                }
                else -> {
                    when (turn) {
                        ListeningTurn.FIRST -> cues.begin()
                        ListeningTurn.NEXT -> cues.turn()
                        ListeningTurn.SILENT -> Unit
                    }
                    VeraState.updateListening(ListeningState.Listening())
                    // Petit délai pour que le signal ne soit pas entendu comme une parole
                    handler.postDelayed(
                        {
                            if (mode ==
                                Mode.COMMAND
                            ) {
                                input.listen(VoiceRecognition.commandGrammar(), CommandListener())
                            }
                        },
                        AFTER_BEEP_MS,
                    )
                }
            }
        }
    }

    /**
     * v0.44 : une suggestion touchée à l'écran d'écoute vaut une phrase dite : l'écoute en cours
     * s'arrête, la phrase part comme si on l'avait dite, puis la conversation continue.
     */
    fun suggested(text: String) {
        if (mode == Mode.COMMAND || mode == Mode.WAKE) input.cancel()
        mode = Mode.IDLE
        conversation = true
        ConversationState.update(true)
        lastHeardAt = SystemClock.elapsedRealtime()
        errors = 0
        onCommand(text)
        finishCommand(ListeningState.Heard(text))
    }

    /** « C'est terminé », le bouton Terminer, ou trop longtemps sans parole : l'écoute s'arrête. */
    fun endConversation() {
        val wasListening = mode == Mode.COMMAND
        val wasConversation = conversation
        conversation = false
        ConversationState.update(false)
        handler.removeCallbacks(nextTurn)
        when {
            !wasConversation -> Unit
            speaking -> endChimePending = true
            else -> cues.finish()
        }
        if (wasListening) {
            input.cancel()
            finishCommand(ListeningState.Idle)
        } else {
            cues.end()
            handler.postDelayed({
                if (mode ==
                    Mode.IDLE
                ) {
                    VeraState.updateListening(ListeningState.Idle)
                }
            }, RESULT_SHOWN_MS)
            refreshWakeLoop()
        }
    }

    fun release() {
        interruption.stop()
        handler.removeCallbacksAndMessages(null)
        input.cancel()
        cues.end()
        mode = Mode.IDLE
        conversation = false
        ConversationState.update(false)
        VeraState.updateWakeWordActive(false)
    }

    private fun finishCommand(state: ListeningState) {
        mode = Mode.IDLE
        // En conversation, la musique reste en pause jusqu'à la fin
        if (!conversation) cues.end()
        VeraState.updateListening(state)
        if (conversation) {
            // Si Vera ne dit rien (« tais-toi »), le tour suivant part quand même
            handler.postDelayed(nextTurn, AFTER_RESULT_MS)
        } else {
            handler.postDelayed({
                if (mode ==
                    Mode.IDLE
                ) {
                    VeraState.updateListening(ListeningState.Idle)
                }
            }, RESULT_SHOWN_MS)
        }
        refreshWakeLoop()
    }

    private fun refreshWakeLoop() {
        val microphone = microphoneForService && MicrophonePermission.granted(appContext)
        val busy = mode == Mode.COMMAND || conversation
        val shouldListen = WakeWordPolicy.shouldListen(wakeEnabled, microphone, speaking, busy)
        when {
            shouldListen && mode == Mode.IDLE -> startWake()
            !shouldListen && mode == Mode.WAKE -> stopWake()
        }
    }

    private fun startWake() {
        mode = Mode.WAKE
        VeraState.updateWakeWordActive(true)
        input.prepare { ready ->
            if (mode != Mode.WAKE) return@prepare
            if (!ready) {
                stopWake()
                return@prepare
            }
            if (!modelAnnounced) {
                modelAnnounced = true
                DiagnosticLog.info(Area.MICRO, "Reconnaissance vocale prête (mot de réveil)")
            }
            val isWakeWord = { result: String ->
                WakeWord.detectedIn(result, VeraState.wakeSensitivity.value.minConfidence)
            }
            input.listenForKeyword(WakeWord.grammar, isWakeWord, onWakeWord, onError = {
                // Micro occupé par une autre appli (appel, navigation…) : on réessaie un peu plus tard
                StateLog.wakeWord(detected = false)
                mode = Mode.IDLE
                VeraState.updateWakeWordActive(false)
                handler.postDelayed(::refreshWakeLoop, RETRY_MS)
            })
        }
    }

    private fun stopWake() {
        if (mode != Mode.WAKE) return
        input.cancel()
        mode = Mode.IDLE
        VeraState.updateWakeWordActive(false)
    }

    private val onWakeWord: () -> Unit = {
        StateLog.wakeWord(detected = true)
        mode = Mode.IDLE
        VeraState.updateWakeWordActive(false)
        onWake()
        startCommand()
    }

    private inner class CommandListener : SpeechInput.Listener {
        override fun onPartial(text: String) {
            val before = (VeraState.listening.value as? ListeningState.Listening)?.partial
            // Ta voix fait battre l'orbe : un battement par mot entendu
            if (text.isNotBlank() && text != before) ConversationState.pulse()
            VeraState.updateListening(ListeningState.Listening(text))
        }

        override fun onResult(text: String) {
            lastHeardAt = SystemClock.elapsedRealtime()
            errors = 0
            // La réponse part d'abord : Vera parle, et peut terminer la conversation (« c'est terminé »)
            onCommand(text)
            finishCommand(ListeningState.Heard(text))
        }

        override fun onSilence() {
            val quietFor = SystemClock.elapsedRealtime() - lastHeardAt
            when {
                !conversation -> finishCommand(ListeningState.Nothing)
                quietFor >= SILENCE_LIMIT_MS -> {
                    endConversation()
                    onAsleep()
                }
                // Personne ne parle : l'écoute repart sans signal
                else -> {
                    mode = Mode.IDLE
                    startCommand(ListeningTurn.SILENT)
                }
            }
        }

        override fun onError() {
            errors++
            if (conversation && errors < MAX_ERRORS) {
                mode = Mode.IDLE
                handler.postDelayed(nextTurn, AFTER_RESULT_MS)
            } else {
                conversation = false
                ConversationState.update(false)
                finishCommand(ListeningState.Error)
            }
        }
    }

    private companion object {
        const val RESULT_SHOWN_MS = 2_500L
        const val RETRY_MS = 10_000L
        const val AFTER_BEEP_MS = 250L
        const val AFTER_SPEECH_MS = 400L
        const val AFTER_RESULT_MS = 1_500L
        const val MAX_ERRORS = 3

        /** Garde-fou : 5 minutes sans aucune phrase reconnue, Vera se remet en veille. */
        const val SILENCE_LIMIT_MS = 5 * 60_000L
    }
}
