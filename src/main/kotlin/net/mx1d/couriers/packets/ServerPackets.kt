package net.mx1d.couriers.packets

import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.StringUtil
import net.mx1d.couriers.dispatch.CourierNetwork
import net.mx1d.couriers.dispatch.Dock
import net.mx1d.couriers.dispatch.Member
import net.mx1d.couriers.gui.DockMenu
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import net.neoforged.neoforge.network.handling.IPayloadContext

// everything a client may ask for. Nothing in here trusts the packet, the open menu decides which dock is meant
object ServerPackets {

    fun register(event: RegisterPayloadHandlersEvent) {
        event.registrar("1")
            .playToClient(DockInfo.TYPE, DockInfo.STREAM_CODEC)
            .playToClient(DockGauges.TYPE, DockGauges.STREAM_CODEC)
            .playToClient(ShowMap.TYPE, ShowMap.STREAM_CODEC)
            .playToClient(MapDocks.TYPE, MapDocks.STREAM_CODEC)
            .playToClient(MapFlight.TYPE, MapFlight.STREAM_CODEC)
            .playToClient(MapFlightEnded.TYPE, MapFlightEnded.STREAM_CODEC)
            .playToServer(RenameDock.TYPE, RenameDock.STREAM_CODEC) { packet, context ->
                withDock(context, packet.containerId) { _, network, dock -> rename(network, dock, packet.name) }
            }
            .playToServer(SaveRoute.TYPE, SaveRoute.STREAM_CODEC) { packet, context ->
                withDock(context, packet.containerId) { player, network, dock -> network.saveRoute(dock, player, packet.route) }
            }
            .playToServer(DeleteRoute.TYPE, DeleteRoute.STREAM_CODEC) { packet, context ->
                withDock(context, packet.containerId) { _, network, dock -> network.deleteRoute(dock, packet.route) }
            }
            .playToServer(ChangeMember.TYPE, ChangeMember.STREAM_CODEC) { packet, context ->
                withDock(context, packet.containerId) { player, network, dock ->
                    if (dock.canManage(player)) changeMember(player, network, dock, packet)
                }
            }
            .playToServer(SetExtraction.TYPE, SetExtraction.STREAM_CODEC) { packet, context ->
                withDock(context, packet.containerId) { player, network, dock ->
                    if (dock.canManage(player)) {
                        dock.extraction = packet.allowed
                        network.setDirty()
                    }
                }
            }
            .playToServer(OpenMap.TYPE, OpenMap.STREAM_CODEC) { packet, context ->
                withDock(context, packet.containerId) { player, network, _ -> network.map.open(player) }
            }
            .playToServer(CloseMap.TYPE, CloseMap.STREAM_CODEC) { _, context ->
                (context.player() as? ServerPlayer)?.let { CourierNetwork.get(it.level()).map.close(it) }
            }
    }

    private fun withDock(context: IPayloadContext, containerId: Int, action: (ServerPlayer, CourierNetwork, Dock) -> Unit) {
        val player = context.player() as? ServerPlayer ?: return
        val menu = player.containerMenu as? DockMenu ?: return
        if (menu.containerId != containerId || !menu.stillValid(player)) return

        action(player, CourierNetwork.get(player.level()), menu.dock ?: return)
    }

    private fun rename(network: CourierNetwork, dock: Dock, name: String) {
        dock.name = StringUtil.filterText(name).trim().take(Dock.MAX_NAME).ifEmpty { return }
        network.setDirty()
    }

    // only online players can be added, looking up others would block the server on a web request
    private fun changeMember(player: ServerPlayer, network: CourierNetwork, dock: Dock, packet: ChangeMember) {
        if (packet.add) {
            val added = player.level().server.playerList.getPlayerByName(packet.name) ?: return
            if (dock.allows(added.uuid) || dock.members.size >= Dock.MAX_MEMBERS) return
            dock.members.add(Member(added.uuid, added.gameProfile.name))
        } else {
            dock.members.removeIf { it.name == packet.name }
        }
        network.setDirty()
    }
}
