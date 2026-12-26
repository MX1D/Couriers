package net.mx1d.couriers.client.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier

// shows its message, or an icon and leaves the message to tooltip and narrator
class CourierButton(
    x: Int, y: Int, width: Int, height: Int,
    message: Component,
    var icon: Identifier? = null,
    private val press: () -> Unit
) : AbstractButton(x, y, width, height, message) {
    var accent = false

    // with a detail the message moves to the left and the detail goes to the right
    var detail: Component? = null

    override fun onPress(input: InputWithModifiers) = press()

    override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partial: Float) {
        val lit = isHovered || isKeyboardFocused
        val sprite = when {
            !active -> Sprites.BUTTON_DISABLED
            accent -> if (lit) Sprites.BUTTON_ACCENT_HOVER else Sprites.BUTTON_ACCENT
            else -> if (lit) Sprites.BUTTON_HOVER else Sprites.BUTTON
        }
        graphics.sprite(sprite, x, y, width, height)

        val icon = icon
        if (icon != null) {
            graphics.sprite(icon, x + (width - ICON) / 2, y + (height - ICON) / 2, ICON, ICON, if (active) -1 else Palette.SLATE_LIGHT)
            return
        }
        val font = Minecraft.getInstance().font
        val color = labelTextColor ?: if (active) Palette.CREAM else Palette.STEEL
        val textY = y + (height - 8) / 2
        val detail = detail
        if (detail != null) {
            val detailWidth = font.width(detail)
            graphics.label(font, message, x + 5, textY, width - 14 - detailWidth, color)
            graphics.text(font, detail, right - 5 - detailWidth, textY, Palette.PALE)
            return
        }
        val text = font.fit(message.string, width - 6)
        graphics.text(font, text, x + (width - font.width(text) + 1) / 2, textY, color, active)
    }

    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)

    companion object {
        private const val ICON = 9
    }
}
