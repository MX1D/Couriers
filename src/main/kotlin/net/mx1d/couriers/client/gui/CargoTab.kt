package net.mx1d.couriers.client.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.mx1d.couriers.dispatch.Dock
import net.mx1d.couriers.dispatch.DockStatus
import net.mx1d.couriers.gui.DockMenu
import java.util.Locale
import kotlin.math.ceil

class CargoTab(screen: DockScreen) : DockTab(screen, "cargo") {

    override fun extract(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        slot(graphics, 0, "drone_slot", "drone_slot", mouseX, mouseY)
        repeat(Dock.UPGRADE_SLOTS) { slot(graphics, 1 + it, "upgrade_slot", "upgrade_slot", mouseX, mouseY) }
        repeat(Dock.STORAGE_SLOTS) { screen.slotFrame(graphics, 1 + Dock.UPGRADE_SLOTS + it) }
        graphics.text(font, gui("dock.storage"), left + DockMenu.INVENTORY_X - 1, top + DockMenu.STORAGE_Y - 11, Palette.PALE)

        val gauges = menu.gauges ?: return
        cargoSize(graphics, gauges.cargoSlots, mouseX, mouseY)
        val battery = if (menu.slots[0].hasItem()) gauges.battery else null
        gauge(graphics, 27, "battery", Sprites.GAUGE_BATTERY, battery, gauges.maxBattery, mouseX, mouseY)
        gauge(graphics, 40, "energy", Sprites.GAUGE_ENERGY, gauges.energy, Dock.ENERGY, mouseX, mouseY)
        status(graphics, gauges.status, gauges.energy)
    }

    private fun slot(graphics: GuiGraphicsExtractor, index: Int, icon: String, tooltip: String, mouseX: Int, mouseY: Int) {
        screen.slotFrame(graphics, index)
        val slot = menu.slots[index]
        if (slot.hasItem()) return

        graphics.sprite(Sprites.icon(icon), left + slot.x, top + slot.y, 16, 16)
        if (screen.isOver(slot.x, slot.y, 16, 16, mouseX, mouseY) && menu.carried.isEmpty) {
            screen.tooltip(graphics, listOf(gui("dock.$tooltip"), gui("dock.$tooltip.hint")), mouseX, mouseY)
        }
    }

    private fun cargoSize(graphics: GuiGraphicsExtractor, slots: Int, mouseX: Int, mouseY: Int) {
        graphics.sprite(Sprites.icon("load"), left + 100, top + 29, 9, 9)
        graphics.centeredText(font, "$slots", left + 105, top + 40, Palette.CREAM)
        if (screen.isOver(98, 28, 13, 20, mouseX, mouseY)) {
            screen.tooltip(graphics, listOf(gui("dock.carries", slots), gui("dock.carries.hint")), mouseX, mouseY)
        }
    }

    private fun gauge(graphics: GuiGraphicsExtractor, y: Int, key: String, fill: Identifier, amount: Int?, max: Int, mouseX: Int, mouseY: Int) {
        val percent = if (amount == null) "--" else "${(amount * 100L / max).coerceAtMost(100)}%"
        graphics.text(font, gui("dock.$key"), left + 119, top + y + 2, Palette.PALE)
        graphics.text(font, percent, left + 181 - font.width(percent), top + y + 2, Palette.CREAM)

        graphics.sprite(Sprites.INSET, left + GAUGE_X, top + y, GAUGE_CELLS * 4 + 1, 10)
        val cells = ceil((amount ?: 0) * GAUGE_CELLS / max.toDouble()).toInt().coerceAtMost(GAUGE_CELLS)
        graphics.sprite(fill, left + GAUGE_X + 1, top + y + 1, cells * 4 - 1, 8)

        if (screen.isOver(119, y + 1, 128, 8, mouseX, mouseY)) {
            val exact = if (amount == null) gui("dock.no_drone") else gui("dock.fe", number(amount), number(max))
            screen.tooltip(graphics, listOf(gui("dock.$key.title"), exact, gui("dock.$key.hint")), mouseX, mouseY)
        }
    }

    private fun status(graphics: GuiGraphicsExtractor, status: DockStatus, energy: Int) {
        // a drone can't charge from an empty dock, so tell the player about that instead
        val hint: Component = if (status == DockStatus.CHARGING && energy == 0) gui("status.charging.empty") else status.hint
        graphics.sprite(Sprites.INSET, left + 8, top + 53, 240, 24)
        graphics.fill(left + 9, top + 54, left + 12, top + 76, status.color)
        graphics.label(font, status.title, left + 17, top + 56, 228, status.color)
        graphics.label(font, hint, left + 17, top + 66, 228, Palette.PALE)
    }

    private fun number(value: Int) = String.format(Locale.ROOT, "%,d", value)

    companion object {
        private const val GAUGE_X = 187
        private const val GAUGE_CELLS = 15
    }
}
