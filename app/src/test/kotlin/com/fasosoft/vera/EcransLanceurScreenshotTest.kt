package com.fasosoft.vera

import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.data.followup.setOdometer
import com.fasosoft.vera.databinding.LayoutDrivingBinding
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.followup.FollowUpActivity
import com.fasosoft.vera.fuel.FuelActivity
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.service.ConversationState
import com.fasosoft.vera.service.ListeningState
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.speed.SpeedSettingsActivity
import com.fasosoft.vera.trips.TripsActivity
import com.fasosoft.vera.ui.SettingsActivity
import com.fasosoft.vera.ui.VeraTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Captures des écrans de la DA sans maquette (ADR 0016, v0.20) en Aurore de nuit, à 1280 × 800 :
 * écoute, mode conduite, Vitesse, Suivi, Carburant, carnet de trajets et Réglages, avec des
 * données d'exemple. Avec `lanceur_aurore`, `applis_aurore` et `reglages_aurore`
 * ([LanceurScreenshotTest]), ce sont les dix écrans principaux du mode lanceur.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-mdpi")
class EcransLanceurScreenshotTest {
    private val theme = VeraTheme.AURORE

    @Test
    fun ecoute() {
        useTheme()
        // L'écran ne montre une phrase entendue qu'après avoir vu l'écoute commencer
        VeraState.updateListening(ListeningState.Listening("quelle est ma"))
        ConversationState.update(true)
        val controller = Robolectric.buildActivity(ListeningActivity::class.java).setup()
        idle()
        VeraState.updateListening(ListeningState.Heard("quelle est ma consommation"))
        ConversationState.replied("Ta consommation moyenne est de 7,6 litres aux 100 kilomètres.")
        idle()
        controller.get().window.decorView.capture("ecran_ecoute.png")
        controller.pause().stop().destroy()
        ConversationState.update(false)
        VeraState.updateListening(ListeningState.Idle)
    }

    /** v0.40 : les 30 essais sur l'autoradio, quelques-uns déjà cochés. */
    @Test
    fun essais() {
        useTheme()
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        com.fasosoft.vera.support.TrialStore.clear(context)
        com.fasosoft.vera.support.TrialStore.set(context, "service", com.fasosoft.vera.core.support.TrialResult.OK)
        com.fasosoft.vera.support.TrialStore.set(context, "reveil", com.fasosoft.vera.core.support.TrialResult.OK)
        com.fasosoft.vera.support.TrialStore.set(
            context,
            "demarrage",
            com.fasosoft.vera.core.support.TrialResult.PROBLEM,
        )
        val controller = Robolectric.buildActivity(com.fasosoft.vera.trials.TrialsActivity::class.java).setup()
        idle()
        controller.get().window.decorView.capture("ecran_essais.png")
        controller.pause().stop().destroy()
        com.fasosoft.vera.support.TrialStore.clear(context)
    }

    /** v0.39 : pendant que Vera parle, le bouton « Arrête de parler » flotte au-dessus de la barre. */
    @Test
    fun vitesseQuandVeraParle() {
        useTheme()
        ConversationState.speaking(true)
        val controller = Robolectric.buildActivity(SpeedSettingsActivity::class.java).setup()
        idle()
        controller.get().window.decorView.capture("ecran_vera_parle.png")
        controller.pause().stop().destroy()
        ConversationState.speaking(false)
    }

    @Test
    fun conduite() {
        useTheme()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val context = ContextThemeWrapper(activity, theme.style)
        val binding = LayoutDrivingBinding.inflate(LayoutInflater.from(context), FrameLayout(context), false)
        binding.drivingSpeed.text = "72"
        binding.drivingLimit.text = context.getString(R.string.speed_profile_chip, "Route", 90)
        binding.root.visibility = View.VISIBLE
        val frame = FrameLayout(context)
        frame.addView(binding.root)
        activity.setContentView(frame)
        frame.capture("ecran_conduite.png")
    }

