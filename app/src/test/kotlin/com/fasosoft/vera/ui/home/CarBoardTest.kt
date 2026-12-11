package com.fasosoft.vera.ui.home

import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.feature.followup.Deadline
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.MaintenanceTask
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.ObdSnapshot
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.service.GpsStatus
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.service.ObdUiState
import com.fasosoft.vera.service.TripState
import com.fasosoft.vera.ui.views.OrbState
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.49 : ordre des lignes du bloc Voiture et choix du bandeau. */
class CarBoardTest {
    private val today = LocalDate.of(2026, 12, 9)

    private val readings =
        EngineReadings(coolantC = 89, rpm = 2_150, speedKmh = 72, voltage = 14.1, fuelLevelPercent = 62)

    private val followUp = FollowUp(
        odometer = Odometer(148_320, today),
        tasks = listOf(
            MaintenanceTask("vidange", "Vidange", "la vidange", 5_000, 6, 144_560, LocalDate.of(2026, 10, 20)),
        ),
        deadlines = emptyList(),
        fuel = emptyList(),
    )

    @Test
    fun `tout va bien - carburant, entretien, moteur`() {
        val items = CarBoard.items(ui())
        assertEquals(
            listOf(CarItem.Fuel::class, CarItem.Service::class, CarItem.EngineOk::class),
            items.map {
                it::class
            },
        )
        assertNull(CarBoard.banner(ui()))
    }

    @Test
    fun `un code defaut passe en tete et ouvre le bandeau`() {
        val ui = ui(codes = listOf("P0171"))
        val first = CarBoard.items(ui).first()
        assertTrue(first is CarItem.EngineAlert && first.codes == listOf("P0171"))
        assertEquals(CarLevel.ALERT, first.level)
        assertEquals(first, CarBoard.banner(ui))
    }

    @Test
    fun `surchauffe et batterie faible moteur tournant sont des alertes`() {
        val hot = CarBoard.items(ui(readings = readings.copy(coolantC = 108))).first() as CarItem.EngineAlert
        assertEquals(108, hot.hotC)
        val weak = CarBoard.items(ui(readings = readings.copy(voltage = 11.6))).first() as CarItem.EngineAlert
        assertEquals(11.6, weak.lowVolts!!, 0.0)
    }

    @Test
    fun `batterie basse moteur coupe n'est pas une alerte`() {
        val off = ui(readings = readings.copy(voltage = 11.9, rpm = 0))
        assertTrue(CarBoard.items(off).none { it is CarItem.EngineAlert })
    }

    @Test
    fun `echeance a 30 jours dans le bloc, a 7 jours dans le bandeau`() {
        val far = ui(deadlineIn = 23)
        assertEquals(CarItem.Deadline("Assurance", 23), CarBoard.items(far).first())
        assertNull(CarBoard.banner(far))
        val near = ui(deadlineIn = 5)
        assertEquals(CarItem.Deadline("Assurance", 5), CarBoard.banner(near))
        assertTrue(CarBoard.items(ui(deadlineIn = 45)).none { it is CarItem.Deadline })
    }

    @Test
    fun `le trajet en cours passe avant l'entretien, trois lignes au plus`() {
        val items = CarBoard.items(ui(codes = listOf("P0171"), deadlineIn = 5, trip = TripState(24, 18.4, 1.3)))
        assertEquals(
            listOf(CarItem.EngineAlert::class, CarItem.Deadline::class, CarItem.Fuel::class),
            items.map { it::class },
        )
        val calm = CarBoard.items(ui(trip = TripState(24, 18.4, 1.3)))
        assertEquals(CarItem.Trip(24, 18.4), calm[1])
    }

    @Test
    fun `sans boitier OBD, seul le suivi parle`() {
        val items = CarBoard.items(ui(connected = false))
        assertEquals(listOf(CarItem.Service::class), items.map { it::class })
    }

    private fun ui(
        codes: List<String> = emptyList(),
        readings: EngineReadings = this.readings,
        deadlineIn: Long? = null,
        trip: TripState? = null,
        connected: Boolean = true,
    ) = HomeUi(
        now = LocalDateTime.of(2026, 12, 9, 16, 51),
        firstName = "",
        speedKmh = 72,
        settings = SpeedSettings.defaults(SpeedPhrases.loadFrench()),
        alerting = false,
        gps = GpsStatus.OK,
        obd = ObdUiState(
            status = if (connected) ObdStatus.CONNECTED else ObdStatus.OFF,
            snapshot = ObdSnapshot(connected = connected, readings = readings, codes = codes),
        ),
        trip = trip,
        followUp = followUp.copy(
            deadlines = listOfNotNull(
                deadlineIn?.let { Deadline("assurance", "Assurance", "l'assurance", today.plusDays(it)) },
            ),
        ),
        tankLiters = 50,
        voice = VoiceStatus.READY,
        wakeWord = true,
        backgroundLocation = true,
        orb = OrbState.IDLE,
    )
}
