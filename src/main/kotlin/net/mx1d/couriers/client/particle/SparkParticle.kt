package net.mx1d.couriers.client.particle

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.particle.ParticleProvider
import net.minecraft.client.particle.SingleQuadParticle
import net.minecraft.client.particle.SpriteSet
import net.minecraft.core.particles.SimpleParticleType
import net.minecraft.util.LightCoordsUtil
import net.minecraft.util.RandomSource

class SparkParticle(level: ClientLevel, x: Double, y: Double, z: Double, private val sprites: SpriteSet) :
    SingleQuadParticle(level, x, y, z, sprites.first()) {

    init {
        friction = 0.92f
        hasPhysics = false
        quadSize = 0.08f + random.nextFloat() * 0.05f
        lifetime = 14 + random.nextInt(10)
        setSpriteFromAge(sprites)
    }

    override fun tick() {
        super.tick()
        setSpriteFromAge(sprites)
        setAlpha((2f - 2f * age / lifetime).coerceIn(0f, 1f))
    }

    override fun getLayer(): Layer = Layer.TRANSLUCENT

    override fun getLightCoords(partialTick: Float) = LightCoordsUtil.FULL_BRIGHT

    class Provider(private val sprites: SpriteSet) : ParticleProvider<SimpleParticleType> {
        override fun createParticle(
            type: SimpleParticleType, level: ClientLevel, x: Double, y: Double, z: Double, dx: Double, dy: Double, dz: Double, random: RandomSource
        ) = SparkParticle(level, x, y, z, sprites).apply { setParticleSpeed(dx, dy, dz) }
    }
}
