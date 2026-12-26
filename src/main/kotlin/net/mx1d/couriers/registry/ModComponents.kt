package net.mx1d.couriers.registry

import net.minecraft.core.component.DataComponentType
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.util.ExtraCodecs
import net.mx1d.couriers.Couriers
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier

object ModComponents {
    val COMPONENTS: DeferredRegister.DataComponents = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Couriers.ID)

    val BATTERY: Supplier<DataComponentType<Int>> = COMPONENTS.registerComponentType("battery") {
        it.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT)
    }
}
