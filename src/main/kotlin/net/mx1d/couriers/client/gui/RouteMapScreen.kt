package net.mx1d.couriers.client.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.util.ARGB
import net.minecraft.util.Mth
import net.minecraft.util.Util
import net.minecraft.world.inventory.tooltip.TooltipComponent
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.client.MapState
import net.mx1d.couriers.dispatch.DockStatus
import net.mx1d.couriers.dispatch.Flight
import net.mx1d.couriers.packets.CloseMap
import net.mx1d.couriers.packets.MapDock
import net.mx1d.couriers.packets.MapLink
import net.mx1d.couriers.packets.ShowMap
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import java.util.Optional
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

class RouteMapScreen(packet: ShowMap, private val parent: Screen?) : Screen(gui("map.title")) {
    val state = MapState().apply { reset(packet) }
    private val player = requireNotNull(minecraft.player)
    private val view = MapView(player.x, player.z)
    private val terrain = MapTerrain(requireNotNull(minecraft.level), player.blockPosition(), minecraft.options.effectiveRenderDistance)

    private lateinit var list: RowList<MapDock>
    private var selected: Int? = null
    private var ticks = 0
    private var lastFrame = Util.getMillis()
    private var dragging = false
    private var dragged = 0.0

    override fun init() {
        val listWidth = if (width < 420) 108 else 140
        view.place(listWidth, 4, width - listWidth - 4, height - 8)

        list = addRenderableWidget(RowList(6, 32, listWidth - 10, height - 38, gui("map.docks"), 24, { Component.literal(it.name) }, ::drawRow, ::focus))
        list.isSelected = { it.id == selected }
        list.emptyText = gui("map.empty")
        list.rows = state.docks

        val x = view.right - 20
        val y = view.bottom - 20
        button(x, y - 34, "plus", "map.zoom_in") { view.zoomBy(1, middleX, middleY) }
        button(x, y - 18, "minus", "map.zoom_out") { view.zoomBy(-1, middleX, middleY) }
        button(x, y, "center", "map.center") { view.glideTo(player.x, player.z) }
    }

    private val middleX get() = view.left + view.width / 2.0
    private val middleY get() = view.top + view.height / 2.0

    private fun button(x: Int, y: Int, icon: String, key: String, press: () -> Unit) {
        addRenderableWidget(CourierButton(x, y, 16, 16, gui(key), Sprites.icon(icon), press)).setTooltip(Tooltip.create(gui(key)))
    }

    fun reset(packet: ShowMap) {
        state.reset(packet)
        list.rows = packet.docks
    }

    fun update(docks: List<MapDock>) {
        state.docks = docks
        list.rows = docks
    }

    private fun focus(dock: MapDock) {
        selected = dock.id
        view.glideTo(dock.pos.x + 0.5, dock.pos.z + 0.5)
    }

    override fun tick() {
        ticks++
        state.tick()
        terrain.tick()
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partial: Float) {
        // the partial tick given to screens is the length of the frame, not the progress of the tick
        val progress = minecraft.deltaTracker.getGameTimeDeltaPartialTick(false)
        val now = Util.getMillis()
        view.advance((now - lastFrame) / 1000.0)
        lastFrame = now

        graphics.fill(0, 0, width, height, Palette.INK)
        graphics.sprite(Sprites.PANEL, 0, 0, view.left, height)
        graphics.text(font, title, 8, 8, Palette.CREAM)
        val count = if (state.docks.size == 1) "map.count.one" else "map.count"
        graphics.label(font, gui(count, state.docks.size, state.flying.size), 8, 19, view.left - 16, Palette.STEEL)

        graphics.enableScissor(view.left, view.top, view.right, view.bottom)
        drawGrid(graphics)
        terrain.extract(graphics, view)
        drawMap(graphics, mouseX, mouseY, progress)
        graphics.disableScissor()
        graphics.outline(view.left - 1, view.top - 1, view.width + 2, view.height + 2, Palette.SLATE_LIGHT)
    }

    private fun drawGrid(graphics: GuiGraphicsExtractor) {
        graphics.fill(view.left, view.top, view.right, view.bottom, Palette.SLATE_DARK)
        var spacing = 16
        while (spacing * view.zoom < 24) spacing *= 2

        for (x in Mth.floor(view.worldX(view.left.toDouble()) / spacing)..Mth.floor(view.worldX(view.right.toDouble()) / spacing)) {
            graphics.verticalLine(view.screenX(x * spacing.toDouble()).roundToInt(), view.top - 1, view.bottom, GRID)
        }
        for (z in Mth.floor(view.worldZ(view.top.toDouble()) / spacing)..Mth.floor(view.worldZ(view.bottom.toDouble()) / spacing)) {
            graphics.horizontalLine(view.left, view.right, view.screenY(z * spacing.toDouble()).roundToInt(), GRID)
        }
    }

