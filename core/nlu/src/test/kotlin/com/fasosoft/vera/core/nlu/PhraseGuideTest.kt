package com.fasosoft.vera.core.nlu

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhraseGuideTest {
    private val matcher = IntentMatcher.loadFrench()

    @Test
    fun `every intent has a subject or is hidden`() {
        val placed = PhraseGuide.SUBJECTS.flatMap { it.second } + PhraseGuide.HIDDEN
        val missing = matcher.catalog.intentions.map { it.intention }.toSet() - placed.toSet()
        assertEquals(emptySet<Intent>(), missing)
    }

    @Test
    fun `each phrase of the page is understood`() {
        val sections = PhraseGuide.sections(matcher.catalog)
        assertEquals(PhraseGuide.SUBJECTS.size, sections.size)
        sections.flatMap { it.phrases }.forEach { phrase ->
            assertNotEquals(phrase, Intent.UNKNOWN, matcher.match(phrase).intent)
        }
        assertTrue(sections.none { section -> section.phrases.any { it.equals("oui", ignoreCase = true) } })
    }

    /** v0.61 : les suggestions de l'écran d'écoute, à l'arrêt et en roulant, sont comprises. */
    @Test
    fun `listening suggestions are understood`() {
        val strings = File("../../app/src/main/res/values/strings.xml").readText()
        listOf("listening_suggestions_stopped", "listening_suggestions_moving").forEach { name ->
            val block = strings.substringAfter("<string-array name=\"$name\">").substringBefore("</string-array>")
            val items = Regex("<item>(.*?)</item>").findAll(block).map {
                it.groupValues[1].replace("\\'", "'")
            }.toList()
            assertEquals(name, 4, items.size)
            items.forEach { assertNotEquals(it, Intent.UNKNOWN, matcher.match(it).intent) }
        }
    }
}
