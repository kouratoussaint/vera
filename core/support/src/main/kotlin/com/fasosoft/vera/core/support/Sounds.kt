package com.fasosoft.vera.core.support

/** Sons de Vera (réglage « Son et mot de réveil ») : tous, seulement les essentiels, ou aucun. */
enum class SoundMode { ON, DISCREET, OFF }

/**
 * Signaux de Vera (v0.16), un fichier `res/raw/<file>.ogg` chacun. [essential] : gardé en mode
 * discret ; [level] : volume relatif, sous celui de la voix sauf l'alerte de vitesse.
 */
@Suppress("MagicNumber") // Durées des fichiers de scripts/sons/generer_sons.py
enum class VeraSound(
    val file: String,
    val durationMs: Long,
    val essential: Boolean,
    val level: Float,
) {
    /** Début d'une conversation : deux notes montantes. */
    OPENING("vera_ouverture", 180, essential = true, level = SoundPolicy.SIGNAL),

    /** L'écoute repart après une réponse : une note douce. */
    YOUR_TURN("vera_a_toi", 90, essential = false, level = SoundPolicy.SOFT),

    /** Phrase non reconnue : deux notes descendantes. */
    NOT_UNDERSTOOD("vera_pas_compris", 160, essential = false, level = SoundPolicy.SIGNAL),

    /** Conversation terminée : trois notes descendantes. */
    END("vera_fin", 250, essential = true, level = SoundPolicy.SIGNAL),

    /** Juste avant la phrase d'alerte de vitesse ; jamais utilisé ailleurs. */
    SPEED_ALERT("vera_alerte", 300, essential = true, level = SoundPolicy.FULL),

    /** Entretien, échéance, pause : carillon de deux notes. */
    REMINDER("vera_rappel", 300, essential = false, level = SoundPolicy.SIGNAL),

    /** Surchauffe, batterie, code défaut : note grave répétée. */
    VEHICLE_PROBLEM("vera_probleme", 350, essential = false, level = SoundPolicy.SIGNAL),

    /** v0.69 : un téléphone vient d'être associé, quatre notes montantes. */
    PAIRED("vera_associe", 360, essential = false, level = SoundPolicy.SIGNAL),

    /** v0.69 : code expiré ou association refusée, deux notes graves. */
    PAIRING_REFUSED("vera_refus", 260, essential = false, level = SoundPolicy.SIGNAL),

    /** v0.69 : une fenêtre de confirmation s'ouvre (« Retirer ? »). */
    SHEET("vera_feuille", 180, essential = false, level = SoundPolicy.SOFT),
}

/** Réglages de la voix et des sons : sons, vitesse de parole, douceur de nuit, voix choisie. */
data class VoiceTuning(
    val sounds: SoundMode = SoundMode.ON,
    val rate: Float = DEFAULT_RATE,
    val nightSoft: Boolean = true,
    val voiceName: String? = null,
) {
    /** Vitesse de parole un cran plus rapide (au plus [MAX_RATE]). */
    fun faster(): VoiceTuning = copy(rate = step(1))

    /** Vitesse de parole un cran plus lente (au moins [MIN_RATE]). */
    fun slower(): VoiceTuning = copy(rate = step(-1))

    private fun step(direction: Int): Float {
        val steps = Math.round((rate - MIN_RATE) / RATE_STEP) + direction
        return (MIN_RATE + steps * RATE_STEP).coerceIn(MIN_RATE, MAX_RATE)
    }

    companion object {
        const val MIN_RATE = 0.9f
        const val MAX_RATE = 1.2f
        const val RATE_STEP = 0.05f
        const val DEFAULT_RATE = 0.95f

        /** Vitesse lue dans les préférences, ramenée entre [MIN_RATE] et [MAX_RATE]. */
        fun rateOf(value: Float): Float = if (value.isNaN()) DEFAULT_RATE else value.coerceIn(MIN_RATE, MAX_RATE)
    }
}

/** Quand jouer un signal et à quel volume ; la nuit (22 h à 6 h), tout est plus doux si demandé. */
object SoundPolicy {
    const val FULL = 1f
    const val SIGNAL = 0.7f
    const val SOFT = 0.45f

    /** Signaux la nuit : 60 % de leur volume ; voix et alerte : 70 %. */
    const val NIGHT_SIGNAL = 0.6f
    const val NIGHT_VOICE = 0.7f
    private const val NIGHT_FROM = 22
    private const val NIGHT_UNTIL = 6

    fun plays(sound: VeraSound, mode: SoundMode): Boolean = when (mode) {
        SoundMode.ON -> true
        SoundMode.DISCREET -> sound.essential
        SoundMode.OFF -> false
    }

    fun isNight(hour: Int): Boolean = hour >= NIGHT_FROM || hour < NIGHT_UNTIL

    /** Volume d'un signal (0 à 1) à l'heure [hour]. L'alerte suit la voix. */
    fun signalVolume(sound: VeraSound, hour: Int, nightSoft: Boolean): Float {
        if (!nightSoft || !isNight(hour)) return sound.level
        return sound.level * if (sound == VeraSound.SPEED_ALERT) NIGHT_VOICE else NIGHT_SIGNAL
    }

    /** Volume de la voix (0 à 1) à l'heure [hour]. */
    fun voiceVolume(hour: Int, nightSoft: Boolean): Float = if (nightSoft && isNight(hour)) NIGHT_VOICE else FULL
}
