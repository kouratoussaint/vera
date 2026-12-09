package io.github.kouratoussaint.vera.core.voice

/** État de la synthèse vocale, affiché à l'écran pour aider au réglage de l'appareil. */
enum class VoiceStatus {
    /** Le moteur de synthèse démarre. */
    STARTING,

    /** Vera peut parler en français. */
    READY,

    /** Un moteur existe mais sans voix française installée. */
    MISSING_FRENCH_VOICE,

    /** Aucun moteur de synthèse vocale n'est disponible sur l'appareil. */
    NO_ENGINE,
}
