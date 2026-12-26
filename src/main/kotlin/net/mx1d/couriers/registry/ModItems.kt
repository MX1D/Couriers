package net.mx1d.couriers.registry

import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.Item
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.items.DroneItem
import net.mx1d.couriers.items.RouteMapItem
import net.mx1d.couriers.items.UpgradeItem
import net.neoforged.neoforge.registries.DeferredItem
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier

object ModItems {
    val ITEMS: DeferredRegister.Items = DeferredRegister.createItems(Couriers.ID)
    val TABS: DeferredRegister<CreativeModeTab> = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Couriers.ID)

    private val single = Supplier { Item.Properties().stacksTo(1) }

    val DOCK: DeferredItem<BlockItem> = ITEMS.registerSimpleBlockItem("dock", ModBlocks.DOCK)
    val SOLAR_PANEL: DeferredItem<BlockItem> = ITEMS.registerSimpleBlockItem("solar_panel", ModBlocks.SOLAR_PANEL)
    val DRONE: DeferredItem<DroneItem> = ITEMS.registerItem("drone", ::DroneItem, single)
    val ROUTE_MAP: DeferredItem<RouteMapItem> = ITEMS.registerItem("route_map", ::RouteMapItem, single)
    val ROTOR: DeferredItem<Item> = ITEMS.registerSimpleItem("rotor")
    val SPEED_UPGRADE = upgrade("speed_upgrade", UpgradeItem.Kind.SPEED)
    val CARGO_UPGRADE = upgrade("cargo_upgrade", UpgradeItem.Kind.CARGO)
    val RANGE_UPGRADE = upgrade("range_upgrade", UpgradeItem.Kind.RANGE)

    val TAB: Supplier<CreativeModeTab> = TABS.register("couriers", Supplier {
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.couriers"))
            .icon { DRONE.get().defaultInstance }
            .displayItems { _, output -> ITEMS.entries.forEach { output.accept(it.get()) } }
            .build()
    })

    private fun upgrade(name: String, kind: UpgradeItem.Kind): DeferredItem<UpgradeItem> =
        ITEMS.registerItem(name, { UpgradeItem(kind, it) }, Supplier { Item.Properties().stacksTo(16) })
}
