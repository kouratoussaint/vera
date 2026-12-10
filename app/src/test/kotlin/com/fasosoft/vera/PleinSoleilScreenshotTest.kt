package com.fasosoft.vera

import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.launcher.LauncherSettingsActivity
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.DayNightMode
import com.fasosoft.vera.ui.SettingsActivity
import com.fasosoft.vera.ui.VeraTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * P1 « Clair renforcé » (v0.25) : écrans Réglages (le hub et « Personnaliser l'accueil ») dans
 * les 3 thèmes de jour. L'accueil, le lanceur et Moteur de jour viennent de
 * [MaquettesScreenshotTest] et [LanceurScreenshotTest].
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-mdpi")
class PleinSoleilScreenshotTest {
    private val preferences = VeraPreferences(RuntimeEnvironment.getApplication())

    @After
    fun night() {
        preferences.dayNight = DayNightMode.NIGHT
    }

    @Test
    fun reglages() = VeraTheme.entries.forEach { theme ->
        day(theme)
        screen(SettingsActivity::class.java, "ecran_reglages_${theme.name.lowercase()}_jour.png")
        screen(LauncherSettingsActivity::class.java, "reglages_${theme.name.lowercase()}_jour.png")
    }

    private fun day(theme: VeraTheme) {
        preferences.theme = theme
        preferences.dayNight = DayNightMode.DAY
        VeraState.updateTheme(theme)
    }

    private fun <T : ComponentActivity> screen(type: Class<T>, file: String) {
        val controller = Robolectric.buildActivity(type).setup()
        shadowOf(Looper.getMainLooper()).idle()
        controller.get().window.decorView.apply {
            measure(
                View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, WIDTH, HEIGHT)
            captureRoboImage(file)
        }
        controller.pause().stop().destroy()
    }

    private companion object {
        const val WIDTH = 1280
        const val HEIGHT = 800
    }
}
