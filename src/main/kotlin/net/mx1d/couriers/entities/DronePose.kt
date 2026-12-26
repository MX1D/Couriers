package net.mx1d.couriers.entities

import net.minecraft.util.Mth

// rotors and legs of one drone. Only ticks on the client, so nothing snaps when a drone lands or takes off
class DronePose {
    var spin = 0f
        private set
    private var angle = 0f
    private var oldAngle = 0f
    private var legs = 1f
    private var oldLegs = 1f
    private var height = 0f
    private var oldHeight = 0f
    private var takeover = 0

    val landing get() = takeover > 0

    fun tick(flying: Boolean, legsDown: Boolean) {
        oldLegs = legs
        legs = Mth.approach(legs, if (legsDown) 1f else 0f, 0.1f)

        oldHeight = height
        height = Mth.approach(height, 0f, 0.1f)
        if (takeover > 0) takeover--

        spin = Mth.approach(spin, if (flying) 1f else 0f, if (flying) 0.1f else 0.04f)
        oldAngle = angle % 360
        angle = oldAngle + spin * TOP_SPEED

        // the last bit is a slow crawl into the resting position
        val rest = Mth.ceil(oldAngle / 180) * 180f
        if (!flying && spin < 0.1f) angle = Mth.approach(oldAngle, rest, 4f)
    }

    // for drones that come into view while they are already on their way
    fun skipToFlight() {
        spin = 1f
        legs = 0f
        oldLegs = 0f
    }

    // clients see a drone a little behind the server, so it is still above the pad when it is removed.
    // The dock carries on from there and shows it until it hears that the drone is parked
    fun land(drone: DronePose, height: Float) {
        spin = drone.spin
        angle = drone.angle
        oldAngle = drone.oldAngle
        legs = drone.legs
        oldLegs = drone.oldLegs
        this.height = height
        oldHeight = height
        takeover = 5
    }

    fun angle(partialTick: Float) = Mth.lerp(partialTick, oldAngle, angle)

    fun legs(partialTick: Float) = Mth.lerp(partialTick, oldLegs, legs)

    fun height(partialTick: Float) = Mth.lerp(partialTick, oldHeight, height)

    companion object {
        private const val TOP_SPEED = 53f
    }
}
