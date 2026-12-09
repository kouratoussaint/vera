package com.fasosoft.vera.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.fasosoft.vera.core.voice.SpeechInput
import com.fasosoft.vera.feature.assistant.wake.WakeWord
import com.fasosoft.vera.feature.assistant.wake.WakeWordPolicy
import com.fasosoft.vera.listening.VoiceRecognition

/**
 * Seul propriétaire du micro, dans le service :
 * - écoute en continu le mot de réveil « Vera » quand il est activé (F07) ;
 * - écoute une commande après « Vera », le bouton « Parler à Vera » ou la commande au volant (F04 à F06) ;
 * - se tait pendant que Vera parle, pour ne pas s'entendre elle-même.
 *
 * Aucun son n'est enregistré : l'audio est analysé à la volée, sur l'appareil.
 */
class VoiceSession(context: Context, private val onWake: () -> Unit, private val onCommand: (String) -> Unit) {
    private enum class Mode { IDLE, WAKE, COMMAND }

    private val appContext = context.applicationContext
    private val input = VoiceRecognition.get(appContext)
    private val cues = ListeningCues(appContext)
    private val handler = Handler(Looper.getMainLooper())
    private var mode = Mode.IDLE
    private var wakeEnabled = false
    private var microphoneForService = false
    private var speaking = false

    /** [microphoneForService] : le service a le droit d'utiliser le micro en arrière-plan. */
    fun configure(wakeEnabled: Boolean, microphoneForService: Boolean) {
        this.wakeEnabled = wakeEnabled
        this.microphoneForService = microphoneForService
        refreshWakeLoop()
    }

    fun onSpeakingChanged(value: Boolean) {
        speaking = value
        refreshWakeLoop()
    }

    /** Écoute une commande ; ignoré si une écoute de commande est déjà en cours. */
    fun startCommand() {
        if (mode == Mode.COMMAND) return
        if (!MicrophonePermission.granted(appContext)) {
            VeraState.updateListening(ListeningState.NeedsMicrophone)
            return
        }
        stopWake()
        mode = Mode.COMMAND
        VeraState.updateListening(ListeningState.Preparing)
        input.prepare { ready ->
            when {
                mode != Mode.COMMAND -> Unit
                !ready -> finishCommand(ListeningState.Error)
                else -> {
                    cues.begin()
                    VeraState.updateListening(ListeningState.Listening())
                    // Petit délai pour que le bip ne soit pas entendu comme une parole
                    handler.postDelayed(
                        { if (mode == Mode.COMMAND) input.listen(VoiceRecognition.grammar, CommandListener()) },
                        AFTER_BEEP_MS,
                    )
                }
            }
        }
    }

    fun cancelCommand() {
        if (mode != Mode.COMMAND) return
        input.cancel()
        finishCommand(ListeningState.Idle)
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        input.cancel()
        cues.end()
        mode = Mode.IDLE
        VeraState.updateWakeWordActive(false)
    }

    private fun finishCommand(state: ListeningState) {
        mode = Mode.IDLE
        cues.end()
        VeraState.updateListening(state)
        handler.postDelayed({ if (mode == Mode.IDLE) VeraState.updateListening(ListeningState.Idle) }, RESULT_SHOWN_MS)
        refreshWakeLoop()
    }

    private fun refreshWakeLoop() {
        val microphone = microphoneForService && MicrophonePermission.granted(appContext)
        val shouldListen = WakeWordPolicy.shouldListen(wakeEnabled, microphone, speaking, mode == Mode.COMMAND)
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
            val isWakeWord = { result: String ->
                WakeWord.detectedIn(result, VeraState.wakeSensitivity.value.minConfidence)
            }
            input.listenForKeyword(WakeWord.grammar, isWakeWord, ::onWakeWord) {
                // Micro occupé par une autre appli (appel, navigation…) : on réessaie un peu plus tard
                StateLog.wakeWord(detected = false)
                mode = Mode.IDLE
                VeraState.updateWakeWordActive(false)
                handler.postDelayed(::refreshWakeLoop, RETRY_MS)
            }
        }
    }

    private fun stopWake() {
        if (mode != Mode.WAKE) return
        input.cancel()
        mode = Mode.IDLE
        VeraState.updateWakeWordActive(false)
    }

    private fun onWakeWord() {
        StateLog.wakeWord(detected = true)
        mode = Mode.IDLE
        VeraState.updateWakeWordActive(false)
        onWake()
        startCommand()
    }

    private inner class CommandListener : SpeechInput.Listener {
        override fun onPartial(text: String) {
            VeraState.updateListening(ListeningState.Listening(text))
        }

        override fun onResult(text: String) {
            // La réponse part d'abord : Vera parle, donc l'écoute du mot de réveil ne reprend pas tout de suite
            onCommand(text)
            finishCommand(ListeningState.Heard(text))
        }

        override fun onSilence() = finishCommand(ListeningState.Nothing)

        override fun onError() = finishCommand(ListeningState.Error)
    }

    private companion object {
        const val RESULT_SHOWN_MS = 2_500L
        const val RETRY_MS = 10_000L
        const val AFTER_BEEP_MS = 250L
    }
}
