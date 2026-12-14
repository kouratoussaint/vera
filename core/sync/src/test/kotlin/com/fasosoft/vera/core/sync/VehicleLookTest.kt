package com.fasosoft.vera.core.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.78 (demande 2) : marque, modèle, année, carrosserie et couleur du véhicule actif. */
class VehicleLookTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `VehicleData d'avant et d'après se relisent des deux côtés`() {
        val old = """{"vehicleId":1,"name":"Corolla","driver":"Ali"}"""
        val read = json.decodeFromString(VehicleData.serializer(), old)
        assertNull(read.make)
        assertNull(read.color)
        val full =
            VehicleData(
                1,
                "Corolla",
                "Ali",
                make = "Toyota",
                model = "Corolla LE",
                year = 2014,
                body = "BERLINE",
                color = "BLANC",
            )
        val text = json.encodeToString(VehicleData.serializer(), full)
        assertEquals(full, json.decodeFromString(VehicleData.serializer(), text))
        val oldPhone = Json { ignoreUnknownKeys = true }
        assertEquals("Corolla", oldPhone.decodeFromString(OldVehicle.serializer(), text).name)
    }

    @Test
    fun `liste blanche, valeurs et bornes`() {
        SettingKeys.VEHICLE_LOOK.forEach { assertTrue(it, SettingKeys.allowed(it)) }
        assertTrue(SettingKeys.valid(SettingKeys.VEHICLE_MAKE, JsonPrimitive("Toyota")))
        assertFalse(SettingKeys.valid(SettingKeys.VEHICLE_MAKE, JsonPrimitive("x".repeat(31))))
        assertTrue(SettingKeys.valid(SettingKeys.VEHICLE_MODEL, JsonPrimitive("Corolla LE")))
        assertFalse(SettingKeys.valid(SettingKeys.VEHICLE_MODEL, JsonPrimitive("  ")))
        assertTrue(SettingKeys.valid(SettingKeys.VEHICLE_YEAR, JsonPrimitive(2014)))
        assertFalse(SettingKeys.valid(SettingKeys.VEHICLE_YEAR, JsonPrimitive(1949)))
        assertFalse(SettingKeys.valid(SettingKeys.VEHICLE_YEAR, JsonPrimitive("2014")))
        assertTrue(SettingKeys.valid(SettingKeys.VEHICLE_BODY, JsonPrimitive("PICKUP")))
        assertFalse(SettingKeys.valid(SettingKeys.VEHICLE_BODY, JsonPrimitive("CABRIOLET")))
        assertTrue(SettingKeys.valid(SettingKeys.VEHICLE_COLOR, JsonPrimitive("BLANC")))
        assertFalse(SettingKeys.valid(SettingKeys.VEHICLE_COLOR, JsonPrimitive("blanc")))
        SettingKeys.VEHICLE_LOOK.forEach { assertTrue(it, SettingKeys.valid(it, JsonNull)) }
        assertEquals(2027, VehicleLook.year(2027, 2026))
        assertNull(VehicleLook.year(2028, 2026))
        assertEquals("Corolla LE", VehicleLook.text("  Corolla   LE ", VehicleLook.MAX_MODEL))
    }

    @Test
    fun `un changement hors liste est refusé comme invalide`() {
        val bad = ChangeSync.change(
            ChangeKinds.SETTING,
            SettingChange(SettingKeys.VEHICLE_COLOR, JsonPrimitive("FUCHSIA")),
            SettingChange.serializer(),
            createdAt = 0,
        )
        assertEquals(ChangeStates.INVALID, ChangeCheck.validate(bad, java.time.LocalDate.of(2026, 12, 14)))
        val good = ChangeSync.change(
            ChangeKinds.SETTING,
            SettingChange(SettingKeys.VEHICLE_COLOR, JsonPrimitive("BLANC")),
            SettingChange.serializer(),
            createdAt = 0,
        )
        assertNull(ChangeCheck.validate(good, java.time.LocalDate.of(2026, 12, 14)))
    }

    @kotlinx.serialization.Serializable
    private data class OldVehicle(val vehicleId: Int, val name: String, val driver: String)
}
