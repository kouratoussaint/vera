package com.fasosoft.vera.mobile

import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.fasosoft.vera.core.support.DeviceCode
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.FuelEntryChange
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SettingChange
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.changes.Changes
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.WeekChecks
import com.fasosoft.vera.mobile.pairing.LinkState
import com.fasosoft.vera.mobile.pairing.PairingPages
import com.fasosoft.vera.mobile.pairing.Problem
import com.fasosoft.vera.mobile.remote.DriveRemote
import com.fasosoft.vera.mobile.screens.DriveSheet
import com.fasosoft.vera.mobile.sound.SoundPlayer
import com.fasosoft.vera.mobile.ui.Segments
import com.fasosoft.vera.mobile.ui.Sheet
import com.fasosoft.vera.mobile.ui.Tab
import com.fasosoft.vera.mobile.ui.Toaster
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.time.Duration
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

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

    /** Lot M2 : un plein et un seuil en attente, formulaire du plein, entretien, contrôles cochés. */
    @Test
    fun saisie() {
        val app = RuntimeEnvironment.getApplication()
        ChangeQueue.clear(app)
        val today = java.time.LocalDate.now()
        Changes.submit(
            app,
            ChangeKinds.FUEL_ENTRY,
            FuelEntryChange(today.toString(), 148_330, 38.0, 32_300),
            FuelEntryChange.serializer(),
            "un plein",
        )
        Changes.submit(
            app,
            ChangeKinds.SETTING,
            SettingChange("speed.limit.route", JsonPrimitive(95)),
            SettingChange.serializer(),
            "le seuil Route",
        )
        AppPrefs(app).checksWeek = WeekChecks.week(today)
        AppPrefs(app).checksDone = WeekChecks.NAMES.take(2).toSet()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.link.publish(LinkState.REACHED)
        listOf(Tab.HOME to "accueil", Tab.FUEL to "carburant", Tab.SETTINGS to "reglages").forEach { (tab, name) ->
            activity.go(tab)
            idle()
            activity.window.decorView.capture("mobile_attente_${name}_nuit.png")
        }
        activity.go(Tab.FOLLOWUP)
        idle()
        val row = activity.findViewById<Segments>(R.id.segments).getChildAt(1) as ViewGroup
        row.getChildAt(2).performClick()
        idle()
        activity.window.decorView.capture("mobile_controles_cocher_nuit.png")
        row.getChildAt(0).performClick()
        controller.pause().stop().destroy()
        val fill = Robolectric.buildActivity(FuelEntryActivity::class.java).setup()
        idle()
        fill.get().window.decorView.capture("mobile_plein_nuit.png")
        fill.pause().stop().destroy()
        val task = Intent(app, TaskActivity::class.java).putExtra(TaskActivity.EXTRA_TASK, "oil")
        val entretien = Robolectric.buildActivity(TaskActivity::class.java, task).setup()
        idle()
        entretien.get().window.decorView.capture("mobile_entretien_nuit.png")
        entretien.pause().stop().destroy()
        ChangeQueue.clear(app)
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

    /** Lot M4 : Google Drive à relier, le code à taper sur google.com/device, puis relié. */
    @Test
    fun drive() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        DriveRemote.clientId = "essai"
        DriveRemote.clientSecret = "essai"
        try {
            DriveSheet.show(activity, activity)
            idle()
            sheetCapture("mobile_drive_relier_nuit.png")
            ShadowDialog.getLatestDialog().dismiss()
            val sheet = Sheet(activity, "")
            val code = DeviceCode("appareil", "KQXP-WMTR", "https://www.google.com/device", 1_800, 5)
            DriveSheet.code(sheet, activity, activity, code)
            sheet.show()
            idle()
            sheetCapture("mobile_drive_code_nuit.png")
            sheet.dismiss()
            activity.getSharedPreferences("vera_mobile_drive", android.content.Context.MODE_PRIVATE).edit()
                .putString("renouvellement", "essai").commit()
            DriveSheet.show(activity, activity)
            idle()
            sheetCapture("mobile_drive_relie_nuit.png")
        } finally {
            DriveRemote.clientId = ""
            DriveRemote.clientSecret = ""
            activity.getSharedPreferences("vera_mobile_drive", android.content.Context.MODE_PRIVATE).edit().clear()
                .commit()
        }
        controller.pause().stop().destroy()
    }

    /** L'écran entier, fenêtre montante comprise. */
    private fun sheetCapture(name: String) {
        val file = File("../app/build/outputs/roborazzi/$name").absoluteFile
        file.parentFile?.mkdirs()
        captureScreenRoboImage(file)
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
