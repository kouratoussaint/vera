package com.fasosoft.vera.mobile

import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.TextView
import com.fasosoft.vera.core.sync.FillData
import com.fasosoft.vera.core.sync.TripData
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.FuelAlerts
import com.fasosoft.vera.mobile.data.TripFilter
import com.fasosoft.vera.mobile.data.TripSearch
import com.fasosoft.vera.mobile.reminders.ReminderRules
import com.fasosoft.vera.mobile.ui.Tab
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.time.Duration
import java.time.LocalDate
import org.junit.After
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

/**
 * Dev Vera Mobile, Vera Mobile 0.19 : chercher dans les trajets et alerte de consommation (planche
 * MobileRechercheHistorique).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class ChercherTest {
    private val app = RuntimeEnvironment.getApplication()
    private val today = LocalDate.of(2026, 12, 15)
    private val trips = listOf(
        TripData(1, "2026-12-14", "18:12", 24, 18.4, score = 8),
        TripData(2, "2026-12-13", "09:05", 70, 58.2, score = 8),
        TripData(3, "2026-12-01", "20:30", 30, 21.0, score = 5),
        TripData(4, "2026-11-28", "14:20", 82, 74.6, score = 6),
        TripData(5, "2026-11-16", "07:40", 25, 12.1, score = 9),
    )

    @Before
    fun prepare() {
        AppPrefs(app).motion = false
        Essais.associer(app)
    }

    @After
    fun reset() {
        AppPrefs(app).fuelAlert = true
    }

    @Test
    fun `chercher un jour, une heure, une distance`() {
        fun ids(query: String, vararg filters: TripFilter) =
            TripSearch.find(trips, query, filters.toSet(), today).map { it.id }.toSet()
        assertEquals(setOf(2L, 4L), ids("50 km"))
        assertEquals(setOf(1L, 5L), ids("lundi"))
        assertEquals(setOf(5L), ids("lundi novembre"))
        assertEquals(setOf(1L), ids("14 déc."))
        assertEquals(setOf(1L), ids("14/12"))
        assertEquals(setOf(3L), ids("1er décembre"))
        assertEquals(setOf(4L, 5L), ids("Novembre"))
        assertEquals(setOf(4L), ids("novembre 50 km"))
        assertEquals(setOf(1L), ids("18 h"))
        assertEquals(trips.map { it.id }.toSet(), ids(""))
        assertEquals(setOf(3L, 4L), ids("", TripFilter.LOW))
        assertEquals(setOf(3L), ids("", TripFilter.EVENING, TripFilter.MONTH))
        assertEquals(setOf(2L, 4L), ids("", TripFilter.LONG))
        assertTrue(ids("mardi 3 juin").isEmpty())
    }

    @Test
    fun `alerte quand le mois depasse de 15 pour cent les trois mois d avant`() {
        val usual =
            fills(listOf("2026-09-05", "2026-10-02", "2026-10-28", "2026-11-20"), start = 140_000, liters = 35.0)
        val heavy = usual + fills(listOf("2026-12-04", "2026-12-12"), start = 142_000, liters = 43.0)
        val alert = FuelAlerts.of(heavy, today)!!
        assertEquals(8.6, alert.now, 0.01)
        assertEquals(7.0, alert.usual, 0.01)
        assertEquals(23, alert.percent)
        assertEquals("conso:2026-12-01", FuelAlerts.key(alert))
        val reminder = ReminderRules.fuel(alert)
        assertEquals("8,6 L/100 en décembre contre 7,0 d’habitude (+23 %). Touche pour voir.", reminder.text)
        assertEquals(Tab.FUEL, reminder.tab)
        assertNull(FuelAlerts.of(usual + fills(listOf("2026-12-04", "2026-12-12"), 142_000, 36.0), today))
        assertNull(FuelAlerts.of(usual + fills(listOf("2026-12-04"), 142_000, 43.0), today))
    }

    /** Trajets : « 50 km » montre les trajets trouvés à la place du carnet ; Carburant : la carte d'alerte. */
    @Test
    fun captures() {
        val now = LocalDate.now()
        fun day(offset: Long) = now.minusDays(offset).toString()
        val vera = Essais.vera(now)
        val heavy = fills(
            listOf(day(80), day(60), day(40), day(31)).map { it } +
                listOf(now.withDayOfMonth(1).toString(), now.toString()),
            start = 140_000,
            liters = 35.0,
        ).mapIndexed { i, fill -> if (i >= 4) fill.copy(liters = 45.0) else fill }
        CopyStore.use(
            Essais.copie(
                vera.copy(
                    fills = heavy,
                    trips =
                    vera.trips + TripData(9, day(2), "09:05", 70, 58.2, score = 8),
                ),
            ),
            System.currentTimeMillis(),
            app,
        )
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.go(Tab.TRIPS)
        idle()
        activity.findViewById<EditText>(R.id.searchInput).setText("50 km")
        idle()
        assertEquals(View.GONE, activity.findViewById<View>(R.id.carnet).visibility)
        assertEquals("1 trajet trouvé", activity.findViewById<TextView>(R.id.foundCount).text.toString())
        capture("mobile_trajets_chercher_nuit.png")
        activity.go(Tab.FUEL)
        idle()
        val alert = activity.findViewById<View>(R.id.fuelAlert)
        val expected = FuelAlerts.of(heavy, now) != null
        assertEquals(if (expected) View.VISIBLE else View.GONE, alert.visibility)
        capture("mobile_carburant_alerte_nuit.png")
        controller.pause().stop().destroy()
    }

    /** Pleins complets tous les 500 km depuis [start] ; [liters] chacun. */
    private fun fills(dates: List<String>, start: Int, liters: Double): List<FillData> =
        dates.mapIndexed { i, date -> FillData((start + i).toLong(), date, start + i * KM_STEP, liters, 30_000) }

    private fun capture(name: String) = captureScreenRoboImage(
        File("../app/build/outputs/roborazzi/$name").absoluteFile.also {
            it.parentFile?.mkdirs()
        },
    )

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    private companion object {
        const val KM_STEP = 500
    }
}
