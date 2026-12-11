package com.fasosoft.vera.support

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.View
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.Releases
import com.fasosoft.vera.core.support.RemoteRelease
import com.fasosoft.vera.core.support.UpdateChannel
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityUpdateBinding
import com.fasosoft.vera.ui.SystemScreens
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.stateColor
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** v0.46 : mises à jour publiées sur GitHub, lues et téléchargées par [Online]. */
object OnlineUpdates {
    private const val DAY_MS = 24L * 60 * 60 * 1000

    suspend fun releases(context: Context): List<RemoteRelease>? =
        Online.text(context, Releases.API)?.let(Releases::parse)

    /** Cherche une version plus récente du canal choisi et la note pour les Réglages. */
    suspend fun check(context: Context): RemoteRelease? {
        val preferences = VeraPreferences(context)
        val found = releases(context)?.let { Releases.newest(it, preferences.updateChannel, BuildConfig.VERSION_NAME) }
        preferences.lastUpdateCheck = System.currentTimeMillis()
        preferences.availableVersion = found?.version
        found?.let { DiagnosticLog.info(Area.MAJ, "Mise à jour disponible par internet : ${it.version}") }
        return found
    }

    /** Une fois par jour au plus, si internet est autorisé. */
    fun daily(context: Context, scope: CoroutineScope) {
        val preferences = VeraPreferences(context)
        if (!preferences.internetAllowed) return
        if (System.currentTimeMillis() - preferences.lastUpdateCheck < DAY_MS) return
        scope.launch { check(context) }
    }

    /** Télécharge l'APK de [release] dans le cache de Vera. */
    suspend fun download(context: Context, release: RemoteRelease, progress: (Float) -> Unit): File? {
        val dir = File(context.cacheDir, "maj").apply { mkdirs() }
        dir.listFiles()?.forEach(File::delete)
        val target = File(dir, "vera-${release.version}.apk")
        return target.takeIf {
            Online.download(context, OnlineRequest(release.apkUrl), it, Releases.MAX_APK_BYTES, progress)
        }
    }
}

/**
 * Panneau « Par internet » de l'écran Mise à jour (v0.46) : chercher, télécharger puis passer la
 * même vérification que pour une clé USB (Vera, même signature, plus récente) ; ou préparer le
 * retour à la version stable précédente.
 */
internal class OnlineUpdatePanel(
    private val activity: VeraActivity,
    private val binding: ActivityUpdateBinding,
    private val verify: (File) -> Unit,
) {
    private val preferences = VeraPreferences(activity)
    private var releases: List<RemoteRelease> = emptyList()

    fun render() {
        binding.onlineBack.visibility = View.GONE
        if (!preferences.internetAllowed) {
            status(activity.getString(R.string.online_off), R.attr.veraTextSecondary)
            action(R.string.online_settings) { activity.startActivity(Intent(activity, InternetActivity::class.java)) }
            return
        }
        val channel = activity.getString(
            if (preferences.updateChannel ==
                UpdateChannel.TRIAL
            ) {
                R.string.internet_channel_trial
            } else {
                R.string.internet_channel_stable
            },
        )
        status(activity.getString(R.string.online_ready, channel), R.attr.veraTextSecondary)
        action(R.string.online_check, ::check)
    }

    private fun check() = activity.lifecycleScope.launch {
        status(activity.getString(R.string.online_checking), R.attr.veraTextSecondary)
        val list = OnlineUpdates.releases(activity)
        if (list == null) {
            status(activity.getString(R.string.online_unreachable), R.attr.veraWarning)
            return@launch
        }
        releases = list
        val found = OnlineUpdates.check(activity)
        Releases.previous(list, BuildConfig.VERSION_NAME)?.let { old ->
            binding.onlineBack.visibility = View.VISIBLE
            binding.onlineBack.setOnClickListener { goBack(old) }
        }
        if (found == null) {
            status(activity.getString(R.string.online_up_to_date, BuildConfig.VERSION_NAME), R.attr.veraPositive)
            return@launch
        }
        status(
            activity.getString(R.string.online_found, found.version, megabytes(found.apkBytes)),
            R.attr.veraPositive,
        )
        action(R.string.online_get) { get(found) }
    }

    private fun get(release: RemoteRelease) = activity.lifecycleScope.launch {
        binding.onlineMain.isEnabled = false
        val file = OnlineUpdates.download(activity, release) { part ->
            activity.runOnUiThread {
                status(
                    activity.getString(R.string.online_downloading, (part * PERCENT).roundToInt()),
                    R.attr.veraTextSecondary,
                )
            }
        }
        binding.onlineMain.isEnabled = true
        if (file ==
            null
        ) {
            status(activity.getString(R.string.online_download_failed), R.attr.veraWarning)
        } else {
            verify(file)
        }
    }

    /**
     * Android n'installe pas une version plus ancienne par-dessus : Vera télécharge l'ancienne
     * version sur la clé, puis explique les étapes (sauvegarde, désinstallation, installation,
     * restauration).
     */
    private fun goBack(old: RemoteRelease) {
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.online_back_title, old.version))
            .setMessage(R.string.online_back_steps)
            .setPositiveButton(R.string.online_back_download) { _, _ -> downloadOld(old) }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }

    private fun downloadOld(old: RemoteRelease) = activity.lifecycleScope.launch {
        val file = OnlineUpdates.download(activity, old) { part ->
            activity.runOnUiThread {
                status(
                    activity.getString(R.string.online_downloading, (part * PERCENT).roundToInt()),
                    R.attr.veraTextSecondary,
                )
            }
        }
        val onKey = file?.let { withContext(Dispatchers.IO) { Sharing.toKey(activity, it) } }
        if (onKey == null) {
            status(activity.getString(R.string.online_back_no_key), R.attr.veraWarning)
            return@launch
        }
        status(activity.getString(R.string.online_back_ready, onKey.name), R.attr.veraPositive)
        action(R.string.online_back_uninstall) {
            SystemScreens.open(
                activity,
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", activity.packageName, null),
                ),
            )
        }
    }

    private fun status(text: String, color: Int) {
        binding.onlineStatus.text = text
        binding.onlineStatus.stateColor(color)
    }

    private fun action(text: Int, onClick: () -> Unit) {
        binding.onlineMain.setText(text)
        binding.onlineMain.setOnClickListener { onClick() }
    }

    private fun megabytes(bytes: Long) = (bytes / BYTES_PER_MB.toDouble()).roundToInt()

    private companion object {
        const val PERCENT = 100
        const val BYTES_PER_MB = 1024 * 1024
    }
}
