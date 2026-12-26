package net.mx1d.couriers.datagen

import net.minecraft.data.PackOutput
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.registry.ModSounds
import net.neoforged.neoforge.common.data.SoundDefinition
import net.neoforged.neoforge.common.data.SoundDefinitionsProvider

class Sounds(output: PackOutput) : SoundDefinitionsProvider(output, Couriers.ID) {

    override fun registerSounds() {
        // the bee event picks a random loop and is only audible up close
        add(ModSounds.HUM.get(), definition()
            .with(sound("minecraft:mob/bee/loop2").volume(0.5).pitch(1.2).attenuationDistance(20))
            .subtitle("subtitles.couriers.drone.hum"))
        add(ModSounds.TAKEOFF.get(), like(SoundEvents.BREEZE_SLIDE, 0.35, 1.5, "takeoff"))
        add(ModSounds.LAND.get(), like(SoundEvents.IRON_TRAPDOOR_CLOSE, 0.5, 1.4, "land"))
        add(ModSounds.UNLOAD.get(), like(SoundEvents.BARREL_OPEN, 0.7, 1.3, "unload"))
        add(ModSounds.CRASH.get(), like(SoundEvents.IRON_GOLEM_DAMAGE, 1.0, 1.3, "crash"))
    }

    private fun like(event: SoundEvent, volume: Double, pitch: Double, subtitle: String): SoundDefinition =
        definition()
            .with(sound(event.location(), SoundDefinition.SoundType.EVENT).volume(volume).pitch(pitch))
            .subtitle("subtitles.couriers.drone.$subtitle")
}
