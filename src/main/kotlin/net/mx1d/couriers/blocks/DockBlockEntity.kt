package net.mx1d.couriers.blocks

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.ProblemReporter
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.TagValueOutput
import net.minecraft.world.level.storage.ValueInput
import net.mx1d.couriers.dispatch.CourierNetwork
import net.mx1d.couriers.dispatch.Dock
import net.mx1d.couriers.dispatch.DroneStats
import net.mx1d.couriers.entities.DronePose
import net.mx1d.couriers.registry.ModBlocks
import net.mx1d.couriers.registry.ModParticles
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.item.ItemResource

// what a client has to know to draw the dock
data class DockView(
    val name: String = "",
    val parked: Boolean = false,
    val charge: Int = 0,
    val charging: Boolean = false,
    val stats: DroneStats = DroneStats()
) {
    companion object {
        val CODEC: Codec<DockView> = RecordCodecBuilder.create {
            it.group(
                Codec.STRING.fieldOf("name").forGetter(DockView::name),
                Codec.BOOL.fieldOf("parked").forGetter(DockView::parked),
                Codec.INT.fieldOf("charge").forGetter(DockView::charge),
                Codec.BOOL.fieldOf("charging").forGetter(DockView::charging),
                DroneStats.CODEC.fieldOf("stats").forGetter(DockView::stats)
            ).apply(it, ::DockView)
        }
    }
}

// the dock itself is kept in the CourierNetwork, this only passes its looks on to clients
class DockBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(ModBlocks.DOCK_ENTITY.get(), pos, state) {
    var view = DockView()
        private set

    val pose = DronePose()

    val dock get() = (level as? ServerLevel)?.let { CourierNetwork.get(it).dockAt(blockPos) }

    // a hopper minecart takes from the block above it, and strangers can still push one under a dock.
    // Hoppers and pipes have a block entity, and those can't be placed next to someone else's dock
    fun items(side: Direction?): ResourceHandler<ItemResource>? {
        val dock = dock ?: return null
        val cart = side == Direction.DOWN && level?.getBlockEntity(blockPos.below()) == null
        return if (cart) dock.intake else dock.automation
    }

    fun tick() {
        val level = level ?: return
        if (level !is ServerLevel) {
            pose.tick(!view.parked, true)
            if (view.charging && level.random.nextInt(4) == 0) spark()
            return
        }

        // placed by a command or a structure, so nobody owns it
        val dock = dock ?: CourierNetwork.get(level).createDock(blockPos, null)
        if (dock.airborne != view.parked && (level.gameTime + dock.id) % 10 != 0L) return

        val updated = viewOf(dock)
        if (updated == view) return

        view = updated
        level.sendBlockUpdated(blockPos, blockState, blockState, Block.UPDATE_CLIENTS)
        level.updateNeighbourForOutputSignal(blockPos, blockState.block)
    }

    private fun viewOf(dock: Dock): DockView {
        val stats = dock.stats
        val parked = !dock.drone.isEmpty
        val charging = parked && dock.battery < stats.battery && dock.energy.amountAsInt > 0
        // tenths are enough for the lights and keep the updates rare
        return DockView(dock.name, parked, dock.charge, charging, stats)
    }

    private fun spark() {
        val level = level ?: return
        val side = if (level.random.nextBoolean()) 0.35 else -0.35
        val along = level.random.nextDouble() * 0.7 - 0.35
        level.addParticle(ModParticles.SPARK.get(), blockPos.x + 0.5 + side, blockPos.y + 0.8, blockPos.z + 0.5 + along, 0.0, 0.02, 0.0)
    }

    override fun preRemoveSideEffects(pos: BlockPos, state: BlockState) {
        dock?.let { dock -> CourierNetwork.get(level as ServerLevel).removeDock(dock) }
    }

    override fun getUpdatePacket(): ClientboundBlockEntityDataPacket = ClientboundBlockEntityDataPacket.create(this)

    override fun getUpdateTag(registries: HolderLookup.Provider): CompoundTag =
        TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries).apply { store("view", DockView.CODEC, view) }.buildResult()

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        input.read("view", DockView.CODEC).ifPresent { view = it }
    }
}
