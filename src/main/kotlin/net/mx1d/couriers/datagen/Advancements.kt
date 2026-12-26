package net.mx1d.couriers.datagen

import net.minecraft.advancements.Advancement
import net.minecraft.advancements.AdvancementHolder
import net.minecraft.advancements.AdvancementType
import net.minecraft.advancements.triggers.Criterion
import net.minecraft.advancements.triggers.InventoryChangeTrigger
import net.minecraft.data.advancements.AdvancementSubProvider
import net.minecraft.data.worldgen.BootstrapContext
import net.minecraft.network.chat.Component
import net.minecraft.world.level.ItemLike
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.registry.DeliveryTrigger
import net.mx1d.couriers.registry.ModItems

class Advancements(output: BootstrapContext<Advancement>) : AdvancementSubProvider(output) {

    override fun generate() {
        val root = Advancement.Builder.advancement()
            .rootDisplay(
                ModItems.DOCK.get(), title("root"), description("root"),
                Couriers.id("block/dock_base"), AdvancementType.TASK, true, false, false
            )
            .addCriterion("has_dock", has(ModItems.DOCK))
            .save(output, "couriers:root")

        val drone = add("drone", root, ModItems.DRONE, "has_drone" to has(ModItems.DRONE))
        add("solar_panel", root, ModItems.SOLAR_PANEL, "has_panel" to has(ModItems.SOLAR_PANEL))

        val delivery = add("first_delivery", drone, ModItems.ROUTE_MAP, "delivered" to DeliveryTrigger.delivered())
        add("long_haul", delivery, ModItems.ROTOR, "delivered" to DeliveryTrigger.delivered(distance = 256))
        add(
            "upgrades", drone, ModItems.SPEED_UPGRADE,
            "has_upgrades" to has(ModItems.SPEED_UPGRADE, ModItems.CARGO_UPGRADE, ModItems.RANGE_UPGRADE)
        )
        // only fits with three cargo upgrades
        add("heavy_lifting", delivery, ModItems.CARGO_UPGRADE, "delivered" to DeliveryTrigger.delivered(items = 512), AdvancementType.CHALLENGE)
    }

    private fun add(
        name: String, parent: AdvancementHolder, icon: ItemLike, criterion: Pair<String, Criterion<*>>, type: AdvancementType = AdvancementType.TASK
    ): AdvancementHolder = Advancement.Builder.advancement()
        .parent(parent)
        .display(icon.asItem(), title(name), description(name), type, true, true, false)
        .addCriterion(criterion.first, criterion.second)
        .save(output, "couriers:$name")

    private fun has(vararg items: ItemLike) = InventoryChangeTrigger.TriggerInstance.hasItems(*items)

    private fun title(name: String) = Component.translatable("advancements.couriers.$name.title")

    private fun description(name: String) = Component.translatable("advancements.couriers.$name.description")
}
