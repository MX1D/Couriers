package net.mx1d.couriers.registry

import net.minecraft.core.registries.Registries
import net.minecraft.world.inventory.MenuType
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.gui.DockMenu
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier

object ModMenus {
    val MENUS: DeferredRegister<MenuType<*>> = DeferredRegister.create(Registries.MENU, Couriers.ID)

    val DOCK: Supplier<MenuType<DockMenu>> = MENUS.register("dock", Supplier {
        IMenuTypeExtension.create { id, inventory, buffer -> DockMenu(id, inventory, buffer.readVarInt()) }
    })
}
