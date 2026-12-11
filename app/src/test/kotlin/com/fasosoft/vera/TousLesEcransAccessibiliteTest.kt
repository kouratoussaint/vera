package com.fasosoft.vera

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * v0.44 : sur tous les écrans, chaque couleur de texte vient du thème (donc des contrôles de
 * contraste 7:1 des variantes de jour), et chaque image touchable a une description pour TalkBack.
 * Lecture directe des fichiers de ressources : aucune exception oubliée quand un écran est ajouté.
 */
class TousLesEcransAccessibiliteTest {
    private val res = File("src/main/res")
    private val layouts = res.listFiles { f -> f.name.startsWith("layout") }.orEmpty()
        .flatMap { it.listFiles { f -> f.extension == "xml" }.orEmpty().toList() }
    private val values = res.listFiles { f -> f.name.startsWith("values") }.orEmpty()
        .flatMap { it.listFiles { f -> f.extension == "xml" }.orEmpty().toList() }

    @Test
    fun `chaque couleur de texte vient du theme`() {
        val layoutColors = layouts.filter { it.name !in FIXED_COLORS }.flatMap { file ->
            Regex("""android:textColor="([^"]*)"""").findAll(file.readText()).map { file.name to it.groupValues[1] }
        }
        val styleColors = values.flatMap { file ->
            Regex("""<item name="android:textColor">([^<]*)</item>""").findAll(file.readText())
                .map { file.name to it.groupValues[1].trim() }
        }
        val outside = (layoutColors + styleColors).filterNot { (_, color) -> color.startsWith("?attr/vera") }
        assertEquals("Couleurs hors thème : $outside", emptyList<Pair<String, String>>(), outside)
    }

    @Test
    fun `chaque image touchable a une description`() {
        val described = describedStyles()
        val missing = layouts.flatMap { file ->
            IMAGE.findAll(file.readText()).mapNotNull { match ->
                val tag = match.groupValues[1]
                val attrs = match.groupValues[2]
                val touchable = tag.endsWith("ImageButton") || "android:clickable=\"true\"" in attrs
                val style = Regex("""style="@style/([^"]*)"""").find(attrs)?.groupValues?.get(1)
                val ok = "android:contentDescription" in attrs ||
                    "android:importantForAccessibility=\"no\"" in attrs ||
                    style in described
                val id = Regex("""android:id="@\+id/([^"]*)"""").find(attrs)?.groupValues?.get(1)
                "${file.parentFile?.name}/${file.name} $id".takeIf { touchable && !ok }
            }
        }
        assertEquals("Images touchables sans description : $missing", emptyList<String>(), missing)
    }

    /** Styles qui donnent eux-mêmes une description, en suivant leurs parents. */
    private fun describedStyles(): Set<String> {
        val styles = values.flatMap { file ->
            STYLE.findAll(file.readText()).map { m ->
                val name = m.groupValues[1]
                val parent = m.groupValues[2].removePrefix("@style/").ifEmpty { name.substringBeforeLast('.', "") }
                Triple(name, parent, "android:contentDescription" in m.groupValues[3])
            }
        }.associate { (name, parent, describes) -> name to (parent to describes) }

        fun describes(name: String?, depth: Int = 0): Boolean {
            val (parent, own) = styles[name] ?: return false
            return own || (depth < MAX_DEPTH && describes(parent, depth + 1))
        }
        return styles.keys.filter { describes(it) }.toSet()
    }

    private companion object {
        /** L'horloge posée sur le fond d'écran garde un blanc translucide dans tous les thèmes. */
        val FIXED_COLORS = setOf("layout_clock.xml")
        val IMAGE = Regex("""<([\w.]*Image(?:View|Button))\b([^>]*)>""")
        val STYLE =
            Regex("""<style name="([^"]+)"(?:\s+parent="([^"]*)")?\s*>(.*?)</style>""", RegexOption.DOT_MATCHES_ALL)
        const val MAX_DEPTH = 10
    }
}
