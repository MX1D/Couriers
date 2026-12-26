package net.mx1d.couriers.client.gui

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

// which part of the world the map shows. x and z are the blocks in its middle, zoom is pixels per block
class MapView(var x: Double, var z: Double) {
    var zoom = 1.0
        private set
    var left = 0
        private set
    var top = 0
        private set
    var width = 0
        private set
    var height = 0
        private set

    private var zoomGoal = zoom
    private var anchorX = 0.0
    private var anchorY = 0.0
    private var glide: Pair<Double, Double>? = null

    val right get() = left + width
    val bottom get() = top + height

    fun place(left: Int, top: Int, width: Int, height: Int) {
        this.left = left
        this.top = top
        this.width = width
        this.height = height
    }

    fun screenX(worldX: Double) = left + width / 2.0 + (worldX - x) * zoom
    fun screenY(worldZ: Double) = top + height / 2.0 + (worldZ - z) * zoom
    fun worldX(screenX: Double) = x + (screenX - left - width / 2.0) / zoom
    fun worldZ(screenY: Double) = z + (screenY - top - height / 2.0) / zoom

    fun contains(screenX: Double, screenY: Double) = screenX >= left && screenX < right && screenY >= top && screenY < bottom

    fun pan(dx: Double, dy: Double) {
        glide = null
        x -= dx / zoom
        z -= dy / zoom
    }

    fun glideTo(x: Double, z: Double) {
        glide = x to z
        zoomGoal = zoom
    }

    // powers of two keep every block a whole number of pixels once the zoom has settled
    fun zoomBy(steps: Int, screenX: Double, screenY: Double) {
        zoomGoal = 2.0.pow(log2(zoomGoal).roundToInt() + steps).coerceIn(MIN_ZOOM, MAX_ZOOM)
        anchorX = screenX
        anchorY = screenY
        glide = null
    }

    fun zoomTo(zoom: Double, screenX: Double, screenY: Double) {
        val worldX = worldX(screenX)
        val worldZ = worldZ(screenY)
        this.zoom = zoom
        x += worldX - worldX(screenX)
        z += worldZ - worldZ(screenY)
    }

    fun advance(seconds: Double) {
        val share = 1 - exp(-EASING * seconds)
        if (zoom != zoomGoal) {
            val next = zoom * (zoomGoal / zoom).pow(share)
            zoomTo(if (abs(zoomGoal / next - 1) < 0.005) zoomGoal else next, anchorX, anchorY)
        }
        glide?.let { (goalX, goalZ) ->
            x += (goalX - x) * share
            z += (goalZ - z) * share
            if (abs(goalX - x) + abs(goalZ - z) < 0.05) glide = null
        }
    }

    companion object {
        const val MIN_ZOOM = 0.125
        const val MAX_ZOOM = 8.0
        private const val EASING = 14.0
    }
}
