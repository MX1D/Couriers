package net.mx1d.couriers.registry

import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.entities.DroneEntity
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier

object ModEntities {
    val ENTITIES: DeferredRegister.Entities = DeferredRegister.createEntities(Couriers.ID)

    val DRONE: Supplier<EntityType<DroneEntity>> = ENTITIES.registerEntityType("drone", ::DroneEntity, MobCategory.MISC) {
        it.sized(0.9f, 0.6f).noSave().noSummon().noLootTable().fireImmune().clientTrackingRange(10).updateInterval(2)
    }
}
