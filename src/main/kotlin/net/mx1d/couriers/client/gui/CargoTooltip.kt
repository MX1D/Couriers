package net.mx1d.couriers.client.gui

import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent
import net.minecraft.world.inventory.tooltip.TooltipComponent
import net.minecraft.world.item.ItemStack

// a row of items inside a tooltip
class CargoTooltip(private val items: List<ItemStack>) : ClientTooltipComponent, TooltipComponent {

    override fun getHeight(font: Font) = 20

    override fun getWidth(font: Font) = items.size * 18

    override fun extractImage(font: Font, x: Int, y: Int, width: Int, height: Int, graphics: GuiGraphicsExtractor) {
        items.forEachIndexed { index, stack ->
            graphics.sprite(Sprites.SLOT, x + index * 18, y, 18, 18)
            graphics.fakeItem(stack, x + index * 18 + 1, y + 1)
            graphics.itemDecorations(font, stack, x + index * 18 + 1, y + 1)
        }
    }
}
