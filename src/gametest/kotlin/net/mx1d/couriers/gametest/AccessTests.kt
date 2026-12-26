package net.mx1d.couriers.gametest

import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.boss.wither.WitherBoss
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.ItemContainerContents
import net.minecraft.world.level.GameType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.Vec3
import net.mx1d.couriers.dispatch.ItemFilter
import net.mx1d.couriers.dispatch.Member
import net.mx1d.couriers.dispatch.Route
import net.mx1d.couriers.gui.DockMenu
import net.mx1d.couriers.registry.ModBlocks
import net.mx1d.couriers.registry.ModItems
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.common.CommonHooks
import net.neoforged.neoforge.common.Tags
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.Transaction
import java.util.UUID

object AccessTests {
    private val owner = Member(UUID.randomUUID(), "Owner")

    private fun stranger(helper: GameTestHelper) = helper.makeMockServerPlayerInLevel().apply { setGameMode(GameType.SURVIVAL) }

    private fun leave(player: ServerPlayer) = player.level().server.playerList.remove(player)

    fun strangersAreKeptOut(helper: GameTestHelper) = Field(helper, owner).run {
        val player = stranger(helper)
        player.setPos(Vec3.atCenterOf(home.pos).add(0.0, 1.0, 0.0))

        check(!home.allows(player), "the stranger has access")
        check(!DockMenu(1, player.inventory, home).stillValid(player), "the stranger can use the menu")
        val state = helper.level.getBlockState(home.pos)
        check(CommonHooks.fireBlockBreak(helper.level, GameType.SURVIVAL, player, home.pos, state).isCanceled, "the stranger can break the dock")

        home.members.add(Member(player.uuid, "Friend"))
        check(DockMenu(1, player.inventory, home).stillValid(player), "a member can't use the menu")
        check(!home.canManage(player), "a member can change who has access")

        network.removeDock(home)
        check(!DockMenu(1, player.inventory, home).stillValid(player), "the menu outlives the dock")
        leave(player)
        helper.succeed()
    }

    fun strangersCannotShootDrones(helper: GameTestHelper) = Field(helper, owner).run {
        val player = stranger(helper)
        launchReady(count = 32)
        route()
        helper.startSequence()
            .thenWaitUntil { check((flightFrom()?.travelled ?: 0.0) > 5, "not on its way yet") }
            .thenExecute {
                val drone = droneFrom(home)
                val sources = helper.level.damageSources()
                check(!drone.hurtServer(helper.level, sources.playerAttack(player), 100f), "a stranger destroyed the drone")
                check(!drone.hurtServer(helper.level, sources.explosion(null, null), 100f), "an explosion destroyed the drone")
                check(flightFrom() != null, "the flight ended")

                home.members.add(Member(player.uuid, "Friend"))
                check(drone.hurtServer(helper.level, sources.playerAttack(player), 100f) && flightFrom() == null, "a member can't take it down")
                check(dropped() == 32, "the cargo did not drop")
                val item = helper.getEntities(EntityTypes.ITEM).first { it.item.`is`(Items.DIAMOND) }
                item.setNoPickUpDelay()
                item.playerTouch(player)
                check(player.inventory.countItem(Items.DIAMOND) == 32, "a member can't pick up the cargo")
                leave(player)
            }
            .thenSucceed()
    }

    fun homelessDroneKeepsItsOwner(helper: GameTestHelper) = Field(helper, owner).run {
        val player = stranger(helper)
        launchReady(count = 32)
        route()
        helper.startSequence()
            .thenWaitUntil { check((flightFrom()?.travelled ?: 0.0) > 5, "not on its way yet") }
            .thenExecute {
                val drone = droneFrom(home)
                helper.setBlock(Field.HOME, Blocks.AIR)
                val source = helper.level.damageSources().playerAttack(player)
                check(!drone.hurtServer(helper.level, source, 100f) && flightFrom() != null, "a stranger got the drone of a broken dock")
                leave(player)
            }
            .thenSucceed()
    }

    fun killedDroneSendsCargoHome(helper: GameTestHelper) = Field(helper, owner).run {
        launchReady(count = 32)
        route()
        expectAlways(32)
        helper.startSequence()
            .thenWaitUntil { check((flightFrom()?.travelled ?: 0.0) > 5, "not on its way yet") }
            .thenExecute {
                droneFrom(home).kill(helper.level)
                check(flightFrom() == null, "the flight goes on without a drone")
                check(dropped() == 0 && stored(home) == 32, "the cargo did not go home")
                check(stored(home, ModItems.DRONE.get()) == 1, "the drone did not go home")
            }
            .thenSucceed()
    }

