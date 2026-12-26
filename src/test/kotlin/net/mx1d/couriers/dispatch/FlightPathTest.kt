package net.mx1d.couriers.dispatch

import net.minecraft.world.phys.Vec3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FlightPathTest {
    private val path = FlightPath(listOf(Vec3(0.0, 0.0, 0.0), Vec3(0.0, 10.0, 0.0), Vec3(0.0, 10.0, 0.0), Vec3(30.0, 10.0, 0.0)))

    @Test
    fun `measures along its corners`() {
        assertEquals(40.0, path.length)
        assertEquals(Vec3(0.0, 5.0, 0.0), path.at(5.0))
        assertEquals(Vec3(10.0, 10.0, 0.0), path.at(20.0))
        assertEquals(path.end, path.at(99.0))
        assertEquals(path.at(12.0), path.reversed().at(28.0))
    }

    @Test
    fun `always arrives`() {
        var travelled = 0.0
        var ticks = 0
        while (travelled < path.length && ticks < 1000) {
            travelled = (travelled + path.step(travelled, 0.4)).coerceAtMost(path.length)
            ticks++
        }
        assertEquals(path.length, travelled)
        assertTrue(ticks in 100..250, "took $ticks ticks")
    }
}
