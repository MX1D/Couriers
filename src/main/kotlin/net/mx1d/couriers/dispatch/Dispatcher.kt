package net.mx1d.couriers.dispatch

import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.transfer.transaction.Transaction

// decides what a docked drone does next
class Dispatcher(private val network: CourierNetwork) {
    class Order(val route: Route, val target: Dock, val path: FlightPath, val cargo: List<ItemStack>)

    private class Detour(val length: Double, val until: Long)

    // planning is expensive, so a way that turned out too long isn't planned again for a while
    private val detours = HashMap<Pair<Int, Int>, Detour>()

    private class Attempt(val order: Order?, val problem: DockStatus = DockStatus.IDLE)

    // highest priority first, equal ones take turns
    fun sorted(dock: Dock): List<Route> = dock.routes
        .filter { it.enabled }
        .sortedWith(compareByDescending<Route> { it.priority }.thenBy { dock.served[it.id] ?: 0L }.thenBy { it.id })

    fun next(dock: Dock): Order? {
        dock.status = when {
            dock.airborne -> DockStatus.AIRBORNE
            dock.drone.isEmpty -> DockStatus.NO_DRONE
            dock.hold.isNotEmpty() -> DockStatus.HOLD_FULL
            !dock.openSky -> DockStatus.NO_SKY
            else -> DockStatus.IDLE
        }
        if (dock.status != DockStatus.IDLE) return null

        val problems = sorted(dock).map {
            val attempt = attempt(dock, it)
            if (attempt.order != null) return attempt.order
            attempt.problem
        }
        // running out of items is normal, so any other problem is more useful to show
        dock.status = problems.firstOrNull { it != DockStatus.NO_ITEMS } ?: problems.firstOrNull() ?: DockStatus.NO_ROUTES
        return null
    }

    private fun attempt(dock: Dock, route: Route): Attempt {
        val target = network.dock(route.target) ?: return Attempt(null, DockStatus.TARGET_GONE)
        if (!target.allows(dock)) return Attempt(null, DockStatus.NO_ACCESS)
        if (!target.openSky) return Attempt(null, DockStatus.NO_SKY)

        val stats = dock.stats
        val distance = dock.pad.distanceTo(target.hover)
        val direct = distance * 2 * stats.energyPerBlock
        if (direct > stats.battery || distance > DroneStats.MAX_REACH) return Attempt(null, DockStatus.TOO_FAR)

        Transaction.openRoot().use { transaction ->
            val cargo = Cargo.load(dock.storage, route.filter, route.batch, stats.cargoSlots, transaction)
            // a batch bigger than the hold leaves once the hold is full
            val ready = Cargo.count(cargo) == route.batch || Cargo.hasMatch(dock.storage, route.filter)
            if (cargo.isEmpty() || !ready) return Attempt(null, DockStatus.NO_ITEMS)
            if (!hasRoom(target, cargo, transaction)) return Attempt(null, DockStatus.TARGET_FULL)
            if (direct > dock.battery) return Attempt(null, DockStatus.CHARGING)

            fun problem(length: Double): DockStatus? {
                val needed = length * 2 * stats.energyPerBlock
                return if (needed > stats.battery) DockStatus.TOO_FAR else if (needed > dock.battery) DockStatus.CHARGING else null
            }

            val now = network.time
            val way = dock.id to target.id
            detours[way]?.takeIf { it.until > now }?.let { problem(it.length) }?.let { return Attempt(null, it) }
            if (!network.mayPlan()) return Attempt(null, DockStatus.IDLE)

            val path = network.plan(dock.pad, target.hover)
            problem(path.length)?.let {
                detours.values.removeIf { detour -> detour.until <= now }
                detours[way] = Detour(path.length, now + RETRY_DELAY)
                return Attempt(null, it)
            }

            transaction.commit()
            return Attempt(Order(route, target, path, cargo))
        }
    }

    // counts what other drones are already bringing. The nested transaction is never committed
    private fun hasRoom(target: Dock, cargo: List<ItemStack>, parent: Transaction): Boolean =
        Transaction.open(parent).use { transaction ->
            network.flights
                .filter { it.target == target.id && it.phase != Flight.Phase.RETURNING }
                .forEach { Cargo.unload(it.cargo, target.storage, transaction) }
            Cargo.unload(cargo, target.storage, transaction).isEmpty()
        }

    companion object {
        private const val RETRY_DELAY = 1200
    }
}