    private fun drawMap(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partial: Float) {
        val overMap = view.contains(mouseX.toDouble(), mouseY.toDouble()) && getChildAt(mouseX.toDouble(), mouseY.toDouble()).isEmpty
        val drone = if (overMap) droneAt(mouseX, mouseY, partial) else null
        val dock = if (overMap && drone == null) dockAt(mouseX.toDouble(), mouseY.toDouble()) else list.rowAt(mouseX.toDouble(), mouseY.toDouble())

        val focused = state.docks.firstOrNull { it.id == selected } ?: dock
        state.docks.forEach { from -> from.links.forEach { drawRoute(graphics, from, it, focused, partial) } }
        if (focused != null) drawRange(graphics, focused)

        state.flying.forEach { drawTrail(graphics, it, partial) }
        state.docks.forEach { drawDock(graphics, it) }
        drawIcon(graphics, "player", view.screenX(player.getX(partial.toDouble())), view.screenY(player.getZ(partial.toDouble())), 9, 11, player.getViewYRot(partial) + 180)
        state.flying.forEach {
            val pos = it.position(partial)
            drawIcon(graphics, "drone", view.screenX(pos.x), view.screenY(pos.z), 13, 13, it.heading(partial))
        }
        drawNames(graphics, focused, dock)
        drawScale(graphics, mouseX, mouseY, overMap)

        when {
            dragging -> return
            drone != null -> droneTooltip(graphics, drone, mouseX, mouseY)
            dock != null && overMap -> dockTooltip(graphics, dock, mouseX, mouseY)
        }
    }

    private fun drawRoute(graphics: GuiGraphicsExtractor, from: MapDock, link: MapLink, focused: MapDock?, partial: Float) {
        val to = state.dock(link.target) ?: return
        val startX = view.screenX(from.pos.x + 0.5)
        val startY = view.screenY(from.pos.z + 0.5)
        val dx = view.screenX(to.pos.x + 0.5) - startX
        val dy = view.screenY(to.pos.z + 0.5) - startY
        val length = (hypot(dx, dy) - DOCK_GAP * 2).toInt()
        if (length <= 0) return

        val related = focused == null || focused.id == from.id || focused.id == to.id
        val strength = if (!link.enabled) 0.35f else if (related) 1f else 0.45f

        graphics.pose().pushMatrix()
        graphics.pose().translate(startX.toFloat(), startY.toFloat())
        graphics.pose().rotate(atan2(dy, dx).toFloat())
        // each direction keeps to its right, so a pair of routes stays readable
        graphics.pose().translate(DOCK_GAP.toFloat(), 2f)

        graphics.fill(0, -1, length, 2, ARGB.color(strength * 0.7f, Palette.INK))
        if (link.enabled) {
            graphics.fill(0, 0, length, 1, ARGB.color(strength, Palette.ORANGE_DARK))
            val offset = dashOffset(ticks + partial, DASH_SPEED, DASH_PERIOD)
            graphics.blit(RenderPipelines.GUI_TEXTURED, DASHES, 0, 0, offset, 0f, length, 1, DASH_PERIOD, 1, ARGB.color(strength, Palette.ORANGE_LIGHT))
            if (length > 24) {
                graphics.pose().translate(length / 2f, 0.5f)
                graphics.pose().rotate((PI / 2).toFloat())
                graphics.sprite(Sprites.map("arrow"), -3, -3, 7, 6, ARGB.white(strength))
            }
        } else {
            graphics.fill(0, 0, length, 1, ARGB.color(strength, Palette.STEEL))
        }
        graphics.pose().popMatrix()
    }

