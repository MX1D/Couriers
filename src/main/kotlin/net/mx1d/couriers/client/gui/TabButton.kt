package net.mx1d.couriers.client.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.network.chat.Component

class TabButton(x: Int, y: Int, message: Component, icon: String, private val selected: () -> Boolean, private val press: () -> Unit) :
    AbstractButton(x, y, WIDTH, HEIGHT, message) {
    private val icon = Sprites.icon(icon)

    init {
        setTooltip(Tooltip.create(message))
    }

    override fun onPress(input: InputWithModifiers) = press()

    override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partial: Float) {
        val sprite = when {
            selected() -> Sprites.TAB_SELECTED
            isHovered || isKeyboardFocused -> Sprites.TAB_HOVER
            else -> Sprites.TAB
        }
        // the selected one covers the edge of the panel, so both look like one piece
        graphics.sprite(sprite, x, y, if (selected()) WIDTH else WIDTH - OVERLAP, HEIGHT)
        graphics.sprite(icon, x + 5, y + 4, 16, 16)
    }

    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)

    companion object {
        const val WIDTH = 26
        const val HEIGHT = 24
        const val OVERLAP = 2
    }
}
