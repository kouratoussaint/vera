package com.fasosoft.vera.service

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.WindowManager
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.LayoutSpeedAlertBannerBinding
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.ui.AlertPulse
import com.fasosoft.vera.ui.AppForeground
import com.fasosoft.vera.ui.DayNight
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * v0.67 : bandeau « Ralentis » par-dessus les autres applis (lecteur, radio, navigation) pendant une
 * alerte de vitesse, quand aucun écran de Vera n'est visible (ils ont le leur). Il faut l'autorisation
 * Android « Afficher par-dessus d'autres applis » ; sans elle, seul le son prévient. Le bandeau ne se
 * touche pas, pour ne rien bloquer en dessous.
 */
class AlertOverlay(private val context: Context, private val scope: CoroutineScope) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private var banner: LayoutSpeedAlertBannerBinding? = null
    private var pulse: AlertPulse? = null
    private var refused = false

    fun start() {
        scope.launch {
            combine(VeraState.speed, VeraState.speedSettings, ::Pair).collect { (live, settings) ->
                render(live, settings)
            }
        }
        // Un écran de Vera peut s'ouvrir ou se fermer sans que la vitesse change
        scope.launch {
            while (true) {
                delay(CHECK_MS)
                render(VeraState.speed.value, VeraState.speedSettings.value)
            }
        }
    }

    fun stop() = hide()

    private fun render(live: LiveSpeed, settings: SpeedSettings) {
        val speed = live.speedKmh
        val wanted = live.alerting && settings.enabled && speed != null && !AppForeground.visible
        if (!wanted) refused = false
        if (!wanted || !allowed(context)) {
            hide()
            return
        }
        val view = banner ?: show() ?: return
        val profile = settings.activeProfile
        view.bannerSpeed.text = speed.toString()
        view.bannerLimit.text = context.getString(R.string.alert_limit, profile.limitKmh, profile.name)
    }

    private fun show(): LayoutSpeedAlertBannerBinding? {
        if (refused) return null
        val theme = VeraPreferences(context).theme
        val themed = ContextThemeWrapper(context, if (DayNight.isDay.value) theme.dayStyle else theme.style)
        val view = LayoutSpeedAlertBannerBinding.inflate(LayoutInflater.from(themed))
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP }
        return try {
            windows.addView(view.root, params)
            banner = view
            pulse = AlertPulse(view.bannerIcon, view.bannerGlow).also { it.run(true) }
            DiagnosticLog.info(Area.VITESSE, "Alerte : bandeau par-dessus les autres applis")
            view
        } catch (e: WindowManager.BadTokenException) {
            refuse(e)
        } catch (e: SecurityException) {
            refuse(e)
        }
    }

    private fun refuse(e: Exception): LayoutSpeedAlertBannerBinding? {
        refused = true
        DiagnosticLog.warn(Area.VITESSE, "Alerte : bandeau refusé par Android (${e.javaClass.simpleName})")
        return null
    }

    private fun hide() {
        val view = banner ?: return
        pulse?.run(false)
        pulse = null
        banner = null
        runCatching { windows.removeView(view.root) }
    }

    companion object {
        private const val CHECK_MS = 1_000L

        /** Autorisation « Afficher par-dessus d'autres applis » accordée ? */
        fun allowed(context: Context): Boolean = Settings.canDrawOverlays(context)
    }
}
