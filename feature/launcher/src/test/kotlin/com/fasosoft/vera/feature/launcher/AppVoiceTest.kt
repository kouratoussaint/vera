package com.fasosoft.vera.feature.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppVoiceTest {
    private val apps = mapOf(
        "com.zjinnova.zlink/.Main" to "ZLink",
        "com.waze/.Main" to "Waze",
        "org.videolan.vlc/.Start" to "VLC",
        "com.syu.radio/.Radio" to "Radio FM",
        "com.android.settings/.Settings" to "Paramètres",
    )

    @Test
    fun `finds the app named after the verb`() {
        assertEquals("com.zjinnova.zlink/.Main", AppVoice.find("Vera, ouvre ZLink", apps))
        assertEquals("com.waze/.Main", AppVoice.find("lance waze", apps))
        assertEquals("org.videolan.vlc/.Start", AppVoice.find("ouvre l'appli VLC", apps))
        assertEquals("com.syu.radio/.Radio", AppVoice.find("ouvre radio", apps))
        assertEquals("com.android.settings/.Settings", AppVoice.find("ouvre les paramètres", apps))
    }

    @Test
    fun `nothing without a verb or a known name`() {
        assertNull(AppVoice.find("waze", apps))
        assertNull(AppVoice.find("ouvre la fenêtre", apps))
        assertNull(AppVoice.find("ouvre", apps))
    }

    @Test
    fun `grammar keeps accents for the speech model`() {
        assertEquals(
            listOf(
                "ouvre zlink",
                "lance zlink",
                "ouvre paramètres",
                "lance paramètres",
                "ouvre radio fm",
                "lance radio fm",
            ),
            AppVoice.grammar(listOf("ZLink", "Paramètres", "Radio-FM", "Go")),
        )
    }
}
