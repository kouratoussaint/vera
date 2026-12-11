package com.fasosoft.vera

import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import com.fasosoft.vera.core.support.CanAir
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.device.Autoradio
import com.fasosoft.vera.device.CarCan
import com.fasosoft.vera.device.SimulatedAutoradio
import com.fasosoft.vera.device.SyuToolkit
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DataActivity
import com.fasosoft.vera.support.DriveActivity
import com.fasosoft.vera.support.GuideActivity
import com.fasosoft.vera.support.InternetActivity
import com.fasosoft.vera.support.LicencesActivity
import com.fasosoft.vera.support.WhatsNewActivity
import com.fasosoft.vera.ui.VeraTheme
import com.fasosoft.vera.vehicle.CanActivity
import com.fasosoft.vera.welcome.WelcomeActivity
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v0.45 : captures du démarrage guidé (première et dernière étape), de « Tes données », de
 * « Quoi de neuf » et des licences, en Aurore de nuit, à 1280 × 800.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-mdpi")
class DemarrageScreenshotTest {
    @Test
    fun demarrage() = screen(WelcomeActivity::class.java, "demarrage_1.png")

    @Test
    fun demarrageVehicule() = screen(WelcomeActivity::class.java, "demarrage_5.png") { root ->
        repeat(STEPS - 1) { root.findViewById<View>(R.id.welcomeNext).performClick() }
    }

    @Test
    fun donnees() = screen(DataActivity::class.java, "ecran_donnees.png")

    @Test
    fun quoiDeNeuf() = screen(WhatsNewActivity::class.java, "ecran_quoi_de_neuf.png")

    @Test
    fun licences() = screen(LicencesActivity::class.java, "ecran_licences.png")

    /** v0.46 : internet (coupé par défaut) et guide du conducteur. */
    @Test
    fun internet() = screen(InternetActivity::class.java, "ecran_internet.png")

    @Test
    fun guide() = screen(GuideActivity::class.java, "ecran_guide.png")

    /** v0.48 : boîtier CAN, avec un relevé simulé (ventilation tournée de 2 à 3). */
    @Test
    fun can() {
        val unit = SimulatedAutoradio()
        Autoradio.current = unit
        CarCan.watch(unit)
        CarCan.clearChanges()
        listOf(
            CanAir.CANBUS_ID to 294,
            CanAir.POWER to 1,
            CanAir.AC to 1,
            CanAir.TEMP_LEFT to 44,
            CanAir.FAN to 2,
            CanAir.FAN to 3,
        )
            .forEach { (code, value) -> unit.push(Autoradio.CANBUS, code, intArrayOf(value)) }
        try {
            screen(CanActivity::class.java, "ecran_can.png")
        } finally {
            Autoradio.current = SyuToolkit
        }
    }

    /** v0.47 : Google Drive (sans identifiant Google dans les tests : « non configuré »). */
    @Test
    fun drive() = screen(DriveActivity::class.java, "ecran_drive.png")

    private fun <T : ComponentActivity> screen(type: Class<T>, file: String, before: (View) -> Unit = {}) {
        VeraPreferences(RuntimeEnvironment.getApplication()).theme = VeraTheme.AURORE
        VeraState.updateTheme(VeraTheme.AURORE)
        val controller = Robolectric.buildActivity(type).setup()
        shadowOf(Looper.getMainLooper()).idle()
        val root = controller.get().window.decorView
        before(root)
        shadowOf(Looper.getMainLooper()).idle()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, WIDTH, HEIGHT)
        root.captureRoboImage(file)
        controller.pause().stop().destroy()
    }

    private companion object {
        const val WIDTH = 1280
        const val HEIGHT = 800
        const val STEPS = 5
    }
}
