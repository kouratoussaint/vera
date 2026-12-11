package com.fasosoft.vera.feature.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherStateTest {
    private val day = 86_400_000L

    @Test
    fun `default shortcuts follow each mockup and end with all apps`() {
        val config = LauncherConfig()
        assertEquals(
            listOf(
                ShortcutKind.MUSIC,
                ShortcutKind.RADIO,
                ShortcutKind.NAVIGATION,
                ShortcutKind.PHONE,
                ShortcutKind.VIDEO,
                ShortcutKind.MIRROR,
                ShortcutKind.SETTINGS,
                ShortcutKind.ALL,
            ),
            config.shortcuts(LauncherStyle.AURORE).map { (it as ShortcutTarget.Auto).kind },
        )
        assertEquals(ShortcutTarget.Auto(ShortcutKind.DIAGNOSTIC), config.shortcuts(LauncherStyle.CARBONE)[4])
        assertEquals(ShortcutTarget.Auto(ShortcutKind.VEHICLE), config.shortcuts(LauncherStyle.HARMATTAN)[4])
        // v0.50 : Lagon, Navigation d'abord (sous « Toutes les applis », dessiné en tête)
        assertEquals(ShortcutTarget.Auto(ShortcutKind.NAVIGATION), config.shortcuts(LauncherStyle.LAGON)[0])
        assertEquals(ShortcutTarget.Auto(ShortcutKind.ALL), config.shortcuts(LauncherStyle.LAGON).last())
        // v0.51 : chaque style a ses sept raccourcis réglables, puis Toutes les applis
        LauncherStyle.entries.forEach { style ->
            assertEquals(LauncherConfig.SETTABLE + 1, config.shortcuts(style).size)
            assertEquals(ShortcutTarget.Auto(ShortcutKind.ALL), config.shortcuts(style).last())
        }
    }

    @Test
    fun `a chosen app replaces the default in every theme and survives saving`() {
        val app = ShortcutTarget.App("com.syu.radio", "Main", "Radio")
        val config = LauncherConfig().withSlot(1, app).copy(side = SideBlock.NAVIGATION, returnHome = true)
        val read = LauncherConfig.decode(config.encode())
        assertEquals(config, read)
        assertEquals(app, read.shortcuts(LauncherStyle.CARBONE)[1])
        assertEquals(ShortcutTarget.Auto(ShortcutKind.RADIO), read.withSlot(1, null).shortcuts(LauncherStyle.AURORE)[1])
    }

    @Test(expected = IllegalArgumentException::class)
    fun `the eighth shortcut cannot be changed`() {
        LauncherConfig().withSlot(7, null)
    }

    @Test
    fun `broken saved config gives defaults`() {
        assertEquals(LauncherConfig(), LauncherConfig.decode("{pas du json"))
        assertEquals(LauncherConfig(), LauncherConfig.decode(null))
    }

    @Test
    fun `unused apps are hidden after the learning week`() {
        val a = AppEntry("a", "A", "A")
        val b = AppEntry("b", "B", "B")
        val c = AppEntry("c", "C", "C")
        val book = UsageBook(since = 0).opened(a.key, 20 * day).opened(c.key, 1 * day)
        assertEquals(emptySet<String>(), book.hidden(listOf(a, b, c), emptySet(), 3 * day))
        assertEquals(setOf(b.key, c.key), book.hidden(listOf(a, b, c), emptySet(), 40 * day))
        assertEquals(setOf(c.key), book.hidden(listOf(a, b, c), setOf(b.key), 40 * day))
        assertEquals(book, UsageBook.decode(book.encode(), 0))
        assertEquals(UsageBook(5), UsageBook.decode("?", 5))
    }

    @Test
    fun `returns home once after thirty seconds stopped`() {
        val timer = ReturnHomeTimer()
        assertFalse(timer.update(0, enabled = true, otherAppInFront = true, speedKmh = 0))
        assertFalse(timer.update(29_000, enabled = true, otherAppInFront = true, speedKmh = 2))
        assertTrue(timer.update(30_000, enabled = true, otherAppInFront = true, speedKmh = 0))
        assertFalse(timer.update(60_000, enabled = true, otherAppInFront = true, speedKmh = 0))
        // On roule, on s'arrête de nouveau : le retour peut revenir
        assertFalse(timer.update(70_000, enabled = true, otherAppInFront = true, speedKmh = 40))
        assertFalse(timer.update(80_000, enabled = true, otherAppInFront = true, speedKmh = 0))
        assertTrue(timer.update(110_000, enabled = true, otherAppInFront = true, speedKmh = 0))
    }

    @Test
    fun `no return when disabled, unknown speed or Vera in front`() {
        val timer = ReturnHomeTimer()
        assertFalse(timer.update(0, enabled = false, otherAppInFront = true, speedKmh = 0))
        assertFalse(timer.update(60_000, enabled = false, otherAppInFront = true, speedKmh = 0))
        assertFalse(timer.update(90_000, enabled = true, otherAppInFront = false, speedKmh = 0))
        val noGps = ReturnHomeTimer()
        assertFalse(noGps.update(0, enabled = true, otherAppInFront = true, speedKmh = null))
        assertFalse(noGps.update(60_000, enabled = true, otherAppInFront = true, speedKmh = null))
    }
}
