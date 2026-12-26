package net.mx1d.couriers.gametest

import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.mx1d.couriers.dispatch.Dock
import net.mx1d.couriers.dispatch.DockStatus
import net.mx1d.couriers.dispatch.Flight
import net.mx1d.couriers.registry.ModComponents
import net.mx1d.couriers.registry.ModItems
import net.neoforged.neoforge.transfer.item.ItemResource

object DeliveryTests {

    fun deliversBatch(helper: GameTestHelper) = Field(helper).run {
        launchReady()
        route()
        expectAlways(64)
        helper.startSequence()
            .thenWaitUntil { check(stored(target) == 32, "first batch has not arrived") }
            .thenWaitUntil { check(stored(target) == 64 && !home.drone.isEmpty, "second batch has not arrived") }
            .thenExecute { check(home.battery < 24000, "the trip was free") }
            .thenSucceed()
    }

    fun bringsBackWhatDoesNotFit(helper: GameTestHelper) = Field(helper).run {
        launchReady(count = 32)
        route()
        helper.startSequence()
            .thenWaitUntil { check(flightFrom() != null, "no takeoff") }
            .thenExecute {
                repeat(Dock.STORAGE_SLOTS) { target.storage.set(it, ItemResource.of(Items.DIRT), 64) }
                target.storage.set(3, ItemResource.of(Items.DIAMOND), 54)
                expectAlways(32 + 54)
            }
            .thenWaitUntil { check(flightFrom() == null, "still flying") }
            .thenExecute {
                check(stored(target) == 64, "the gap in the target was not filled")
                check(stored(home) == 22, "the rest did not come back")
            }
            .thenSucceed()
    }

    fun turnsBackWhenTargetBreaks(helper: GameTestHelper) = Field(helper).run {
        launchReady(count = 32)
        route()
        expectAlways(32)
        helper.startSequence()
            .thenWaitUntil { check((flightFrom()?.travelled ?: 0.0) > 15, "not on its way yet") }
            .thenExecute { helper.setBlock(Field.TARGET, Blocks.AIR) }
            .thenWaitUntil { check(flightFrom() == null, "still flying") }
            .thenExecute { check(stored(home) == 32, "cargo did not come back") }
            .thenSucceed()
    }

    fun dropsEverythingWhenHomeBreaks(helper: GameTestHelper) = Field(helper).run {
        launchReady(count = 48)
        route()
        expectAlways(48)
        helper.startSequence()
            .thenWaitUntil { check((flightFrom()?.travelled ?: 0.0) > 15, "not on its way yet") }
            .thenExecute { helper.setBlock(Field.HOME, Blocks.AIR) }
            .thenWaitUntil { check(flightFrom() == null, "still flying") }
            .thenExecute {
                check(stored(target) == 32, "the cargo should still be delivered")
                check(dropped() == 16, "the dock did not drop its storage")
                check(dropped(ModItems.DRONE.get()) == 1, "the drone did not drop")
            }
            .thenSucceed()
    }

    fun destroyedDroneDropsCargo(helper: GameTestHelper) = Field(helper).run {
        launchReady(count = 32)
        route()
        expectAlways(32)
        helper.startSequence()
            .thenWaitUntil { check((flightFrom()?.travelled ?: 0.0) > 5, "not on its way yet") }
            .thenExecute {
                val drone = droneFrom(home)
                drone.hurtServer(helper.level, helper.level.damageSources().generic(), 100f)
                check(flightFrom() == null, "the flight goes on without a drone")
                check(dropped() == 32, "the cargo did not drop")
                check(!home.airborne, "the dock still waits for its drone")
            }
            .thenSucceed()
    }

    fun fliesThroughUnloadedChunks(helper: GameTestHelper) = Field(helper).run {
        val far = network.createDock(home.pos.offset(0, 0, 150), null)
        launchReady(count = 32, battery = 24000 * 4)
        repeat(3) { home.upgrades.set(it, ItemResource.of(ModItems.SPEED_UPGRADE.get()), 1) }
        route(to = far)
        helper.startSequence()
            .thenWaitUntil { check(flightFrom()?.phase == Flight.Phase.UNLOADING, "not there yet") }
            .thenExecute { check(!helper.level.isLoaded(far.pos), "the target chunk was loaded") }
            .thenWaitUntil { check(flightFrom() == null, "still flying") }
            .thenExecute {
                check(stored(far) == 32, "nothing was delivered")
                check(!home.drone.isEmpty, "the drone did not come home")
                network.removeDock(far)
            }
            .thenSucceed()
    }

