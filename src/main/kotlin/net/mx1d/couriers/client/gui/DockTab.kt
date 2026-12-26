package net.mx1d.couriers.client.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.mx1d.couriers.gui.DockMenu
import net.neoforged.neoforge.client.network.ClientPacketDistributor

// one page of the dock screen. Its widgets always exist and are only hidden on the other tabs
abstract class DockTab(protected val screen: DockScreen, val name: String) {
    private val widgets = mutableListOf<AbstractWidget>()

    protected val menu: DockMenu get() = screen.menu
    protected val font get() = screen.font
    protected val left get() = screen.leftPos
    protected val top get() = screen.topPos

    fun init() {
        widgets.clear()
        addWidgets()
    }

    fun show(active: Boolean) {
        widgets.forEach { it.visible = active }
        if (active) refresh()
    }

    protected fun <T : AbstractWidget> add(widget: T): T {
        widgets.add(widget)
        return screen.add(widget)
    }

    protected fun send(packet: CustomPacketPayload) = ClientPacketDistributor.sendToServer(packet)

    protected open fun addWidgets() {}

    // called after every change of the dock or of what the player is editing
    open fun refresh() {}

    abstract fun extract(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int)
}
