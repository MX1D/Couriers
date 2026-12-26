package net.mx1d.couriers.client.render

import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.mx1d.couriers.dispatch.DroneStats
import net.mx1d.couriers.entities.DronePose

class DroneRenderState : EntityRenderState() {
    var stats = DroneStats()
    var loaded = false
    var yaw = 0f
    var lean = 0f
    var wobble = 0f
    var angle = 0f
    var legs = 1f
    var glow = 1f

    fun pose(pose: DronePose, partialTick: Float) {
        angle = pose.angle(partialTick)
        legs = pose.legs(partialTick)
        glow = 0.5f + pose.spin * 0.5f
    }
}
