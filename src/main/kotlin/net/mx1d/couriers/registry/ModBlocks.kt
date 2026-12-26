package net.mx1d.couriers.registry

import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.material.MapColor
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.blocks.DockBlock
import net.mx1d.couriers.blocks.DockBlockEntity
import net.mx1d.couriers.blocks.SolarPanelBlock
import net.mx1d.couriers.blocks.SolarPanelBlockEntity
import net.neoforged.neoforge.registries.DeferredBlock
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier

object ModBlocks {
    val BLOCKS: DeferredRegister.Blocks = DeferredRegister.createBlocks(Couriers.ID)
    val ENTITIES: DeferredRegister<BlockEntityType<*>> = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Couriers.ID)

    // as tough as obsidian against explosions, so nobody can blow a dock open to get to its storage
    val DOCK: DeferredBlock<DockBlock> = BLOCKS.registerBlock("dock", ::DockBlock, metal(3f, 1200f))
    val SOLAR_PANEL: DeferredBlock<SolarPanelBlock> = BLOCKS.registerBlock("solar_panel", ::SolarPanelBlock, metal(2f, 6f))

    val DOCK_ENTITY: Supplier<BlockEntityType<DockBlockEntity>> = ENTITIES.register("dock", Supplier {
        BlockEntityType(::DockBlockEntity, DOCK.get())
    })
    val SOLAR_PANEL_ENTITY: Supplier<BlockEntityType<SolarPanelBlockEntity>> = ENTITIES.register("solar_panel", Supplier {
        BlockEntityType(::SolarPanelBlockEntity, SOLAR_PANEL.get())
    })

    private fun metal(hardness: Float, resistance: Float) = Supplier {
        BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_GRAY)
            .strength(hardness, resistance)
            .sound(SoundType.METAL)
            .requiresCorrectToolForDrops()
            .noOcclusion()
    }
}
