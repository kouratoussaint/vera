package com.fasosoft.vera.core.sync

import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.time.LocalDate
import kotlin.concurrent.thread
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Protocole 4 : changements du téléphone, vérifiés, gardés, appliqués à l'arrêt une seule fois. */
class ChangeTest {
    private val today = LocalDate.of(2026, 12, 12)
    private val fill = FuelEntryChange("2026-12-12", 148_400, 38.0, 32_300)

    private fun fuel(value: FuelEntryChange = fill) =
        ChangeSync.change(ChangeKinds.FUEL_ENTRY, value, FuelEntryChange.serializer(), NOW)

    private fun setting(key: String, value: kotlinx.serialization.json.JsonElement) =
        ChangeSync.change(ChangeKinds.SETTING, SettingChange(key, value), SettingChange.serializer(), NOW)

    @Test
    fun `verification des valeurs et de la liste blanche`() {
        assertNull(ChangeCheck.validate(fuel(), today))
        assertEquals(ChangeStates.INVALID, ChangeCheck.validate(fuel(fill.copy(liters = 0.0)), today))
        assertEquals(ChangeStates.INVALID, ChangeCheck.validate(fuel(fill.copy(liters = 900.0)), today))
        assertEquals(ChangeStates.INVALID, ChangeCheck.validate(fuel(fill.copy(date = "2027-01-30")), today))
        assertEquals(ChangeStates.INVALID, ChangeCheck.validate(fuel(fill.copy(date = "demain")), today))
        val unknown = fuel().copy(kind = "ENGINE_START")
        assertEquals(ChangeStates.UNKNOWN, ChangeCheck.validate(unknown, today))
        assertEquals(ChangeStates.INVALID, ChangeCheck.validate(fuel().copy(payload = JsonPrimitive(3)), today))
        // Liste blanche : jamais internet, la sauvegarde, les boîtiers, les essais, les téléphones
        listOf("internet", "backup.password", "obd.host", "can.watch", "trials", "phones", "announce.radio").forEach {
            assertEquals(it, ChangeStates.FORBIDDEN, ChangeCheck.validate(setting(it, JsonPrimitive(true)), today))
        }
        assertNull(ChangeCheck.validate(setting(SettingKeys.THEME, JsonPrimitive("LAGON")), today))
        assertNull(ChangeCheck.validate(setting("speed.limit.ville", JsonPrimitive(50)), today))
        assertNull(ChangeCheck.validate(setting("announce.clim", JsonPrimitive(true)), today))
        // v1.1.2 : rappel de la ceinture
        assertNull(ChangeCheck.validate(setting("announce.ceinture", JsonPrimitive(false)), today))
        assertEquals(
            ChangeStates.INVALID,
            ChangeCheck.validate(setting("announce.ceinture", JsonPrimitive("non")), today),
        )
        assertNull(ChangeCheck.validate(setting(SettingKeys.FREE_LAYOUT, JsonNull), today))
        assertEquals(
            ChangeStates.INVALID,
            ChangeCheck.validate(setting("speed.limit.ville", JsonPrimitive("50")), today),
        )
        assertEquals(
            ChangeStates.INVALID,
            ChangeCheck.validate(setting(SettingKeys.DRIVER_NAME, JsonPrimitive(" ")), today),
        )
        val done = ChangeSync.change(
            ChangeKinds.MAINTENANCE_DONE,
            MaintenanceDoneChange("vidange", "2026-12-12", 148_400),
            MaintenanceDoneChange.serializer(),
            NOW,
        )
        assertNull(ChangeCheck.validate(done, today))
        val schedule = ChangeSync.change(
            ChangeKinds.SCHEDULE,
            ScheduleChange("vidange", intervalKm = 0),
            ScheduleChange.serializer(),
            NOW,
        )
        assertEquals(ChangeStates.INVALID, ChangeCheck.validate(schedule, today))
        val checks = ChangeSync.change(
            ChangeKinds.CHECK_DONE,
            CheckDoneChange("2026-12-12", List(11) { "Pneu $it" }),
            CheckDoneChange.serializer(),
            NOW,
        )
        assertEquals(ChangeStates.INVALID, ChangeCheck.validate(checks, today))
        val paper = ChangeSync.change(ChangeKinds.PAPER, PaperChange("assurance", null), PaperChange.serializer(), NOW)
        assertNull(ChangeCheck.validate(paper, today))
    }

    @Test
    fun `un meme identifiant n'est enregistre qu'une fois, et garde son etat`() {
        val book = ChangeBook()
        val change = fuel()
        assertEquals(ChangeStates.QUEUED, book.receive(change, NOW, today).state)
        assertEquals(ChangeStates.QUEUED, book.receive(change, NOW + 1, today).state)
        assertEquals(1, book.pending().size)
        book.settle(change.id, null, NOW + 5)
        book.settle(change.id, ChangeStates.CONFLICT, NOW + 9)
        val ack = book.receive(change, NOW + 10, today)
        assertEquals(SyncMessage.Ack(listOf(change.id), ChangeStates.APPLIED, null, NOW + 5), ack)
        assertTrue(book.pending().isEmpty())
        val bad = fuel(fill.copy(liters = -1.0))
        assertEquals(ChangeStates.REJECTED, book.receive(bad, NOW, today).state)
        assertEquals(ChangeStates.INVALID, book.ack(bad.id)?.reason)
        assertEquals(ChangeStates.INVALID, book.receive(fuel().copy(id = ""), NOW, today).reason)
        val loaded = ChangeBook.load(book.save())
        assertEquals(ack, loaded.ack(change.id))
        assertEquals(book.recent(5), loaded.recent(5))
        assertNull(ChangeBook.load("illisible").ack(change.id))
    }

