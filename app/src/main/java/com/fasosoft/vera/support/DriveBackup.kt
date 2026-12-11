package com.fasosoft.vera.support

import android.content.Context
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.BackupFiles
import com.fasosoft.vera.core.support.DeviceCode
import com.fasosoft.vera.core.support.DriveFile
import com.fasosoft.vera.core.support.GoogleAuth
import com.fasosoft.vera.core.support.GoogleDrive
import com.fasosoft.vera.core.support.TokenResult
import java.io.File
import java.time.LocalDate
import java.util.UUID

/** Issue d'un envoi sur Google Drive. */
enum class DriveResult { DONE, NOT_CONFIGURED, NO_INTERNET, NOT_CONNECTED, NO_PASSWORD, FAILED }

/**
 * Sauvegarde sur Google Drive (v0.47, choix du porteur). La sauvegarde envoyée est la même que sur
 * la clé : déjà chiffrée par le mot de passe du conducteur ; Google ne voit qu'un fichier illisible.
 * Connexion par un code tapé sur le téléphone ; portée `drive.file` (Vera ne voit que ses fichiers).
 */
object DriveBackup {
    private const val FORM = "application/x-www-form-urlencoded"
    private const val EVERY_MS = 20 * 60 * 60 * 1_000L
    private const val MAX_BACKUP_BYTES = 100L * 1024 * 1024

    /** Jeton d'accès en mémoire seulement, avec son heure d'expiration. */
    private var access: Pair<String, Long>? = null

    /** L'identifiant Google de cette version (secret de la CI) ; vide dans une version de test locale. */
    fun configured(): Boolean = BuildConfig.GOOGLE_CLIENT_ID.isNotBlank()

    suspend fun requestCode(context: Context): DeviceCode? = Online.send(
        context,
        OnlineRequest(
            GoogleAuth.DEVICE_CODE_URL,
            "POST",
            body = GoogleAuth.deviceCodeForm(BuildConfig.GOOGLE_CLIENT_ID).toByteArray(),
            contentType = FORM,
        ),
    )?.takeIf { it.ok }?.text?.let(GoogleAuth::parseDeviceCode)

    /** Une attente du code ; garde le jeton de renouvellement quand le conducteur a accepté. */
    suspend fun poll(context: Context, code: DeviceCode): TokenResult {
        val form = GoogleAuth.pollForm(BuildConfig.GOOGLE_CLIENT_ID, BuildConfig.GOOGLE_CLIENT_SECRET, code.deviceCode)
        val result = GoogleAuth.parseToken(
            Online.send(
                context,
                OnlineRequest(GoogleAuth.TOKEN_URL, "POST", body = form.toByteArray(), contentType = FORM),
            )?.text,
        )
        if (result is TokenResult.Granted) {
            result.refreshToken?.let { DriveTokens.save(context, it) }
            access = result.accessToken to expiry(result.expiresInSeconds)
            DiagnosticLog.info(Area.APP, "Google Drive : relié")
        }
        return result
    }

    /** Envoie la sauvegarde du jour, puis efface les plus anciennes (7 gardées). */
    suspend fun upload(context: Context): DriveResult {
        val blocked = blocker(context)
        val token = if (blocked == null) accessToken(context) else null
        val data = token?.let { Backups.bytes(context) }
        return when {
            blocked != null -> blocked
            token == null -> DriveResult.NOT_CONNECTED
            data == null -> DriveResult.NO_PASSWORD
            else -> send(context, token, data)
        }
    }

    private suspend fun send(context: Context, token: String, data: ByteArray): DriveResult {
        val (type, body) = GoogleDrive.multipart(BackupFiles.name(LocalDate.now()), data, "vera-${UUID.randomUUID()}")
        val sent = Online.send(context, OnlineRequest(GoogleDrive.UPLOAD_URL, "POST", bearer(token), body, type))
        if (sent?.ok != true) return DriveResult.FAILED
        DriveTokens.markUploaded(context)
        DiagnosticLog.info(Area.APP, "Google Drive : sauvegarde envoyée")
        list(context)?.let { files ->
            GoogleDrive.outdated(files).forEach {
                Online.send(context, OnlineRequest(GoogleDrive.fileUrl(it.id), "DELETE", bearer(token)))
            }
        }
        return DriveResult.DONE
    }

