package com.fasosoft.vera.core.support

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.45 : « Quoi de neuf ». */
class NewsTest {
    private val text = """
        ## 0.45.0 Premier démarrage
        - Démarrage guidé.
        - Miles à côté du kilométrage.

        ## 0.44.0 Écrans finis
        - Suggestions à toucher.
        texte ignoré
    """.trimIndent()

    @Test
    fun `parse releases newest first`() {
        val releases = News.parse(text)
        assertEquals(listOf("0.45.0", "0.44.0"), releases.map { it.version })
        assertEquals("Premier démarrage", releases[0].title)
        assertEquals(2, releases[0].items.size)
        assertEquals(listOf("Suggestions à toucher."), releases[1].items)
    }

    @Test
    fun `what is new since the last version seen`() {
        val releases = News.parse(text)
        assertEquals(listOf("0.45.0"), News.since(releases, "0.44.0", "0.45.0").map { it.version })
        assertEquals(listOf("0.45.0", "0.44.0"), News.since(releases, "0.43.0", "0.45.0-debug").map { it.version })
        assertTrue(News.since(releases, null, "0.45.0").isEmpty())
        assertTrue(News.since(releases, "0.45.0", "0.45.0").isEmpty())
    }

    @Test
    fun `versions compare number by number`() {
        assertTrue(News.compareVersions("0.10.0", "0.9.9") > 0)
        assertEquals(0, News.compareVersions("1.0", "1.0.0-debug"))
    }

    /** Le fichier de l'appli a une entrée pour la version en cours, et des phrases courtes. */
    @Test
    fun `the app file covers the current version`() {
        val version = File("../../gradle.properties").readLines()
            .first { it.startsWith("vera.versionName=") }.substringAfter('=')
        val releases = News.parse(File("../../app/src/main/assets/nouveautes.txt").readText())
        val current = assertNotNullRelease(News.of(releases, version))
        assertTrue(current.items.isNotEmpty())
        assertTrue(releases.flatMap { it.items }.all { it.length <= 160 })
    }

    private fun assertNotNullRelease(release: Release?): Release {
        assertNotNull("nouveautes.txt n'a pas la version en cours", release)
        return release!!
    }
}