    // the packet lets this through, but it can't be written to disk
    fun unsavableFilterIsRejected(helper: GameTestHelper) = Field(helper).run {
        val player = stranger(helper)
        fun save(stack: ItemStack) = network.saveRoute(home, player, Route(0, target.id, ItemFilter(listOf(ItemResource.of(stack)), exact = true)))

        val broken = ItemStack(Items.DIAMOND).apply { set(DataComponents.CONTAINER, ItemContainerContents.fromItems(listOf(ItemStack(Items.DIRT, 500)))) }
        save(broken)
        check(home.routes.isEmpty(), "an item that can't be saved got into a filter")

        save(ItemStack(Items.DIAMOND).apply { set(DataComponents.CUSTOM_NAME, Component.literal("x".repeat(20_000))) })
        check(home.routes.isEmpty(), "a huge item got into a filter")

        save(ItemStack(Items.DIAMOND).apply { set(DataComponents.CUSTOM_NAME, Component.literal("Shiny")) })
        check(home.routes.size == 1, "a named item was refused")

        // even if one gets in some other way, the rest is still saved
        home.routes.add(Route(9, target.id, ItemFilter(listOf(ItemResource.of(broken), ItemResource.of(Items.DIRT)), exact = true)))
        val copy = network.savedAndLoaded(helper)
        val filter = copy.dock(home.id)!!.routes.first { it.id == 9 }.filter
        check(filter.items == listOf(ItemResource.EMPTY, ItemResource.of(Items.DIRT)), "loaded as ${filter.items}")
        home.routes.clear()
        leave(player)
        helper.succeed()
    }

    fun hoppersNeedPermission(helper: GameTestHelper) = Field(helper, owner).run {
        launchReady(count = 5)
        fun capability() = helper.level.getCapability(Capabilities.Item.BLOCK, home.pos, Direction.DOWN)!!
        var handler = capability()
        val diamond = ItemResource.of(Items.DIAMOND)
        fun take() = Transaction.openRoot().use { handler.extract(diamond, 5, it) }

        check(take() == 0, "anyone's hopper can empty the dock")
        check(Transaction.openRoot().use { handler.insert(diamond, 5, it) } == 5, "hoppers can't fill the dock")
        home.extraction = true
        check(take() == 0, "a hopper minecart can empty the dock")
        helper.setBlock(Field.HOME.below(), Blocks.HOPPER)
        handler = capability()
        check(take() == 5, "the owner's switch does nothing")
        check(network.savedAndLoaded(helper).dock(home.id)!!.extraction, "the switch is not saved")
        helper.succeed()
    }

    fun bossesCannotBreakDocks(helper: GameTestHelper) = Field(helper, owner).run {
        val state = helper.level.getBlockState(home.pos)
        check(!state.canEntityDestroy(helper.level, home.pos, helper.spawn(EntityTypes.WITHER, 5, 3, 1).apply { isNoAi = true }), "a wither can break the dock")
        check(state.`is`(BlockTags.DRAGON_IMMUNE), "the dragon can break the dock")
        check(state.`is`(Tags.Blocks.RELOCATION_NOT_SUPPORTED), "other mods can carry the dock away")

        val piston = Field.HOME.south()
        helper.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH))
        helper.setBlock(piston.east(), Blocks.REDSTONE_BLOCK)
        val pos = Vec3.atCenterOf(home.pos)
        helper.level.explode(null, pos.x, pos.y + 1, pos.z, 6f, Level.ExplosionInteraction.TNT)
        helper.runAfterDelay(10) {
            check(network.dockAt(home.pos) === home, "the dock is gone")
            helper.assertBlockPresent(ModBlocks.DOCK.get(), Field.HOME)
            helper.killAllEntitiesOfClass(WitherBoss::class.java)
            helper.succeed()
        }
    }

    fun badRoutesAreRejected(helper: GameTestHelper) = Field(helper).run {
        val player = stranger(helper)
        val locked = place(Field.HOME.offset(0, 0, 3), owner)

        network.saveRoute(home, player, Route(0, home.id))
        network.saveRoute(home, player, Route(0, 999_999))
        network.saveRoute(home, player, Route(0, locked.id))
        network.saveRoute(home, player, Route(0, target.id, batch = 0))
        network.saveRoute(home, player, Route(0, target.id, priority = 50))
        network.saveRoute(home, player, Route(77, target.id))
        check(home.routes.isEmpty(), "a bad route was saved: ${home.routes}")

        network.saveRoute(home, player, Route(0, target.id, ItemFilter(listOf(ItemResource.EMPTY, ItemResource.of(Items.DIRT)))))
        val saved = home.routes.single()
        check(saved.id != 0 && saved.filter.items.size == 2, "saved as $saved")

        repeat(20) { network.saveRoute(home, player, Route(0, target.id)) }
        // the item of this filter came from a mod that is gone
        network.saveRoute(home, player, saved.copy(filter = ItemFilter(listOf(ItemResource.EMPTY)), priority = 3))
        val edited = home.routes.first { it.id == saved.id }
        check(edited.priority == 3 && !edited.filter.matches(ItemResource.of(Items.DIAMOND)), "the filter opened up")
        check(home.routes.size == Route.MAX_PER_DOCK, "${home.routes.size} routes were saved")
        leave(player)
        helper.succeed()
    }
}
