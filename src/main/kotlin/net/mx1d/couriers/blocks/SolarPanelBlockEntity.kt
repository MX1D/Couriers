package net.mx1d.couriers.blocks

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.mx1d.couriers.Config
import net.mx1d.couriers.registry.ModBlocks
import net.neoforged.neoforge.capabilities.BlockCapabilityCache
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler
import kotlin.math.min

class SolarPanelBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(ModBlocks.SOLAR_PANEL_ENTITY.get(), pos, state) {
    val energy = object : SimpleEnergyHandler(CAPACITY, 0, CAPACITY) {
        override fun onEnergyChanged(previousAmount: Int) = setChanged()
    }

    private val neighbours by lazy {
        Direction.entries.map {
            BlockCapabilityCache.create(Capabilities.Energy.BLOCK, level as ServerLevel, blockPos.relative(it), it.opposite)
        }
    }

    fun tick() {
        energy.set(min(CAPACITY, energy.amountAsInt + output()))
        if (energy.amountAsInt == 0) return

        neighbours.forEach { cache ->
            cache.capability?.let { EnergyHandlerUtil.move(energy, it, energy.amountAsInt, null) }
        }
    }

    private fun output(): Int {
        val level = level ?: return 0
        if (!level.isBrightOutside || !level.canSeeSky(blockPos.above())) return 0
        return if (level.isRaining) Config.solarOutput.get() / 2 else Config.solarOutput.get()
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        energy.serialize(output)
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        energy.deserialize(input)
    }

    companion object {
        private const val CAPACITY = 1000
    }
}
