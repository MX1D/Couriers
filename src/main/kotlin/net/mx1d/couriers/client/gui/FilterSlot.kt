package net.mx1d.couriers.client.gui

import net.minecraft.client.gui.ComponentPath
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.narration.NarratedElementType
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.gui.navigation.FocusNavigationEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import net.neoforged.neoforge.transfer.item.ItemResource

// only remembers the item it was clicked with, nothing is ever taken from the player
class FilterSlot(x: Int, y: Int, private val item: () -> ItemResource, private val click: () -> Unit, private val clear: () -> Unit) :
    AbstractWidget(x, y, 18, 18, gui("route.filter_slot")) {

    override fun isValidClickButton(button: MouseButtonInfo) = button.button() == 1 || button.button() == 3

    override fun onClick(event: MouseButtonEvent, doubleClick: Boolean) = if (event.button() == 1) click() else clear()

    override fun keyPressed(event: KeyEvent): Boolean {
        if (!event.isSelection) return false
        clear()
        return true
    }

    // without a mouse there is nothing to do on an empty one
    override fun nextFocusPath(event: FocusNavigationEvent): ComponentPath? = if (item().isEmpty) null else super.nextFocusPath(event)

    override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partial: Float) {
        graphics.sprite(Sprites.FILTER_SLOT, x, y, 18, 18)
        if (!item().isEmpty) graphics.fakeItem(item().toStack(), x + 1, y + 1)
        if (isHovered || isKeyboardFocused) graphics.fill(x + 1, y + 1, x + 17, y + 17, HOVER)
    }

    override fun updateWidgetNarration(output: NarrationElementOutput) {
        output.add(NarratedElementType.TITLE, if (item().isEmpty) message else gui("narrate.filter_item", item().hoverName))
        output.add(NarratedElementType.USAGE, gui("route.filter_slot.hint"))
    }

    companion object {
        private const val HOVER = 0x50F1EFE6
    }
}
