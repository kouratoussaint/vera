package com.fasosoft.vera.core.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.46 : versions publiées sur GitHub et choix selon le canal. */
class ReleasesTest {
    private fun entry(tag: String, prerelease: Boolean, apk: String? = "vera-$tag.apk", draft: Boolean = false) = """
        {"tag_name":"$tag","draft":$draft,"prerelease":$prerelease,"body":"Notes $tag","extra":1,
         "assets":[${apk?.let {
        """{"name":"$it","size":47000000,"browser_download_url":"https://github.com/kouratoussaint/vera/releases/download/$tag/$it"}"""
    } ?: ""}]}
    """.trimIndent()

    private val json = "[" + listOf(
        entry("v0.47.0", prerelease = true),
        entry("v0.46.0", prerelease = false),
        entry("v0.45.0", prerelease = false),
        entry("v0.48.0", prerelease = true, draft = true),
        entry("v0.44.0", prerelease = false, apk = null),
        entry("nightly", prerelease = true),
    ).joinToString(",") + "]"

    @Test
    fun `parse keeps published releases with an apk, newest first`() {
        val releases = Releases.parse(json)
        assertEquals(listOf("0.47.0", "0.46.0", "0.45.0"), releases.map { it.version })
        assertTrue(releases.first().trial)
        assertEquals(47_000_000, releases.first().apkBytes)
        assertTrue(Releases.parse("pas du json").isEmpty())
    }

    @Test
    fun `stable takes stable only, trial takes both`() {
        val releases = Releases.parse(json)
        assertEquals("0.46.0", Releases.newest(releases, UpdateChannel.STABLE, "0.45.0")?.version)
        assertEquals("0.47.0", Releases.newest(releases, UpdateChannel.TRIAL, "0.45.0")?.version)
        assertNull(Releases.newest(releases, UpdateChannel.STABLE, "0.46.0-debug"))
    }

    @Test
    fun `previous stable for going back`() {
        val releases = Releases.parse(json)
        assertEquals("0.45.0", Releases.previous(releases, "0.46.0")?.version)
        assertEquals("0.46.0", Releases.previous(releases, "0.47.0")?.version)
        assertNull(Releases.previous(releases, "0.45.0"))
    }
}
