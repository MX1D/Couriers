package net.mx1d.couriers.client.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.narration.NarratedElementType
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component

// a number with a button on each side. Shift and ctrl take bigger steps
class Stepper(
    x: Int, y: Int, width: Int,
    message: Component,
    private val range: IntRange,
    private val shiftStep: Int,
    private val ctrlStep: Int,
    private val change: (Int) -> Unit
) : AbstractWidget(x, y, width, HEIGHT, message) {
    var value = range.first

    private fun step(up: Boolean, shift: Boolean, ctrl: Boolean) {
        val next = stepped(value, up, if (ctrl) ctrlStep else if (shift) shiftStep else 1, range)
        if (next == value) return
        value = next
        change(next)
    }

    private fun step(up: Boolean, input: InputWithModifiers) = step(up, input.hasShiftDown(), input.hasControlDown())

    override fun onClick(event: MouseButtonEvent, doubleClick: Boolean) {
        if (event.x() < x + BUTTON) step(false, event)
        if (event.x() >= right - BUTTON) step(true, event)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        val minecraft = Minecraft.getInstance()
        if (scrollY != 0.0) step(scrollY > 0, minecraft.hasShiftDown(), minecraft.hasControlDown())
        return true
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (!event.isLeft && !event.isRight) return false
        step(event.isRight, event)
        return true
    }

    override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partial: Float) {
        val font = Minecraft.getInstance().font
        graphics.sprite(if (isKeyboardFocused) Sprites.FIELD_FOCUSED else Sprites.FIELD, x + BUTTON - 1, y, width - BUTTON * 2 + 2, HEIGHT)
        val text = value.toString()
        graphics.text(font, text, x + (width - font.width(text) + 1) / 2, y + 3, Palette.CREAM)

        button(graphics, x, "minus", value > range.first, isHovered && mouseX < x + BUTTON)
        button(graphics, right - BUTTON, "plus", value < range.last, isHovered && mouseX >= right - BUTTON)
        handleCursor(graphics)
    }

    private fun button(graphics: GuiGraphicsExtractor, x: Int, icon: String, usable: Boolean, hovered: Boolean) {
        graphics.sprite(if (!usable) Sprites.BUTTON_DISABLED else if (hovered) Sprites.BUTTON_HOVER else Sprites.BUTTON, x, y, BUTTON, HEIGHT)
        graphics.sprite(Sprites.icon(icon), x + 2, y + 2, 9, 9, if (usable) -1 else Palette.SLATE_LIGHT)
    }

    override fun updateWidgetNarration(output: NarrationElementOutput) {
        output.add(NarratedElementType.TITLE, gui("narrate.value", message, value))
        output.add(NarratedElementType.USAGE, gui("narrate.stepper"))
    }

    companion object {
        const val HEIGHT = 13
        private const val BUTTON = 13
    }
}
