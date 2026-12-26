package net.mx1d.couriers.client.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.network.chat.Component
import net.mx1d.couriers.dispatch.Dock
import net.mx1d.couriers.dispatch.Member
import net.mx1d.couriers.packets.ChangeMember
import net.mx1d.couriers.packets.SetExtraction

class AccessTab(screen: DockScreen) : DockTab(screen, "access") {
    private lateinit var list: RowList<Member>
    private lateinit var field: TextBox
    private lateinit var invite: CourierButton
    private lateinit var extraction: CourierButton
    private var typed = ""

    private val owned get() = menu.info?.owner?.isNotEmpty() == true
    private val canManage get() = menu.info?.canManage == true

    override fun addWidgets() {
        list = add(RowList(left + 8, top + 50, 240, 58, gui("access.members"), 14, { Component.literal(it.name) }, ::drawMember, ::remove))
        list.emptyText = gui("access.nobody")
        field = add(TextBox(font, left + 8, top + 111, 180, gui("access.name"), 16))
        field.setHint(gui("access.name.hint").withColor(Palette.STEEL))
        field.value = typed
        field.setResponder {
            typed = it
            refresh()
        }
        extraction = add(CourierButton(left + 148, top + 26, 100, 14, gui("access.extraction.off")) {
            send(SetExtraction(menu.containerId, menu.info?.extraction != true))
        })
        extraction.setTooltip(Tooltip.create(gui("access.extraction.hint")))
        invite = add(CourierButton(left + 192, top + 111, 56, 14, gui("access.add")) { submit() })
    }

    override fun refresh() {
        val open = menu.info?.extraction == true
        extraction.visible = owned
        extraction.active = canManage
        extraction.accent = open
        extraction.message = gui(if (open) "access.extraction.on" else "access.extraction.off")

        list.visible = owned
        list.active = canManage
        list.rows = menu.info?.members.orEmpty()

        field.visible = owned && canManage
        invite.visible = field.visible
        val problem = problem()
        invite.active = typed.isNotBlank() && problem == null
        invite.accent = invite.active
        invite.setTooltip(problem?.let(Tooltip::create))
    }

    private fun problem(): Component? {
        val info = menu.info ?: return null
        val name = typed.trim()
        return when {
            info.members.size >= Dock.MAX_MEMBERS -> gui("access.full", Dock.MAX_MEMBERS)
            name.isEmpty() -> gui("access.online_only")
            name.equals(info.owner, true) || info.members.any { it.name.equals(name, true) } -> gui("access.known", name)
            Minecraft.getInstance().connection?.getPlayerInfoIgnoreCase(name) == null -> gui("access.offline", name)
            else -> null
        }
    }

    fun submit() {
        if (!invite.isActive) return
        send(ChangeMember(menu.containerId, typed.trim(), true))
        field.value = ""
    }

    private fun remove(member: Member) = send(ChangeMember(menu.containerId, member.name, false))

    override fun extract(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val info = menu.info ?: return
        if (!owned) {
            graphics.sprite(Sprites.INSET, left + 8, top + 26, 240, 99)
            font.split(gui("access.open"), 200).forEachIndexed { index, line ->
                graphics.centeredText(font, line, left + 128, top + 66 + index * 10, Palette.PALE)
            }
            return
        }

        graphics.sprite(Sprites.icon("owner"), left + 9, top + 27, 9, 9)
        graphics.label(font, gui("access.owner", info.owner), left + 22, top + 28, 122, Palette.CREAM)
        graphics.label(font, gui("access.members.count", info.members.size), left + 9, top + 40, 239, Palette.PALE)
        if (!canManage) {
            graphics.label(font, gui("access.read_only", info.owner), left + 9, top + 114, 239, Palette.ORANGE_LIGHT)
        }
    }

    private fun drawMember(graphics: GuiGraphicsExtractor, member: Member, row: RowList.Row) {
        graphics.label(font, member.name, row.x + 5, row.y + 3, row.width - 70, Palette.CREAM)
        if (!canManage) return

        val text = gui("access.remove")
        val x = row.x + row.width - 16 - font.width(text)
        if (row.hovered) graphics.text(font, text, x, row.y + 3, Palette.RED)
        graphics.sprite(Sprites.icon("delete"), row.x + row.width - 12, row.y + 3, 9, 9)
    }
}
