package net.mx1d.couriers.client

import net.mx1d.couriers.client.gui.MapView
import net.mx1d.couriers.client.gui.dashOffset
import net.mx1d.couriers.client.gui.stepped
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MapViewTest {
    private val view = MapView(100.0, -40.0).apply { place(120, 4, 300, 200) }

    @Test
    fun `the middle of the map shows the centre`() {
        assertEquals(270.0, view.screenX(100.0))
        assertEquals(104.0, view.screenY(-40.0))
    }

    @Test
    fun `screen and world positions convert back and forth`() {
        view.zoomTo(2.0, 0.0, 0.0)
        assertEquals(313.0, view.screenX(view.worldX(313.0)), 1e-9)
        assertEquals(57.0, view.screenY(view.worldZ(57.0)), 1e-9)
    }

    @Test
    fun `zooming keeps the block under the cursor in place`() {
        val x = view.worldX(150.0)
        val z = view.worldZ(180.0)
        view.zoomBy(2, 150.0, 180.0)
        repeat(200) {
            view.advance(0.016)
            assertEquals(x, view.worldX(150.0), 1e-6)
            assertEquals(z, view.worldZ(180.0), 1e-6)
        }
        assertEquals(4.0, view.zoom)
    }

    @Test
    fun `zoom stops at its limits`() {
        view.zoomBy(50, 200.0, 100.0)
        repeat(300) { view.advance(0.016) }
        assertEquals(MapView.MAX_ZOOM, view.zoom)

        view.zoomBy(-50, 200.0, 100.0)
        repeat(300) { view.advance(0.016) }
        assertEquals(MapView.MIN_ZOOM, view.zoom)
    }

    @Test
    fun `dragging moves the map with the cursor`() {
        view.zoomTo(4.0, 270.0, 104.0)
        view.pan(20.0, -8.0)
        assertEquals(95.0, view.x)
        assertEquals(-38.0, view.z)
    }

    @Test
    fun `dragging stops a glide`() {
        view.glideTo(500.0, 500.0)
        view.pan(1.0, 0.0)
        val x = view.x
        view.advance(1.0)
        assertEquals(x, view.x)
    }

    @Test
    fun `steps land on multiples`() {
        assertEquals(16, stepped(1, true, 16, 1..512))
        assertEquals(32, stepped(16, true, 16, 1..512))
        assertEquals(64, stepped(65, false, 64, 1..512))
        assertEquals(1, stepped(16, false, 16, 1..512))
        assertEquals(512, stepped(500, true, 64, 1..512))
    }

    @Test
    fun `dashes run forward and repeat`() {
        assertEquals(0f, dashOffset(0f, 0.5f, 12))
        assertEquals(11f, dashOffset(2f, 0.5f, 12))
        assertEquals(0f, dashOffset(24f, 0.5f, 12))
        assertTrue((0..500).all { dashOffset(it * 0.37f, 0.6f, 12) in 0f..12f })
    }
}
