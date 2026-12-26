package net.mx1d.couriers.client.sound

import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.sounds.SoundSource
import net.minecraft.util.Mth
import net.mx1d.couriers.entities.DroneEntity
import net.mx1d.couriers.registry.ModSounds
import net.neoforged.neoforge.client.event.ClientTickEvent

class DroneHum(private val drone: DroneEntity) :
    AbstractTickableSoundInstance(ModSounds.HUM.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom()) {

    init {
        looping = true
        delay = 0
        volume = 0f
        follow()
    }

    override fun canStartSilent() = true

    override fun tick() {
        // fades out when other drones are closer
        val wanted = playing[drone] === this
        volume = Mth.approach(volume, if (wanted) drone.pose.spin * VOLUME else 0f, 0.05f)
        if (drone.isRemoved || !wanted && volume == 0f) return stop()

        pitch = 0.8f + drone.pose.spin * 0.2f + drone.lean * 0.8f
        follow()
    }

    private fun follow() {
        x = drone.x
        y = drone.y
        z = drone.z
    }

    companion object {
        private const val MAX_PLAYING = 4
        private const val RANGE = 20.0
        private const val VOLUME = 0.5f

        private val playing = HashMap<DroneEntity, DroneHum>()

        // only the closest drones are audible, a busy dock would be unbearable otherwise
        fun onTick(event: ClientTickEvent.Post) {
            val minecraft = Minecraft.getInstance()
            val level = minecraft.level
            val player = minecraft.player
            if (level == null || player == null) return playing.clear()
            if (player.tickCount % 5 != 0) return

            val closest = level.getEntitiesOfClass(DroneEntity::class.java, player.boundingBox.inflate(RANGE))
                .sortedBy { it.distanceToSqr(player) }
                .take(MAX_PLAYING)
            playing.keys.retainAll(closest.toSet())
            closest.filterNot { it in playing }.forEach { drone ->
                playing[drone] = DroneHum(drone).also(minecraft.soundManager::play)
            }
        }
    }
}
