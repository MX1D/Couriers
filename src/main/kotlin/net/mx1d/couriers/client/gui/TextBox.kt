package net.mx1d.couriers.client.gui

import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.network.chat.Component

class TextBox(font: Font, x: Int, y: Int, width: Int, message: Component, maxLength: Int, private val leave: () -> Unit = {}) :
    EditBox(font, x + PADDING, y + PADDING, width - PADDING * 2, HEIGHT - PADDING * 2, message) {

    init {
        setMaxLength(maxLength)
        isBordered = false
        setTextColor(Palette.CREAM)
    }

    override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partial: Float) {
        val sprite = if (isFocused) Sprites.FIELD_FOCUSED else Sprites.FIELD
        graphics.sprite(sprite, x - PADDING, y - PADDING, width + PADDING * 2, HEIGHT)
        super.extractWidgetRenderState(graphics, mouseX, mouseY, partial)
    }

    override fun isMouseOver(mouseX: Double, mouseY: Double) =
        isActive && mouseX >= x - PADDING && mouseX < right + PADDING && mouseY >= y - PADDING && mouseY < y - PADDING + HEIGHT

    override fun setFocused(focused: Boolean) {
        val left = isFocused && !focused
        super.setFocused(focused)
        if (left) leave()
    }

    companion object {
        const val HEIGHT = 14
        private const val PADDING = 3
    }
}
