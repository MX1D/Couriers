package net.mx1d.couriers.client

import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import net.mx1d.couriers.dispatch.Flight
import net.mx1d.couriers.packets.MapDock
import net.mx1d.couriers.packets.MapFlight
import net.mx1d.couriers.packets.ShowMap
import kotlin.math.atan2

// what an open route map knows. The server only sends each leg once, everything in between is worked out here
class MapState {
    var docks = emptyList<MapDock>()
    private val drones = LinkedHashMap<Int, Drone>()

    val flying: Collection<Drone> get() = drones.values

    fun reset(packet: ShowMap) {
        docks = packet.docks
        drones.clear()
        packet.flights.forEach(::add)
    }

    fun add(flight: MapFlight) {
        drones[flight.id] = Drone(flight, drones[flight.id])
    }

    fun remove(id: Int) {
        drones.remove(id)
    }

    fun dock(id: Int) = docks.firstOrNull { it.id == id }

    fun tick() = drones.values.forEach(Drone::tick)

    class Drone(val flight: MapFlight, previous: Drone?) {
        private val path = flight.path
        private var travelled = flight.travelled.coerceIn(0.0, path.length)
        private var oldTravelled = travelled
        private var heading: Float = previous?.heading ?: direction() ?: 0f
        private var oldHeading = heading

        val progress get() = if (path.length == 0.0) 1.0 else travelled / path.length

        fun tick() {
            oldTravelled = travelled
            oldHeading = heading
            if (flight.phase != Flight.Phase.UNLOADING) {
                travelled = (travelled + path.step(travelled, flight.cruise)).coerceAtMost(path.length)
            }
            direction()?.let { heading += Mth.wrapDegrees(it - heading) * TURN }
        }

        fun position(partial: Float): Vec3 = path.at(Mth.lerp(partial.toDouble(), oldTravelled, travelled))

        // where it was some blocks earlier on this leg
        fun trail(partial: Float, distance: Double): Vec3? =
            (Mth.lerp(partial.toDouble(), oldTravelled, travelled) - distance).takeIf { it > 0 }?.let(path::at)

        fun heading(partial: Float) = Mth.lerp(partial, oldHeading, heading)

        // degrees clockwise from north, null while it only goes up or down
        private fun direction(): Float? {
            val step = path.at(travelled + 0.5).subtract(path.at(travelled - 0.5))
            if (step.horizontalDistanceSqr() < 0.01) return null
            return Math.toDegrees(atan2(step.x, -step.z)).toFloat()
        }

        companion object {
            private const val TURN = 0.25f
        }
    }
}
