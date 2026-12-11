package com.fasosoft.vera.core.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.47 : sauvegarde sur Google Drive, requêtes et réponses. */
class GoogleDriveTest {
    @Test
    fun `device code and its response`() {
        assertEquals(
            "client_id=abc.apps.googleusercontent.com&scope=https%3A%2F%2Fwww.googleapis.com%2Fauth%2Fdrive.file",
            GoogleAuth.deviceCodeForm("abc.apps.googleusercontent.com"),
        )
        val code = GoogleAuth.parseDeviceCode(
            """{"device_code":"4/4-GMMhmH","user_code":"GQVQ-JKEC","verification_url":"https://www.google.com/device",
                "expires_in":1800,"interval":2}""",
        )
        assertEquals("GQVQ-JKEC", code?.userCode)
        assertEquals(5, code?.intervalSeconds)
        assertNull(
            GoogleAuth.parseDeviceCode("""{"device_code":"x","user_code":"y","verification_url":"http://evil"}"""),
        )
        assertNull(GoogleAuth.parseDeviceCode("pas du json"))
    }

    @Test
    fun `polling answers`() {
        assertEquals(TokenResult.Pending, GoogleAuth.parseToken("""{"error":"authorization_pending"}"""))
        assertEquals(TokenResult.SlowDown, GoogleAuth.parseToken("""{"error":"slow_down"}"""))
        assertEquals(TokenResult.Denied, GoogleAuth.parseToken("""{"error":"access_denied"}"""))
        assertEquals(TokenResult.Expired, GoogleAuth.parseToken("""{"error":"expired_token"}"""))
        assertEquals(TokenResult.Failed, GoogleAuth.parseToken(null))
        assertEquals(
            TokenResult.Granted("ya29.a", "1//r", 3599),
            GoogleAuth.parseToken(
                """{"access_token":"ya29.a","refresh_token":"1//r","expires_in":3599,"scope":"x"}""",
            ),
        )
        assertTrue(
            GoogleAuth.pollForm(
                "id",
                "s",
                "d",
            ).endsWith("grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Adevice_code"),
        )
    }

    @Test
    fun `backups listed, others ignored, the oldest pruned`() {
        val files = GoogleDrive.parseFiles(
            """{"files":[
              {"id":"3","name":"vera-sauvegarde-2026-12-11.vera","size":"2048","modifiedTime":"t3"},
              {"id":"2","name":"vera-sauvegarde-2026-12-10.vera","size":"2048","modifiedTime":"t2"},
              {"id":"9","name":"photo.jpg","size":"1","modifiedTime":"t"},
              {"id":"1","name":"vera-sauvegarde-2026-12-09.vera","modifiedTime":"t1"}]}""",
        )!!
        assertEquals(listOf("3", "2", "1"), files.map { it.id })
        assertEquals(listOf("1"), GoogleDrive.outdated(files, keep = 2).map { it.id })
        assertTrue(GoogleDrive.listUrl().startsWith(GoogleDrive.FILES_URL + "?q=name%20contains"))
        assertNull(GoogleDrive.parseFiles("non"))
    }

    @Test
    fun `multipart body holds the name then the bytes`() {
        val (type, body) = GoogleDrive.multipart("vera-sauvegarde-2026-12-11.vera", byteArrayOf(1, 2, 3), "b0und")
        assertEquals("multipart/related; boundary=b0und", type)
        val text = String(body, Charsets.ISO_8859_1)
        assertTrue(text.startsWith("--b0und\r\nContent-Type: application/json"))
        assertTrue(text.contains("{\"name\":\"vera-sauvegarde-2026-12-11.vera\"}"))
        assertTrue(text.endsWith("\u0001\u0002\u0003\r\n--b0und--\r\n"))
    }
}
