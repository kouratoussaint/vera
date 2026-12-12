package com.fasosoft.vera.ui

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.LayoutSpeedAlertBinding
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.service.LiveSpeed
import com.fasosoft.vera.service.VeraState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Écran « Ralentis » (v0.20) : plein écran au cadre rouge, vitesse en très grand, limite et profil,
 * phrase de Vera, « Changer de profil ». Visible tant que l'alerte de vitesse est en cours.
 */
class SpeedAlertScreen(private val binding: LayoutSpeedAlertBinding) {
    private val phrases by lazy { SpeedPhrases.loadFrench() }

    /** v0.66 : le triangle et le halo pulsent tant que l'alerte est visible (sauf animations coupées). */
    private val pulse = AlertPulse(binding.alertIcon, binding.alertGlow)

    init {
        binding.alertChangeProfile.setOnClickListener { VeraState.updateSpeedSettings(SpeedSettings::withNextProfile) }
    }

    fun render(live: LiveSpeed, settings: SpeedSettings) {
        val speed = live.speedKmh
        val visible = live.alerting && settings.enabled && speed != null
        Motion.alert(binding.root, visible)
        pulse.run(visible)
        if (!visible) return
        val profile = settings.activeProfile
        val context = binding.root.context
        binding.alertSpeed.text = speed.toString()
        binding.alertLimit.text = context.getString(R.string.alert_limit, profile.limitKmh, profile.name)
        binding.alertQuote.text = context.getString(R.string.alert_quote, phrases.alert(speed, profile.limitKmh))
    }
}

/** v0.66 : battement du triangle et halo du cadre, partagés par l'écran et le bandeau (v0.67). */
class AlertPulse(private val icon: View, private val glow: View) {
    private var animation: AnimatorSet? = null

    fun run(on: Boolean) {
        if (!on || !Motion.enabled()) {
            animation?.cancel()
            animation = null
            icon.scaleX = 1f
            icon.scaleY = 1f
            glow.alpha = 0f
            return
        }
        if (animation != null) return
        fun loop(animator: ObjectAnimator) = animator.apply {
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
        }
        animation = AnimatorSet().apply {
            playTogether(
                loop(ObjectAnimator.ofFloat(icon, View.SCALE_X, 1f, ICON_SCALE)),
                loop(ObjectAnimator.ofFloat(icon, View.SCALE_Y, 1f, ICON_SCALE)),
                loop(ObjectAnimator.ofFloat(glow, View.ALPHA, 0f, GLOW_ALPHA)),
            )
            duration = PULSE_MS
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    private companion object {
        const val PULSE_MS = 550L
        const val ICON_SCALE = 1.22f
        const val GLOW_ALPHA = 0.85f
    }
}

/**
 * v0.65 : l'écran « Ralentis » par-dessus tous les écrans de Vera, et plus seulement l'accueil
 * (qui a le sien, [com.fasosoft.vera.ui.home.HomeOverlays]). Il passe devant l'écran de conduite ;
 * le bouton « Arrête de parler » reste au-dessus.
 */
internal object SpeedAlertOverlay {
    fun attach(activity: VeraActivity) {
        val binding = LayoutSpeedAlertBinding.inflate(activity.layoutInflater)
        activity.addContentView(
            binding.root,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
        )
        val screen = SpeedAlertScreen(binding)
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(VeraState.speed, VeraState.speedSettings, ::Pair).collect { (live, settings) ->
                    screen.render(live, settings)
                }
            }
        }
    }
}
