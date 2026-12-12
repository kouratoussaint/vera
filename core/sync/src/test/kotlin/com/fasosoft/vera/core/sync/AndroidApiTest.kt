package com.fasosoft.vera.core.sync

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * v0.71.1 : les modules en Kotlin pur tournent aussi sous Android 8.1 (API 27, l'autoradio), mais
 * sont compilés et testés avec un JDK récent : un appel Java apparu après Android 8.1 passe les tests
 * et plante sur l'autoradio (`URLEncoder.encode(String, Charset)` à « Associer un téléphone »).
 * Ce test refuse ces appels dans les sources des modules sans Android.
 */
class AndroidApiTest {
    private val forbidden = listOf(
        Regex("""URL(En|De)coder\.(en|de)code\([^)]*Charsets?\b""") to "URLEncoder/URLDecoder avec un Charset (API 33)",
        Regex("""\.readAllBytes\(""") to "InputStream.readAllBytes (API 33)",
        Regex("""\.readNBytes\(""") to "InputStream.readNBytes (API 33)",
        Regex("""\.transferTo\(""") to "InputStream.transferTo (API 33)",
        Regex("""\bHexFormat\b""") to "HexFormat (API 34)",
        Regex("""\b(List|Set|Map)\.of\(""") to "List.of / Set.of / Map.of (API 30)",
    )

    @Test
    fun `aucun appel Java plus recent qu'Android 8_1 dans les modules sans Android`() {
        val root = File("../..")
        val modules = listOf("core/sync", "core/support", "core/nlu", "feature/assistant", "feature/followup") +
            listOf("feature/greeting", "feature/launcher", "feature/obd", "feature/speed")
        val found = modules.flatMap { module ->
            File(root, "$module/src/main").walkTopDown().filter { it.extension == "kt" }.flatMap { file ->
                file.readLines().withIndex().flatMap { (index, line) ->
                    forbidden.filter { (pattern, _) -> pattern.containsMatchIn(line) }
                        .map { (_, what) -> "$module/${file.name}:${index + 1} $what" }
                }
            }.toList()
        }
        assertEquals(emptyList<String>(), found)
    }
}
