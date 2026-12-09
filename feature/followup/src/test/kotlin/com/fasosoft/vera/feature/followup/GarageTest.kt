package com.fasosoft.vera.feature.followup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class GarageTest {
    private val start = Garage.initial("Ma voiture", "  Toussaint ")

    @Test
    fun `initial garage keeps the previous first name on the first ids`() {
        assertEquals(1, start.vehicle.id)
        assertEquals("Toussaint", start.driver.firstName)
        assertEquals("", Garage.suffix(1))
        assertEquals("_3", Garage.suffix(3))
    }

    @Test
    fun `added vehicle gets a new id and becomes active`() {
        val garage = start.addVehicle("Pick-up   du chantier")
        assertEquals(2, garage.activeVehicleId)
        assertEquals("Pick-up du chantier", garage.vehicle.name)
        assertEquals(1, garage.nextVehicle().activeVehicleId)
    }

    @Test
    fun `at most five vehicles and drivers`() {
        var garage = start
        repeat(6) { garage = garage.addVehicle("V$it").addDriver("D$it") }
        assertEquals(Garage.MAX_VEHICLES, garage.vehicles.size)
        assertEquals(Garage.MAX_DRIVERS, garage.drivers.size)
        assertFalse(garage.canAddVehicle)
        assertFalse(garage.canAddDriver)
    }

    @Test
    fun `removing the active vehicle selects the first remaining one, the last one stays`() {
        val garage = start.addVehicle("Deux").addVehicle("Trois").selectVehicle(2)
        val removed = garage.removeVehicle(2)
        assertEquals(listOf(1, 3), removed.vehicles.map { it.id })
        assertEquals(1, removed.activeVehicleId)
        assertSame(start, start.removeVehicle(1))
        assertSame(garage, garage.removeVehicle(9))
    }

    @Test
    fun `rename ignores blank vehicle names but allows a blank first name`() {
        assertEquals("Ma voiture", start.renameVehicle(1, "  ").vehicle.name)
        assertEquals("Corolla", start.renameVehicle(1, "Corolla").vehicle.name)
        assertEquals("", start.renameDriver(1, " ").driver.firstName)
    }

    @Test
    fun `a vin belongs to one vehicle only`() {
        val garage = start.addVehicle("Deux").withVin(1, "vf1abc").withVin(2, "VF1ABC ")
        assertNull(garage.vehicles.first { it.id == 1 }.vin)
        assertEquals(2, garage.vehicleForVin("vf1abc")?.id)
        assertNull(garage.vehicleForVin(null))
        assertNull(garage.vehicleForVin("AUTRE"))
    }

    @Test
    fun `drivers can be added, selected, cycled and removed`() {
        val garage = start.addDriver("Awa")
        assertEquals("Awa", garage.driver.firstName)
        assertEquals(1, garage.nextDriver().activeDriverId)
        assertEquals(2, garage.selectDriver(1).selectDriver(2).activeDriverId)
        assertSame(garage, garage.selectDriver(7))
        assertEquals(1, garage.removeDriver(2).activeDriverId)
        assertSame(start, start.removeDriver(1))
    }

    @Test
    fun `json round trip and invalid json`() {
        val garage = start.addVehicle("Deux").withVin(2, "VIN2").addDriver("Awa")
        assertEquals(garage, Garage.fromJson(garage.toJson()))
        assertNull(Garage.fromJson("{}"))
        assertNull(Garage.fromJson(null))
        assertNull(Garage.fromJson("""{"vehicles":[{"id":1,"name":"a"}],"drivers":[{"id":1}],"activeVehicleId":4}"""))
    }
}
