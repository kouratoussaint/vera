package com.fasosoft.vera.core.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.45 : rappel du mot de passe de sauvegarde. */
class PasswordReminderTest {
    private val day = 24L * 60 * 60 * 1000

    @Test
    fun `due after thirty days, never without a password`() {
        assertFalse(PasswordReminder.due(passwordSet = false, lastCheckMillis = null, nowMillis = 100 * day))
        assertTrue(PasswordReminder.due(passwordSet = true, lastCheckMillis = null, nowMillis = 100 * day))
        assertFalse(PasswordReminder.due(passwordSet = true, lastCheckMillis = 71 * day, nowMillis = 100 * day))
        assertTrue(PasswordReminder.due(passwordSet = true, lastCheckMillis = 70 * day, nowMillis = 100 * day))
        assertEquals(30, PasswordReminder.daysSince(70 * day, 100 * day))
    }

    @Test
    fun `the right password matches the stored key`() {
        val key = BackupFormat.newKey("bonne route".toCharArray(), iterations = 1_000)
        assertTrue(key.matches("bonne route".toCharArray()))
        assertFalse(key.matches("bonne routE".toCharArray()))
    }
}
