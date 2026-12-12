package com.fasosoft.vera.mobile.sound

/** Forme d'onde d'un son : sinus, ou triangle plus doux. */
enum class Wave { SINE, TRIANGLE }

/** Une note : fréquence, début et durée en secondes, forme et volume (0 à 1). */
data class Tone(val hz: Double, val start: Double, val duration: Double, val wave: Wave, val gain: Double)

/**
 * Les sons de Vera Mobile, validés au Labo (cadrage, « Sons ») et repris note pour note du
 * prototype `MobileAnime`. Ils sont synthétisés par l'appli : aucun fichier ni licence.
 *
 * Chaque note s'écrit « fréquence en Hz, début en ms, durée en ms, forme, volume ».
 */
enum class Sound(vararg notes: String) {
    /** Chaque bouton : 2,2 kHz, 35 ms. */
    TAP("2200, 0, 35, sinus, 0.04"),

    /** Changement d'onglet : 740 puis 988 Hz. */
    NAV("740, 0, 70, sinus, 0.05", "988, 40, 80, sinus, 0.035"),

    /** Fenêtre qui s'ouvre : 392 puis 523 Hz, triangle. */
    SHEET("392, 0, 120, triangle, 0.05", "523, 50, 140, triangle, 0.04"),

    /** Plein ou réglage enregistré : 659 puis 988 Hz. */
    SUCCESS("659, 0, 140, sinus, 0.08", "988, 100, 220, sinus, 0.08"),

    /** Fin de synchronisation : 523, 659 puis 784 Hz, triangle. */
    SYNC("523, 0, 100, triangle, 0.05", "659, 80, 100, triangle, 0.05", "784, 160, 160, triangle, 0.05"),

    /** Association réussie : arpège do-mi-sol-do. */
    PAIR(
        "523, 0, 120, sinus, 0.06",
        "659, 100, 120, sinus, 0.06",
        "784, 200, 120, sinus, 0.06",
        "1047, 300, 300, sinus, 0.07",
    ),

    /** Échec (hors de portée, code expiré) : 330 puis 262 Hz, triangle, 380 ms. */
    ERROR("330, 0, 160, triangle, 0.06", "262, 140, 240, triangle, 0.06"),
    ;

    val tones: List<Tone> = notes.map(::tone)

    /** Durée totale, dernière note comprise. */
    val seconds: Double get() = tones.maxOf { it.start + it.duration }
}

// Lu pendant la création des sons : hors de l'objet compagnon, qui n'existe pas encore à ce moment
private const val MS = 1000.0
private const val HZ = 0
private const val START = 1
private const val DURATION = 2
private const val WAVE = 3
private const val GAIN = 4

/** « 659, 0, 140, sinus, 0.08 » → la note. */
private fun tone(note: String): Tone {
    val parts = note.split(',').map(String::trim)
    return Tone(
        hz = parts[HZ].toDouble(),
        start = parts[START].toDouble() / MS,
        duration = parts[DURATION].toDouble() / MS,
        wave = if (parts[WAVE] == "triangle") Wave.TRIANGLE else Wave.SINE,
        gain = parts[GAIN].toDouble(),
    )
}
