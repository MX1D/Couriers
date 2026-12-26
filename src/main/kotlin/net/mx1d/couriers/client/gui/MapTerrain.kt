package net.mx1d.couriers.client.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.core.BlockPos
import net.minecraft.core.SectionPos
import net.minecraft.util.ARGB
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.level.chunk.status.ChunkStatus
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.material.MapColor
import net.mx1d.couriers.Couriers
import java.util.function.Supplier
import kotlin.math.min

// the ground below the map, drawn a few chunks per tick into one texture. Chunks the client doesn't have stay empty
class MapTerrain(private val level: ClientLevel, center: BlockPos, viewDistance: Int) : AutoCloseable {
    // one pixel is one block, or two with a view distance that wouldn't fit otherwise
    private val step = if (viewDistance * 2 + 1 > SIZE / 16) 2 else 1
    private val originX = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(center.x)) - SIZE * step / 2
    private val originZ = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(center.z)) - SIZE * step / 2

    private val texture = DynamicTexture(Supplier { "Couriers route map" }, SIZE, SIZE, true)
    private val waiting = ArrayDeque<Pair<Int, Int>>()
    private val pos = BlockPos.MutableBlockPos()

    init {
        Minecraft.getInstance().textureManager.register(TEXTURE, texture)
        texture.upload()

        // below a roof there is only bedrock to see, and drones don't fly there anyway
        if (!level.dimensionType().hasCeiling()) {
            val chunks = SIZE * step / 16
            val firstX = SectionPos.blockToSectionCoord(originX)
            val firstZ = SectionPos.blockToSectionCoord(originZ)
            val middle = chunks / 2
            (0 until chunks * chunks).map { it % chunks to it / chunks }
                .filter { (x, z) -> maxOf(x - middle, middle - x, z - middle, middle - z) <= viewDistance + 1 }
                .sortedBy { (x, z) -> (x - middle) * (x - middle) + (z - middle) * (z - middle) }
                .mapTo(waiting) { (x, z) -> firstX + x to firstZ + z }
        }
    }

    fun tick() {
        var drawn = 0
        repeat(waiting.size) {
            val (x, z) = waiting.removeFirst()
            val chunk = chunk(x, z)
            if (chunk == null) waiting.addLast(x to z) else draw(chunk)
            if (chunk != null && ++drawn == CHUNKS_PER_TICK) return texture.upload()
        }
        if (drawn > 0) texture.upload()
    }

    fun extract(graphics: GuiGraphicsExtractor, view: MapView) {
        graphics.pose().pushMatrix()
        graphics.pose().translate(view.screenX(originX.toDouble()).toFloat(), view.screenY(originZ.toDouble()).toFloat())
        graphics.pose().scale((view.zoom * step).toFloat())
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, 0f, 0f, SIZE, SIZE, SIZE, SIZE)
        graphics.pose().popMatrix()
    }

    private fun chunk(x: Int, z: Int) = level.chunkSource.getChunk(x, z, ChunkStatus.FULL, false) as? LevelChunk

    private fun draw(chunk: LevelChunk) {
        for (x in chunk.pos.minBlockX..chunk.pos.maxBlockX step step) {
            for (z in chunk.pos.minBlockZ..chunk.pos.maxBlockZ step step) {
                texture.pixels.setPixel((x - originX) / step, (z - originZ) / step, color(chunk, x, z))
            }
        }
    }

    private fun color(chunk: LevelChunk, x: Int, z: Int): Int {
        val surface = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z)
        pos.set(x, surface, z)
        var state = chunk.getBlockState(pos)
        var color = state.getMapColor(level, pos)
        // glass, torches and the like have no colour of their own
        while (color === MapColor.NONE && pos.y > level.minY) {
            pos.move(0, -1, 0)
            state = chunk.getBlockState(pos)
            color = state.getMapColor(level, pos)
        }
        if (color === MapColor.NONE) return 0

        val light = if (state.fluidState.isEmpty) {
            val slope = surface * 2 - height(chunk, x - step, z, surface) - height(chunk, x, z - step, surface)
            1 + slope.coerceIn(-3, 3) * 0.08f
        } else {
            var depth = 0
            while (depth < 12 && !chunk.getBlockState(pos.move(0, -1, 0)).fluidState.isEmpty) depth++
            1.05f - depth / 3 * 0.09f
        }
        return shade(color.col, light)
    }

    private fun height(chunk: LevelChunk, x: Int, z: Int, fallback: Int): Int {
        val chunkX = SectionPos.blockToSectionCoord(x)
        val chunkZ = SectionPos.blockToSectionCoord(z)
        val owner = if (chunkX == chunk.pos.x && chunkZ == chunk.pos.z) chunk else chunk(chunkX, chunkZ)
        return owner?.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) ?: fallback
    }

    override fun close() = Minecraft.getInstance().textureManager.release(TEXTURE)

    companion object {
        private const val SIZE = 512
        private const val CHUNKS_PER_TICK = 24
        private const val TINT = 0.35f
        private const val PALENESS = 0.35f
        private const val DARKNESS = 0.75f
        private val TEXTURE = Couriers.id("route_map")

        // paler, darker and pulled towards slate so docks and routes stand out even on snow
        fun shade(color: Int, light: Float): Int {
            val grey = (ARGB.red(color) + ARGB.green(color) + ARGB.blue(color)) / 3f
            fun mix(channel: Int, slate: Int): Int {
                val pale = channel + (grey - channel) * PALENESS
                return min(255, (pale * DARKNESS * light * (1 - TINT) + slate * TINT).toInt())
            }
            return ARGB.color(
                mix(ARGB.red(color), ARGB.red(Palette.SLATE_DARK)),
                mix(ARGB.green(color), ARGB.green(Palette.SLATE_DARK)),
                mix(ARGB.blue(color), ARGB.blue(Palette.SLATE_DARK))
            )
        }
    }
}
