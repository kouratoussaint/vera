package com.fasosoft.vera.core.sync

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import kotlin.concurrent.thread
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Protocole 3 : copie des données de Vera sur le téléphone, identique des deux côtés. */
class DataSyncTest {
    private class Duplex {
        val phoneIn = PipedInputStream(BUFFER)
        val veraOut = PipedOutputStream(phoneIn)
        val veraIn = PipedInputStream(BUFFER)
        val phoneOut = PipedOutputStream(veraIn)
    }

    private val qr = PairingCode.create("Vera", null, null)
    private val auth = SyncMessage.Auth("Téléphone", "0.4.0")
    private val welcome = SyncMessage.Welcome("Vera", "0.70.0", moving = false)

    private fun trip(id: Long, km: Double, points: Int = 3) = TripData(
        id = id,
        date = "2026-12-1${id % 10}",
        start = "07:${10 + id % 40}",
        minutes = 20,
        km = km,
        liters = 1.2,
        score = 8,
        points = VeraData.points(List(points) { 12.3714 + it * 0.0001 to -1.5197 + it * 0.0001 }),
    )

    private fun sample(trips: List<TripData> = listOf(trip(1, 11.6), trip(2, 38.2))) = VeraData(
        vehicle = VehicleData(1, "Corolla", "Toussaint", 148_320, "2026-12-12", listOf("Corolla"), listOf("Toussaint")),
        tasks = listOf(
            TaskData("vidange", "Vidange", intervalKm = 5000, lastKm = 145_000, urgency = "OK", wear = 0.66),
        ),
        papers = listOf(PaperData("assurance", "Assurance", "2026-12-31", 19, "SOON")),
        checks = ChecksData("2026-12-10", due = false, problems = listOf("Pression des pneus")),
        fills = listOf(
            FillData(1, "2026-11-20", 147_000, 40.0, 34_000),
            FillData(2, "2026-12-08", 147_600, 45.4, 38_600),
        ),
        trips = trips,
        engine = EngineData(connected = true, coolantC = 90, rpm = 800, voltage = 14.1, codes = emptyList()),
        air = AirData(available = true, on = true, ac = true, fan = 2, temperatureC = 24.4, outlets = listOf("FACE")),
        settings = SettingsData(
            "AURORE",
            SpeedData(true, "ville", listOf(ProfileData("ville", "Ville", 50)), 5, 3, 30),
            mapOf("appels" to true),
        ),
    )

    /** Une liaison : Vera sert [data], le téléphone copie dans [copy]. */
    private fun sync(
        data: VeraData,
        copy: PhoneCopy,
        phonePlaces: Boolean = false,
        veraPlaces: Boolean = false,
    ): SyncResult {
        val duplex = Duplex()
        val server = thread {
            try {
                val accepted = Handshake.accept(duplex.veraIn, duplex.veraOut, { qr.secret }, { welcome })
                LinkResponder.serve(accepted.link, {}, { pull ->
                    SyncDiff.answer(data.sections(pull.places && veraPlaces), pull, NOW)
                })
            } catch (_: SyncException) {
                // Fin de liaison
            } finally {
                duplex.veraOut.close()
            }
        }
        val (link, _) = Handshake.connect(duplex.phoneIn, duplex.phoneOut, qr.credentials(), auth)
        assertEquals(SyncProtocol.VERSION, link.protocol)
        val result = DataSync.phone(link, copy, phonePlaces)
        link.close()
        server.join(TIMEOUT)
        return result
    }

    @Test
    fun `premiere copie complete puis identique, sans positions par defaut`() {
        val copy = PhoneCopy()
        val result = sync(sample(), copy)
        assertTrue(result.identical)
        assertEquals(SyncSections.ALL.size, result.sections)
        assertEquals(NOW, copy.readAt)
        val trips = SyncRead.trips(copy)
        assertEquals(listOf(2L, 1L), trips.map { it.id })
        assertTrue(trips.all { it.points == null })
        assertEquals("Corolla", SyncRead.vehicle(copy)?.name)
        assertEquals(listOf("vidange"), SyncRead.tasks(copy).map { it.id })
        assertEquals("SOON", SyncRead.papers(copy).single().urgency)
        assertEquals(listOf("Pression des pneus"), SyncRead.checks(copy)?.problems)
        assertEquals(listOf(2L, 1L), SyncRead.fills(copy).map { it.id })
        assertEquals(90, SyncRead.engine(copy)?.coolantC)
        assertEquals(24.4, SyncRead.air(copy)?.temperatureC)
        assertEquals("ville", SyncRead.settings(copy)?.speed?.activeProfileId)
        sample().sections(false).forEach { (name, items) -> assertEquals(SyncHash.digest(items), copy.digest(name)) }
    }

