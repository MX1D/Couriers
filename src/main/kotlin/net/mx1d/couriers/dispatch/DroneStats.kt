package net.mx1d.couriers.dispatch

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.mx1d.couriers.Config

data class DroneStats(val speed: Int = 0, val cargo: Int = 0, val range: Int = 0) {
    val cruise get() = Config.droneSpeed.get() * (1 + speed * 0.5)
    val energyPerBlock get() = Config.energyPerBlock.get() * (1 + speed * 0.25)
    val cargoSlots get() = 2 + cargo * 2
    val battery get() = BATTERY * (1 + range)

    // how far away a dock can be for a round trip on a full battery
    val reach get() = (battery / (2 * energyPerBlock)).coerceAtMost(MAX_REACH).toInt()

    companion object {
        const val BATTERY = 24000
        const val MAX_REACH = 2000.0

        val CODEC: Codec<DroneStats> = RecordCodecBuilder.create {
            it.group(
                Codec.INT.fieldOf("speed").forGetter(DroneStats::speed),
                Codec.INT.fieldOf("cargo").forGetter(DroneStats::cargo),
                Codec.INT.fieldOf("range").forGetter(DroneStats::range)
            ).apply(it, ::DroneStats)
        }
    }
}
