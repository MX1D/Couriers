package net.mx1d.couriers.datagen

import net.minecraft.data.PackOutput
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.registry.ModParticles
import net.neoforged.neoforge.client.data.ParticleDescriptionProvider

class Particles(output: PackOutput) : ParticleDescriptionProvider(output) {
    override fun addDescriptions() = spriteSet(ModParticles.SPARK.get(), Couriers.id("spark"), 3, false)
}
