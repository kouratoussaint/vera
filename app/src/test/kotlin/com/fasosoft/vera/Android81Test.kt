package com.fasosoft.vera

import android.app.Activity
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.launcher.LauncherActivity
import com.fasosoft.vera.launcher.LauncherAppsActivity
import com.fasosoft.vera.launcher.LauncherSettingsActivity
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.WhatsNewActivity
import com.fasosoft.vera.ui.DayNightMode
import com.fasosoft.vera.ui.ThemeSettingsActivity
import com.fasosoft.vera.ui.VeraTheme
import com.fasosoft.vera.ui.themeResource
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v0.51.1 : l'autoradio tourne sous Android 8.1 (API 27). Les autres tests d'écran tournent sous
 * l'API 34 ; celui-ci ouvre les écrans de l'accueil sous l'API 27, dans chaque thème, de nuit et
 * de jour, pour qu'une ressource ou un appel absent d'Android 8.1 fasse échouer la CI et non Vera.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [27], qualifiers = "w1280dp-h800dp-land-mdpi")
class Android81Test {
    @Test
    fun misesEnPageDuLanceur() = VeraTheme.entries.forEach { theme ->
        listOf(theme.style, theme.dayStyle).forEach { style ->
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            val context = ContextThemeWrapper(activity, style)
            val parent = FrameLayout(context)
            listOf(R.attr.veraLauncherLayout, R.attr.veraShortcutLayout).forEach { attr ->
                val view = LayoutInflater.from(context).inflate(context.themeResource(attr), parent, false)
                view.measure(WIDTH, HEIGHT)
                view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            }
        }
    }

    @Test
    fun accueilDansChaqueTheme() = each { open(LauncherActivity::class.java) }

    @Test
    fun ecransDeLAccueil() = each {
        open(LauncherAppsActivity::class.java)
        open(LauncherSettingsActivity::class.java)
        open(ThemeSettingsActivity::class.java)
    }

    /** v0.59 : Voiture (bandeau de santé, tuile Clim) et l'écran Clim. */
    @Test
    fun voitureEtClim() = each {
        open(com.fasosoft.vera.ui.CarActivity::class.java)
        open(com.fasosoft.vera.vehicle.AirActivity::class.java)
        open(com.fasosoft.vera.support.PhrasesActivity::class.java)
        open(com.fasosoft.vera.trips.TripPlacesActivity::class.java)
    }

    /** v0.62 : le tracé d'un trajet se dessine sous Android 8.1. */
    @Test
    fun traceDUnTrajet() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = com.fasosoft.vera.ui.views.TrackView(ContextThemeWrapper(activity, VeraTheme.AURORE.style))
        view.points =
            (0..20).map { com.fasosoft.vera.feature.followup.TrackPoint(12.37 + it * 0.001, -1.52 + it * 0.0005) }
        view.measure(WIDTH, HEIGHT)
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        view.draw(android.graphics.Canvas(android.graphics.Bitmap.createBitmap(PX_W, PX_H, BITMAP)))
    }

    /** v0.59 : Aurore reste le thème des nouvelles installations. */
    @Test
    fun auroreParDefaut() {
        org.junit.Assert.assertEquals(VeraTheme.AURORE, VeraTheme.fromName(null))
    }

    /** v0.58 : les réglages rangés en tuiles (dix depuis v0.69) et leurs groupes ; v0.69 : Téléphones associés. */
    @Test
    fun reglagesRanges() = each {
        listOf(
            com.fasosoft.vera.ui.SettingsActivity::class.java,
            com.fasosoft.vera.ui.DrivingSettingsActivity::class.java,
            com.fasosoft.vera.ui.AnnouncementsActivity::class.java,
            com.fasosoft.vera.ui.DiagnosticSettingsActivity::class.java,
            com.fasosoft.vera.ui.OnlineSettingsActivity::class.java,
            com.fasosoft.vera.ui.AboutActivity::class.java,
            com.fasosoft.vera.phone.PhonesActivity::class.java,
        ).forEach(::open)
    }

    @Test
    fun entreeEtNouveautes() {
        prefs().apply {
            welcomeDone = true
            lastSeenVersion = "0.49.0"
        }
        VeraState.updateTheme(prefs().theme)
        open(MainActivity::class.java)
        open(WhatsNewActivity::class.java)
    }

    private fun each(block: () -> Unit) = VeraTheme.entries.forEach { theme ->
        listOf(DayNightMode.NIGHT, DayNightMode.DAY).forEach { mode ->
            prefs().apply {
                this.theme = theme
                dayNight = mode
                welcomeDone = true
                lastSeenVersion = BuildConfig.VERSION_NAME
            }
            VeraState.updateTheme(theme)
            block()
        }
    }

    private fun prefs() = VeraPreferences(RuntimeEnvironment.getApplication())

    private fun open(type: Class<out Activity>) {
        val controller = Robolectric.buildActivity(type).setup()
        val decor = controller.get().window.decorView
        decor.measure(WIDTH, HEIGHT)
        decor.layout(0, 0, decor.measuredWidth, decor.measuredHeight)
        decor.draw(android.graphics.Canvas(android.graphics.Bitmap.createBitmap(PX_W, PX_H, BITMAP)))
        controller.pause().stop().destroy()
    }

    private companion object {
        const val PX_W = 1280
        const val PX_H = 800
        val BITMAP = android.graphics.Bitmap.Config.ARGB_8888
        val WIDTH = android.view.View.MeasureSpec.makeMeasureSpec(PX_W, android.view.View.MeasureSpec.EXACTLY)
        val HEIGHT = android.view.View.MeasureSpec.makeMeasureSpec(PX_H, android.view.View.MeasureSpec.EXACTLY)
    }
}
