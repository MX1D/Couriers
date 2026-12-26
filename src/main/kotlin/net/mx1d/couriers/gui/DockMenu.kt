package net.mx1d.couriers.gui

import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack
import net.mx1d.couriers.dispatch.CourierNetwork
import net.mx1d.couriers.dispatch.Dock
import net.mx1d.couriers.packets.DockGauges
import net.mx1d.couriers.packets.DockInfo
import net.mx1d.couriers.packets.RouteTarget
import net.mx1d.couriers.registry.ModMenus
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot
import kotlin.math.sqrt

class DockMenu private constructor(id: Int, private val inventory: Inventory, source: Dock, val dock: Dock?) : AbstractContainerMenu(ModMenus.DOCK.get(), id) {

    // the client only shows the dock's own slots on the cargo tab
    var showCargo = true

    // sent by the server, null until the first packet arrives
    var info: DockInfo? = null
    var gauges: DockGauges? = null

    constructor(id: Int, inventory: Inventory, dock: Dock) : this(id, inventory, dock, dock)

    // client side, the slots are filled by the normal menu sync
    constructor(id: Int, inventory: Inventory, dockId: Int) : this(id, inventory, Dock(dockId, BlockPos.ZERO, "", null), null)

    init {
        addSlot(DockSlot(source.droneSlot, 0, DRONE_X, DEVICE_Y))
        repeat(Dock.UPGRADE_SLOTS) { addSlot(DockSlot(source.upgrades, it, UPGRADE_X + it * 18, DEVICE_Y)) }
        repeat(Dock.STORAGE_SLOTS) { addSlot(DockSlot(source.storage, it, INVENTORY_X + it % 9 * 18, STORAGE_Y + it / 9 * 18)) }
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y)
    }

    override fun stillValid(player: Player): Boolean {
        if (dock == null) return true
        val level = (player as? ServerPlayer)?.level() ?: return false
        return CourierNetwork.get(level).dock(dock.id) === dock && dock.allows(player) && player.isWithinBlockInteractionRange(dock.pos, 4.0)
    }

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        val slot = slots[index]
        if (!slot.hasItem()) return ItemStack.EMPTY

        val stack = slot.item
        val original = stack.copy()
        val moved = if (index < PLAYER_START) {
            moveItemStackTo(stack, PLAYER_START, slots.size, true)
        } else {
            moveItemStackTo(stack, 0, STORAGE_START, false) || moveItemStackTo(stack, STORAGE_START, PLAYER_START, false)
        }
        if (!moved) return ItemStack.EMPTY

        slot.setByPlayer(stack)
        return original
    }

    override fun broadcastChanges() {
        super.broadcastChanges()
        val player = inventory.player as? ServerPlayer ?: return
        val dock = dock ?: return

        val gauges = dock.stats.let { DockGauges(containerId, dock.status, dock.energy.amountAsInt, dock.battery, it.battery, it.cargoSlots) }
        if (gauges != this.gauges) {
            this.gauges = gauges
            PacketDistributor.sendToPlayer(player, gauges)
        }

        val info = infoFor(player, dock)
        if (info != this.info) {
            this.info = info
            PacketDistributor.sendToPlayer(player, info)
        }
    }

    private fun infoFor(player: ServerPlayer, dock: Dock) = DockInfo(
        containerId,
        dock.name,
        dock.owner?.name.orEmpty(),
        dock.canManage(player),
        dock.extraction,
        dock.members.toList(),
        dock.routes.toList(),
        CourierNetwork.get(player.level()).docksFor(player)
            .filter { it !== dock }
            .map { RouteTarget(it.id, it.name, sqrt(it.pos.distSqr(dock.pos)).toInt()) }
            .sortedBy { it.distance }
    )

    private inner class DockSlot(handler: Dock.Slots, index: Int, x: Int, y: Int) : ResourceHandlerSlot(handler, handler::set, index, x, y) {
        override fun isActive() = showCargo
    }

    companion object {
        const val WIDTH = 256
        const val HEIGHT = 224
        const val INVENTORY_X = 48
        const val INVENTORY_Y = 141
        const val STORAGE_Y = 91
        const val DEVICE_Y = 30
        const val DRONE_X = 12
        const val UPGRADE_X = 38

        private const val STORAGE_START = 1 + Dock.UPGRADE_SLOTS
        const val PLAYER_START = STORAGE_START + Dock.STORAGE_SLOTS

        fun open(player: ServerPlayer, dock: Dock) {
            if (!dock.allows(player)) {
                player.sendOverlayMessage(Component.translatable("message.couriers.no_access", dock.owner?.name.orEmpty()))
                return
            }
            player.openMenu(SimpleMenuProvider({ id, inventory, _ -> DockMenu(id, inventory, dock) }, Component.translatable("block.couriers.dock"))) {
                it.writeVarInt(dock.id)
            }
        }
    }
}
