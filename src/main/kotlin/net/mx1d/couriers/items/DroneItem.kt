package net.mx1d.couriers.items

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import net.mx1d.couriers.dispatch.DroneStats
import net.mx1d.couriers.registry.ModComponents
import java.util.function.Consumer
import kotlin.math.roundToInt

class DroneItem(properties: Properties) : Item(properties) {

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, lines: Consumer<Component>, flag: TooltipFlag) {
        lines.accept(Component.translatable("item.couriers.drone.battery", (charge(stack) * 100).roundToInt()).withStyle(ChatFormatting.GRAY))
    }

    override fun isBarVisible(stack: ItemStack) = stack.has(ModComponents.BATTERY.get()) && charge(stack) < 1

    override fun getBarWidth(stack: ItemStack) = (charge(stack) * MAX_BAR_WIDTH).roundToInt()

    override fun getBarColor(stack: ItemStack) = 0x5BD6C8

    private fun charge(stack: ItemStack) =
        (stack.getOrDefault(ModComponents.BATTERY.get(), 0) / DroneStats.BATTERY.toFloat()).coerceAtMost(1f)
}
