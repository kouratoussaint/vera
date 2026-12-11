package com.fasosoft.vera.launcher

import android.content.Intent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.launcher.BigBlock
import com.fasosoft.vera.feature.launcher.MediaBlock
import com.fasosoft.vera.followup.FollowUpActivity
import com.fasosoft.vera.obd.EngineActivity
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.SettingsActivity
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.home.CarItem
import com.fasosoft.vera.ui.home.HomeViews
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.views.CompactGaugeView
import com.fasosoft.vera.ui.views.Glow
import com.fasosoft.vera.ui.views.GlowDrawable
import com.fasosoft.vera.ui.views.OrbView
import com.fasosoft.vera.ui.views.WallpaperDrawable

/**
 * Accueil du lanceur (ADR 0014), pour les trois mises en page (`?attr/veraLauncherLayout`).
 * L'accueil de Vera ([com.fasosoft.vera.ui.home.HomeScreen]) remplit la salutation et la vitesse ;
 * cet écran ajoute l'en-tête, le bloc média, le bloc de droite, les raccourcis et la barre.
 * Un bloc sans donnée est caché, sans laisser de trou.
 */
class LauncherScreen(root: View, greetings: GreetingBuilder, private val actions: LauncherActions) {
    private val views = HomeViews(root, greetings)
    private var shortcuts: List<ShortcutButton>? = null

    init {
        val context = root.context
        // v0.31 : fond d'écran dans les trois thèmes ; halos d'Aurore sans fond d'écran
        WallpaperDrawable.forTheme(context)?.let { root.background = it }
        if (root.background !is WallpaperDrawable && root.findViewById<View>(R.id.launcherOrb) != null) {
            root.background = GlowDrawable(
                context.themeColor(R.attr.veraBackground),
                listOf(
                    Glow(
                        GLOW1_X,
                        GLOW1_Y,
                        context.dp(GLOW1_RX),
                        context.dp(GLOW1_RY),
                        context.themeColor(R.attr.veraGlow1),
                    ),
                    Glow(
                        GLOW2_X,
                        GLOW2_Y,
                        context.dp(GLOW2_RX),
                        context.dp(GLOW2_RY),
                        context.themeColor(R.attr.veraGlow2),
                    ),
                ),
            )
        }
        root.findViewById<View>(R.id.launcherMediaArt)?.let { art ->
            art.tagValue("radius")?.toFloatOrNull()?.let(art::roundOutline)
        }
        dock(root)
        clicks(root)
        // v0.16 : léger enfoncement à l'appui sur les blocs et la barre du bas
        Motion.pressableTree(root)
    }

    /** Bloc média seul : la barre d'avancement suit la musique chaque seconde. */
    fun renderMedia(ui: LauncherUi) = with(views) { media(ui) }

    fun render(ui: LauncherUi) = with(views) {
        header(ui)
        status(ui)
        speedLine(ui)
        root.findViewById<CompactGaugeView>(R.id.launcherGauge)
            ?.setValues(ui.home.speedKmh, ui.home.limitKmh, ui.home.alerting)
        root.findViewById<OrbView>(R.id.launcherOrb)?.state = ui.home.orb
        veraLine()
        val withSpeed = ui.config.big == BigBlock.VERA_FULL
        show(R.id.launcherSpeedBlock, withSpeed)
        show(R.id.launcherGauge, withSpeed)
        media(ui)
        side(ui)
        if (ui.shortcuts != shortcuts) {
            shortcuts = ui.shortcuts
            root.findViewById<LinearLayout>(R.id.launcherShortcuts)?.let {
                shortcutViews(it, ui.shortcuts, actions)
                Motion.pressableTree(it)
            }
        }
        widen(ui.config.media == MediaBlock.HIDDEN)
    }

    /** Sans bloc média, le grand bloc d'Aurore prend la place libre. */
    private fun HomeViews.widen(mediaHidden: Boolean) {
        val big = root.findViewById<View>(R.id.launcherBig)?.takeIf {
            root.findViewById<View>(R.id.launcherOrb) != null
        }
        val params = big?.layoutParams as? LinearLayout.LayoutParams ?: return
        val weight = if (mediaHidden) 1f else 0f
        if (params.weight != weight) {
            params.width = if (mediaHidden) 0 else context.dp(AURORE_BIG_WIDTH).toInt()
            params.weight = weight
            big.layoutParams = params
        }
    }

    private fun dock(root: View) {
        // v0.43 : les cinq entrées de tous les écrans (Accueil, Vera, Voiture, Applis, Réglages)
        listOf(
            R.id.launcherDockHome,
            R.id.launcherDockTalk,
            R.id.launcherDockCar,
            R.id.launcherDockApps,
            R.id.launcherDockSettings,
        )
            .mapNotNull { root.findViewById<TextView>(it) }
            .forEach { it.centerWithIcon() }
        root.findViewById<View>(R.id.launcherDockTalk)?.setOnClickListener { actions.talk() }
        root.findViewById<View>(R.id.launcherDockCar)?.setOnClickListener { actions.car() }
        root.findViewById<View>(R.id.launcherDockApps)?.setOnClickListener { actions.apps() }
        root.findViewById<View>(R.id.launcherDockSettings)?.setOnClickListener { actions.settings() }
    }

    private fun clicks(root: View) {
        root.findViewById<View>(R.id.launcherOrb)?.setOnClickListener { actions.talk() }
        root.findViewById<View>(R.id.launcherNav)?.setOnClickListener { actions.navigation() }
        root.findViewById<View>(R.id.launcherVehicle)?.setOnClickListener { actions.vehicle() }
        // v0.49 : le bandeau voiture ouvre le moteur, ou le suivi pour une échéance
        root.findViewById<View>(R.id.launcherCarAlert)?.setOnClickListener { banner ->
            val target = when (banner.tag) {
                is CarItem.Deadline -> FollowUpActivity::class.java
                else -> EngineActivity::class.java
            }
            banner.context.startActivity(Intent(banner.context, target))
        }
        root.findViewById<View>(R.id.launcherSide)?.takeIf { root.findViewById<View>(R.id.launcherLiveRpm) != null }
            ?.setOnClickListener { actions.vehicle() }
        root.findViewById<View>(R.id.launcherMedia)?.setOnClickListener { actions.mediaBlock() }
        root.findViewById<View>(R.id.launcherMediaPrev)?.setOnClickListener { MediaState.previous() }
        root.findViewById<View>(R.id.launcherMediaPlay)?.setOnClickListener { MediaState.playPause() }
        root.findViewById<View>(R.id.launcherMediaNext)?.setOnClickListener { MediaState.next() }
        // v0.21 : Réglages de Vera sans passer par Toutes les applis
        root.findViewById<View>(R.id.launcherSettings)?.setOnClickListener {
            it.context.startActivity(Intent(it.context, SettingsActivity::class.java))
        }
    }

    private companion object {
        /** Halos de la maquette LanceurAurore : 600 × 380 à 22 % 40 %, 520 × 320 à 90 % 100 %. */
        const val GLOW1_X = 0.22f
        const val GLOW1_Y = 0.4f
        const val GLOW1_RX = 600f
        const val GLOW1_RY = 380f
        const val GLOW2_X = 0.9f
        const val GLOW2_Y = 1f
        const val GLOW2_RX = 520f
        const val GLOW2_RY = 320f
        const val AURORE_BIG_WIDTH = 400f
    }
}
