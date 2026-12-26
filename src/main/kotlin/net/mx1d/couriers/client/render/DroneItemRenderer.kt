package net.mx1d.couriers.client.render

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.serialization.MapCodec
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer
import net.minecraft.client.renderer.special.SpecialModelRenderer
import org.joml.Vector3f
import org.joml.Vector3fc
import java.util.function.Consumer

class DroneItemRenderer(private val model: DroneModel) : NoDataSpecialModelRenderer {
    // faces north like every other block model
    private val state = DroneRenderState().apply { yaw = 180f }

    override fun submit(poseStack: PoseStack, collector: SubmitNodeCollector, light: Int, overlay: Int, foil: Boolean, outline: Int) {
        poseStack.pushPose()
        poseStack.translate(0.5f, 0.2f, 0.5f)
        model.submit(state, poseStack, collector, light, overlay, outline)
        poseStack.popPose()
    }

    override fun getExtents(output: Consumer<Vector3fc>) {
        listOf(-0.1f, 1.1f).forEach { x ->
            listOf(0.2f, 0.85f).forEach { y ->
                listOf(-0.1f, 1.1f).forEach { z -> output.accept(Vector3f(x, y, z)) }
            }
        }
    }

    class Unbaked : NoDataSpecialModelRenderer.Unbaked {
        override fun type() = CODEC

        override fun bake(context: SpecialModelRenderer.BakingContext) =
            DroneItemRenderer(DroneModel(context.entityModelSet().bakeLayer(DroneModel.LAYER)))
    }

    companion object {
        val CODEC: MapCodec<Unbaked> = MapCodec.unit(Unbaked())
    }
}
