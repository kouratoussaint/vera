package com.fasosoft.vera.feature.followup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VehicleLooksTest {
    private val corolla = VehicleDescription("Toyota", "Corolla LE", 2014, "BERLINE", "BLANC")

    @Test
    fun `chaque véhicule garde sa description, gardée dans le garage`() {
        val garage = Garage.initial("Corolla", "Toussaint").addVehicle("Hilux")
        val described = garage.withDescription(Garage.FIRST_ID, corolla)
        val back = checkNotNull(Garage.fromJson(described.toJson()))
        assertEquals(corolla, back.vehicles.first { it.id == Garage.FIRST_ID }.description)
        assertEquals(VehicleDescription(), back.vehicles.first { it.id != Garage.FIRST_ID }.description)
        val pickup = back.updateDescription(2) { it.copy(body = "PICKUP") }
        assertEquals("PICKUP", pickup.vehicles.first { it.id == 2 }.body)
        assertEquals(corolla, pickup.vehicles.first { it.id == Garage.FIRST_ID }.description)
    }

    @Test
    fun `un garage d'avant se relit sans description`() {
        val old = """{"vehicles":[{"id":1,"name":"Corolla"}],"drivers":[{"id":1,"firstName":"Ali"}]}"""
        val garage = checkNotNull(Garage.fromJson(old))
        assertNull(garage.vehicle.make)
        assertEquals(VehicleDescription(), garage.vehicle.description)
    }
}
