package com.fasosoft.vera.device

import com.fasosoft.vera.core.support.CanAir
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v0.48 : le boîtier CAN est lu (valeurs, changements), jamais commandé. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CarCanTest {
    @Test
    fun `values and changes from the can module only, no command sent`() {
        val unit = SimulatedAutoradio()
        CarCan.watch(unit)
        CarCan.clearChanges()
        unit.push(Autoradio.CANBUS, CanAir.CANBUS_ID, intArrayOf(294))
        unit.push(Autoradio.CANBUS, CanAir.FAN, intArrayOf(2))
        unit.push(Autoradio.CANBUS, CanAir.FAN, intArrayOf(3))
        unit.push(Autoradio.CANBUS, CanAir.FAN, intArrayOf(3))
        unit.push(Autoradio.SOUND, CanAir.FAN, intArrayOf(9))
        assertEquals(294, CarCan.canbusId())
        assertEquals(3, CarCan.values.value[CanAir.FAN])
        assertEquals(listOf(null to 2, 2 to 3), CarCan.changes.value.takeLast(2).map { it.before to it.after })
        assertTrue(unit.commands.isEmpty())
    }
}
