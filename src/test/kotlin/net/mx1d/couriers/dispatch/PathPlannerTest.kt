package net.mx1d.couriers.dispatch

import net.minecraft.world.phys.Vec3
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PathPlannerTest {
    private val from = Vec3(0.5, 65.0, 0.5)
    private val to = Vec3(300.5, 65.0, 40.5)

    private fun FlightPath.highest() = points.maxOf { it.y }

    @Test
    fun `starts and ends at the docks`() {
        val path = PathPlanner { _, _ -> 64 }.plan(from, to)
        assertEquals(from, path.start)
        assertEquals(to, path.end)
        assertTrue(path.length < from.distanceTo(to) * 1.3, "detour over flat land: ${path.length}")
    }

    @Test
    fun `stays above random hills`() {
        val random = Random(7)
        repeat(30) {
            val (a, b, size) = List(3) { random.nextDouble(10.0, 40.0) }
            val terrain = Terrain { x, z -> (80 + size * sin(x / a) * sin(z / b)).toInt() }
            fun pad() = random.nextInt(-400, 400).let { x ->
                val z = random.nextInt(-400, 400)
                Vec3(x + 0.5, terrain.height(x, z)!! + 1.0, z + 0.5)
            }

            val planner = PathPlanner(terrain)
            val path = planner.plan(pad(), pad())
            assertTrue(planner.isClear(path, 0.0, path.length), "flies through a hill, seed step $it")
        }
    }

    @Test
    fun `goes around a tower but over a long wall`() {
        val tower = PathPlanner { x, z -> if (x in 130..170 && z in 0..40) 250 else 64 }.plan(from, to)
        assertTrue(tower.highest() < 150, "climbed to ${tower.highest()}")

        val wall = PathPlanner { x, _ -> if (x in 130..170) 110 else 64 }.plan(from, to)
        assertTrue(wall.highest() > 110, "went through the wall")
    }

    // a maze of towers over the longest possible distance, the search has to give up and fly over it
    @Test
    fun `stays affordable over the longest distance`() {
        val random = Random(3)
        val far = Vec3(DroneStats.MAX_REACH * 0.92, 65.0, DroneStats.MAX_REACH * 0.38)
        val towers = listOf(from, far).associateTo(HashMap()) { (it.x.toInt() shr 3) to (it.z.toInt() shr 3) to 64 }
        val planner = PathPlanner { x, z -> towers.getOrPut((x shr 3) to (z shr 3)) { random.nextInt(64, 300) } }

        val path = planner.plan(from, far)
        assertEquals(far, path.end)
        assertTrue(planner.isClear(path, 0.0, path.length))
        assertTrue(towers.size < 40_000, "looked at ${towers.size} places")
    }

    @Test
    fun `notices terrain it did not know about`() {
        var loaded = false
        val terrain = Terrain { x, _ -> if (!loaded) null else if (x in 130..170) 200 else 64 }
        val path = PathPlanner(terrain).plan(from, to)
        loaded = true
        assertTrue(!PathPlanner(terrain).isClear(path, 0.0, path.length))
    }
}
