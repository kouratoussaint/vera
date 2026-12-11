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

/** Requête vers internet (v0.47) : méthode, en-têtes, corps. */
class OnlineRequest(
    val url: String,
    val method: String = "GET",
    val headers: Map<String, String> = emptyMap(),
    val body: ByteArray? = null,
    val contentType: String? = null,
)

/** Réponse lue : code HTTP et texte (1 Mo au plus), même en cas d'erreur. */
class OnlineReply(val code: Int, val text: String) {
    val ok: Boolean get() = code in OK_CODES

    private companion object {
        val OK_CODES = 200..299
    }
}

/**
 * Le seul passage de Vera vers internet (v0.46). Rien ne part si le conducteur n'a pas autorisé
 * internet ; ensuite, chaque adresse — et chaque redirection — doit passer [OnlinePolicy]
 * (HTTPS, services nommés). Le journal ne note que le service joint et le résultat, jamais les
 * en-têtes (jetons) ni les corps.
 */
object Online {
    private const val CONNECT_MS = 15_000
    private const val READ_MS = 30_000
    private const val MAX_REDIRECTS = 5
    private const val MAX_TEXT_BYTES = 1L * 1024 * 1024
    private const val BUFFER = 64 * 1024
    private const val REDIRECT_FIRST = 300
    private const val REDIRECT_LAST = 399
    private val HTTP_REDIRECT = REDIRECT_FIRST..REDIRECT_LAST

    fun allowed(context: Context): Boolean = VeraPreferences(context).internetAllowed

    /** Texte d'une réponse réussie, `null` si refusé ou en échec. */
    suspend fun text(context: Context, url: String, headers: Map<String, String> = emptyMap()): String? =
        send(context, OnlineRequest(url, headers = headers))?.takeIf { it.ok }?.text

    /** v0.47 : requête complète ; la réponse est rendue aussi en cas d'erreur HTTP (jetons Google). */
    suspend fun send(context: Context, request: OnlineRequest): OnlineReply? = withContext(Dispatchers.IO) {
        runCatching {
            open(context, request) { connection, code ->
                val stream = if (code <
                    HttpURLConnection.HTTP_BAD_REQUEST
                ) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                OnlineReply(code, stream?.use { String(readCapped(it, MAX_TEXT_BYTES), Charsets.UTF_8) }.orEmpty())
            }
        }.onFailure { failed(request.url, it) }.getOrNull()
    }

    /**
     * Télécharge la réponse de [request] dans [target] ([maxBytes] au plus) ; [progress] reçoit la part reçue de 0 à 1.
     * Vrai si le fichier est complet.
     */
    suspend fun download(
        context: Context,
        request: OnlineRequest,
        target: File,
        maxBytes: Long,
        progress: (Float) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            open(context, request) { connection, code ->
                if (code != HttpURLConnection.HTTP_OK) throw IOException("réponse $code")
                val total = connection.contentLengthLong
                if (total > maxBytes) throw IOException("trop gros")
                target.parentFile?.mkdirs()
                val received = connection.inputStream.use { input -> copy(input, target, maxBytes, total, progress) }
                total < 0 || received == total
            }
        }.onFailure {
            target.delete()
            failed(request.url, it)
        }.getOrDefault(false)
    }

    /** Ouvre la requête en suivant les redirections une à une, chacune contrôlée. */
    private fun <T> open(context: Context, request: OnlineRequest, read: (HttpURLConnection, Int) -> T): T {
        val internet = allowed(context)
        var current = request.url
        repeat(MAX_REDIRECTS + 1) {
            check(OnlinePolicy.allows(current, internet)) { "refusé" }
            val connection = connect(current, request)
            try {
                val code = connection.responseCode
                if (code !in HTTP_REDIRECT) {
                    DiagnosticLog.info(Area.MAJ, "Internet : ${host(request.url)} joint ($code)")
                    return read(connection, code)
                }
                current = URI(current).resolve(connection.getHeaderField("Location").orEmpty()).toString()
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("trop de redirections")
    }

    private fun connect(url: String, request: OnlineRequest) = (URL(url).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = CONNECT_MS
        readTimeout = READ_MS
        requestMethod = request.method
        setRequestProperty("User-Agent", "Vera/${BuildConfig.VERSION_NAME}")
        // Les jetons ne suivent jamais une redirection vers un autre service
        if (url == request.url) request.headers.forEach { (name, value) -> setRequestProperty(name, value) }
        request.body?.takeIf { url == request.url }?.let { body ->
            doOutput = true
            request.contentType?.let { setRequestProperty("Content-Type", it) }
            setFixedLengthStreamingMode(body.size)
            outputStream.use { it.write(body) }
        }
    }

    private fun copy(input: InputStream, target: File, maxBytes: Long, total: Long, progress: (Float) -> Unit): Long =
        target.outputStream().use { output ->
            val buffer = ByteArray(BUFFER)
            var received = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                received += read
                if (received > maxBytes) throw IOException("trop gros")
                output.write(buffer, 0, read)
                if (total > 0) progress(received.toFloat() / total)
            }
            received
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
