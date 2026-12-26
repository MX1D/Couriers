package net.mx1d.couriers.dispatch

import net.minecraft.world.phys.Vec3
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

// surface height of a column, or null if that chunk isn't loaded
fun interface Terrain {
    fun height(x: Int, z: Int): Int?
}

// A* over a coarse height grid. Climbing costs extra, so a drone flies around a mountain when that is cheaper than going over it
class PathPlanner(private val terrain: Terrain) {
    private data class Cell(val x: Int, val z: Int) {
        val center get() = Vec3((x * CELL + CELL / 2).toDouble(), 0.0, (z * CELL + CELL / 2).toDouble())
    }

    private class Node(val cell: Cell, val cost: Double, val estimate: Double)

    private val heights = HashMap<Cell, Int>()
    private val altitudes = HashMap<Cell, Double>()
    private var cruise = 0.0

    fun plan(from: Vec3, to: Vec3): FlightPath {
        cruise = max(from.y, to.y) + CRUISE_HEIGHT
        altitudes.clear()

        val start = cellAt(from)
        val goal = cellAt(to)

        val waypoints = search(start, goal)?.let { cells ->
            straighten(buildList {
                add(Vec3(from.x, altitude(start), from.z))
                cells.drop(1).dropLast(1).forEach { add(it.center.add(0.0, altitude(it), 0.0)) }
                add(Vec3(to.x, altitude(goal), to.z))
            })
        }
        return FlightPath(round(listOf(from) + (waypoints ?: straightOver(from, to)) + to))
    }

    private fun straightOver(from: Vec3, to: Vec3): List<Vec3> {
        val steps = ceil(from.distanceTo(to) / 2).toInt().coerceAtLeast(1)
        val top = (0..steps).maxOf { altitude(cellAt(from.lerp(to, it / steps.toDouble()))) }
        return listOf(Vec3(from.x, top, from.z), Vec3(to.x, top, to.z))
    }

    fun isClear(path: FlightPath, from: Double, to: Double): Boolean {
        var distance = from
        while (distance <= min(to, path.length)) {
            val point = path.at(distance)
            val height = terrain.height(floor(point.x).toInt(), floor(point.z).toInt())
            if (height != null && height > point.y) return false
            distance += 2.0
        }
        return true
    }

    // null when it takes too long, the caller then flies over everything instead
    private fun search(start: Cell, goal: Cell): List<Cell>? {
        val costs = hashMapOf(start to 0.0)
        val previous = HashMap<Cell, Cell>()
        val open = PriorityQueue<Node>(compareBy { it.estimate })
        open.add(Node(start, 0.0, 0.0))

        val xs = min(start.x, goal.x) - MARGIN..max(start.x, goal.x) + MARGIN
        val zs = min(start.z, goal.z) - MARGIN..max(start.z, goal.z) + MARGIN

        var visited = 0
        while (true) {
            val node = open.poll() ?: return null
            if (node.cell == goal) break
            if (node.cost > costs.getValue(node.cell)) continue
            if (++visited > MAX_VISITED) return null

            for (dx in -1..1) for (dz in -1..1) {
                val next = Cell(node.cell.x + dx, node.cell.z + dz)
                if (next == node.cell || next.x !in xs || next.z !in zs) continue

                val climb = abs(altitude(next) - altitude(node.cell))
                val cost = node.cost + CELL * hypot(dx.toDouble(), dz.toDouble()) + climb * CLIMB_COST
                if (cost >= (costs[next] ?: Double.MAX_VALUE)) continue

                costs[next] = cost
                previous[next] = node.cell
                open.add(Node(next, cost, cost + left(next, goal)))
            }
        }

        return generateSequence(goal) { previous[it] }.toList().asReversed()
    }

    // the shortest way on a grid with diagonals
    private fun left(from: Cell, goal: Cell): Double {
        val x = abs(goal.x - from.x)
        val z = abs(goal.z - from.z)
        return CELL * (max(x, z) + min(x, z) * (sqrt(2.0) - 1))
    }

    // drops every waypoint that can be skipped without flying lower than allowed
    private fun straighten(points: List<Vec3>): List<Vec3> {
        val result = mutableListOf(points.first())
        var current = 0
        while (current < points.lastIndex) {
            var next = points.lastIndex
            while (next > current + 1 && !clearBetween(points[current], points[next])) next--
            result.add(points[next])
            current = next
        }
        return result
    }

    private fun clearBetween(from: Vec3, to: Vec3): Boolean {
        val steps = ceil(from.distanceTo(to) / 2).toInt()
        return (0..steps).all {
            val point = from.lerp(to, it / steps.coerceAtLeast(1).toDouble())
            point.y >= altitude(cellAt(point)) - 0.01
        }
    }

    // replaces every corner with a short curve
    private fun round(points: List<Vec3>): List<Vec3> = buildList {
        add(points.first())
        for (i in 1 until points.lastIndex) {
            val corner = points[i]
            val before = towards(corner, points[i - 1])
            val after = towards(corner, points[i + 1])
            for (step in 0..CURVE_STEPS) {
                val t = step / CURVE_STEPS.toDouble()
                add(before.lerp(corner, t).lerp(corner.lerp(after, t), t))
            }
        }
        add(points.last())
    }

    private fun towards(corner: Vec3, other: Vec3): Vec3 {
        val distance = corner.distanceTo(other)
        return if (distance < 0.01) corner else corner.lerp(other, min(CURVE_RADIUS, distance / 2) / distance)
    }

    // includes the neighbours, so a drone is already high enough when it reaches a cliff
    private fun altitude(cell: Cell): Double = altitudes.getOrPut(cell) {
        var highest = Int.MIN_VALUE
        for (dx in -1..1) for (dz in -1..1) {
            highest = max(highest, height(Cell(cell.x + dx, cell.z + dz)))
        }
        max(cruise, highest.toDouble() + CLEARANCE)
    }

    private fun height(cell: Cell): Int = heights.getOrPut(cell) {
        var highest = Int.MIN_VALUE
        for (x in 0 until CELL step 2) for (z in 0 until CELL step 2) {
            highest = max(highest, terrain.height(cell.x * CELL + x, cell.z * CELL + z) ?: continue)
        }
        highest
    }

    private fun cellAt(pos: Vec3) = Cell(Math.floorDiv(floor(pos.x).toInt(), CELL), Math.floorDiv(floor(pos.z).toInt(), CELL))

    companion object {
        const val CELL = 8
        const val CLEARANCE = 5
        const val CRUISE_HEIGHT = 9
        private const val MAX_VISITED = 10_000
        private const val MARGIN = 6
        private const val CLIMB_COST = 1.5
        private const val CURVE_RADIUS = 7.0
        private const val CURVE_STEPS = 6
    }
}
