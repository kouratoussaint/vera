package com.fasosoft.vera.mobile.car

import java.text.Normalizer

/** La silhouette déduite du nom du véhicule, et le mot qui l'a fait reconnaître (« corolla »). */
internal data class CarGuess(val shape: CarShape, val word: String) {
    /** Le mot tel qu'on l'affiche : « Corolla ». */
    val shown: String get() = word.replaceFirstChar { it.uppercase() }
}

/**
 * Dev Vera Mobile, Vera Mobile 0.12 (planche MobileVoitureAuto) : reconnaît le modèle dans le nom du
 * véhicule de Vera (« Toyota Corolla LE 2014 ») grâce à la table `vehicule/modeles.csv`, sans
 * internet. Un mot de genre (break, pick-up…) passe avant le modèle ; entre deux modèles, le plus long
 * (« corolla cross » avant « corolla »). Rien de reconnu : null, l'accueil dessine une berline.
 */
internal object CarModels {
    private class Row(val shape: CarShape, val word: String, val genre: Boolean)

    private val rows: List<Row> by lazy { parse(resource()) }

    fun guess(name: String?): CarGuess? {
        val text = " ${normalize(name.orEmpty())} "
        if (text.isBlank()) return null
        val found = rows.filter { text.contains(" ${it.word} ") }
        val best = found.firstOrNull { it.genre } ?: found.maxByOrNull { it.word.length }
        return best?.let { CarGuess(it.shape, it.word) }
    }

    /** Minuscules, sans accents ; tirets et points collés (« C-HR » → « chr »), le reste en espaces. */
    fun normalize(name: String): String {
        val plain = Normalizer.normalize(name.lowercase(), Normalizer.Form.NFD)
            .replace(ACCENTS, "")
            .replace('×', 'x')
            .replace(JOINED, "")
        return plain.replace(OTHER, " ").trim()
    }

    private fun parse(csv: String): List<Row> = csv.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .flatMap { line ->
            val (kind, words) = line.split(';', limit = 2)
            val genre = kind.startsWith(GENRE)
            val shape = CarShape.valueOf(kind.removePrefix(GENRE).uppercase())
            words.split(',').map { Row(shape, it.trim(), genre) }
        }
        .toList()

    private fun resource(): String = checkNotNull(CarModels::class.java.getResourceAsStream("/vehicule/modeles.csv"))
        .bufferedReader(Charsets.UTF_8)
        .use { it.readText() }

    private const val GENRE = "genre-"
    private val ACCENTS = Regex("\\p{M}+")
    private val JOINED = Regex("[-.]")
    private val OTHER = Regex("[^a-z0-9]+")
}
