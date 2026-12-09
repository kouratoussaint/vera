package com.fasosoft.vera.support

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.fasosoft.vera.core.support.AppIdentity
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.UpdateDecision
import com.fasosoft.vera.core.support.UpdateRules
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Mise à jour par clé USB (F33) : copie l'APK choisi, vérifie qu'il s'agit bien de Vera, signée
 * par la même clé et plus récente, puis le confie à l'installateur d'Android.
 */
object UsbUpdater {
    /** Copie l'APK de la clé dans l'appli : Android doit pouvoir le relire pendant l'installation. */
    fun copy(context: Context, source: Uri): File? {
        val target = File(context.cacheDir, CANDIDATE_FILE)
        return try {
            context.contentResolver.openInputStream(source)?.use { input ->
                target.outputStream().use { input.copyTo(it) }
            } ?: return null
            target
        } catch (error: IOException) {
            DiagnosticLog.error(Area.MAJ, "Copie de l'APK impossible", error)
            null
        }
    }

    fun copy(source: File, context: Context): File? = try {
        source.copyTo(File(context.cacheDir, CANDIDATE_FILE), overwrite = true)
    } catch (error: IOException) {
        DiagnosticLog.error(Area.MAJ, "Copie de l'APK impossible", error)
        null
    }

    fun check(context: Context, apk: File): UpdateDecision {
        val pm = context.packageManager
        val installed = identity(pm.getPackageInfo(context.packageName, SIGNATURE_FLAGS))
        val candidate = pm.getPackageArchiveInfo(apk.path, SIGNATURE_FLAGS)?.let(::identity)
        val decision = UpdateRules.decide(checkNotNull(installed), candidate)
        DiagnosticLog.info(Area.MAJ, "APK ${candidate?.versionName ?: "illisible"} : $decision".take(LOG_MAX))
        return decision
    }

    /** Vrai si Vera peut installer des applis ; sinon, Android demande d'abord l'accord du conducteur. */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Lance l'installation ; Android affiche sa fenêtre de confirmation. */
    fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            apk.inputStream().use { input ->
                session.openWrite("vera.apk", 0, apk.length()).use { output ->
                    input.copyTo(output)
                    session.fsync(output)
                }
            }
            val intent = Intent(context, UpdateResultReceiver::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pending = PendingIntent.getBroadcast(context, sessionId, intent, flags)
            DiagnosticLog.info(Area.MAJ, "Installation lancée")
            session.commit(pending.intentSender)
        }
    }

    private fun identity(info: PackageInfo?): AppIdentity? {
        info ?: return null
        val certificates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        val digest = MessageDigest.getInstance("SHA-256")
        val signatures = certificates.orEmpty().map { UpdateRules.fingerprint(digest.digest(it.toByteArray())) }.toSet()

        @Suppress("DEPRECATION")
        val versionCode = if (Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.P
        ) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
        return AppIdentity(info.packageName, versionCode, info.versionName, signatures)
    }

    private const val CANDIDATE_FILE = "mise-a-jour.apk"
    private const val LOG_MAX = 300

    @Suppress("DEPRECATION")
    private val SIGNATURE_FLAGS =
        if (Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.P
        ) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
}
