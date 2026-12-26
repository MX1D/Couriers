package net.mx1d.couriers.client.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractScrollArea
import net.minecraft.client.gui.narration.NarratedElementType
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component

// a scrolling list of clickable rows. The arrow keys move through it and enter picks
class RowList<T>(
    x: Int, y: Int, width: Int, height: Int,
    message: Component,
    private val rowHeight: Int,
    private val name: (T) -> Component,
    private val draw: (GuiGraphicsExtractor, T, Row) -> Unit,
    private val pick: (T) -> Unit
) : AbstractScrollArea(x, y, width, height, message, SCROLLBAR) {
    class Row(val x: Int, val y: Int, val width: Int, val hovered: Boolean)

    var rows: List<T> = emptyList()
        set(value) {
            field = value
            cursor = cursor.coerceAtMost(value.lastIndex).coerceAtLeast(0)
            refreshScrollAmount()
        }
    var isSelected: (T) -> Boolean = { false }
    var emptyText: Component? = null
    private var cursor = 0

    private val rowWidth get() = width - 2 - if (scrollable()) scrollbarWidth() else 0

    override fun contentHeight() = rows.size * rowHeight + 2

    fun rowAt(mouseX: Double, mouseY: Double): T? {
        if (!isMouseOver(mouseX, mouseY) || mouseX >= x + 1 + rowWidth || mouseY < y + 1 || mouseY >= bottom - 1) return null
        return rows.getOrNull(((mouseY - y - 1 + scrollAmount()) / rowHeight).toInt())
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (isActive && updateScrolling(event)) return true
        // clicks next to the rows do nothing, so they shouldn't make a sound either
        if (rowAt(event.x(), event.y()) == null) return false
        return super.mouseClicked(event, doubleClick)
    }

    override fun onClick(event: MouseButtonEvent, doubleClick: Boolean) {
        val row = rowAt(event.x(), event.y()) ?: return
        cursor = rows.indexOf(row)
        pick(row)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (rows.isEmpty()) return false
        when {
            event.isDown && cursor < rows.lastIndex -> cursor++
            event.isUp && cursor > 0 -> cursor--
            event.isSelection -> pick(rows[cursor])
            else -> return false
        }
        val top = cursor * rowHeight
        setScrollAmount(scrollAmount().coerceIn((top + rowHeight + 2.0 - height).coerceAtMost(top.toDouble()), top.toDouble()))
        return true
    }

    override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partial: Float) {
        graphics.sprite(Sprites.INSET, x, y, width, height)
        graphics.enableScissor(x + 1, y + 1, right - 1, bottom - 1)

        val empty = emptyText
        if (rows.isEmpty() && empty != null) {
            val font = Minecraft.getInstance().font
            val lines = font.split(empty, width - 16)
            lines.forEachIndexed { index, line ->
                graphics.centeredText(font, line, x + width / 2, y + height / 2 - lines.size * 5 + 1 + index * 10, Palette.STEEL)
            }
        }

        val hovered = rowAt(mouseX.toDouble(), mouseY.toDouble())
        rows.forEachIndexed { index, row ->
            val top = y + 1 + index * rowHeight - scrollAmount().toInt()
            if (top + rowHeight <= y || top >= bottom) return@forEachIndexed

            val lit = row === hovered || isKeyboardFocused && index == cursor
            if (isSelected(row)) {
                graphics.fill(x + 1, top, x + 1 + rowWidth, top + rowHeight, Palette.SLATE)
                graphics.fill(x + 1, top, x + 2, top + rowHeight, Palette.ORANGE)
            } else if (lit) {
                graphics.fill(x + 1, top, x + 1 + rowWidth, top + rowHeight, HOVER)
            }
            draw(graphics, row, Row(x + 1, top, rowWidth, lit))
        }

        graphics.disableScissor()
        if (scrollable()) extractScrollbar(graphics, mouseX, mouseY)
        if (hovered != null) handleCursor(graphics)
    }

    override fun updateWidgetNarration(output: NarrationElementOutput) {
        output.add(NarratedElementType.TITLE, message)
        rows.getOrNull(cursor)?.let {
            output.add(NarratedElementType.POSITION, gui("narrate.row", name(it), cursor + 1, rows.size))
        }
        output.add(NarratedElementType.USAGE, gui("narrate.list"))
    }

    companion object {
        private const val HOVER = 0x803C4459.toInt()
        private val SCROLLBAR = ScrollbarSettings(Sprites.SCROLLER, null, Sprites.SCROLLER_BACKGROUND, 6, 16, 12, true)
    }
}
