package net.mx1d.couriers.client.render

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.client.model.EntityModel
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.util.ARGB
import net.minecraft.util.LightCoordsUtil
import net.minecraft.util.Mth
import net.mx1d.couriers.Couriers

class DroneModel(root: ModelPart) : EntityModel<DroneRenderState>(root) {
    private val body = root.getChild("body")
    private val rotors = List(4) { body.getChild("rotor$it") }
    private val skids = List(2) { body.getChild("skid$it") }
    private val crate = body.getChild("crate")
    private val racks = body.getChild("racks")
    private val antenna = body.getChild("antenna")
    private val boxes = List(3) { body.getChild("boxes$it") }
    private val batteries = List(3) { body.getChild("battery$it") }
    private val thrusters = List(3) { body.getChild("thruster$it") }

    override fun setupAnim(state: DroneRenderState) {
        super.setupAnim(state)
        body.xRot = state.lean
        body.zRot = state.wobble

        // neighbours turn against each other like on a real quadcopter
        rotors.forEachIndexed { index, rotor ->
            val angle = 45 + state.angle
            rotor.yRot = (if (index == 0 || index == 3) angle else -angle) * Mth.DEG_TO_RAD
        }
        skids[0].zRot = (1 - state.legs) * FOLD
        skids[1].zRot = (state.legs - 1) * FOLD

        crate.visible = state.loaded
        racks.visible = state.stats.cargo > 0
        antenna.visible = state.stats.range > 0
        show(boxes, if (state.loaded) state.stats.cargo else 0)
        show(batteries, state.stats.range)
        show(thrusters, state.stats.speed)
    }

    // the first part sits in the middle, the other two next to it
    private fun show(parts: List<ModelPart>, count: Int) {
        parts[0].visible = count % 2 == 1
        parts[1].visible = count > 1
        parts[2].visible = count > 1
    }

    // the origin is the spot the drone stands on
    fun submit(state: DroneRenderState, poseStack: PoseStack, collector: SubmitNodeCollector, light: Int, overlay: Int, outline: Int) {
        poseStack.pushPose()
        poseStack.rotateDegrees(Axis.YP, 180 - state.yaw)
        poseStack.scale(-1f, -1f, 1f)
        collector.submitModel(this, state, poseStack, TEXTURE, light, overlay, outline)
        collector.order(1).submitModel(
            this, state, poseStack, RenderTypes.eyes(GLOW), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.white(state.glow), null, 0
        )
        poseStack.popPose()
    }

    companion object {
        val LAYER = ModelLayerLocation(Couriers.id("drone"), "main")
        private val TEXTURE = Couriers.id("textures/entity/drone.png")
        private val GLOW = Couriers.id("textures/entity/drone_glow.png")
        private const val FOLD = 60 * Mth.DEG_TO_RAD

        fun createLayer(): LayerDefinition {
            val mesh = MeshDefinition()
            val body = mesh.root.addOrReplaceChild(
                "body",
                CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4f, -2f, -4f, 8f, 4f, 8f)
                    .texOffs(0, 12).addBox(-3f, -3f, -3f, 6f, 1f, 6f),
                PartPose.offset(0f, -6f, 0f)
            )

            listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f).forEachIndexed { index, (x, z) ->
                body.addOrReplaceChild(
                    "arm$index",
                    CubeListBuilder.create().texOffs(32, 12).addBox(-1f, 0f, 0f, 2f, 1f, 5f),
                    PartPose.offsetAndRotation(x * 3, -2f, z * 3, 0f, Mth.atan2(x.toDouble(), z.toDouble()).toFloat(), 0f)
                )
                body.addOrReplaceChild(
                    "motor$index",
                    CubeListBuilder.create().texOffs(24, 12).addBox(-1f, 0f, -1f, 2f, 4f, 2f),
                    PartPose.offset(x * 6, -3f, z * 6)
                )
                body.addOrReplaceChild(
                    "rotor$index",
                    CubeListBuilder.create()
                        .texOffs(0, 20).addBox(-4f, -0.5f, -1f, 8f, 0.5f, 2f)
                        .texOffs(12, 34).addBox(-0.5f, -1f, -0.5f, 1f, 1f, 1f),
                    PartPose.offset(x * 6, -3f, z * 6)
                )
            }

            listOf(-1f, 1f).forEachIndexed { index, x ->
                body.addOrReplaceChild(
                    "skid$index",
                    CubeListBuilder.create()
                        .texOffs(0, 24).addBox(-0.5f, 3f, -4f, 1f, 1f, 8f)
                        .texOffs(60, 0).addBox(-0.5f, 0f, -3f, 1f, 3f, 1f)
                        .texOffs(60, 0).addBox(-0.5f, 0f, 2f, 1f, 3f, 1f),
                    PartPose.offset(x * 3.5f, 2f, 0f)
                )
            }

            body.addOrReplaceChild("crate", CubeListBuilder.create().texOffs(32, 0).addBox(-3f, 2f, -3f, 6f, 4f, 6f), PartPose.ZERO)
            body.addOrReplaceChild(
                "racks",
                CubeListBuilder.create().texOffs(32, 20)
                    .addBox(-7f, 1f, -4.5f, 3f, 1f, 9f)
                    .addBox(4f, 1f, -4.5f, 3f, 1f, 9f),
                PartPose.ZERO
            )
            body.addOrReplaceChild("antenna", CubeListBuilder.create().texOffs(56, 0).addBox(2.5f, -7f, 2.5f, 1f, 5f, 1f), PartPose.ZERO)

            listOf(0f, -1f, 1f).forEachIndexed { index, side ->
                body.addOrReplaceChild(
                    "boxes$index",
                    CubeListBuilder.create().texOffs(18, 24)
                        .addBox(-7f, -2f, side * 3 - 1.5f, 3f, 3f, 3f)
                        .addBox(4f, -2f, side * 3 - 1.5f, 3f, 3f, 3f),
                    PartPose.ZERO
                )
                body.addOrReplaceChild(
                    "battery$index",
                    CubeListBuilder.create().texOffs(0, 34).addBox(-2f, -5f, side * 2 - 1, 4f, 2f, 2f),
                    PartPose.ZERO
                )
                body.addOrReplaceChild(
                    "thruster$index",
                    CubeListBuilder.create().texOffs(46, 12).addBox(side * 2.5f - 1, -1f, 4f, 2f, 2f, 3f),
                    PartPose.ZERO
                )
            }
            return LayerDefinition.create(mesh, 64, 64)
        }
    }
}
