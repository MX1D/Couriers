package net.mx1d.couriers.gametest

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.HopperBlock
import net.minecraft.world.level.block.entity.HopperBlockEntity
import net.mx1d.couriers.dispatch.DockStatus
import net.mx1d.couriers.registry.ModBlocks

object DockTests {

    fun staysHomeWithoutEnergy(helper: GameTestHelper) = Field(helper).run {
        launchReady(battery = 100)
        route()
        helper.startSequence()
            .thenWaitUntil { check(home.status == DockStatus.CHARGING, "status is ${home.status}") }
            .thenIdle(40)
            .thenExecute { check(flightFrom() == null, "it took off with an empty battery") }
            .thenExecute { home.energy.set(50_000) }
            .thenWaitUntil { check(flightFrom() != null, "a charged drone should fly") }
            .thenSucceed()
    }

    fun solarPanelChargesDock(helper: GameTestHelper) = Field(helper).run {
        helper.setBlock(Field.HOME.east(), ModBlocks.SOLAR_PANEL.get())
        helper.startSequence()
            .thenWaitUntil { check(home.energy.amountAsInt >= 500, "only ${home.energy.amountAsInt} FE") }
            .thenSucceed()
    }

    fun hoppersFillAndEmpty(helper: GameTestHelper) = Field(helper).run {
        val into = Field.HOME.east()
        val below = BlockPos(Field.TARGET.x, 1, 4)
        helper.setBlock(into, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.WEST))
        helper.getBlockEntity(into, HopperBlockEntity::class.java).setItem(0, ItemStack(Items.DIAMOND, 5))

        // the second dock stands on a hopper
        helper.setBlock(below, Blocks.AIR)
        helper.setBlock(below, Blocks.HOPPER)
        val raised = place(below.above())
        launchReady(raised, 5)

        helper.startSequence()
            .thenWaitUntil { check(stored(home) == 5, "the hopper did not fill the dock") }
            .thenWaitUntil { check(stored(raised) == 0, "the hopper did not empty the dock") }
            .thenExecute {
                val hopper = helper.getBlockEntity(below, HopperBlockEntity::class.java)
                check(hopper.countItem(Items.DIAMOND) == 5, "items got lost in the hopper")
                check(!raised.drone.isEmpty, "the hopper took the drone")
            }
            .thenSucceed()
    }

    fun replacedDockDropsOnce(helper: GameTestHelper) = Field(helper).run {
        launchReady(count = 40)
        helper.startSequence()
            .thenExecute { helper.setBlock(Field.HOME, Blocks.STONE) }
            .thenIdle(5)
            .thenExecute { helper.setBlock(Field.HOME, ModBlocks.DOCK.get()) }
            .thenIdle(30)
            .thenExecute {
                check(dropped() == 40, "dropped ${dropped()} of 40")
                val fresh = network.dockAt(helper.absolutePos(Field.HOME))
                check(fresh != null && fresh.contents().isEmpty(), "the new dock is not empty")
            }
            .thenSucceed()
    }
}
