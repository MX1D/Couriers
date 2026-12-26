package net.mx1d.couriers.dispatch

import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.mx1d.couriers.packets.MapDock
import net.mx1d.couriers.packets.MapDocks
import net.mx1d.couriers.packets.MapFlight
import net.mx1d.couriers.packets.MapFlightEnded
import net.mx1d.couriers.packets.MapLink
import net.mx1d.couriers.packets.ShowMap
import net.neoforged.neoforge.network.PacketDistributor
import java.util.UUID

// keeps open route maps up to date. A flight costs one packet per leg and docks are only sent when they change
class MapFeed(private val level: ServerLevel, private val network: CourierNetwork) {
    private val viewers = HashMap<UUID, List<MapDock>>()
    private val opened = HashMap<UUID, Long>()

    fun open(player: ServerPlayer) {
        // all docks and paths are a lot to send, so not on every packet
        if (player.uuid in opened) return
        opened[player.uuid] = level.gameTime

        val docks = docksFor(player)
        viewers[player.uuid] = docks
        PacketDistributor.sendToPlayer(player, ShowMap(docks, network.flights.filter { network.mayControl(player, it) }.map(::MapFlight)))
    }

    fun close(player: ServerPlayer) {
        viewers.remove(player.uuid)
    }

    fun tick() {
        opened.values.removeIf { level.gameTime - it >= REFRESH_INTERVAL }
        if (viewers.isEmpty() || level.gameTime % REFRESH_INTERVAL != 0L) return

        viewers.keys.retainAll { player(it) != null }
        viewers.entries.forEach { viewer ->
            val player = player(viewer.key) ?: return@forEach
            val docks = docksFor(player)
            if (docks != viewer.value) {
                viewer.setValue(docks)
                PacketDistributor.sendToPlayer(player, MapDocks(docks))
            }
        }
    }

    fun send(flight: Flight) = viewers.keys.mapNotNull(::player).filter { network.mayControl(it, flight) }.forEach {
        PacketDistributor.sendToPlayer(it, MapFlight(flight))
    }

    fun remove(flight: Flight) = viewers.keys.mapNotNull(::player).forEach {
        PacketDistributor.sendToPlayer(it, MapFlightEnded(flight.id))
    }

    private fun player(id: UUID) = level.getPlayerByUUID(id) as? ServerPlayer

    private fun docksFor(player: ServerPlayer) = network.docksFor(player).map { dock ->
        val stats = dock.stats
        MapDock(
            dock.id, dock.name, dock.pos, dock.status, dock.charge, stats.reach,
            dock.routes.map { MapLink(it.target, it.enabled) }
        )
    }

    companion object {
        private const val REFRESH_INTERVAL = 10
    }
}
