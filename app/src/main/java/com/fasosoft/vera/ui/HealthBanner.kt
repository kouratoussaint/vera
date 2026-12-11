package com.fasosoft.vera.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.device.Autoradio
import com.fasosoft.vera.device.SyuToolkit
import com.fasosoft.vera.service.GpsStatus
import com.fasosoft.vera.service.MicrophonePermission
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Mode dégradé visible (v0.40) : sur l'accueil et le lanceur, une pastille discrète en haut dit
 * ce qui manque (voix, micro, GPS, boîtier OBD, service de l'autoradio) au lieu d'un silence. Elle
 * attend la fin du démarrage et deux constats de suite ; un appui ouvre le journal.
 */
internal object HealthBanner {
    private const val CHECK_MS = 5_000L
    private const val STARTUP_GRACE_MS = 45_000L

    fun attach(activity: VeraActivity) {
        val banner = activity.layoutInflater.inflate(R.layout.view_health, null) as TextView
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL,
        ).apply { topMargin = activity.resources.getDimensionPixelSize(R.dimen.health_top) }
        activity.addContentView(banner, params)
        banner.visibility = View.GONE
        banner.setOnClickListener { activity.startActivity(Intent(activity, DiagnosticActivity::class.java)) }
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var previous = emptyList<Int>()
                while (true) {
                    val now = issues(activity)
                    // Deux constats de suite, et pas pendant le démarrage : les états changent vite
                    val shown = now.filter { it in previous }.takeIf { pastStartup() }.orEmpty()
                    banner.visibility = if (shown.isEmpty()) View.GONE else View.VISIBLE
                    banner.text = activity.getString(R.string.health_prefix) + " " +
                        shown.joinToString(", ") { activity.getString(it) }
                    previous = now
                    delay(CHECK_MS)
                }
            }
        }
    }

    @StringRes
    private fun issues(context: Context): List<Int> {
        val preferences = VeraPreferences(context)
        val voice = VeraState.voice.value
        val obd = VeraState.obd.value.status
        return listOfNotNull(
            R.string.health_voice.takeIf { voice != VoiceStatus.READY && voice != VoiceStatus.STARTING },
            R.string.health_microphone.takeIf { preferences.wakeWordEnabled && !MicrophonePermission.granted(context) },
            R.string.health_gps.takeIf {
                VeraState.speed.value.gps in setOf(GpsStatus.NO_PERMISSION, GpsStatus.DISABLED)
            },
            R.string.health_obd.takeIf {
                preferences.obdEnabled && obd in setOf(ObdStatus.UNREACHABLE, ObdStatus.NO_PERMISSION, ObdStatus.NO_CAR)
            },
            R.string.health_unit.takeIf { unitPresent(context) && !Autoradio.current.available },
        )
    }

    private fun unitPresent(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(SyuToolkit.PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun pastStartup() = SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime() > STARTUP_GRACE_MS
}
