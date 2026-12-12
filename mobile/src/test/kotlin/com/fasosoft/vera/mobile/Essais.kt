package com.fasosoft.vera.mobile

import android.content.Context
import com.fasosoft.vera.core.sync.AirData
import com.fasosoft.vera.core.sync.ChecksData
import com.fasosoft.vera.core.sync.EngineData
import com.fasosoft.vera.core.sync.FillData
import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.ProfileData
import com.fasosoft.vera.core.sync.SettingsData
import com.fasosoft.vera.core.sync.SpeedData
import com.fasosoft.vera.core.sync.SyncHash
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.core.sync.TripData
import com.fasosoft.vera.core.sync.VehicleData
import com.fasosoft.vera.core.sync.VeraData
import java.time.LocalDate

/** Aides des essais Robolectric (le coffre d'Android n'y existe pas). */
internal object Essais {
    /** Une Vera associée, au secret illisible : l'appli s'ouvre sur l'accueil. */
    fun associer(context: Context) {
        context.getSharedPreferences("vera_mobile_association", Context.MODE_PRIVATE).edit()
            .putString("id", "essai").commit()
    }

    /** Les données des maquettes (Corolla 2014, 148 320 km…), comme Vera les enverrait. */
    fun vera(today: LocalDate = LocalDate.now()): VeraData {
        fun day(offset: Long) = today.minusDays(offset).toString()
        return VeraData(
            vehicle = VehicleData(1, "Toyota Corolla 2014 · 11 GH 4521", "Awa", 148_320, day(0)),
            tasks = listOf(
                TaskData(
                    "oil",
                    "Vidange",
                    10_000,
                    12,
                    remainingKm = 1240,
                    remainingDays = 150,
                    urgency = "OK",
                    wear = 0.82,
                ),
                TaskData("air", "Filtre à air", 15_000, remainingKm = 8200, urgency = "OK", wear = 0.45),
                TaskData("pads", "Plaquettes avant", 40_000, remainingKm = 21_000, urgency = "OK", wear = 0.3),
                TaskData(
                    "belt",
                    "Courroie de distribution",
                    intervalMonths = 84,
                    remainingDays = 2190,
                    urgency = "OK",
                    wear = 0.12,
                ),
            ),
            papers = listOf(
                PaperData("ins", "Assurance", today.plusDays(23).toString(), 23, "OK"),
                PaperData("vt", "Visite technique", today.plusDays(120).toString(), 120, "OK"),
                PaperData("reg", "Carte grise"),
                PaperData("lic", "Permis de conduire", "2031-05-01", 1600, "OK"),
            ),
            checks = ChecksData(day(4), due = true, problems = listOf("Lave-glace presque vide")),
            fills = listOf(
                FillData(1, day(19), 146_960, 42.0, 35_700),
                FillData(2, day(11), 147_450, 35.0, 29_750),
                FillData(3, day(4), 148_012, 40.0, 34_000),
            ),
            trips = listOf(
                TripData(1, day(0), "18:12", 24, 18.4, purpose = "PERSO", score = 8),
                TripData(2, day(0), "07:40", 25, 12.1, purpose = "PRO", score = 9),
                TripData(3, day(1), "17:55", 45, 26.3, purpose = "PRO", score = 7),
                TripData(4, day(1), "12:10", 12, 4.8, purpose = "PERSO", score = 9),
            ),
            engine = EngineData(
                connected = true, coolantC = 89, rpm = 820, voltage = 14.1, loadPercent = 32,
                fuelLevelPercent = 62, ambientC = 34, intakeC = 41, codes = emptyList(),
            ),
            air = AirData(true, on = true, ac = true, fan = 2, temperatureC = 24.0, outlets = listOf("FACE", "FEET")),
            settings = reglages(),
        )
    }

    /** Réglages de Vera des maquettes : Aurore, Ville · Route · Autoroute à 50 · 90 · 110. */
    private fun reglages() = SettingsData(
        "AURORE",
        SpeedData(
            true,
            "ville",
            listOf(
                ProfileData("ville", "Ville", 50),
                ProfileData("route", "Route", 90),
                ProfileData("autoroute", "Autoroute", 110),
            ),
            3,
            3,
            30,
        ),
        mapOf("appels" to true, "clim" to true, "bilan" to true, "controles" to true, "pause" to false),
    )

    /** La copie du téléphone après une synchronisation complète de [data]. */
    fun copie(data: VeraData = vera(), readAt: Long = System.currentTimeMillis()): PhoneCopy {
        val copy = PhoneCopy()
        val sections = data.sections(places = false)
        sections.forEach { (name, items) -> copy.apply(SyncMessage.Snapshot(name, readAt, items)) }
        copy.apply(SyncMessage.Synced(readAt, sections.mapValues { SyncHash.digest(it.value) }))
        return copy
    }
}
