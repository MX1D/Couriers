package net.mx1d.couriers.client.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.mx1d.couriers.dispatch.Dock
import net.mx1d.couriers.gui.DockMenu
import net.mx1d.couriers.packets.DockGauges
import net.mx1d.couriers.packets.DockInfo
import net.mx1d.couriers.packets.OpenMap
import net.mx1d.couriers.packets.RenameDock
import net.neoforged.neoforge.client.network.ClientPacketDistributor

class DockScreen(menu: DockMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<DockMenu>(menu, inventory, title, DockMenu.WIDTH, DockMenu.HEIGHT) {
    private val cargo = CargoTab(this)
    private val routes = RoutesTab(this)
    private val access = AccessTab(this)
    private val tabs = listOf(cargo, routes, access)
    private var tab: DockTab = cargo

    private lateinit var name: TextBox
    private var info: DockInfo? = null
    private var gauges: DockGauges? = null

    override fun init() {
        super.init()
        name = add(TextBox(font, leftPos + 8, topPos + 5, 172, gui("dock.name"), Dock.MAX_NAME) { rename() })
        name.value = menu.info?.name.orEmpty()
        name.setTooltip(Tooltip.create(gui("dock.name.hint")))
        add(CourierButton(leftPos + 184, topPos + 5, 64, 14, gui("dock.map")) { ClientPacketDistributor.sendToServer(OpenMap(menu.containerId)) })
            .setTooltip(Tooltip.create(gui("dock.map.hint")))

        tabs.forEachIndexed { index, tab ->
            add(TabButton(leftPos + TabButton.OVERLAP - TabButton.WIDTH, topPos + 24 + index * 26, gui("tab.${tab.name}"), tab.name, { this.tab === tab }) { open(tab) })
        }
        tabs.forEach { it.init() }
        open(tab)
    }

    fun <T : AbstractWidget> add(widget: T): T = addRenderableWidget(widget)

    private fun open(tab: DockTab) {
        this.tab = tab
        menu.showCargo = tab === cargo
        tabs.forEach { it.show(it === tab) }
    }

    override fun containerTick() {
        if (menu.info === info && menu.gauges === gauges) {
            // players join and leave without the dock changing
            if (tab === access) tab.refresh()
            return
        }
        info = menu.info
        gauges = menu.gauges

        if (!name.isFocused) name.value = info?.name.orEmpty()
        tab.refresh()
    }

    private fun rename() {
        val current = menu.info?.name ?: return
        val typed = name.value.trim()
        if (typed.isEmpty()) name.value = current
        else if (typed != current) ClientPacketDistributor.sendToServer(RenameDock(menu.containerId, typed))
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partial: Float) {
        super.extractBackground(graphics, mouseX, mouseY, partial)
        graphics.sprite(Sprites.PANEL, leftPos, topPos, imageWidth, imageHeight)
        graphics.sprite(Sprites.STRIPES, leftPos + 2, topPos + 21, imageWidth - 4, 3)

        for (index in DockMenu.PLAYER_START until menu.slots.size) slotFrame(graphics, index)
        graphics.text(font, playerInventoryTitle, leftPos + DockMenu.INVENTORY_X - 1, topPos + DockMenu.INVENTORY_Y - 11, Palette.PALE)
        tab.extract(graphics, mouseX, mouseY)
    }

    // everything is already part of the background
    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {}

    fun slotFrame(graphics: GuiGraphicsExtractor, index: Int) {
        val slot = menu.slots[index]
        graphics.sprite(Sprites.SLOT, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18)
    }

    fun isOver(x: Int, y: Int, width: Int, height: Int, mouseX: Int, mouseY: Int) =
        isHovering(x, y, width, height, mouseX.toDouble(), mouseY.toDouble())

    fun tooltip(graphics: GuiGraphicsExtractor, lines: List<Component>, mouseX: Int, mouseY: Int) {
        val split = lines.flatMapIndexed { index, line ->
            font.split(if (index == 0) line else line.copy().withColor(Palette.PALE), TOOLTIP_WIDTH)
        }
        graphics.setTooltipForNextFrame(font, split, mouseX, mouseY)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        val typing = focused as? TextBox
        if (typing != null && !typing.isMouseOver(event.x(), event.y())) clearFocus()
        if (tab === cargo) return super.mouseClicked(event, doubleClick)

        // the dock's slots are hidden here, so shift and double clicks must not move items into or out of them
        val slot = menu.slots.firstOrNull { it.isActive && isHovering(it.x, it.y, 16, 16, event.x(), event.y()) }
        if (slot == null || !event.hasShiftDown()) return super.mouseClicked(event, false)
        if (tab === routes) routes.quickAdd(slot.item)
        return true
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double) =
        super.mouseScrolled(mouseX, mouseY, scrollX, scrollY) ||
            getChildAt(mouseX, mouseY).filter { it.mouseScrolled(mouseX, mouseY, scrollX, scrollY) }.isPresent

    // letters like E belong to the text field and not to the inventory key
    override fun keyPressed(event: KeyEvent): Boolean {
        val typing = focused as? TextBox
        if (typing == null || event.isEscape || event.isCycleFocus) return super.keyPressed(event)

        when {
            !event.isConfirmation -> typing.keyPressed(event)
            typing === name -> clearFocus()
            else -> access.submit()
        }
        return true
    }

    // the tabs stick out on the left, clicking there with an item must not throw it away
    override fun hasClickedOutside(mouseX: Double, mouseY: Double, left: Int, top: Int) =
        super.hasClickedOutside(mouseX, mouseY, left, top) && !(mouseX >= left - TabButton.WIDTH && mouseX < left && mouseY >= top && mouseY < top + imageHeight)

    override fun onClose() {
        clearFocus()
        super.onClose()
    }

    companion object {
        private const val TOOLTIP_WIDTH = 170
    }
}