    private fun drawRange(graphics: GuiGraphicsExtractor, dock: MapDock) {
        val radius = dock.range * view.zoom
        val segments = (radius / 3).roundToInt().coerceIn(24, 180)
        val length = (PI * radius / segments).roundToInt().coerceAtLeast(1)
        repeat(segments) {
            val angle = it * 2 * PI / segments
            val x = view.screenX(dock.pos.x + 0.5) + cos(angle) * radius
            val y = view.screenY(dock.pos.z + 0.5) + sin(angle) * radius
            if (!view.contains(x, y)) return@repeat

            graphics.pose().pushMatrix()
            graphics.pose().translate(x.toFloat(), y.toFloat())
            graphics.pose().rotate((angle + PI / 2).toFloat())
            graphics.fill(-length / 2 - 1, -1, length - length / 2 + 1, 2, ARGB.color(0.5f, Palette.INK))
            graphics.fill(-length / 2, 0, length - length / 2, 1, Palette.TEAL)
            graphics.pose().popMatrix()
        }
    }

    private fun drawTrail(graphics: GuiGraphicsExtractor, drone: MapState.Drone, partial: Float) {
        for (dot in 4 downTo 1) {
            val pos = drone.trail(partial, dot * 6 / view.zoom) ?: continue
            graphics.pose().pushMatrix()
            graphics.pose().translate(view.screenX(pos.x).toFloat(), view.screenY(pos.z).toFloat())
            graphics.fill(-1, -1, 1, 1, ARGB.color(0.9f - dot * 0.18f, Palette.TEAL))
            graphics.pose().popMatrix()
        }
    }

    private fun drawDock(graphics: GuiGraphicsExtractor, dock: MapDock) {
        val x = view.screenX(dock.pos.x + 0.5).roundToInt()
        val y = view.screenY(dock.pos.z + 0.5).roundToInt()
        if (dock.id == selected) graphics.sprite(Sprites.map("dock_selected"), x - 8, y - 8, 17, 17)
        graphics.sprite(Sprites.map("dock"), x - 6, y - 6, 13, 13)
        graphics.fill(x + 3, y - 8, x + 8, y - 3, Palette.INK)
        graphics.fill(x + 4, y - 7, x + 7, y - 4, dock.status.color)
    }

    private fun drawIcon(graphics: GuiGraphicsExtractor, icon: String, x: Double, y: Double, width: Int, height: Int, degrees: Float) {
        graphics.pose().pushMatrix()
        graphics.pose().translate(x.toFloat(), y.toFloat())
        graphics.pose().rotate(degrees * Mth.DEG_TO_RAD)
        graphics.pose().translate(-width / 2f, -height / 2f)
        graphics.sprite(Sprites.map(icon), 0, 0, width, height)
        graphics.pose().popMatrix()
    }

    // names that would cover another one are left out, the focused dock goes first
    private fun drawNames(graphics: GuiGraphicsExtractor, vararg first: MapDock?) {
        val taken = mutableListOf<IntArray>()
        (first.filterNotNull() + state.docks).distinctBy { it.id }.forEach { dock ->
            val name = font.fit(dock.name, 110)
            val half = font.width(name) / 2 + 3
            val x = view.screenX(dock.pos.x + 0.5).roundToInt()
            val y = view.screenY(dock.pos.z + 0.5).roundToInt() + 10
            if (taken.any { abs(it[0] - x) < it[2] + half && abs(it[1] - y) < 13 }) return@forEach

            taken.add(intArrayOf(x, y, half))
            graphics.fill(x - half, y, x + half, y + 11, LABEL)
            graphics.centeredText(font, name, x, y + 2, Palette.CREAM)
        }
    }

    private fun drawScale(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, overMap: Boolean) {
        val blocks = SCALES.last { it * view.zoom <= 80 || it == SCALES.first() }
        val length = (blocks * view.zoom).roundToInt()
        val x = view.left + 6
        val y = view.bottom - 8
        val text = gui("map.blocks", blocks)
        graphics.fill(x - 2, y - 14, x + maxOf(length, font.width(text)) + 4, y + 4, LABEL)
        graphics.text(font, text, x, y - 11, Palette.PALE)
        graphics.fill(x, y, x + length, y + 1, Palette.CREAM)
        graphics.fill(x, y - 2, x + 1, y + 1, Palette.CREAM)
        graphics.fill(x + length - 1, y - 2, x + length, y + 1, Palette.CREAM)

        if (!overMap) return
        val cursor = "${Mth.floor(view.worldX(mouseX.toDouble()))}, ${Mth.floor(view.worldZ(mouseY.toDouble()))}"
        graphics.fill(view.left + 4, view.top + 4, view.left + font.width(cursor) + 10, view.top + 16, LABEL)
        graphics.text(font, cursor, view.left + 7, view.top + 6, Palette.PALE)
    }

