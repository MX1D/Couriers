package net.mx1d.couriers.client.render

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.network.chat.Component
import net.minecraft.util.LightCoordsUtil
import net.minecraft.util.Mth
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.blocks.DockBlock
import net.mx1d.couriers.blocks.DockBlockEntity
import net.mx1d.couriers.dispatch.Dock
import kotlin.math.sin

class DockRenderState : BlockEntityRenderState() {
    val drone = DroneRenderState()
    var parked = false
    var height = 0f
    var charge = 0
    var name: Component? = null
}

class DockRenderer(context: BlockEntityRendererProvider.Context) : BlockEntityRenderer<DockBlockEntity, DockRenderState> {
    private val model = DroneModel(context.bakeLayer(DroneModel.LAYER))
    private val minecraft = Minecraft.getInstance()

    override fun createRenderState() = DockRenderState()

    override fun extractRenderState(
        dock: DockBlockEntity, state: DockRenderState, partialTicks: Float, camera: Vec3, breakProgress: ModelFeatureRenderer.CrumblingOverlay?
    ) {
        super.extractRenderState(dock, state, partialTicks, camera, breakProgress)
        state.parked = dock.view.parked || dock.pose.landing
        state.height = dock.pose.height(partialTicks)
        state.charge = if (dock.view.parked) dock.view.charge else 0
        state.name = Component.literal(dock.view.name).takeIf { lookedAt(dock) }

        state.drone.pose(dock.pose, partialTicks)
        state.drone.stats = dock.view.stats
        state.drone.yaw = dock.blockState.getValue(DockBlock.FACING).toYRot()
        if (dock.view.charging) {
            val time = (dock.level?.gameTime ?: 0) % PULSE + partialTicks
            state.drone.glow = 0.65f + 0.35f * sin(time / PULSE * Mth.TWO_PI)
        }
    }

    private fun lookedAt(dock: DockBlockEntity) =
        !minecraft.gui.hud.isHidden && (minecraft.hitResult as? BlockHitResult)?.blockPos == dock.blockPos

    override fun submit(state: DockRenderState, poseStack: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        poseStack.pushPose()
        poseStack.translate(0.5, Dock.PAD_HEIGHT, 0.5)
        if (state.parked) {
            poseStack.pushPose()
            poseStack.translate(0f, state.height, 0f)
            model.submit(state.drone, poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0)
            poseStack.popPose()
        }
        state.name?.let { collector.submitNameTag(poseStack, NAME_OFFSET, 0, it, false, state.lightCoords, camera) }

        if (state.charge > 0) {
            poseStack.rotateDegrees(Axis.YP, -state.drone.yaw)
            submitGauge(state.charge / 10f, poseStack, collector)
        }
        poseStack.popPose()
    }

    // ten columns of light in the window on the front, one for every tenth of the battery
    private fun submitGauge(charge: Float, poseStack: PoseStack, collector: SubmitNodeCollector) {
        collector.submitCustomGeometry(poseStack, RenderTypes.eyes(GAUGE)) { pose, buffer ->
            fun corner(x: Float, y: Float, u: Float, v: Float) {
                buffer.addVertex(pose, x, y, FRONT)
                    .setColor(-1)
                    .setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT)
                    .setNormal(pose, 0f, 0f, 1f)
            }

            val right = LEFT + charge * WIDTH
            corner(LEFT, BOTTOM, 0f, 1f)
            corner(right, BOTTOM, charge, 1f)
            corner(right, TOP, charge, 0f)
            corner(LEFT, TOP, 0f, 0f)
        }
    }

    override fun getViewDistance() = 128

    override fun getRenderBoundingBox(dock: DockBlockEntity): AABB = AABB(dock.blockPos).inflate(0.2).expandTowards(0.0, 1.5, 0.0)

    companion object {
        private val GAUGE = Couriers.id("textures/entity/dock_gauge.png")
        private val NAME_OFFSET = Vec3(0.0, 0.7, 0.0)
        private const val PULSE = 30f

        // the window in the block model, measured from the middle of the pad
        private const val LEFT = -5 / 16f
        private const val WIDTH = 10 / 16f
        private const val BOTTOM = -8 / 16f
        private const val TOP = -6 / 16f
        private const val FRONT = 7.52f / 16f
    }
}
