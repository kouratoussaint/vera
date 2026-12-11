package com.fasosoft.vera.core.support

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.46 : internet coupé par défaut, puis seulement les services nommés, en HTTPS. */
class OnlinePolicyTest {
    @Test
    fun `nothing when internet is off`() {
        assertFalse(OnlinePolicy.allows(Releases.API, internetAllowed = false))
    }

    @Test
    fun `github in https only`() {
        assertTrue(OnlinePolicy.allows(Releases.API, internetAllowed = true))
        assertTrue(OnlinePolicy.allows("https://objects.githubusercontent.com/x/vera.apk", true))
        assertFalse(OnlinePolicy.allows("http://api.github.com/repos", true))
        assertFalse(OnlinePolicy.allows("https://api.github.com:8443/repos", true))
        assertFalse(OnlinePolicy.allows("https://user:pass@api.github.com/repos", true))
    }

    @Test
    fun `unknown or look-alike hosts are refused`() {
        assertFalse(OnlinePolicy.allows("https://example.com/vera.apk", true))
        assertFalse(OnlinePolicy.allows("https://github.com.evil.example/vera.apk", true))
        assertFalse(OnlinePolicy.allows("https://notgithub.com/vera.apk", true))
        assertFalse(OnlinePolicy.allows("pas une adresse", true))
        assertFalse(OnlinePolicy.allows("https://192.168.0.10/", true))
    }
}
