package com.fasosoft.vera

import android.content.Context
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.feature.followup.Deadline
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.MaintenanceTask
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.greeting.GreetingPhrases
import com.fasosoft.vera.feature.obd.DtcCatalog
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.ObdSnapshot
import com.fasosoft.vera.feature.obd.Readiness
import com.fasosoft.vera.feature.obd.VehicleSheet
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.obd.EngineScreen
import com.fasosoft.vera.obd.EngineUi
import com.fasosoft.vera.service.GpsStatus
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.service.ObdUiState
import com.fasosoft.vera.service.Sensor
import com.fasosoft.vera.service.TripState
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.VeraTheme
import com.fasosoft.vera.ui.home.HomeScreen
import com.fasosoft.vera.ui.home.HomeUi
import com.fasosoft.vera.ui.themeResource
import com.fasosoft.vera.ui.views.OrbState
import com.fasosoft.vera.vehicle.HealthScreen
import com.fasosoft.vera.vehicle.HealthUi
import com.fasosoft.vera.vehicle.SheetUi
import com.fasosoft.vera.vehicle.VehicleSheetScreen
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Captures des six écrans des maquettes du Labo, à 1280 × 800 (1 px = 1 dp), dans les trois
 * thèmes, de nuit et de jour, avec les valeurs d'exemple des maquettes. Images dans
 * `app/build/outputs/roborazzi/`, à comparer aux maquettes.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-mdpi")
class MaquettesScreenshotTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val now = LocalDateTime.of(2026, 12, 9, 16, 51)
    private val greetings = GreetingBuilder(GreetingPhrases.loadFrench())

    private val readings = EngineReadings(
        coolantC = 89,
        rpm = 2_150,
        speedKmh = 72,
        voltage = 14.1,
        loadPercent = 34,
        fuelRateLh = 4.9,
        fuelLevelPercent = 62,
        ambientC = 31,
        intakeC = 41,
    )

    /** Courbes des capteurs de la maquette (ordonnées SVG retournées). */
    private val history = mapOf(
        Sensor.RPM to listOf(36, 30, 34, 22, 26, 14, 20, 18, 24, 16, 20),
        Sensor.COOLANT to listOf(44, 40, 34, 28, 24, 22, 22, 21, 22, 22, 22),
        Sensor.BATTERY to listOf(20, 21, 20, 22, 21, 20, 21, 20, 21, 20, 21),
        Sensor.LOAD to listOf(30, 26, 32, 18, 24, 30, 22, 28, 20, 26, 24),
        Sensor.CONSUMPTION to listOf(24, 18, 28, 30, 16, 22, 26, 20, 24, 28, 22),
        Sensor.INTAKE to listOf(30, 28, 26, 26, 24, 24, 22, 22, 22, 20, 20),
    ).mapValues { (_, ys) -> ys.map { (48 - it).toDouble() } }

    private val obd = ObdUiState(
        status = ObdStatus.CONNECTED,
        snapshot = ObdSnapshot(connected = true, readings = readings, codes = emptyList(), milOn = false),
        history = history,
        readiness = listOf(
            Readiness(Readiness.Monitor.CATALYST, true),
            Readiness(Readiness.Monitor.OXYGEN_SENSOR, true),
            Readiness(Readiness.Monitor.MISFIRE, true),
            Readiness(Readiness.Monitor.EVAP, false),
        ),
    )

    private val followUp = FollowUp(
        odometer = Odometer(148_320, today),
        tasks = listOf(
            MaintenanceTask("vidange", "Vidange", "la vidange", 5_000, 6, 144_560, LocalDate.of(2026, 10, 20)),
            MaintenanceTask("plaquettes", "Plaquettes de frein", "les plaquettes", 30_000, null, 130_000, null),
        ),
        deadlines = listOf(
            Deadline("assurance", "Assurance", "l'assurance", LocalDate.of(2027, 1, 1)),
            Deadline("visite-technique", "Visite technique", "la visite technique", LocalDate.of(2027, 4, 15)),
        ),
        fuel = listOf(
            FuelFill(1, LocalDate.of(2026, 11, 20), 147_000, 40.0, 34_000),
            FuelFill(2, LocalDate.of(2026, 12, 5), 147_600, 45.4, 38_600),
        ),
    )

    private val sheet = VehicleSheet(
        vin = "JTDBR32E720123456",
        make = "Toyota",
        country = "Japon",
        modelYear = 2014,
        fuel = "Essence",
        protocol = "ISO 15765-4 · CAN 11 bits",
        supportedPids = (1..38).toList(),
        tankLiters = 50,
        displacement = "1,6 L",
        oil = "5W-30 · 4,2 L",
        tires = "195/65 R15 · 2,2 bar",
        plate = "11 GH 4521",
    )

    @Test
    fun accueil() = each("accueil") { context, activity ->
        val root = inflate(context, context.themeResource(R.attr.veraHomeLayout))
        val home = HomeScreen(root, greetings, {}, {})
        root.findViewById<DockView>(R.id.dock).bind(activity, DockView.Destination.HOME, withTalk = !home.hasTalkButton)
        val settings = SpeedSettings.defaults(SpeedPhrases.loadFrench()).withActiveProfile("route")
        home.render(
            HomeUi(
                now = now,
                firstName = "",
                speedKmh = 72,
                settings = settings,
                alerting = false,
                gps = GpsStatus.OK,
                obd = obd,
                trip = TripState(24, 18.4, 1.27),
                followUp = followUp,
                tankLiters = 50,
                voice = VoiceStatus.READY,
                wakeWord = true,
                backgroundLocation = true,
                orb = OrbState.IDLE,
            ),
        )
        root
    }

    @Test
    fun moteur() = each("moteur") { context, _ ->
        val root = inflate(context, R.layout.activity_engine)
        val withCode = obd.copy(snapshot = obd.snapshot.copy(codes = listOf("P0171")))
        EngineScreen(root, DtcCatalog.loadFrench()).render(
            EngineUi(withCode, sheet.protocol, Sensor.entries, tripAverage = 6.9, fillAverage = 7.6, rangeKm = 410),
        )
        root
    }

    @Test
    fun fiche() = each("fiche") { context, _ ->
        val root = inflate(context, R.layout.activity_vehicle)
        VehicleSheetScreen(root) {}.render(
            SheetUi("Corolla", sheet.copy(tankLiters = null), followUp.odometer, ObdStatus.CONNECTED, false, 6, true),
        )
        root
    }

    @Test
    fun sante() = each("sante") { context, _ ->
        val root = inflate(context, R.layout.activity_vehicle_health)
        HealthScreen(root) {}.render(HealthUi("Corolla", sheet, followUp, obd, today))
        root
    }

    /** Rend l'écran dans chaque thème, de nuit puis de jour (v0.18), et enregistre ses captures. */
    private fun each(name: String, build: (Context, ComponentActivity) -> View) {
        VeraTheme.entries.flatMap { listOf(it to false, it to true) }.forEach { (theme, day) ->
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            val context = ContextThemeWrapper(activity, if (day) theme.dayStyle else theme.style)
            val frame = FrameLayout(context).apply { background = windowBackground(context) }
            frame.addView(build(context, activity))
            activity.setContentView(frame)
            frame.measure(
                View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY),
            )
            frame.layout(0, 0, WIDTH, HEIGHT)
            val suffix = if (day) "_jour" else ""
            frame.captureRoboImage("${name}_${theme.name.lowercase()}$suffix.png")
        }
    }

    private fun inflate(context: Context, layout: Int): View =
        LayoutInflater.from(context).inflate(layout, FrameLayout(context), false)

    private fun windowBackground(context: Context) = TypedValue().let {
        context.theme.resolveAttribute(android.R.attr.windowBackground, it, true)
        context.getDrawable(it.resourceId)
    }

    private companion object {
        const val WIDTH = 1280
        const val HEIGHT = 800
    }
}
