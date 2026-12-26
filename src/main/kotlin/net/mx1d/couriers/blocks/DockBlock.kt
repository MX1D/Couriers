package net.mx1d.couriers.blocks

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Containers
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape
import net.mx1d.couriers.Config
import net.mx1d.couriers.dispatch.CourierNetwork
import net.mx1d.couriers.dispatch.Member
import net.mx1d.couriers.gui.DockMenu
import net.mx1d.couriers.registry.ModBlocks
import net.neoforged.neoforge.transfer.ResourceHandlerUtil

class DockBlock(properties: Properties) : BaseEntityBlock(properties) {

    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState? {
        val player = context.player
        val limit = Config.maxDocksPerPlayer.get()
        if (player is ServerPlayer && CourierNetwork.get(player.level()).ownedBy(player) >= limit) {
            val message = if (limit == 1) "message.couriers.dock_limit.one" else "message.couriers.dock_limit"
            player.sendOverlayMessage(Component.translatable(message, limit))
            return null
        }
        return defaultBlockState().setValue(FACING, context.horizontalDirection.opposite)
    }

    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, by: LivingEntity?, stack: ItemStack) {
        if (level is ServerLevel) {
            CourierNetwork.get(level).createDock(pos, (by as? Player)?.let { Member(it.uuid, it.gameProfile.name) })
        }
    }

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        if (player is ServerPlayer) {
            CourierNetwork.get(player.level()).dockAt(pos)?.let { DockMenu.open(player, it) }
        }
        return InteractionResult.SUCCESS
    }

    override fun affectNeighborsAfterRemoval(state: BlockState, level: ServerLevel, pos: BlockPos, movedByPiston: Boolean) {
        Containers.updateNeighboursAfterDestroy(state, level, pos)
    }

    override fun hasAnalogOutputSignal(state: BlockState) = true

    override fun getAnalogOutputSignal(state: BlockState, level: Level, pos: BlockPos, direction: Direction): Int {
        val dock = (level as? ServerLevel)?.let { CourierNetwork.get(it).dockAt(pos) } ?: return 0
        return ResourceHandlerUtil.getRedstoneSignalFromResourceHandler(dock.storage)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE

    override fun rotate(state: BlockState, rotation: Rotation): BlockState = state.setValue(FACING, rotation.rotate(state.getValue(FACING)))

    override fun mirror(state: BlockState, mirror: Mirror): BlockState = state.rotate(mirror.getRotation(state.getValue(FACING)))

    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity = DockBlockEntity(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        createTickerHelper(type, ModBlocks.DOCK_ENTITY.get()) { _, _, _, dock -> dock.tick() }

    companion object {
        val FACING = BlockStateProperties.HORIZONTAL_FACING
        private val SHAPE = column(16.0, 0.0, 12.0)
    }
}