    private fun drawRow(graphics: GuiGraphicsExtractor, dock: MapDock, row: RowList.Row) {
        graphics.fill(row.x + 5, row.y + 4, row.x + 10, row.y + 9, Palette.INK)
        graphics.fill(row.x + 6, row.y + 5, row.x + 9, row.y + 8, dock.status.color)
        graphics.label(font, dock.name, row.x + 14, row.y + 3, row.width - 17, Palette.CREAM)
        graphics.label(font, dock.status.title, row.x + 14, row.y + 13, row.width - 17, Palette.STEEL)
    }

    private fun dockTooltip(graphics: GuiGraphicsExtractor, dock: MapDock, mouseX: Int, mouseY: Int) {
        // the battery is only known while the drone is parked
        val parked = dock.status != DockStatus.AIRBORNE && dock.status != DockStatus.NO_DRONE
        val lines = listOfNotNull(
            Component.literal(dock.name),
            dock.status.title.copy().withColor(dock.status.color),
            gui("map.dock.position", dock.pos.x, dock.pos.y, dock.pos.z).withColor(Palette.PALE),
            gui("map.dock.battery", dock.charge * 10).withColor(Palette.PALE).takeIf { parked },
            gui("map.dock.range", dock.range).withColor(Palette.PALE)
        )
        graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY)
    }

    private fun droneTooltip(graphics: GuiGraphicsExtractor, drone: MapState.Drone, mouseX: Int, mouseY: Int) {
        val flight = drone.flight
        val home = state.dock(flight.home)?.name ?: gui("map.unknown_dock")
        val target = state.dock(flight.target)?.name ?: gui("map.unknown_dock")
        val lines = mutableListOf<Component>(gui("map.drone.route", home, target))
        lines += when {
            flight.phase == Flight.Phase.RETURNING -> gui("map.drone.returning", (drone.progress * 100).toInt())
            drone.progress >= 1 -> gui("map.drone.unloading")
            else -> gui("map.drone.outbound", (drone.progress * 100).toInt())
        }.withColor(Palette.TEAL)

        val cargo: Optional<TooltipComponent> = if (flight.cargo.isEmpty()) Optional.empty() else Optional.of(CargoTooltip(flight.cargo))
        graphics.setTooltipForNextFrame(font, lines, cargo, mouseX, mouseY)
    }

    private fun dockAt(x: Double, y: Double) = state.docks.lastOrNull {
        abs(view.screenX(it.pos.x + 0.5) - x) < 8 && abs(view.screenY(it.pos.z + 0.5) - y) < 8
    }

    private fun droneAt(x: Int, y: Int, partial: Float) = state.flying.lastOrNull {
        val pos = it.position(partial)
        abs(view.screenX(pos.x) - x) < 7 && abs(view.screenY(pos.z) - y) < 7
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (super.mouseClicked(event, doubleClick)) return true
        if (event.button() != 1 || !view.contains(event.x(), event.y())) return false
        dragging = true
        dragged = 0.0
        return true
    }

    override fun mouseDragged(event: MouseButtonEvent, dx: Double, dy: Double): Boolean {
        if (!dragging) return super.mouseDragged(event, dx, dy)
        view.pan(dx, dy)
        dragged += abs(dx) + abs(dy)
        return true
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        if (!dragging) return super.mouseReleased(event)
        dragging = false
        if (dragged < 3) selected = dockAt(event.x(), event.y())?.id
        return true
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true
        if (!view.contains(mouseX, mouseY) || scrollY == 0.0) return false
        view.zoomBy(if (scrollY > 0) 1 else -1, mouseX, mouseY)
        return true
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (super.keyPressed(event)) return true
        if (!minecraft.options.keyInventory.matches(event)) return false
        onClose()
        return true
    }

    override fun isPauseScreen() = false

    // back to the dock if it was opened from there
    override fun onClose() = minecraft.gui.setScreen(parent)

    override fun removed() {
        terrain.close()
        if (minecraft.connection != null) ClientPacketDistributor.sendToServer(CloseMap)
    }

    companion object {
        private const val GRID = 0xFF343B4E.toInt()
        private const val LABEL = 0xC01B1F2A.toInt()
        private const val DOCK_GAP = 9
        private const val DASH_PERIOD = 12
        private const val DASH_SPEED = 0.6f
        private val DASHES: Identifier = Couriers.id("textures/gui/route.png")
        private val SCALES = listOf(4, 8, 16, 32, 64, 128, 256, 512)
    }
}
