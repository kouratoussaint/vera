package com.fasosoft.vera.feature.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShortcutResolverTest {
    private val own = "com.fasosoft.vera"
    private val vera = AppEntry(own, "MainActivity", "Vera")
    private val music = AppEntry("com.syu.music", "Main", "Musique", AppCategory.AUDIO)
    private val radio = AppEntry("com.syu.radio", "Main", "Radio FM", AppCategory.AUDIO)
    private val btMusic = AppEntry("com.syu.btmusic", "Main", "Bluetooth Musique")
    private val phone = AppEntry("com.syu.bt", "Main", "Bluetooth")
    private val maps = AppEntry("com.google.android.apps.maps", "Maps", "Maps", roles = setOf(Role.MAPS))
    private val browser = AppEntry("org.mozilla.firefox", "App", "Navigateur", roles = setOf(Role.BROWSER))
    private val video = AppEntry("com.syu.video", "Main", "Vidéo")
    private val zlink = AppEntry("com.zjinnova.zlink", "Main", "ZLink")
    private val settings = AppEntry("com.android.settings", "Settings", "Paramètres", roles = setOf(Role.SETTINGS))
    private val apps = listOf(vera, browser, btMusic, radio, music, phone, maps, video, zlink, settings)

    @Test
    fun `finds each kind on a typical head unit`() {
        assertEquals(music, ShortcutResolver.resolve(ShortcutKind.MUSIC, apps, own))
        assertEquals(radio, ShortcutResolver.resolve(ShortcutKind.RADIO, apps, own))
        assertEquals(maps, ShortcutResolver.resolve(ShortcutKind.NAVIGATION, apps, own))
        assertEquals(phone, ShortcutResolver.resolve(ShortcutKind.PHONE, apps, own))
        assertEquals(video, ShortcutResolver.resolve(ShortcutKind.VIDEO, apps, own))
        assertEquals(zlink, ShortcutResolver.resolve(ShortcutKind.MIRROR, apps, own))
        assertEquals(settings, ShortcutResolver.resolve(ShortcutKind.SETTINGS, apps, own))
    }

    @Test
    fun `role wins over words`() {
        val player = AppEntry("com.example.player", "Main", "Lecteur", roles = setOf(Role.MUSIC))
        assertEquals(player, ShortcutResolver.resolve(ShortcutKind.MUSIC, listOf(music, player), own))
    }

    @Test
    fun `browser is never the navigation app`() {
        assertNull(ShortcutResolver.resolve(ShortcutKind.NAVIGATION, listOf(browser), own))
    }

    @Test
    fun `nothing for missing apps and Vera screens`() {
        assertNull(ShortcutResolver.resolve(ShortcutKind.RADIO, listOf(vera, music), own))
        assertNull(ShortcutResolver.resolve(ShortcutKind.VEHICLE, apps, own))
        assertNull(ShortcutResolver.resolve(ShortcutKind.ALL, apps, own))
    }

    @Test
    fun `kind of an app`() {
        assertEquals(ShortcutKind.RADIO, ShortcutResolver.kindOf(radio))
        assertEquals(ShortcutKind.MUSIC, ShortcutResolver.kindOf(music))
        assertEquals(ShortcutKind.PHONE, ShortcutResolver.kindOf(phone))
        assertEquals(ShortcutKind.MIRROR, ShortcutResolver.kindOf(zlink))
        assertNull(ShortcutResolver.kindOf(AppEntry("com.example.calc", "Main", "Calculatrice")))
    }

    @Test
    fun `accents and case are ignored`() {
        assertEquals("telephone", normalize("Téléphone"))
        assertEquals(ShortcutKind.PHONE, ShortcutResolver.kindOf(AppEntry("x.y", "A", "TÉLÉPHONE")))
    }
}
