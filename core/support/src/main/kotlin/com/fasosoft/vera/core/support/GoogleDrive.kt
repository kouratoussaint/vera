package com.fasosoft.vera.core.support

import java.net.URLEncoder
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Code à taper sur le téléphone pour relier Google Drive (flux des appareils à saisie limitée). */
data class DeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUrl: String,
    val expiresInSeconds: Int,
    val intervalSeconds: Int,
)

/** Réponse de Google pendant l'attente du code, puis jeton. */
sealed interface TokenResult {
    data class Granted(val accessToken: String, val refreshToken: String?, val expiresInSeconds: Int) : TokenResult
    data object Pending : TokenResult
    data object SlowDown : TokenResult
    data object Denied : TokenResult
    data object Expired : TokenResult
    data object Failed : TokenResult
}

/** Une sauvegarde de Vera sur Google Drive. */
data class DriveFile(val id: String, val name: String, val bytes: Long, val modified: String)

/** Connexion à Google (v0.47) : code à taper sur le téléphone, puis jetons. */
object GoogleAuth {
    const val DEVICE_CODE_URL = "https://oauth2.googleapis.com/device/code"
    const val TOKEN_URL = "https://oauth2.googleapis.com/token"
    const val REVOKE_URL = "https://oauth2.googleapis.com/revoke"
    const val SCOPE = "https://www.googleapis.com/auth/drive.file"
    const val DEVICE_GRANT = "urn:ietf:params:oauth:grant-type:device_code"

    private const val MIN_INTERVAL = 5
    private const val MAX_CODE_LENGTH = 32
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class DeviceJson(
        @SerialName("device_code") val deviceCode: String = "",
        @SerialName("user_code") val userCode: String = "",
        @SerialName("verification_url") val verificationUrl: String = "",
        @SerialName("expires_in") val expiresIn: Int = 0,
        val interval: Int = MIN_INTERVAL,
    )

    @Serializable
    private data class TokenJson(
        @SerialName("access_token") val accessToken: String? = null,
        @SerialName("refresh_token") val refreshToken: String? = null,
        @SerialName("expires_in") val expiresIn: Int = 0,
        val error: String? = null,
    )

    /** Corps de la demande de code. */
    fun deviceCodeForm(clientId: String): String = form("client_id" to clientId, "scope" to SCOPE)

    /** Corps de l'attente du code. */
    fun pollForm(clientId: String, clientSecret: String, deviceCode: String): String = form(
        "client_id" to clientId,
        "client_secret" to clientSecret,
        "device_code" to deviceCode,
        "grant_type" to DEVICE_GRANT,
    )

    /** Corps du renouvellement du jeton d'accès. */
    fun refreshForm(clientId: String, clientSecret: String, refreshToken: String): String = form(
        "client_id" to clientId,
        "client_secret" to clientSecret,
        "refresh_token" to refreshToken,
        "grant_type" to "refresh_token",
    )

    /** Corps de la révocation (déconnexion). */
    fun revokeForm(token: String): String = form("token" to token)

    fun parseDeviceCode(text: String): DeviceCode? = runCatching { json.decodeFromString<DeviceJson>(text) }
        .getOrNull()
        ?.takeIf { it.deviceCode.isNotBlank() && it.userCode.length in 1..MAX_CODE_LENGTH }
        ?.takeIf { it.verificationUrl.startsWith("https://") }
        ?.let {
            DeviceCode(it.deviceCode, it.userCode, it.verificationUrl, it.expiresIn, maxOf(it.interval, MIN_INTERVAL))
        }

    fun parseToken(text: String?): TokenResult {
        val token = text?.let { runCatching { json.decodeFromString<TokenJson>(it) }.getOrNull() }
            ?: return TokenResult.Failed
        return when {
            !token.accessToken.isNullOrBlank() -> TokenResult.Granted(
                token.accessToken,
                token.refreshToken,
                token.expiresIn,
            )
            else -> when (token.error) {
                "authorization_pending" -> TokenResult.Pending
                "slow_down" -> TokenResult.SlowDown
                "access_denied" -> TokenResult.Denied
                "expired_token" -> TokenResult.Expired
                else -> TokenResult.Failed
            }
        }
    }

    private fun form(vararg fields: Pair<String, String>): String =
        fields.joinToString("&") { (key, value) -> "${urlEncode(key)}=${urlEncode(value)}" }
}

/**
 * Sauvegarde sur Google Drive (v0.47) : adresses, requêtes et lecture des réponses, sans réseau.
 * Portée `drive.file` : Vera ne voit que les fichiers qu'elle a elle-même créés.
 */
object GoogleDrive {
    const val FILES_URL = "https://www.googleapis.com/drive/v3/files"
    const val UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name"

    /** Sauvegardes gardées sur Drive, comme sur la clé. */
    const val KEEP = 7

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class FileJson(
        val id: String = "",
        val name: String = "",
        val size: String? = null,
        val modifiedTime: String = "",
    )

    @Serializable
    private data class ListJson(val files: List<FileJson> = emptyList())

    /** Adresse de la liste des sauvegardes de Vera, les plus récentes d'abord. */
    fun listUrl(): String {
        val query = "name contains 'vera-sauvegarde-' and trashed = false"
        return "$FILES_URL?q=${urlEncode(query)}&orderBy=${urlEncode("modifiedTime desc")}" +
            "&fields=${urlEncode("files(id,name,size,modifiedTime)")}&pageSize=50"
    }

    fun parseFiles(text: String?): List<DriveFile>? = text
        ?.let { runCatching { json.decodeFromString<ListJson>(it) }.getOrNull() }
        ?.files
        ?.filter { it.id.isNotBlank() && BackupFiles.isBackup(it.name) }
        ?.map { DriveFile(it.id, it.name, it.size?.toLongOrNull() ?: 0L, it.modifiedTime) }

    /** Sauvegardes en trop sur Drive, à effacer. */
    fun outdated(files: List<DriveFile>, keep: Int = KEEP): List<DriveFile> {
        val old = BackupFiles.outdated(files.map { it.name }, keep).toSet()
        return files.filter { it.name in old }
    }

    fun fileUrl(id: String): String = "$FILES_URL/${urlEncode(id)}"

    fun downloadUrl(id: String): String = "${fileUrl(id)}?alt=media"

    /** Envoi d'un fichier : partie JSON (nom), puis partie binaire ; renvoie le type et le corps. */
    fun multipart(name: String, content: ByteArray, boundary: String): Pair<String, ByteArray> {
        val head = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" +
            "{\"name\":\"${name.replace("\"", "")}\"}\r\n" +
            "--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n"
        val tail = "\r\n--$boundary--\r\n"
        return "multipart/related; boundary=$boundary" to (head.toByteArray() + content + tail.toByteArray())
    }
}

/** Encodage d'adresse et de formulaire ; espaces en `%20`. */
internal fun urlEncode(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
