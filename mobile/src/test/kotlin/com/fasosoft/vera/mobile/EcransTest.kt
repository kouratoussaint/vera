package com.fasosoft.vera.mobile

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.pairing.LinkState
import com.fasosoft.vera.mobile.pairing.PairingPages
import com.fasosoft.vera.mobile.pairing.Problem
import com.fasosoft.vera.mobile.sound.SoundPlayer
import com.fasosoft.vera.mobile.ui.Segments
import com.fasosoft.vera.mobile.ui.Tab
import com.fasosoft.vera.mobile.ui.Toaster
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
 * Captures de Vera Mobile (390 × 844, comme les maquettes), de nuit et de jour, mouvement
 * coupé pour voir l'état final. Elles vont avec celles de Vera dans l'artefact de la CI
 * `captures-maquettes`, sous le préfixe `mobile_`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class EcransTest {
    @Before
    fun calme() {
        val app = RuntimeEnvironment.getApplication()
        AppPrefs(app).motion = false
        Essais.associer(app)
        CopyStore.use(Essais.copie(), System.currentTimeMillis() - TWO_MINUTES, app)
    }

    @Test
    fun `moteur et clim`() {
        val controller = Robolectric.buildActivity(EngineActivity::class.java).setup()
        idle()
        controller.get().window.decorView.capture("mobile_moteur_nuit.png")
        controller.pause().stop().destroy()
    }

    @Test
    fun `premiere copie en attente`() {
        CopyStore.use(PhoneCopy())
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        idle()
        controller.get().window.decorView.capture("mobile_attente_nuit.png")
        controller.pause().stop().destroy()
    }

    @Test
    fun nuit() = onglets("nuit")

    @Test
    @Config(qualifiers = "w390dp-h844dp-port-notnight-xhdpi")
    fun jour() = onglets("jour")

    @Test
    fun `association nuit`() = association("nuit")

    @Test
    @Config(qualifiers = "w390dp-h844dp-port-notnight-xhdpi")
    fun `association jour`() = association("jour")

    /** Maquettes Main, code à 6 chiffres, MobileEchec (échec et réussite). */
    private fun association(variante: String) {
        PairingStore.forget(RuntimeEnvironment.getApplication())
        val controller = Robolectric.buildActivity(PairingActivity::class.java).setup()
        val activity = controller.get()
        idle()
        activity.window.decorView.capture("mobile_associer_$variante.png")
        val host = activity.findViewById<FrameLayout>(R.id.page)
        val toast = activity.findViewById<View>(R.id.toast)
        val pages = PairingPages(host, SoundPlayer(activity), Toaster(toast, toast.findViewById(R.id.toastText)))
        pages.code("482913", same = {}, different = {})
        idle()
        activity.window.decorView.capture("mobile_code_$variante.png")
        pages.failed(Problem.EXPIRED, rescan = {}, later = {})
        idle()
        activity.window.decorView.capture("mobile_echec_$variante.png")
        pages.paired {}
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        activity.window.decorView.capture("mobile_associee_$variante.png")
        controller.pause().stop().destroy()
    }

    /** Onglets Papiers et Contrôles du suivi, touchés comme par le conducteur. */
    private fun suivi(activity: MainActivity, variante: String) {
        val row = activity.findViewById<Segments>(R.id.segments).getChildAt(1) as ViewGroup
        listOf("papiers", "controles").forEachIndexed { i, name ->
            row.getChildAt(i + 1).performClick()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            activity.window.decorView.capture("mobile_suivi_${name}_$variante.png")
        }
        row.getChildAt(0).performClick()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    private companion object {
        const val TWO_MINUTES = 120_000L
    }

    private fun onglets(variante: String) {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.link.publish(LinkState.OUT_OF_RANGE)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3))
        activity.window.decorView.capture("mobile_hors_portee_$variante.png")
        activity.link.publish(LinkState.REACHED)
        listOf(Tab.HOME, Tab.FUEL, Tab.TRIPS, Tab.FOLLOWUP, Tab.SETTINGS).forEach { tab ->
            activity.go(tab)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3))
            activity.window.decorView.capture("mobile_${tab.name.lowercase()}_$variante.png")
            if (tab == Tab.FOLLOWUP) suivi(activity, variante)
        }
        activity.toast("Vera associée")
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
