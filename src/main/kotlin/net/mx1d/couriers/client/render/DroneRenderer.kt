package net.mx1d.couriers.client.render

import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.util.Mth
import net.minecraft.world.phys.AABB
import net.mx1d.couriers.entities.DroneEntity
import kotlin.math.sin

class DroneRenderer(context: EntityRendererProvider.Context) : EntityRenderer<DroneEntity, DroneRenderState>(context) {
    private val model = DroneModel(context.bakeLayer(DroneModel.LAYER))

    init {
        shadowRadius = 0.45f
    }

    override fun createRenderState() = DroneRenderState()

    override fun extractRenderState(entity: DroneEntity, state: DroneRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.pose(entity.pose, partialTicks)
        state.stats = entity.stats
        state.loaded = entity.loaded
        state.yaw = entity.getYRot(partialTicks)
        state.lean = Mth.lerp(partialTicks, entity.oldLean, entity.lean)

        val hurt = (entity.hurtTime - partialTicks).coerceAtLeast(0f)
        state.wobble = sin(hurt * 1.3f) * hurt * 0.04f
    }

    override fun submit(state: DroneRenderState, poseStack: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        poseStack.pushPose()
        // no bobbing with the legs down, or it would sink into the pad
        poseStack.translate(0f, sin(state.ageInTicks * 0.15f) * 0.05f * (1 - state.legs), 0f)
        model.submit(state, poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor)
        poseStack.popPose()
        super.submit(state, poseStack, collector, camera)
    }

    override fun getBoundingBoxForCulling(entity: DroneEntity, partialTicks: Float): AABB =
        super.getBoundingBoxForCulling(entity, partialTicks).inflate(0.2)
}
