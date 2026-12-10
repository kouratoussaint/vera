package com.fasosoft.vera.core.nlu

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v0.28 : dates et quantités dictées. */
class SpokenValuesTest {
    private val today = LocalDate.of(2026, 12, 10)
    private val matcher = IntentMatcher.loadFrench()

    @Test
    fun dates() {
        assertEquals(LocalDate.of(2027, 3, 31), SpokenValues.date("mon assurance expire le trente et un mars", today))
        assertEquals(LocalDate.of(2026, 12, 31), SpokenValues.date("assurance jusqu'au 31 décembre", today))
        assertEquals(LocalDate.of(2027, 6, 1), SpokenValues.date("valable jusqu'au premier juin", today))
        assertEquals(
            LocalDate.of(2028, 1, 15),
            SpokenValues.date("la visite technique expire le quinze janvier deux mille vingt huit", today),
        )
        assertNull(SpokenValues.date("le trente et un février", today))
        assertNull(SpokenValues.date("mon assurance expire bientôt", today))
    }

    @Test
    fun quantites() {
        val heard = "j'ai fait le plein de quarante litres pour trente mille francs"
        assertEquals(40L, SpokenValues.numberBefore(heard, setOf("litre", "litres")))
        assertEquals(30_000L, SpokenValues.numberBefore(heard, setOf("franc", "francs")))
        assertEquals(35L, SpokenValues.numberBefore("j'ai mis 35 litres", setOf("litres")))
        assertNull(SpokenValues.numberBefore("j'ai fait le plein", setOf("litres")))
    }

    @Test
    fun intentions() {
        fun check(heard: String, intent: Intent, argument: String?) =
            assertEquals(heard, intent to argument, matcher.match(heard).let { it.intent to it.argument })
        check("mon assurance expire le trente et un mars", Intent.DEADLINE_SET, "assurance")
        check("mon assurance expire quand", Intent.DEADLINE, "assurance")
        check("quand expire mon assurance", Intent.DEADLINE, "assurance")
        check("la visite technique est valable jusqu'au quinze juin", Intent.DEADLINE_SET, "visite-technique")
        check("j'ai fait le plein de quarante litres pour trente mille francs", Intent.FUEL_ADD, null)
        check("quand j'ai fait le plein", Intent.FUEL, "dernier")
        check("mon dernier plein", Intent.FUEL, "dernier")
    }
}
