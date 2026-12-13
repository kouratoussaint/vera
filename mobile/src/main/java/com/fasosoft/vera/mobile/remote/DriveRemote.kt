package com.fasosoft.vera.mobile.remote

import android.content.Context
import androidx.annotation.VisibleForTesting
import com.fasosoft.vera.core.support.DeviceCode
import com.fasosoft.vera.core.support.DriveFile
import com.fasosoft.vera.core.support.GoogleAuth
import com.fasosoft.vera.core.support.GoogleDrive
import com.fasosoft.vera.core.support.TokenResult
import com.fasosoft.vera.mobile.BuildConfig
import java.io.IOException

/**
 * Google Drive vu du téléphone (lot M4) : relier le compte par un code (google.com/device, comme
 * Vera), puis lister et télécharger les sauvegardes que Vera y a mises (portée `drive.file`). Tout
 * est bloquant : à appeler hors du fil principal.
 */
internal object DriveRemote {
    @VisibleForTesting
    internal var clientId = BuildConfig.GOOGLE_CLIENT_ID

    @VisibleForTesting
    internal var clientSecret = BuildConfig.GOOGLE_CLIENT_SECRET

    /** L'identifiant OAuth est-il dans cette version (fourni par la CI) ? */
    fun configured(): Boolean = clientId.isNotBlank() && clientSecret.isNotBlank()

    fun start(): DeviceCode? =
        GoogleAuth.parseDeviceCode(Http.postForm(GoogleAuth.DEVICE_CODE_URL, GoogleAuth.deviceCodeForm(clientId)).text)

    /** Une attente du code ; une fois accordé, le compte est gardé. */
    fun poll(context: Context, code: DeviceCode): TokenResult {
        val reply = Http.postForm(GoogleAuth.TOKEN_URL, GoogleAuth.pollForm(clientId, clientSecret, code.deviceCode))
        val result = GoogleAuth.parseToken(reply.text)
        if (result is TokenResult.Granted) {
            DriveAccount.granted(context, result.accessToken, result.refreshToken, result.expiresInSeconds, now())
        }
        return result
    }

    /** La sauvegarde de Vera la plus récente sur Drive, ou rien. */
    fun latest(context: Context): DriveFile? {
        val reply = Http.get(GoogleDrive.listUrl(), token(context))
        if (!reply.ok) throw IOException("Liste Drive : ${reply.code}")
        return GoogleDrive.parseFiles(reply.text)?.maxByOrNull { it.name }
    }

    fun download(context: Context, file: DriveFile): ByteArray {
        val reply = Http.get(GoogleDrive.downloadUrl(file.id), token(context))
        if (!reply.ok) throw IOException("Téléchargement Drive : ${reply.code}")
        return reply.bytes
    }

    /** Délie le compte : jeton révoqué chez Google (si possible), puis oublié sur le téléphone. */
    fun unlink(context: Context) {
        DriveAccount.refreshToken(context)?.let {
            runCatching { Http.postForm(GoogleAuth.REVOKE_URL, GoogleAuth.revokeForm(it)) }
        }
        DriveAccount.unlink(context)
    }

    /** Jeton d'accès valable, renouvelé si besoin. */
    private fun token(context: Context): String = DriveAccount.token(now()) ?: refresh(context)

    private fun refresh(context: Context): String {
        val refresh = DriveAccount.refreshToken(context) ?: throw IOException("Compte Google non relié")
        val reply = Http.postForm(GoogleAuth.TOKEN_URL, GoogleAuth.refreshForm(clientId, clientSecret, refresh))
        val result = GoogleAuth.parseToken(reply.text) as? TokenResult.Granted ?: throw IOException("Jeton refusé")
        DriveAccount.granted(context, result.accessToken, null, result.expiresInSeconds, now())
        return result.accessToken
    }

    private fun now() = System.currentTimeMillis()
}
