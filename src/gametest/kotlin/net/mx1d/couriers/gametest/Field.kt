package net.mx1d.couriers.gametest

import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.NbtOps
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB
import net.mx1d.couriers.dispatch.CourierNetwork
import net.mx1d.couriers.dispatch.Dock
import net.mx1d.couriers.dispatch.DroneStats
import net.mx1d.couriers.dispatch.Flight
import net.mx1d.couriers.dispatch.ItemFilter
import net.mx1d.couriers.dispatch.Member
import net.mx1d.couriers.dispatch.Route
import net.mx1d.couriers.entities.DroneEntity
import net.mx1d.couriers.registry.ModBlocks
import net.mx1d.couriers.registry.ModComponents
import net.mx1d.couriers.registry.ModEntities
import net.mx1d.couriers.registry.ModItems
import net.neoforged.neoforge.transfer.item.ItemResource

fun CourierNetwork.savedAndLoaded(helper: GameTestHelper): CourierNetwork {
    val ops = helper.level.registryAccess().createSerializationContext(NbtOps.INSTANCE)
    val codec = CourierNetwork.TYPE.codecFactory().create(helper.level)
    return codec.parse(ops, codec.encodeStart(ops, this).getOrThrow()).getOrThrow()
}

// two docks at opposite ends of the test field
class Field(val helper: GameTestHelper, owner: Member? = null) {
    val network = CourierNetwork.get(helper.level)
    val home = place(HOME, owner)
    val target = place(TARGET, owner)

    fun place(pos: BlockPos, owner: Member? = null): Dock {
        helper.setBlock(pos, ModBlocks.DOCK.get())
        return network.createDock(helper.absolutePos(pos), owner)
    }

    fun launchReady(dock: Dock = home, count: Int = 64, battery: Int = DroneStats.BATTERY) {
        dock.drone = ItemStack(ModItems.DRONE.get()).apply { set(ModComponents.BATTERY.get(), battery) }
        dock.storage.set(0, ItemResource.of(Items.DIAMOND), count)
    }

    fun route(from: Dock = home, to: Dock = target, batch: Int = 32) {
        from.routes.add(Route(from.nextRoute++, to.id, ItemFilter(listOf(ItemResource.of(Items.DIAMOND))), batch))
    }

    fun flightFrom(dock: Dock = home): Flight? = network.flights.firstOrNull { it.home == dock.id }

    fun droneFrom(dock: Dock): DroneEntity = helper.getEntities(ModEntities.DRONE.get()).minBy { it.distanceToSqr(dock.pad) }

    fun stored(dock: Dock, item: Item = Items.DIAMOND) = dock.contents().filter { it.`is`(item) }.sumOf { it.count }

    fun dropped(item: Item = Items.DIAMOND): Int {
        val area = AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(32.0, 40.0, 9.0).inflate(4.0)
        return helper.level.getEntities(EntityTypes.ITEM, area) { it.item.`is`(item) }.sumOf { it.item.count }
    }

    fun airborne(item: Item = Items.DIAMOND) = network.flights
        .filter { it.home == home.id }
        .sumOf { flight -> (flight.cargo + flight.droneItem()).filter { it.`is`(item) }.sumOf { it.count } }

    fun total(item: Item = Items.DIAMOND) =
        listOf(home, target).filter { network.dock(it.id) === it }.sumOf { stored(it, item) } + dropped(item) + airborne(item)

    fun check(condition: Boolean, message: String) = helper.assertTrue(condition, message)

    // counts items on every tick, so even a short duplicate is caught
    fun expectAlways(diamonds: Int) = helper.onEachTick {
        check(total() == diamonds, "expected $diamonds diamonds, found ${total()}")
        check(total(ModItems.DRONE.get()) == 1, "expected one drone, found ${total(ModItems.DRONE.get())}")
    }

    companion object {
        val HOME = BlockPos(2, 1, 4)
        val TARGET = BlockPos(29, 1, 4)
    }
}
