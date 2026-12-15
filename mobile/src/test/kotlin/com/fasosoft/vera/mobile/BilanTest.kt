package com.fasosoft.vera.mobile

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.fasosoft.vera.core.sync.FillData
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.core.sync.TripData
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.CsvExport
import com.fasosoft.vera.mobile.data.ExportKind
import com.fasosoft.vera.mobile.data.MonthReports
import com.fasosoft.vera.mobile.screens.BilanStats
import com.fasosoft.vera.mobile.screens.ExportSheet
import com.fasosoft.vera.mobile.screens.ForgetSheet
import com.fasosoft.vera.mobile.ui.PullToSync
import com.fasosoft.vera.mobile.ui.Tab
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.time.Duration
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
 * Dev Vera Mobile, Vera Mobile 0.18 : bilan du mois, export CSV, tirer pour synchroniser, aide,
 * confidentialité et fenêtres de l'appli (planches MobileBilanExport et MobileAideConfidentialite).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class BilanTest {
    private val app = RuntimeEnvironment.getApplication()
    private val december = LocalDate.of(2026, 12, 1)
    private val trips = listOf(
        TripData(1, "2026-12-14", "18:12", 24, 18.4, score = 8),
        TripData(2, "2026-12-03", "07:40", 25, 12.1, liters = 0.95, amount = 760, score = 9),
        TripData(3, "2026-11-20", "17:55", 45, 26.3, score = 7),
    )
    private val fills = listOf(
        FillData(1, "2026-11-25", 146_960, 42.0, 35_700),
        FillData(2, "2026-12-05", 147_450, 35.0, 29_750),
        FillData(3, "2026-12-12", 148_012, 40.0, 34_000),
    )

    @Before
    fun prepare() {
        AppPrefs(app).motion = false
        Essais.associer(app)
        CopyStore.use(Essais.copie(), System.currentTimeMillis(), app)
    }

    @Test
    fun `bilan du mois compare au mois d avant`() {
        val tasks =
            listOf(
                TaskData("oil", "Vidange", lastDate = "2026-12-03"),
                TaskData("air", "Filtre", lastDate = "2026-10-01"),
            )
        val report = MonthReports.of(LocalDate.of(2026, 12, 20), trips, fills, tasks)
        assertEquals(december, report.month)
        assertEquals(30.5, report.now.km, 0.001)
        assertEquals(2, report.now.trips)
        assertEquals(49, report.now.minutes)
        assertEquals(8.5, report.now.score!!, 0.001)
        assertEquals(2, report.now.fills)
        assertEquals(63_750, report.now.amount)
        assertEquals(1, report.before.trips)
        assertEquals(listOf("Vidange"), report.done.map { it.name })
        assertEquals(listOf(LocalDate.of(2026, 11, 1), december), MonthReports.months(trips, fills))
        assertEquals("+16 %", MonthReports.percent(30.5, 26.3))
        assertEquals("−20 %", MonthReports.percent(8.0, 10.0))
        assertNull(MonthReports.percent(8.0, 0.0))
        assertEquals("+1,5", MonthReports.gap(8.5, 7.0, 1))
        assertEquals("−3", MonthReports.gap(2.0, 5.0))
        assertEquals(R.color.vm_positive, BilanStats.tone(8.5, 7.0, higherIsBetter = true))
        assertEquals(R.color.vm_warning, BilanStats.tone(63_750.0, 35_700.0, higherIsBetter = false))
        assertEquals(R.color.vm_text_secondary, BilanStats.tone(null, 7.0, higherIsBetter = true))
    }

    @Test
    fun `CSV pour un tableur, du mois ou de tout le carnet`() {
        val month = CsvExport.trips(trips, december)
        assertEquals("date;départ;durée (min);km;note;litres;F CFA", month[0])
        assertEquals(listOf("2026-12-03;07:40;25;12,1;9;0,95;760", "2026-12-14;18:12;24;18,4;8;;"), month.drop(1))
        assertEquals(4, CsvExport.trips(trips, null).size)
        val pleins = CsvExport.fills(fills, null)
        assertEquals("date;km au compteur;litres;F CFA;plein complet;L/100", pleins[0])
        assertEquals("2026-11-25;146960;42,00;35700;oui;", pleins[1])
        assertTrue(pleins[2].startsWith("2026-12-05;147450;35,00;29750;oui;"))
        assertEquals("vera-trajets-2026-12.csv", CsvExport.name(ExportKind.TRIPS, december))
        assertEquals("vera-pleins-tout.csv", CsvExport.name(ExportKind.FILLS, null))
    }

    @Test
    fun `tirer vers le bas, en haut de la page, synchronise`() {
        val frame = FrameLayout(app)
        val scroll = ScrollView(app)
        scroll.addView(LinearLayout(app), ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 3000))
        frame.addView(scroll)
        var synced = 0
        PullToSync.attach(scroll, frame) { synced++ }
        fun drag(distance: Float) {
            val t = SystemClock.uptimeMillis()
            scroll.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 100f, 100f, 0))
            scroll.dispatchTouchEvent(MotionEvent.obtain(t, t + 50, MotionEvent.ACTION_MOVE, 100f, 100f + distance, 0))
            scroll.dispatchTouchEvent(MotionEvent.obtain(t, t + 100, MotionEvent.ACTION_UP, 100f, 100f + distance, 0))
        }
        drag(60f)
        assertEquals(0, synced)
        drag(600f)
        assertEquals(1, synced)
    }

    /** Accueil avec la carte du bilan, le bilan, l'export ; chaque élément touchable lu et assez grand. */
    @Test
    fun `bilan et export, captures et lecteur d ecran`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idle()
        val card = activity.findViewById<View>(R.id.bilan)
        assertEquals(View.VISIBLE, card.visibility)
        assertTrue(card.contentDescription.contains("kilomètres"))
        capture("mobile_bilan_accueil_nuit.png")
        card.performClick()
        idle()
        capture("mobile_bilan_mois_nuit.png")
        val bilan = ShadowDialog.getLatestDialog().window!!.decorView
        readable(bilan)
        assertTrue(bilan.findViewById<View>(R.id.statKm).contentDescription.startsWith("Distance"))
        ShadowDialog.getLatestDialog().dismiss()
        ExportSheet.show(activity, activity)
        idle()
        capture("mobile_export_csv_nuit.png")
        readable(ShadowDialog.getLatestDialog().window!!.decorView)
        val file = File(app.cacheDir, "rapports").listFiles()!!.first { it.name.startsWith("vera-trajets-") }
        assertTrue(file.readText().startsWith("date;départ"))
        ShadowDialog.getLatestDialog().dismiss()
        activity.go(Tab.SETTINGS)
        idle()
        assertTrue(
            texts(
                activity.window.decorView,
            ).containsAll(listOf("Exporter en CSV", "Aide et premiers pas", "Confidentialité")),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun `aide, confidentialite et fenetre Oublier`() {
        for ((page, name) in listOf(
            "aide" to "mobile_aide_nuit.png",
            "confidentialite" to "mobile_confidentialite_nuit.png",
        )) {
            val intent = android.content.Intent(app, InfoActivity::class.java).putExtra("page", page)
            val controller = Robolectric.buildActivity(InfoActivity::class.java, intent).setup()
            idle()
            readable(controller.get().window.decorView)
            controller.get().window.decorView.captureRoboImage(file(name))
            controller.pause().stop().destroy()
        }
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        var confirmed = false
        ForgetSheet.show(activity, {}) { confirmed = true }
        idle()
        capture("mobile_oublier_fenetre_nuit.png")
        val sheet = ShadowDialog.getLatestDialog()
        readable(sheet.window!!.decorView)
        sheet.findViewById<View>(R.id.sheetSave).performClick()
        assertTrue(confirmed)
        controller.pause().stop().destroy()
    }

    /** Tout élément touchable visible : lu par TalkBack (texte ou description) et au moins 44 dp de haut. */
    private fun readable(root: View) {
        val density = root.resources.displayMetrics.density
        walk(root).filter { it.isShown && it.isClickable }.forEach { view ->
            val label = view.contentDescription ?: (view as? TextView)?.text ?: texts(view).joinToString(" ")
            assertTrue("sans nom : $view", label.isNotBlank())
            assertTrue("trop petit : $view (${view.height / density} dp)", view.height >= MIN_DP * density)
        }
    }

    private fun walk(view: View): List<View> = listOf(view) +
        (
            (view as? ViewGroup)?.let { group -> (0 until group.childCount).flatMap { walk(group.getChildAt(it)) } }
                ?: emptyList()
            )

    private fun texts(view: View): List<String> = walk(view).filter {
        it.isShown
    }.mapNotNull { (it as? TextView)?.text?.toString() }

    private fun file(name: String) = File("../app/build/outputs/roborazzi/$name").absoluteFile.also {
        it.parentFile?.mkdirs()
    }

    private fun capture(name: String) = captureScreenRoboImage(file(name))

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    private companion object {
        const val MIN_DP = 44
    }
}
