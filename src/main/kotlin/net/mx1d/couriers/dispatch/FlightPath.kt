package net.mx1d.couriers.dispatch

import com.mojang.serialization.Codec
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.phys.Vec3
import kotlin.math.min

class FlightPath(points: List<Vec3>) {
    val points = points.toList()
    private val marks = DoubleArray(points.size)

    init {
        require(points.size >= 2) { "a path needs a start and an end" }
        for (i in 1 until points.size) {
            marks[i] = marks[i - 1] + points[i].distanceTo(points[i - 1])
        }
    }

    val length get() = marks.last()
    val start get() = points.first()
    val end get() = points.last()

    fun at(distance: Double): Vec3 {
        if (distance <= 0) return start
        if (distance >= length) return end

        var next = marks.binarySearch(distance)
        if (next < 0) next = -next - 1
        if (next == 0) return start

        val from = points[next - 1]
        val leg = marks[next] - marks[next - 1]
        return if (leg == 0.0) from else from.lerp(points[next], (distance - marks[next - 1]) / leg)
    }

    // slows down near both ends, the client runs the same maths to move the map markers
    fun step(travelled: Double, cruise: Double): Double {
        val fromEnd = min(travelled, length - travelled).coerceAtLeast(0.0)
        return cruise * (0.2 + fromEnd / EASE_DISTANCE).coerceAtMost(1.0)
    }

    fun reversed() = FlightPath(points.asReversed())

    companion object {
        private const val EASE_DISTANCE = 8.0
        private const val MAX_POINTS = 4096

        val CODEC: Codec<FlightPath> = Vec3.CODEC.listOf(2, MAX_POINTS).xmap(::FlightPath, FlightPath::points)
        val STREAM_CODEC: StreamCodec<ByteBuf, FlightPath> = Vec3.STREAM_CODEC
            .apply(ByteBufCodecs.list(MAX_POINTS))
            .map(::FlightPath, FlightPath::points)
    }
}
