package com.fasosoft.vera.core.support

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Canal de mise à jour (v0.46) : stable (par défaut) ou essai (chaque lot dès sa fusion). */
enum class UpdateChannel { STABLE, TRIAL }

/** Une version publiée sur GitHub, avec son APK signé. */
data class RemoteRelease(
    val version: String,
    val trial: Boolean,
    val apkUrl: String,
    val apkBytes: Long,
    val notes: String,
)

/**
 * Versions publiées (v0.46) : lues dans la réponse de l'API GitHub
 * `repos/kouratoussaint/vera/releases`, puis choisies selon le canal.
 */
object Releases {
    const val API = "https://api.github.com/repos/kouratoussaint/vera/releases?per_page=20"

    /** Taille maximale d'un APK accepté au téléchargement (le modèle vocal en fait ~45 Mo). */
    const val MAX_APK_BYTES = 120L * 1024 * 1024

    private const val MAX_NOTES = 2_000
    private val json = Json { ignoreUnknownKeys = true }
    private val TAG = Regex("""^v(\d+\.\d+\.\d+)$""")

    @Serializable
    private data class Asset(
        val name: String = "",
        val size: Long = 0,
        @SerialName("browser_download_url") val url: String = "",
    )

    @Serializable
    private data class Entry(
        @SerialName("tag_name") val tag: String = "",
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val body: String? = null,
        val assets: List<Asset> = emptyList(),
    )

    /** Versions publiées, avec un APK de Vera ; brouillons et réponses illisibles ignorés. */
    fun parse(text: String): List<RemoteRelease> = runCatching { json.decodeFromString<List<Entry>>(text) }
        .getOrDefault(emptyList())
        .filter { !it.draft }
        .mapNotNull { entry ->
            val version = TAG.matchEntire(entry.tag)?.groupValues?.get(1) ?: return@mapNotNull null
            val apk = entry.assets.firstOrNull { it.name.startsWith("vera-") && it.name.endsWith(".apk") }
                ?.takeIf { it.size in 1..MAX_APK_BYTES && it.url.startsWith("https://") }
                ?: return@mapNotNull null
            RemoteRelease(version, entry.prerelease, apk.url, apk.size, entry.body.orEmpty().take(MAX_NOTES))
        }
        .sortedWith { a, b -> News.compareVersions(b.version, a.version) }

    /** Version la plus récente du canal, plus récente que [installed] ; le canal essai prend aussi les stables. */
    fun newest(releases: List<RemoteRelease>, channel: UpdateChannel, installed: String): RemoteRelease? =
        releases.filter { channel == UpdateChannel.TRIAL || !it.trial }
            .firstOrNull { News.compareVersions(it.version, installed) > 0 }

    /** Dernière version stable plus ancienne que [installed] : pour revenir en arrière. */
    fun previous(releases: List<RemoteRelease>, installed: String): RemoteRelease? =
        releases.firstOrNull { !it.trial && News.compareVersions(it.version, installed) < 0 }
}
