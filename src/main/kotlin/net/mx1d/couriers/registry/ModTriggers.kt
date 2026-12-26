package net.mx1d.couriers.registry

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.advancements.triggers.Criterion
import net.minecraft.advancements.triggers.CriterionTrigger
import net.minecraft.advancements.triggers.SimpleCriterionTrigger
import net.minecraft.core.Holder
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition
import net.mx1d.couriers.Couriers
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.Optional
import java.util.function.Supplier

// fires for the owner of a dock when one of its drones drops off cargo
class DeliveryTrigger : SimpleCriterionTrigger<DeliveryTrigger.Instance>() {
    override fun codec(): Codec<Instance> = Instance.CODEC

    fun trigger(player: Player?, items: Int, distance: Int) {
        if (player is ServerPlayer) trigger(player) { items >= it.items && distance >= it.distance }
    }

    data class Instance(val condition: Optional<Holder<LootItemCondition>>, val items: Int, val distance: Int) : SimpleInstance {
        override fun player() = condition

        companion object {
            val CODEC: Codec<Instance> = RecordCodecBuilder.create {
                it.group(
                    LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::condition),
                    Codec.INT.optionalFieldOf("items", 1).forGetter(Instance::items),
                    Codec.INT.optionalFieldOf("distance", 0).forGetter(Instance::distance)
                ).apply(it, ::Instance)
            }
        }
    }

    companion object {
        fun delivered(items: Int = 1, distance: Int = 0): Criterion<Instance> =
            ModTriggers.DELIVERY.get().createCriterion(Instance(Optional.empty(), items, distance))
    }
}

object ModTriggers {
    val TRIGGERS: DeferredRegister<CriterionTrigger<*>> = DeferredRegister.create(Registries.TRIGGER_TYPE, Couriers.ID)

    val DELIVERY: Supplier<DeliveryTrigger> = TRIGGERS.register("delivery", Supplier(::DeliveryTrigger))
}
