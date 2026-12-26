package net.mx1d.couriers.listeners

import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.mx1d.couriers.dispatch.CourierNetwork
import net.mx1d.couriers.dispatch.Dock
import net.neoforged.neoforge.event.level.BlockEvent
import net.neoforged.neoforge.event.level.block.BreakBlockEvent

object DockProtection {

    fun onBreak(event: BreakBlockEvent) {
        val player = event.player as? ServerPlayer ?: return
        val dock = CourierNetwork.get(player.level()).dockAt(event.pos) ?: return
        if (dock.allows(player)) return

        event.isCanceled = true
        deny(player, dock)
    }

    // with extraction on, a hopper next to a dock could empty it, so strangers can't build there
    fun onPlace(event: BlockEvent.EntityPlaceEvent) {
        val player = event.entity as? ServerPlayer ?: return
        val network = CourierNetwork.get(player.level())
        val dock = Direction.entries.firstNotNullOfOrNull { side ->
            network.dockAt(event.pos.relative(side))?.takeUnless { it.allows(player) }
        } ?: return

        event.isCanceled = true
        deny(player, dock)
    }

    private fun deny(player: Player, dock: Dock) =
        player.sendOverlayMessage(Component.translatable("message.couriers.no_access", dock.owner?.name.orEmpty()))
}
