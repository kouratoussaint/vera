package com.fasosoft.vera.support

import android.content.Context
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.OnlinePolicy
import com.fasosoft.vera.data.VeraPreferences
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Le seul passage de Vera vers internet (v0.46). Rien ne part si le conducteur n'a pas autorisé
 * internet ; ensuite, chaque adresse — et chaque redirection — doit passer [OnlinePolicy]
 * (HTTPS, services nommés). Aucune donnée personnelle n'est envoyée ; le journal ne note que
 * le service joint et le résultat.
 */
object Online {
    private const val CONNECT_MS = 15_000
    private const val READ_MS = 30_000
    private const val MAX_REDIRECTS = 5
    private const val MAX_TEXT_BYTES = 1L * 1024 * 1024
    private const val BUFFER = 64 * 1024
    private const val HTTP_OK = 200
    private const val REDIRECT_FIRST = 300
    private const val REDIRECT_LAST = 399
    private val HTTP_REDIRECT = REDIRECT_FIRST..REDIRECT_LAST

    fun allowed(context: Context): Boolean = VeraPreferences(context).internetAllowed

    /** Texte d'une réponse (1 Mo au plus), `null` si refusé ou en échec. */
    suspend fun text(context: Context, url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            open(context, url) { connection ->
                connection.inputStream.use { input -> String(readCapped(input, MAX_TEXT_BYTES), Charsets.UTF_8) }
            }
        }.onFailure { failed(url, it) }.getOrNull()
    }

    /**
     * Télécharge [url] dans [target] ([maxBytes] au plus) ; [progress] reçoit la part reçue de 0 à 1.
     * Vrai si le fichier est complet.
     */
    suspend fun download(
        context: Context,
        url: String,
        target: File,
        maxBytes: Long,
        progress: (Float) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            open(context, url) { connection ->
                val total = connection.contentLengthLong.takeIf { it in 1..maxBytes }
                    ?: throw IOException("taille inattendue")
                target.parentFile?.mkdirs()
                connection.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER)
                        var received = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            received += read
                            if (received > maxBytes) throw IOException("trop gros")
                            output.write(buffer, 0, read)
                            progress(received.toFloat() / total)
                        }
                        received == total
                    }
                }
            }
        }.onFailure {
            target.delete()
            failed(url, it)
        }.getOrDefault(false)
    }

    /** Ouvre [url] en suivant les redirections une à une, chacune contrôlée. */
    private fun <T> open(context: Context, url: String, read: (HttpURLConnection) -> T): T {
        val internet = allowed(context)
        var current = url
        repeat(MAX_REDIRECTS + 1) {
            check(OnlinePolicy.allows(current, internet)) { "refusé" }
            val connection = connect(current)
            try {
                val code = connection.responseCode
                if (code !in HTTP_REDIRECT) {
                    check(code == HTTP_OK) { "réponse $code" }
                    DiagnosticLog.info(Area.MAJ, "Internet : ${host(url)} joint")
                    return read(connection)
                }
                current = URI(current).resolve(connection.getHeaderField("Location").orEmpty()).toString()
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("trop de redirections")
    }

    private fun connect(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = CONNECT_MS
        readTimeout = READ_MS
        setRequestProperty("User-Agent", "Vera/${BuildConfig.VERSION_NAME}")
        setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream")
    }

    /** Lit au plus [max] octets ; au-delà, la réponse est refusée. */
    private fun readCapped(input: InputStream, max: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (out.size() + read > max) throw IOException("réponse trop longue")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun failed(url: String, error: Throwable) = DiagnosticLog.warn(
        Area.MAJ,
        "Internet : ${host(url)} injoignable (${error.message ?: error.javaClass.simpleName})",
    )

    private fun host(url: String): String = runCatching { URI(url).host }.getOrNull() ?: "adresse illisible"
}