    @Test
    fun `apres un trajet, seul ce qui a change repart`() {
        val copy = PhoneCopy()
        sync(sample(), copy)
        val before = sample()
        val after = before.copy(
            vehicle = before.vehicle.copy(odometerKm = 148_360),
            trips = before.trips + trip(3, 40.1),
            fills = before.fills.drop(1),
        )
        val result = sync(after, copy)
        assertTrue(result.identical)
        // Le compteur et le nouveau trajet ; le premier plein retiré
        assertEquals(2, result.received)
        assertEquals(1, result.removed)
        assertEquals(3, SyncRead.trips(copy).size)
        assertEquals(148_360, SyncRead.vehicle(copy)?.odometerKm)
        // Rien n'a changé : rien ne repart
        val again = sync(after, copy)
        assertEquals(0, again.received)
        assertTrue(again.identical)
    }

    @Test
    fun `positions seulement avec l'accord des deux cotes`() {
        val both = PhoneCopy()
        sync(sample(), both, phonePlaces = true, veraPlaces = true)
        assertEquals(6, SyncRead.trips(both).first().points?.size)
        val veraOnly = PhoneCopy()
        sync(sample(), veraOnly, phonePlaces = false, veraPlaces = true)
        assertNull(SyncRead.trips(veraOnly).first().points)
        val phoneOnly = PhoneCopy()
        sync(sample(), phoneOnly, phonePlaces = true, veraPlaces = false)
        assertNull(SyncRead.trips(phoneOnly).first().points)
        // Retirer l'accord efface les positions déjà copiées
        val result = sync(sample(), both, phonePlaces = false, veraPlaces = true)
        assertEquals(2, result.received)
        assertNull(SyncRead.trips(both).first().points)
    }

    @Test
    fun `gros carnet en plusieurs parts, copie gardee entre deux liaisons`() {
        val trips = List(60) { trip(it.toLong() + 1, it + 0.5, points = 4_000) }
        val data = sample(trips)
        val parts = SyncDiff.answer(data.sections(true), SyncMessage.Pull(places = true), NOW)
            .filterIsInstance<SyncMessage.Snapshot>().filter { it.section == SyncSections.TRIPS }
        assertTrue(parts.size > 1)
        assertTrue(parts.all { SyncMessage.encode(it).size < SyncProtocol.MAX_FRAME })
        val copy = PhoneCopy()
        assertTrue(sync(data, copy, phonePlaces = true, veraPlaces = true).identical)
        assertEquals(60, SyncRead.trips(copy).size)
        val reloaded = PhoneCopy.load(copy.save())
        assertEquals(copy.readAt, reloaded.readAt)
        assertEquals(copy.digest(SyncSections.TRIPS), reloaded.digest(SyncSections.TRIPS))
        assertEquals(0, sync(data, reloaded, phonePlaces = true, veraPlaces = true).received)
        assertNull(PhoneCopy.load("illisible").readAt)
        assertNull(PhoneCopy.load(null).readAt)
    }

    @Test
    fun `un element abime ou un message inattendu sont refuses`() {
        val copy = PhoneCopy()
        val item = SyncItem("fill:1", "0000000000000000", JsonPrimitive(1))
        assertFalse(item.intact())
        val snapshot = SyncMessage.Snapshot(SyncSections.FUEL, NOW, listOf(item))
        assertThrows(SyncException::class.java) { copy.apply(snapshot) }
        assertThrows(SyncException::class.java) { copy.apply(SyncMessage.Ping(1, "")) }
        // Une section qui ne correspond pas est signalée
        assertEquals(listOf("fuel"), copy.apply(SyncMessage.Synced(NOW, mapOf("fuel" to "autre"))))
        assertNull(copy.readAt)
        assertEquals(1, SyncDiff.split(emptyList()).size)
    }

    @Test
    fun `un telephone au protocole 2 se relie toujours, sans les donnees`() {
        val hello = SyncMessage.encode(SyncMessage.Hello(2, qr.pairId, "AAAAAAAAAAAAAAAAAAAAAA=="))
        val input = ByteArrayInputStream(ByteArrayOutputStream().also { Frames.write(it, hello) }.toByteArray())
        val output = ByteArrayOutputStream()
        // La poignée de main continue (défi envoyé), puis s'arrête faute de suite
        val error = assertThrows(SyncException::class.java) {
            Handshake.accept(input, output, { qr.secret }, { welcome })
        }
        assertEquals(SyncFailure.CLOSED, error.reason)
        val challenge = SyncMessage.decode(Frames.read(ByteArrayInputStream(output.toByteArray())))
        assertNotNull(challenge as? SyncMessage.Challenge)
        assertEquals(SyncProtocol.VERSION, (challenge as SyncMessage.Challenge).protocol)
    }

    private companion object {
        const val BUFFER = 1 shl 20
        const val TIMEOUT = 10_000L
        const val NOW = 1_765_569_600_000L
    }
}
