package com.fasosoft.vera.ui

import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.service.ConversationState
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Base des écrans de Vera : met l'écran à l'échelle des maquettes ([MockupScale]), applique le
 * thème choisi, dans sa variante de jour ou de nuit (F28),
 * avant de dessiner l'écran, et redessine l'écran dès que l'un ou l'autre change, y compris
 * pendant qu'il était en arrière-plan.
 */
abstract class VeraActivity : ComponentActivity() {
    private var appliedTheme: VeraTheme = VeraTheme.DEFAULT
    private var appliedDay = false
    private var appliedRefresh = 0

    /** v0.40 : vrai pour l'accueil et le lanceur, qui montrent ce qui manque (micro, GPS, OBD…). */
    protected open val showsHealth: Boolean = false

    /**
     * v0.43 : mode conduite par-dessus l'écran au-dessus de 10 km/h. Faux pour le lanceur (il a le
     * sien) et l'écran d'écoute (on parle à Vera en roulant).
     */
    protected open val showsDriving: Boolean = true

    /** v0.65 : faux pour l'accueil, qui montre l'alerte de vitesse dans ses propres calques. */
    protected open val showsSpeedAlert: Boolean = true

    /** v0.79 : réponse de Vera écrite en bas ; l'écran d'écoute a la sienne. */
    protected open val showsReplySubtitle: Boolean = true

    /** Faux pour l'écran qui teste la commande au volant : il reçoit la touche voix lui-même. */
    protected open val handlesVoiceKey: Boolean = true

    /** Maquettes à l'échelle de l'écran (1 px = 1 dp sur 1280 × 800), fenêtres de saisie comprises. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        MockupScale.override(newBase, VeraPreferences(newBase).textSize.scale)?.let(::applyOverrideConfiguration)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        DayNight.refresh(this)
        appliedTheme = VeraPreferences(this).theme
        appliedDay = DayNight.isDay.value
        appliedRefresh = VoiceScreens.refresh.value
        setTheme(if (appliedDay) appliedTheme.dayStyle else appliedTheme.style)
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) = AppForeground.onStart()

                override fun onStop(owner: LifecycleOwner) = AppForeground.onStop()
            },
        )
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                DayNight.refresh(this@VeraActivity)
                combine(
                    VeraState.theme,
                    DayNight.isDay,
                    VoiceScreens.refresh,
                    ::Triple,
                ).collect { (theme, day, refresh) ->
                    if (theme != appliedTheme || day != appliedDay || refresh != appliedRefresh) recreate()
                }
            }
        }
    }

    /** v0.27 : l'écran ouvert, pour « qu'est-ce que je peux dire ici ? ». */
    override fun onResume() {
        super.onResume()
        VoiceScreens.shown(this)
    }

    /** v0.18 : léger enfoncement à l'appui sur tout ce qui se touche, sur tous les écrans. */
    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        Motion.pressableTree(window.decorView)
        if (showsDriving) DrivingOverlay.attach(this)
        // v0.65 : l'écran « Ralentis » sur tous les écrans (l'accueil a le sien)
        if (showsSpeedAlert) SpeedAlertOverlay.attach(this)
        if (showsReplySubtitle) ReplySubtitle.attach(this)
        HushButton.attach(this)
        if (showsHealth) HealthBanner.attach(this)
        // v0.45 : pas de clavier au-dessus de 10 km/h
        TypingGuard.attach(this)
    }

    /**
     * Touche voix du volant (F06), sur tous les écrans : appui court, parler à Vera ; appui long
     * ([VoiceKeys.LONG_PRESS_MS]), finir la conversation sans parler ni toucher l'écran (v0.17) ;
     * pendant que Vera parle, n'importe quel appui la fait taire (v0.39).
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (!handlesVoiceKey || !VoiceKeys.isVoiceKey(keyCode)) return super.onKeyDown(keyCode, event)
        event?.startTracking()
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (!handlesVoiceKey || !VoiceKeys.isVoiceKey(keyCode) || event == null) return super.onKeyUp(keyCode, event)
        // v0.39 : pendant que Vera parle, la touche voix la fait taire
        when {
            ConversationState.speaking.value -> VeraService.hush(this)
            VoiceKeys.isLongPress(event) -> VeraService.cancelListening(this)
            else -> onVoiceKey()
        }
        return true
    }

    /** Appui court sur la touche voix : l'écran d'écoute (le lanceur y fait grandir son orbe). */
    protected open fun onVoiceKey() = ListeningActivity.open(this)
}
