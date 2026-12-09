package io.github.kouratoussaint.vera.feature.greeting

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GreetingPolicyTest {
    private val policy = GreetingPolicy()
    private val last = Instant.parse("2026-12-09T08:00:00Z")

    @Test
    fun `premiere salutation toujours autorisee`() {
        assertTrue(policy.shouldGreet(null, last))
    }

    @Test
    fun `pas de nouvelle salutation avant 10 minutes`() {
        assertFalse(policy.shouldGreet(last, last.plus(Duration.ofMinutes(9))))
    }

    @Test
    fun `nouvelle salutation apres 10 minutes`() {
        assertTrue(policy.shouldGreet(last, last.plus(Duration.ofMinutes(10))))
    }

    @Test
    fun `horloge remise en arriere au demarrage`() {
        assertTrue(policy.shouldGreet(last, last.minus(Duration.ofDays(30))))
    }
}
