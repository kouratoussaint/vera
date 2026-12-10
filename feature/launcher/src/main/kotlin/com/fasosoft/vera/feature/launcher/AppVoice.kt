package com.fasosoft.vera.feature.launcher

import com.fasosoft.vera.core.nlu.TextNormalizer
import java.util.Locale

/**
 * « Vera, ouvre ZLink » (v0.17) : retrouve l'appli nommée après « ouvre » ou « lance » parmi
 * celles de l'autoradio, et fournit ces formulations à la reconnaissance vocale.
 */
object AppVoice {
    private val verbs = setOf("ouvre", "ouvrir", "lance", "lancer", "demarre", "demarrer", "affiche")
    private val fillers = setOf("vera", "he", "l", "la", "le", "les", "mon", "ma", "mes", "appli", "application")
    private val letters = Regex("[^\\p{L}0-9 ]")
    private val spaces = Regex("\\s+")
    private const val MIN_NAME = 3

    /** Clé de l'appli nommée dans [heard] parmi [apps] (clé → nom affiché), ou null. */
    fun find(heard: String, apps: Map<String, String>): String? {
        val words = TextNormalizer.normalize(heard).split(' ')
        val verbAt = words.indexOfFirst { it in verbs }
        val name = if (verbAt < 0) "" else words.drop(verbAt + 1).filterNot { it in fillers }.joinToString(" ")
        if (name.length < MIN_NAME) return null
        val names = apps.mapValues { (_, label) -> TextNormalizer.normalize(label) }.filterValues {
            it.length >=
                MIN_NAME
        }
        return names.entries.firstOrNull { it.value == name }?.key
            ?: names.entries.filter {
                name.startsWith(it.value) || it.value.startsWith(name)
            }.minByOrNull { it.value.length }?.key
    }

    /** « ouvre <nom> » et « lance <nom> » pour chaque appli, en minuscules avec les accents (vocabulaire du modèle). */
    fun grammar(labels: Collection<String>): List<String> = labels
        .map { it.lowercase(Locale.FRENCH).replace(letters, " ").replace(spaces, " ").trim() }
        .filter { it.length >= MIN_NAME }
        .distinct()
        .flatMap { listOf("ouvre $it", "lance $it") }
}
