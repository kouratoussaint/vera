package com.fasosoft.vera.mobile.remote

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Réponse HTTP : code et corps (texte ou octets). */
internal class HttpReply(val code: Int, val bytes: ByteArray) {
    val text: String get() = String(bytes, Charsets.UTF_8)
    val ok: Boolean get() = code in OK_RANGE

    private companion object {
        val OK_RANGE = 200..299
    }
}

/**
 * Requêtes vers Google seulement (lot M4), en HTTPS, hors du fil principal. Le téléphone ne parle à
 * aucun autre serveur : adresses de [com.fasosoft.vera.core.support.GoogleAuth] et
 * [com.fasosoft.vera.core.support.GoogleDrive].
 */
internal object Http {
    private const val TIMEOUT_MS = 20_000
    private val ALLOWED = setOf("oauth2.googleapis.com", "www.googleapis.com")

    fun postForm(url: String, form: String): HttpReply =
        call(url, "POST", "application/x-www-form-urlencoded", form.toByteArray(Charsets.UTF_8), null)

    fun get(url: String, token: String): HttpReply = call(url, "GET", null, null, token)

    private fun call(url: String, method: String, type: String?, body: ByteArray?, token: String?): HttpReply {
        val address = URL(url)
        if (address.protocol != "https" || address.host !in ALLOWED) throw IOException("Adresse refusée")
        val connection = address.openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", type)
                connection.outputStream.use { it.write(body) }
            }
            val code = connection.responseCode
            val stream = if (code >=
                HttpURLConnection.HTTP_BAD_REQUEST
            ) {
                connection.errorStream
            } else {
                connection.inputStream
            }
            HttpReply(code, stream?.use { it.readBytes() } ?: ByteArray(0))
        } finally {
            connection.disconnect()
        }
    }
}
