package net.mx1d.couriers.registry

import net.minecraft.core.particles.ParticleType
import net.minecraft.core.particles.SimpleParticleType
import net.minecraft.core.registries.Registries
import net.mx1d.couriers.Couriers
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier

object ModParticles {
    val PARTICLES: DeferredRegister<ParticleType<*>> = DeferredRegister.create(Registries.PARTICLE_TYPE, Couriers.ID)

    val SPARK: Supplier<SimpleParticleType> = PARTICLES.register("spark", Supplier { SimpleParticleType(false) })
}
