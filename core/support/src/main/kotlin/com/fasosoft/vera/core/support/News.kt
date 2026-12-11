package com.fasosoft.vera.core.support

/** Une version et ce qu'elle apporte au conducteur, en phrases courtes. */
data class Release(val version: String, val title: String, val items: List<String>)

/**
 * « Quoi de neuf » (v0.45) : nouveautés lues dans `nouveautes.txt`, du plus récent au plus
 * ancien. Format : une ligne `## 0.45.0 Titre`, puis une ligne `- …` par nouveauté.
 */
object News {
    private val HEADER = Regex("""^##\s+(\d+(?:\.\d+)*)\s+(.+)$""")
    private const val ITEM = "- "
    private const val MAX_ITEMS = 12
    private const val MAX_LENGTH = 240

    fun parse(text: String): List<Release> {
        val releases = mutableListOf<Release>()
        text.lineSequence().map(String::trim).forEach { line ->
            val header = HEADER.matchEntire(line)
            when {
                header != null -> releases.add(
                    Release(header.groupValues[1], header.groupValues[2].trim(), emptyList()),
                )
                line.startsWith(ITEM) && releases.isNotEmpty() -> {
                    val last = releases.removeAt(releases.lastIndex)
                    val item = line.removePrefix(ITEM).trim().take(MAX_LENGTH)
                    releases.add(last.copy(items = (last.items + item).take(MAX_ITEMS)))
                }
            }
        }
        return releases.sortedWith { a, b -> compareVersions(b.version, a.version) }
    }

    /** Versions à présenter : plus récentes que [seen] (rien si `null` : première installation), jusqu'à [current]. */
    fun since(releases: List<Release>, seen: String?, current: String): List<Release> {
        if (seen == null) return emptyList()
        return releases.filter { compareVersions(it.version, seen) > 0 && compareVersions(it.version, current) <= 0 }
    }

    /** Nouveautés de [version] seulement. */
    fun of(releases: List<Release>, version: String): Release? =
        releases.firstOrNull { compareVersions(it.version, version) == 0 }

    /** Comparaison de numéros de version « 0.45.0 » nombre par nombre ; le suffixe « -debug » est ignoré. */
    fun compareVersions(a: String, b: String): Int {
        val left = numbers(a)
        val right = numbers(b)
        for (i in 0 until maxOf(left.size, right.size)) {
            val diff = left.getOrElse(i) { 0 }.compareTo(right.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    private fun numbers(version: String): List<Int> =
        version.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
}
