package net.mx1d.couriers.datagen

import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.ModelProvider
import net.minecraft.client.data.models.model.ItemModelUtils
import net.minecraft.client.data.models.model.ModelLocationUtils
import net.minecraft.client.data.models.model.ModelTemplates
import net.minecraft.data.PackOutput
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.client.render.DroneItemRenderer
import net.mx1d.couriers.registry.ModBlocks
import net.mx1d.couriers.registry.ModItems

// the block models and the display settings of the drone item are made by hand, see models/ in the resources
class Models(output: PackOutput) : ModelProvider(output, Couriers.ID) {

    override fun registerModels(blocks: BlockModelGenerators, items: ItemModelGenerators) {
        blocks.createNonTemplateHorizontalBlock(ModBlocks.DOCK.get())
        blocks.createNonTemplateModelBlock(ModBlocks.SOLAR_PANEL.get())

        val drone = ModItems.DRONE.get()
        items.itemModelOutput.accept(drone, ItemModelUtils.specialModel(ModelLocationUtils.getModelLocation(drone), DroneItemRenderer.Unbaked()))

        listOf(ModItems.ROUTE_MAP, ModItems.ROTOR, ModItems.SPEED_UPGRADE, ModItems.CARGO_UPGRADE, ModItems.RANGE_UPGRADE).forEach {
            items.generateFlatItem(it.get(), ModelTemplates.FLAT_ITEM)
        }
    }
}