    /** Envoi automatique une fois par jour, si internet est autorisé et Drive relié. */
    suspend fun autoIfDue(context: Context) {
        if (!configured() || !Online.allowed(context) || !DriveTokens.connected(context)) return
        val last = DriveTokens.lastUpload(context)?.toEpochMilli() ?: 0L
        if (System.currentTimeMillis() - last >= EVERY_MS) upload(context)
    }

    /** Sauvegardes de Vera sur Drive, les plus récentes d'abord ; `null` si Drive est injoignable. */
    suspend fun list(context: Context): List<DriveFile>? {
        val token = accessToken(context) ?: return null
        return GoogleDrive.parseFiles(Online.text(context, GoogleDrive.listUrl(), bearer(token)))
    }

    /** Télécharge une sauvegarde dans le cache, pour la restaurer avec le mot de passe. */
    suspend fun download(context: Context, file: DriveFile): File? {
        val token = accessToken(context) ?: return null
        val target = File(File(context.cacheDir, "drive").apply { mkdirs() }, file.name)
        return target.takeIf {
            Online.download(
                context,
                OnlineRequest(GoogleDrive.downloadUrl(file.id), headers = bearer(token)),
                it,
                MAX_BACKUP_BYTES,
            ) {
            }
        }
    }

    /** Déconnexion : le jeton est révoqué chez Google (si possible) et effacé de l'autoradio. */
    suspend fun disconnect(context: Context) {
        DriveTokens.refreshToken(context)?.let { token ->
            Online.send(
                context,
                OnlineRequest(
                    GoogleAuth.REVOKE_URL,
                    "POST",
                    body = GoogleAuth.revokeForm(token).toByteArray(),
                    contentType = FORM,
                ),
            )
        }
        DriveTokens.clear(context)
        access = null
        DiagnosticLog.info(Area.APP, "Google Drive : délié")
    }

    private suspend fun accessToken(context: Context): String? {
        val cached = access?.takeIf { it.second > System.currentTimeMillis() }?.first
        val granted = if (cached == null) refreshGrant(context) else null
        granted?.let { access = it.accessToken to expiry(it.expiresInSeconds) }
        return cached ?: granted?.accessToken
    }
}

/** Raison de ne pas envoyer : version sans identifiant Google, ou internet coupé. */
private fun blocker(context: Context): DriveResult? = when {
    !DriveBackup.configured() -> DriveResult.NOT_CONFIGURED
    !Online.allowed(context) -> DriveResult.NO_INTERNET
    else -> null
}

/** Nouveau jeton d'accès à partir du jeton de renouvellement gardé. */
private suspend fun refreshGrant(context: Context): TokenResult.Granted? {
    val refresh = DriveTokens.refreshToken(context) ?: return null
    val form = GoogleAuth.refreshForm(BuildConfig.GOOGLE_CLIENT_ID, BuildConfig.GOOGLE_CLIENT_SECRET, refresh)
    val reply = Online.send(
        context,
        OnlineRequest(
            GoogleAuth.TOKEN_URL,
            "POST",
            body = form.toByteArray(),
            contentType = "application/x-www-form-urlencoded",
        ),
    )
    return GoogleAuth.parseToken(reply?.text) as? TokenResult.Granted
}

private fun bearer(token: String) = mapOf("Authorization" to "Bearer $token")

private const val EARLY_S = 60
private const val MS = 1_000L

/** Le jeton d'accès est renouvelé une minute avant son expiration. */
private fun expiry(seconds: Int) = System.currentTimeMillis() + (seconds - EARLY_S).coerceAtLeast(0) * MS
