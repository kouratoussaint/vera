package com.fasosoft.vera.core.support

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateRulesTest {
    private val installed = AppIdentity("com.fasosoft.vera", 900, "0.9.0", setOf("AB:CD"))

    private fun refused(candidate: AppIdentity?) =
        (UpdateRules.decide(installed, candidate) as UpdateDecision.Refuse).reason

    @Test
    fun `newer vera with the same key is installed`() {
        val candidate = installed.copy(versionCode = 10_000, versionName = "1.0.0")
        assertEquals(UpdateDecision.Install(candidate), UpdateRules.decide(installed, candidate))
    }

    @Test
    fun `refusals explain why`() {
        assertEquals(UpdateDecision.Reason.UNREADABLE, refused(null))
        assertEquals(
            UpdateDecision.Reason.OTHER_APP,
            refused(installed.copy(packageName = "com.fasosoft.vera.debug", versionCode = 10_000)),
        )
        assertEquals(
            UpdateDecision.Reason.UNSIGNED,
            refused(installed.copy(versionCode = 10_000, signatures = emptySet())),
        )
        assertEquals(
            UpdateDecision.Reason.OTHER_SIGNATURE,
            refused(installed.copy(versionCode = 10_000, signatures = setOf("EF"))),
        )
        assertEquals(UpdateDecision.Reason.NOT_NEWER, refused(installed))
        assertEquals(UpdateDecision.Reason.NOT_NEWER, refused(installed.copy(versionCode = 800)))
    }

    @Test
    fun `candidates on a usb stick`() {
        assertEquals(
            listOf("vera-v1.0.1.apk", "Vera-v1.0.0.APK"),
            UpdateRules.candidates(
                listOf("musique.mp3", "Vera-v1.0.0.APK", "autre.apk", "vera-v1.0.1.apk", "vera.txt"),
            ),
        )
        assertEquals("0A:FF", UpdateRules.fingerprint(byteArrayOf(0x0A, 0xFF.toByte())))
    }

    @Test
    fun `racine du support`() {
        assertEquals(
            "/storage/1A2B-3C4D",
            UpdateRules.volumeRoot("/storage/1A2B-3C4D/Android/data/com.fasosoft.vera/files"),
        )
        assertEquals(null, UpdateRules.volumeRoot("/data/user/0/com.fasosoft.vera/files"))
    }
}
