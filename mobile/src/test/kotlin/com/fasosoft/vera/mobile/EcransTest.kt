package com.fasosoft.vera.mobile

import android.os.Looper
import android.view.View
import com.fasosoft.vera.mobile.ui.Tab
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.time.Duration
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Captures de Vera Mobile 0.2 (390 × 844, comme les maquettes), de nuit et de jour, mouvement
 * coupé pour voir l'état final. Elles vont avec celles de Vera dans l'artefact de la CI
 * `captures-maquettes`, sous le préfixe `mobile_`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class EcransTest {
    @Before
    fun calme() {
        AppPrefs(RuntimeEnvironment.getApplication()).motion = false
    }

    @Test
    fun nuit() = onglets("nuit")

    @Test
    @Config(qualifiers = "w390dp-h844dp-port-notnight-xhdpi")
    fun jour() = onglets("jour")

    private fun onglets(variante: String) {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        listOf(Tab.HOME, Tab.FUEL, Tab.TRIPS, Tab.FOLLOWUP, Tab.SETTINGS).forEach { tab ->
            activity.go(tab)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3))
            activity.window.decorView.capture("mobile_${tab.name.lowercase()}_$variante.png")
        }
        activity.toast("Synchronisé avec Vera")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        activity.window.decorView.capture("mobile_message_$variante.png")
        controller.pause().stop().destroy()
    }

    /** Dans le dossier des captures de Vera, pour que la CI les joigne au même artefact. */
    private fun View.capture(name: String) {
        val file = File("../app/build/outputs/roborazzi/$name").absoluteFile
        file.parentFile?.mkdirs()
        captureRoboImage(file)
    }
}
