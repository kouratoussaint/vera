package com.fasosoft.vera.mobile

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.fasosoft.vera.core.sync.FillData
import com.fasosoft.vera.core.sync.TripData
import com.fasosoft.vera.mobile.data.Carnet
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.FuelMonths
import com.fasosoft.vera.mobile.data.FuelStats
import com.fasosoft.vera.mobile.data.Level
import com.fasosoft.vera.mobile.screens.VeraCard
import com.fasosoft.vera.mobile.ui.Tab
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.time.Duration
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
 * Dev Vera Mobile, Vera Mobile 0.14 : carnet de trajets repliable par mois, semaine et jour, pleins
 * par mois (planche MobileTrajetsReplis), réglages rangés et rangée « Outils » (planche
 * MobileReglagesRanges).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h2000dp-port-night-xhdpi")
class CarnetTest {
    private val app = RuntimeEnvironment.getApplication()
    private val today = LocalDate.now()

    @Before
    fun calme() {
        AppPrefs(app).motion = false
        Essais.associer(app)
        reset()
        CopyStore.use(
            Essais.copie(Essais.vera().copy(trips = trips(), fills = fills())),
            System.currentTimeMillis(),
            app,
        )
    }

    @After
    fun reset() {
        app.getSharedPreferences("vera_mobile_replis", 0).edit().clear().commit()
    }

    @Test
    fun `mois, semaines et jours du plus recent au plus ancien`() {
        val day = LocalDate.of(2026, 12, 15)
        val trips = listOf(
            TripData(1, "2026-12-15", "18:12", 24, 18.4, score = 8),
            TripData(2, "2026-12-15", "07:40", 25, 12.1, score = 9),
            TripData(3, "2026-12-14", "17:55", 45, 26.3, score = 7),
            TripData(4, "2026-11-30", "12:10", 70, 158.2),
            TripData(5, "pas une date", "10:00", 5, 1.0),
        )
        val months = Carnet.months(trips)
        assertEquals(listOf("m:2026-12-01", "m:2026-11-01", "m:?"), months.map { it.key })
        assertEquals("Décembre 2026", Carnet.title(months[0], day))
        assertEquals("3 trajets · 1 h 34 · note 8,0", Carnet.summary(months[0], withScore = true))
        assertEquals("56,8 km", Carnet.km(months[0]))
        assertEquals("158 km", Carnet.km(months[1]))
        assertEquals("Date inconnue", Carnet.title(months[2], day))
        val weeks = Carnet.weeks(trips)
        assertEquals("Semaine du 14 déc.", Carnet.title(weeks[0], day))
        assertEquals("w:2026-11-30", weeks[1].key)
        val days = Carnet.of(Level.DAY, trips)
        assertEquals(listOf("Aujourd’hui", "Hier"), days.take(2).map { Carnet.title(it, day) })
        assertEquals(listOf(1L, 2L), days[0].trips.map { it.id })
        assertEquals("1 trajet · 1 h 10", Carnet.summary(days[2], withScore = true))
        assertEquals(setOf("m:2026-12-01", "w:2026-12-14", "d:2026-12-15"), Carnet.opened(day))
    }

    @Test
    fun `pleins par mois avec litres, depense et consommation`() {
        val months = FuelMonths.of(FuelStats.lines(fills()))
        assertEquals(4, months.size)
        assertEquals("m:${today.withDayOfMonth(1)}", months[0].key)
        val all = months.sumOf { it.lines.size }
        assertEquals(fills().size, all)
        assertTrue(FuelMonths.summary(months[1]).contains("pleins"))
        assertEquals("Awa · Corolla", VeraCard.names("Awa", "Toyota Corolla 2014 · 11 GH 4521"))
        assertEquals("Awa · Ma voiture", VeraCard.names("Awa", "Ma voiture"))
    }

    @Test
    fun `replier et deplier est garde`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.go(Tab.TRIPS)
        idle()
        val month = activity.findViewById<View>(android.R.id.content).find(monthTitle())
        assertNotNull(month)
        val head = month!!.parent.parent as View
        val body = (head.parent as ViewGroup).getChildAt(1)
        assertEquals(View.VISIBLE, body.visibility)
        head.performClick()
        idle()
        assertEquals(View.GONE, body.visibility)
        val opened = FoldPrefs(app).opened(FoldPrefs.TRIPS)
        assertTrue(opened != null && "m:${today.withDayOfMonth(1)}" !in opened)
        controller.pause().stop().destroy()
    }

    /** Trajets, par mois puis par jour ; Carburant ; Réglages rangés ; accueil avec la rangée Outils. */
    @Test
    fun captures() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.go(Tab.TRIPS)
        idle()
        capture(activity, "mobile_trajets_mois_nuit.png")
        FoldPrefs(app).level = Level.DAY
        activity.go(Tab.HOME)
        activity.go(Tab.TRIPS)
        idle()
        capture(activity, "mobile_trajets_jours_nuit.png")
        activity.go(Tab.FUEL)
        idle()
        capture(activity, "mobile_carburant_mois_nuit.png")
        activity.go(Tab.SETTINGS)
        idle()
        capture(activity, "mobile_reglages_ranges_nuit.png")
        activity.go(Tab.HOME)
        idle()
        capture(activity, "mobile_accueil_outils_nuit.png")
        controller.pause().stop().destroy()
    }

    private fun monthTitle() = Carnet.title(Carnet.months(trips()).first(), today)

    private fun trips(): List<TripData> = (0L until 120L step 3).mapIndexed { i, back ->
        val start = if (i % 2 == 0) "07:40" else "18:12"
        TripData(i + 1L, today.minusDays(back).toString(), start, 20 + i % 30, 8.0 + i % 25, score = 6 + i % 4)
    }

    private fun fills(): List<FillData> = (0 until 8).map { i ->
        FillData(i + 1L, today.minusDays(i * 13L).toString(), 148_000 - i * 520, 38.0 + i % 3, 32_000 + i * 300)
    }

    private fun View.find(text: String): TextView? = when {
        this is TextView && this.text.toString() == text -> this
        this is ViewGroup -> (0 until childCount).firstNotNullOfOrNull { getChildAt(it).find(text) }
        else -> null
    }

    private fun capture(activity: MainActivity, name: String) {
        val file = File("../app/build/outputs/roborazzi/$name").absoluteFile
        file.parentFile?.mkdirs()
        activity.window.decorView.captureRoboImage(file)
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
}
