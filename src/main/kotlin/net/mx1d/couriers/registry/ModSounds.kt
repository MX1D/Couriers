package net.mx1d.couriers.registry

import net.minecraft.core.registries.Registries
import net.minecraft.sounds.SoundEvent
import net.mx1d.couriers.Couriers
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier

object ModSounds {
    val SOUNDS: DeferredRegister<SoundEvent> = DeferredRegister.create(Registries.SOUND_EVENT, Couriers.ID)

    val HUM = sound("drone.hum")
    val TAKEOFF = sound("drone.takeoff")
    val LAND = sound("drone.land")
    val UNLOAD = sound("drone.unload")
    val CRASH = sound("drone.crash")

    private fun sound(name: String): Supplier<SoundEvent> =
        SOUNDS.register(name, Supplier { SoundEvent.createVariableRangeEvent(Couriers.id(name)) })
}
