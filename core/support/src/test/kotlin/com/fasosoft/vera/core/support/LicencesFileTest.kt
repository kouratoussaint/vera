package com.fasosoft.vera.core.support

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.45 : la page des licences de l'appli reprend NOTICE, LICENSE et chaque licence de police. */
class LicencesFileTest {
    private val root = File("../..")
    private val shown = File(root, "app/src/main/assets/licences.txt").readText().unix()

    @Test
    fun `the in-app licences are up to date`() {
        val sources = listOf(File(root, "NOTICE"), File(root, "LICENSE")) +
            File(root, "docs/licences").listFiles { f -> f.name.startsWith("OFL-") }.orEmpty()
        sources.forEach { file ->
            assertTrue(
                "${file.name} a changé : relancer scripts/licences/generer_licences.py",
                file.readText().unix().trim() in shown,
            )
        }
    }
}

/** Fins de ligne Unix : le script les normalise en lisant. */
private fun String.unix() = replace("\r\n", "\n")
