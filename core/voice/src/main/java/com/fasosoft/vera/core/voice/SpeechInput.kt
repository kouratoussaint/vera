package com.fasosoft.vera.core.voice

/** Contrat de la reconnaissance vocale de Vera (F04), hors ligne. */
interface SpeechInput {
    /** Prépare le modèle vocal (long la première fois) ; [onReady] reçoit `false` en cas d'échec. */
    fun prepare(onReady: (Boolean) -> Unit)

    /**
     * Écoute une phrase. [grammar] restreint la reconnaissance aux formulations connues,
     * ce qui la rend bien plus fiable avec un petit modèle.
     */
    fun listen(grammar: List<String>, listener: Listener)

    /**
     * Écoute en continu, sans délai, jusqu'à ce que [isDetected] accepte un résultat
     * (JSON de la reconnaissance avec le détail et la confiance de chaque mot) : mot de réveil (F07).
     * v0.42 : [echoCancel] retire la voix de Vera du micro, si l'appareil le permet.
     */
    fun listenForKeyword(
        grammar: List<String>,
        isDetected: (String) -> Boolean,
        onDetected: () -> Unit,
        onError: () -> Unit,
        echoCancel: Boolean = false,
    )

    /** v0.42 : vrai si l'appareil propose l'annulation d'écho (essai d'interruption à la voix). */
    val echoCancellation: Boolean get() = false

    /** Arrête l'écoute en cours sans résultat. */
    fun cancel()

    interface Listener {
        /** Texte provisoire pendant que le conducteur parle. */
        fun onPartial(text: String)

        /** Phrase complète reconnue. */
        fun onResult(text: String)

        /** Aucune phrase reconnue avant la fin du délai d'écoute. */
        fun onSilence()

        /** Micro ou modèle indisponible. */
        fun onError()
    }
}
