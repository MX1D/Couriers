package net.mx1d.couriers.items

import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.level.Level
import net.mx1d.couriers.dispatch.CourierNetwork

class RouteMapItem(properties: Properties) : Item(properties) {

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        if (player is ServerPlayer) CourierNetwork.get(player.level()).map.open(player)
        return InteractionResult.SUCCESS
    }
}