    @Test
    fun `les changements en attente ne sont jamais oublies`() {
        val book = ChangeBook()
        val waiting = fuel()
        book.receive(waiting, 0, today)
        repeat(ChangeBook.KEEP + 20) { book.receive(fuel(fill.copy(liters = -1.0)), it + 1L, today) }
        assertEquals(listOf(waiting.id), book.pending().map { it.change.id })
        assertTrue(book.recent(Int.MAX_VALUE).size <= ChangeBook.KEEP)
    }

    @Test
    fun `un plein recu en roulant n'est applique qu'a l'arret, une seule fois`() {
        val book = ChangeBook()
        var moving = true
        val applied = mutableListOf<FuelEntryChange>()
        fun applyPending() = book.pending().forEach {
            applied += ChangeCheck.read(it.change, FuelEntryChange.serializer())
            book.settle(it.change.id, null, NOW + 60_000)
        }
        val duplex = Duplex()
        val qr = PairingCode.create("Vera", null, null)
        val server = thread {
            try {
                val accepted = Handshake.accept(duplex.veraIn, duplex.veraOut, { qr.secret }, { WELCOME })
                LinkResponder.serve(accepted.link, {}, null) { change ->
                    val ack = book.receive(change, NOW, today)
                    if (!moving) applyPending()
                    book.ack(change.id) ?: ack
                }
            } catch (_: SyncException) {
                // Fin de liaison
            } finally {
                duplex.veraOut.close()
            }
        }
        val (link, _) = Handshake.connect(duplex.phoneIn, duplex.phoneOut, qr.credentials(), AUTH)
        assertEquals(SyncProtocol.VERSION, link.protocol)
        val change = fuel()
        assertEquals(ChangeStates.QUEUED, ChangeSync.phone(link, change).state)
        assertEquals(ChangeStates.QUEUED, ChangeSync.phone(link, change).state)
        assertTrue(applied.isEmpty())
        moving = false
        val ack = ChangeSync.phone(link, change)
        assertEquals(ChangeStates.APPLIED, ack.state)
        assertEquals(NOW + 60_000, ack.at)
        assertEquals(ChangeStates.APPLIED, ChangeSync.phone(link, change).state)
        assertEquals(listOf(fill), applied)
        val forbidden = setting("internet", JsonPrimitive(true))
        assertEquals(ChangeStates.FORBIDDEN, ChangeSync.phone(link, forbidden).reason)
        link.close()
        server.join(TIMEOUT)
    }

    @Test
    fun `l'empreinte vue par le telephone accompagne le changement`() {
        val data = VeraData(
            vehicle = VehicleData(1, "Corolla", "Toussaint"),
            tasks = listOf(TaskData("vidange", "Vidange", intervalKm = 5000)),
            settings = SettingsData(
                "AURORE",
                SpeedData(true, "ville", listOf(ProfileData("ville", "Ville", 50)), 5, 3, 30),
            ),
        )
        val copy = PhoneCopy()
        SyncDiff.answer(data.sections(false), copy.pull(), NOW).forEach { copy.apply(it) }
        val done = ChangeSync.change(
            ChangeKinds.MAINTENANCE_DONE,
            MaintenanceDoneChange("vidange", "2026-12-12"),
            MaintenanceDoneChange.serializer(),
            NOW,
        )
        val task = data.sections(false).getValue(SyncSections.FOLLOWUP).first { it.id == "task:vidange" }
        assertEquals(ChangeCheck.basisOf(task), ChangeSync.basis(done, copy))
        // Rouler change le reste en km, pas l'empreinte qui compte pour un conflit
        val driven = SyncItem.of(
            task.id,
            TaskData("vidange", "Vidange", intervalKm = 5000, remainingKm = 120),
            TaskData.serializer(),
        )
        assertEquals(ChangeCheck.basisOf(task), ChangeCheck.basisOf(driven))
        val redone = SyncItem.of(
            task.id,
            TaskData("vidange", "Vidange", intervalKm = 5000, lastKm = 148_000),
            TaskData.serializer(),
        )
        assertFalse(ChangeCheck.basisOf(task) == ChangeCheck.basisOf(redone))
        assertEquals(SyncSections.SETTINGS, ChangeCheck.basisItem(setting(SettingKeys.THEME, JsonPrimitive("LAGON"))))
        assertNull(ChangeCheck.basisItem(fuel()))
        assertNull(ChangeSync.basis(fuel(), copy))
        assertFalse(SettingKeys.allowed("announce."))
    }

    private class Duplex {
        val phoneIn = PipedInputStream(BUFFER)
        val veraOut = PipedOutputStream(phoneIn)
        val veraIn = PipedInputStream(BUFFER)
        val phoneOut = PipedOutputStream(veraIn)
    }

    private companion object {
        const val BUFFER = 1 shl 20
        const val TIMEOUT = 10_000L
        const val NOW = 1_765_569_600_000L
        val AUTH = SyncMessage.Auth("Téléphone", "0.5.0")
        val WELCOME = SyncMessage.Welcome("Vera", "0.71.0", moving = false)
    }
}