    /** v0.67 : le bandeau « Ralentis » posé en haut d'une autre appli (ici un fond neutre). */
    @Test
    fun bandeauRalentis() {
        useTheme()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val context = ContextThemeWrapper(activity, theme.style)
        val binding = com.fasosoft.vera.databinding.LayoutSpeedAlertBannerBinding.inflate(
            LayoutInflater.from(context),
            FrameLayout(context),
            false,
        )
        binding.bannerSpeed.text = "98"
        binding.bannerLimit.text = context.getString(R.string.alert_limit, 90, "Route")
        val frame = FrameLayout(context).apply { setBackgroundColor(android.graphics.Color.rgb(60, 72, 88)) }
        frame.addView(
            binding.root,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT),
        )
        activity.setContentView(frame)
        frame.capture("bandeau_ralentis.png")
    }

    @Test
    fun vitesse() = screen(SpeedSettingsActivity::class.java, "ecran_vitesse.png")

    @Test
    fun suivi() {
        sampleData()
        screen(FollowUpActivity::class.java, "ecran_suivi.png")
    }

    @Test
    fun carburant() {
        sampleData()
        screen(FuelActivity::class.java, "ecran_carburant.png")
    }

    @Test
    fun trajets() {
        sampleData()
        screen(TripsActivity::class.java, "ecran_trajets.png")
    }

    /** v0.77 : un trajet touché, son détail à gauche ; « Tout replier ». */
    @Test
    fun trajetsDetail() {
        sampleData()
        useTheme()
        val controller = Robolectric.buildActivity(TripsActivity::class.java).setup()
        idle()
        val activity = controller.get()
        activity.findViewById<android.view.View>(com.fasosoft.vera.R.id.tripCard).performClick()
        idle()
        activity.window.decorView.capture("ecran_trajets_detail.png")
        activity.findViewById<android.view.View>(com.fasosoft.vera.R.id.tripsFoldAll).performClick()
        idle()
        activity.window.decorView.capture("ecran_trajets_replie.png")
        controller.pause().stop().destroy()
    }

    @Test
    fun reglages() = screen(SettingsActivity::class.java, "ecran_reglages.png")

    /** v0.43 : Voiture, huit tuiles ; v0.49 : Suivi, Carburant et Moteur avec leur valeur. */
    @Test
    fun voiture() {
        sampleData()
        val before = VeraState.obd.value
        VeraState.updateObd {
            it.copy(
                status = com.fasosoft.vera.service.ObdStatus.CONNECTED,
                snapshot = com.fasosoft.vera.feature.obd.ObdSnapshot(
                    connected = true,
                    readings = com.fasosoft.vera.feature.obd.EngineReadings(
                        coolantC = 89,
                        rpm = 2_150,
                        speedKmh = 0,
                        voltage = 14.1,
                        fuelLevelPercent = 62,
                    ),
                    codes = emptyList(),
                ),
            )
        }
        screen(com.fasosoft.vera.ui.CarActivity::class.java, "ecran_voiture.png")
        VeraState.updateObd { before }
    }

    /** v0.64.1 : l'écran Sauvegarde, avec Google Drive sur sa propre ligne. */
    @Test
    fun sauvegarde() = screen(com.fasosoft.vera.support.BackupActivity::class.java, "ecran_sauvegarde.png")

    /** v0.62 : les réglages de conduite, avec les positions des trajets. */
    @Test
    fun conduiteEtPositions() =
        screen(com.fasosoft.vera.support.DataActivity::class.java, "ecran_donnees_positions.png")

    /** v0.61 : la page « Que dire à Vera ». */
    @Test
    fun queDire() = screen(com.fasosoft.vera.support.PhrasesActivity::class.java, "ecran_que_dire.png")

    /** v0.59 : écran Clim (sans boîtier CAN dans les tests : message d'attente et annonce). */
    @Test
    fun clim() = screen(com.fasosoft.vera.vehicle.AirActivity::class.java, "ecran_clim.png")

    /** v0.58 : les groupes de réglages (l'ancien « Avancé »). */
    @Test
    fun groupesDeReglages() {
        screen(com.fasosoft.vera.ui.DrivingSettingsActivity::class.java, "ecran_reglages_conduite.png")
        screen(com.fasosoft.vera.ui.AnnouncementsActivity::class.java, "ecran_reglages_annonces.png")
        screen(com.fasosoft.vera.ui.DiagnosticSettingsActivity::class.java, "ecran_reglages_diagnostic.png")
        screen(com.fasosoft.vera.ui.OnlineSettingsActivity::class.java, "ecran_reglages_en_ligne.png")
        screen(com.fasosoft.vera.ui.AboutActivity::class.java, "ecran_reglages_a_propos.png")
    }

    /** v0.43 : le mode conduite couvre un écran ordinaire au-dessus de 10 km/h. */
    @Test
    fun conduiteSurUnEcran() {
        useTheme()
        com.fasosoft.vera.service.VeraState.updateSpeed(com.fasosoft.vera.service.LiveSpeed(speedKmh = 72))
        val controller = Robolectric.buildActivity(com.fasosoft.vera.fuel.FuelActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(3))
        controller.get().window.decorView.capture("ecran_conduite_partout.png")
        controller.pause().stop().destroy()
        com.fasosoft.vera.service.VeraState.updateSpeed(com.fasosoft.vera.service.LiveSpeed())
    }

    /** v0.65 : l'écran « Ralentis » par-dessus un écran ordinaire (Carburant), de nuit et de jour. */
    @Test
    fun alerteDeVitesse() {
        val speed = com.fasosoft.vera.service.LiveSpeed(speedKmh = 98, alerting = true)
        listOf("ecran_alerte_vitesse.png" to false, "ecran_alerte_vitesse_jour.png" to true).forEach { (file, day) ->
            useTheme()
            if (day) {
                com.fasosoft.vera.data.VeraPreferences(RuntimeEnvironment.getApplication()).dayNight =
                    com.fasosoft.vera.ui.DayNightMode.DAY
            }
            com.fasosoft.vera.service.VeraState.updateSpeed(speed)
            val controller = Robolectric.buildActivity(com.fasosoft.vera.fuel.FuelActivity::class.java).setup()
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2))
            controller.get().window.decorView.capture(file)
            controller.pause().stop().destroy()
        }
        com.fasosoft.vera.data.VeraPreferences(RuntimeEnvironment.getApplication()).dayNight =
            com.fasosoft.vera.ui.DayNightMode.AUTO
        com.fasosoft.vera.service.VeraState.updateSpeed(com.fasosoft.vera.service.LiveSpeed())
    }

    private fun <T : ComponentActivity> screen(type: Class<T>, file: String) {
        useTheme()
        val controller = Robolectric.buildActivity(type).setup()
        idle()
        controller.get().window.decorView.capture(file)
        controller.pause().stop().destroy()
    }

    /** Compteur, une vidange faite, quatre pleins (courbe) et quelques trajets ; attend que Room les ait rendus. */
    private fun sampleData() {
        val repository = VeraState.followUp
        if (repository.trips.value.size >= TRIPS) return
        val today = LocalDate.now()
        repository.setOdometer(148_320, today)
        repository.recordDone("vidange", 145_000, today.minusMonths(2))
        repository.addFuel(FuelFill(0, today.minusDays(50), 145_900, 38.0, 32_300))
        repository.addFuel(FuelFill(0, today.minusDays(35), 146_450, 44.5, 37_800))
        repository.addFuel(FuelFill(0, today.minusDays(19), 147_000, 40.0, 34_000))
        repository.addFuel(FuelFill(0, today.minusDays(4), 147_600, 45.4, 38_600))
        listOf(
            TripEntry(date = today, start = LocalTime.of(7, 55), minutes = 22, km = 11.6, liters = 0.9, amount = 675),
            TripEntry(date = today.minusDays(1), start = LocalTime.of(17, 30), minutes = 48, km = 38.2, liters = 2.9),
            TripEntry(date = today.minusDays(1), start = LocalTime.of(7, 40), minutes = 35, km = 18.2, liters = 1.4),
            TripEntry(date = today.minusDays(3), start = LocalTime.of(12, 10), minutes = 95, km = 102.5, liters = 7.8),
        ).forEach(repository::addTrip)
        repeat(WAIT_STEPS) {
            if (repository.trips.value.size >= TRIPS && repository.snapshot.value?.followUp?.fuel?.size == FILLS) return
            idle()
            Thread.sleep(WAIT_MS)
        }
    }

    private fun useTheme() {
        VeraPreferences(RuntimeEnvironment.getApplication()).theme = theme
        VeraState.updateTheme(theme)
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun View.capture(file: String) {
        measure(
            View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY),
        )
        layout(0, 0, WIDTH, HEIGHT)
        this.captureRoboImage(file)
    }

    private companion object {
        const val WIDTH = 1280
        const val HEIGHT = 800
        const val TRIPS = 4
        const val FILLS = 4
        const val WAIT_STEPS = 50
        const val WAIT_MS = 100L
    }
}