    fun comesHomeAfterADetour(helper: GameTestHelper) = Field(helper).run {
        launchReady(count = 32)
        route()
        expectAlways(32)
        helper.startSequence()
            .thenWaitUntil { check((flightFrom()?.travelled ?: 0.0) > 5, "not on its way yet") }
            .thenExecute {
                val path = flightFrom()!!.path
                val top = path.points.maxOf { it.y }.toInt() - helper.absolutePos(BlockPos.ZERO).y + 3
                for (z in 0..8) helper.setBlock(BlockPos(20, top, z), Blocks.GLASS)
            }
            .thenWaitUntil { check(flightFrom()?.phase == Flight.Phase.RETURNING, "not on its way back") }
            .thenExecute {
                val end = flightFrom()!!.path.end
                check(end.distanceTo(home.pad) < 0.01, "it wants to land at $end")
            }
            .thenWaitUntil { check(flightFrom() == null && stored(target) == 32, "still flying") }
            .thenSucceed()
    }

    // almost out of reach, so the way around costs more than the battery holds. South, because east are other tests
    fun doesNotPlanAgainAndAgain(helper: GameTestHelper) = Field(helper).run {
        val far = network.createDock(home.pos.offset(0, 0, 297), null)
        launchReady(count = 32)
        route(to = far)
        helper.startSequence()
            .thenWaitUntil { check(home.status == DockStatus.TOO_FAR, "status is ${home.status}") }
            .thenExecute { check(home.pad.distanceTo(far.hover) < home.stats.reach, "the test dock is too far away") }
            .thenIdle(45)
            .thenExecute {
                check(home.status == DockStatus.TOO_FAR, "status changed to ${home.status}")
                home.upgrades.set(0, ItemResource.of(ModItems.RANGE_UPGRADE.get()), 1)
                home.drone = ItemStack(ModItems.DRONE.get()).apply { set(ModComponents.BATTERY.get(), 48000) }
            }
            .thenWaitUntil { check(flightFrom() != null, "the upgrade did not help") }
            .thenExecute { network.removeDock(far) }
            .thenSucceed()
    }

    // writes the network in the middle of a flight, reads it back and lets the copy finish the job
    fun survivesRestart(helper: GameTestHelper) = Field(helper).run {
        launchReady()
        route()
        helper.startSequence()
            .thenWaitUntil { check((flightFrom()?.travelled ?: 0.0) > 15, "not on its way yet") }
            .thenExecute {
                val copy = network.savedAndLoaded(helper)

                val flight = flightFrom()!!
                val restored = copy.flight(flight.id)
                check(restored != null, "the flight is gone")
                check(restored!!.cargo.zip(flight.cargo).all { (a, b) -> ItemStack.matches(a, b) } && restored.cargo.size == flight.cargo.size, "the cargo changed")
                check(restored.position.distanceTo(flight.position) < 0.01, "the drone jumped")
                check(copy.dock(home.id)!!.airborne, "the dock forgot its drone")
                check(copy.dock(home.id)!!.routes == home.routes, "the routes changed")
                check(stored(copy.dock(home.id)!!) == 32, "the storage changed")
            }
            .thenSucceed()
    }

    fun queuesAboveSharedDock(helper: GameTestHelper) = Field(helper).run {
        val second = place(Field.HOME.offset(0, 0, 3))
        launchReady(count = 32)
        launchReady(second, 32)
        route()
        route(second)
        helper.onEachTick {
            val flights = network.flights.filter { it.target == target.id && it.phase != Flight.Phase.RETURNING && it.remaining < 8 }
            if (flights.size == 2) {
                check(flights[0].position.distanceTo(flights[1].position) > 1.5, "two drones overlap")
            }
        }
        helper.startSequence()
            .thenWaitUntil { check(stored(target) == 64, "still waiting for both") }
            .thenSucceed()
    }
}
