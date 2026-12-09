package io.github.kouratoussaint.vera.core.voice

/**
 * Contrat de la synthèse vocale de Vera (implémentation prévue en v0.1, moteur TTS Android).
 */
interface SpeechOutput {
    /** Dit [text] à voix haute en baissant la musique ; une phrase prioritaire coupe celle en cours. */
    fun speak(text: String, priority: Priority = Priority.NORMAL)

    /** Arrête immédiatement la phrase en cours (« Vera, tais-toi »). */
    fun stop()

    enum class Priority {
        NORMAL,

        /** Réservé aux alertes de sécurité, comme le dépassement de vitesse. */
        URGENT,
    }
}
