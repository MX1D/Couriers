package net.mx1d.couriers.items

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import java.util.function.Consumer

class UpgradeItem(val kind: Kind, properties: Properties) : Item(properties) {
    enum class Kind { SPEED, CARGO, RANGE }

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, lines: Consumer<Component>, flag: TooltipFlag) {
        lines.accept(Component.translatable("$descriptionId.desc").withStyle(ChatFormatting.GRAY))
    }
}
