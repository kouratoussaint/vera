package com.fasosoft.vera.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.AirRows
import com.fasosoft.vera.core.support.CanAir
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityTilesBinding
import com.fasosoft.vera.device.Autoradio
import com.fasosoft.vera.device.CarCan
import com.fasosoft.vera.feature.assistant.pro.HealthScore
import com.fasosoft.vera.feature.assistant.pro.ProSpeech
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.followup.FollowUpActivity
import com.fasosoft.vera.fuel.FuelActivity
import com.fasosoft.vera.obd.EngineActivity
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.speed.SpeedSettingsActivity
import com.fasosoft.vera.trips.TripsActivity
import com.fasosoft.vera.ui.home.homeUi
import com.fasosoft.vera.vehicle.AirActivity
import com.fasosoft.vera.vehicle.ChecksActivity
import com.fasosoft.vera.vehicle.GarageReportActivity
import com.fasosoft.vera.vehicle.VehicleActivity
import com.fasosoft.vera.vehicle.VehicleHealthActivity
import com.fasosoft.vera.vehicle.healthColor
import com.fasosoft.vera.vehicle.healthLabel
import java.time.LocalDate

/**
 * Voiture (v0.43, entrée de la barre du bas) : tout ce qui concerne le véhicule, en huit grandes
 * tuiles : vitesse, suivi, carburant, moteur, trajets, clim (v0.59, à la place de santé, passée en
 * bandeau au-dessus des tuiles), fiche et rapport pour le garagiste.
 * v0.49 : Suivi, Carburant et Moteur montrent leur valeur du moment (voir CarTiles.kt).
 */
class CarActivity : VeraActivity() {
    private lateinit var binding: ActivityTilesBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTilesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.title.setText(R.string.car_title)
        binding.dock.bind(this, DockView.Destination.CAR)
        // v0.56 : contrôles avant départ, en barre sous les tuiles
        binding.more.visibility = View.VISIBLE
        binding.moreTitle.setText(R.string.checks_title)
        binding.more.setOnClickListener { open(ChecksActivity::class.java) }
    }

    override fun onResume() {
        super.onResume()
        fillTiles(binding.tiles, tiles(), COLUMNS)
        health()
        val preferences = VeraPreferences(this)
        val problems = preferences.checksProblems
        // v0.60 : les points à régler passent avant la date du contrôle
        binding.moreValue.text = if (problems.isEmpty()) {
            ChecksActivity.statusText(this, preferences.checksDone, LocalDate.now())
        } else {
            getString(R.string.checks_more_problems, problems.joinToString(", "))
        }
    }

    private fun tiles(): List<Tile> {
        val profile = VeraState.speedSettings.value.activeProfile
        val trips = VeraState.followUp.trips.value.size
        val home = homeUi(this, VeraPreferences(this))
        return listOf(
            Tile(
                R.string.nav_speed,
                R.drawable.ic_m_gauge,
                getString(R.string.speed_profile_chip, profile.name, profile.limitKmh),
            ) {
                open(SpeedSettingsActivity::class.java)
            },
            Tile(R.string.nav_follow_up, R.drawable.ic_m_calendar, followUpText(home)) {
                open(FollowUpActivity::class.java)
            },
            Tile(R.string.nav_fuel, R.drawable.ic_m_fuel, fuelText(home)) {
                open(FuelActivity::class.java)
            },
            Tile(R.string.nav_engine, R.drawable.ic_m_activity, engineText(home)) {
                open(EngineActivity::class.java)
            },
            Tile(R.string.settings_hub_trips, R.drawable.ic_m_route, getString(R.string.car_trips, trips)) {
                open(TripsActivity::class.java)
            },
            // v0.59 : la santé passe en bandeau, la clim prend sa place
            Tile(R.string.air_title, R.drawable.ic_m_wind, airText()) {
                open(AirActivity::class.java)
            },
            Tile(R.string.vehicle_title, R.drawable.ic_m_file, getString(R.string.car_sheet)) {
                open(VehicleActivity::class.java)
            },
            Tile(R.string.car_report_title, R.drawable.ic_m_qr, getString(R.string.car_report)) {
                open(GarageReportActivity::class.java)
            },
        )
    }

    /** v0.59 : santé en tête (score sur 100, état, ce qui est à voir) ; un appui ouvre le détail. */
    private fun health() {
        val report = HealthScore.compute(
            VeraState.followUp.snapshot.value?.followUp ?: FollowUp(),
            VeraState.obd.value.snapshot,
            LocalDate.now(),
        )
        val sentence = ProSpeech.french().health(report)
        binding.banner.visibility = View.VISIBLE
        binding.bannerScore.text = report.score.toString()
        binding.bannerScore.setTextColor(themeColor(healthColor(report.score)))
        binding.bannerTitle.text = getString(R.string.car_health_banner, getString(healthLabel(report.score)))
        binding.bannerValue.text = sentence
        binding.banner.contentDescription = sentence
        binding.banner.setOnClickListener { open(VehicleHealthActivity::class.java) }
    }

    private fun airText(): String {
        if (!Autoradio.current.available) return getString(R.string.air_tile_none)
        return CanAir.read(CarCan.values.value)?.let(AirRows::summary) ?: getString(R.string.air_tile_none)
    }

    private fun open(target: Class<*>) = startActivity(Intent(this, target))

    private companion object {
        const val COLUMNS = 4
    }
}
