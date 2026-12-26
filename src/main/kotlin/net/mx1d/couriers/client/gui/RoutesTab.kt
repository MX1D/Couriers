package net.mx1d.couriers.client.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.mx1d.couriers.dispatch.ItemFilter
import net.mx1d.couriers.dispatch.Route
import net.mx1d.couriers.packets.DeleteRoute
import net.mx1d.couriers.packets.RouteTarget
import net.mx1d.couriers.packets.SaveRoute
import net.neoforged.neoforge.transfer.item.ItemResource

class RoutesTab(screen: DockScreen) : DockTab(screen, "routes") {
    // edits are kept per route, so looking at another one doesn't throw them away. 0 is the new route
    private val drafts = LinkedHashMap<Int, RouteDraft>()
    private var selected: Int? = null
    private var picking = false
    private var known = emptySet<Int>()

    private val draft get() = drafts[selected]
    private val targets get() = menu.info?.targets.orEmpty()

    private lateinit var list: RowList<RouteDraft>
    private lateinit var newRoute: CourierButton
    private lateinit var picker: RowList<RouteTarget>
    private lateinit var target: CourierButton
    private lateinit var deny: CourierButton
    private lateinit var exact: CourierButton
    private lateinit var batch: Stepper
    private lateinit var priority: Stepper
    private lateinit var enabled: CourierButton
    private lateinit var delete: CourierButton
    private lateinit var save: CourierButton
    private val editor = mutableListOf<AbstractWidget>()

    override fun addWidgets() {
        list = add(RowList(left + 8, top + 26, 92, 82, gui("route.list"), 10, ::targetName, ::drawRoute) { select(it) })
        list.isSelected = { it === draft }
        newRoute = add(CourierButton(left + 8, top + 111, 92, 14, gui("route.new")) { create() })

        val x = left + EDITOR_X
        picker = add(RowList(x, top + 38, EDITOR_WIDTH, 87, gui("route.pick"), 12, { Component.literal(it.name) }, ::drawTarget) { pick(it) })
        picker.isSelected = { it.id == draft?.target }

        editor.clear()
        target = edit(CourierButton(x, top + 26, EDITOR_WIDTH, 14, gui("route.target")) { openPicker() })
        repeat(ItemFilter.SIZE) { slot ->
            edit(FilterSlot(x + slot % 3 * 18, top + 43 + slot / 3 * 18, { filterItem(slot) }, { clickFilter(slot) }, { change { clear(slot) } }))
        }
        deny = edit(CourierButton(x + 58, top + 43, 86, 13, gui("route.allow")) { change { deny = !deny } })
        exact = edit(CourierButton(x + 58, top + 57, 86, 13, gui("route.any")) { change { exact = !exact } })
        batch = edit(Stepper(x + 90, top + 71, 54, gui("route.batch"), 1..Route.MAX_BATCH, 16, 64) { change { batch = it } })
        priority = edit(Stepper(x + 90, top + 85, 54, gui("route.priority"), 0..Route.MAX_PRIORITY, 3, 3) { change { priority = it } })
        enabled = edit(CourierButton(x, top + 111, 40, 14, gui("route.on")) { change { enabled = !enabled } })
        delete = edit(CourierButton(x + 42, top + 111, 48, 14, gui("route.delete")) { deleteOrDiscard() })
        save = edit(CourierButton(x + 92, top + 111, 52, 14, gui("route.save")) { save() })

        batch.setTooltip(tooltip("route.batch.hint"))
        priority.setTooltip(tooltip("route.priority.hint"))
    }

    private fun <T : AbstractWidget> edit(widget: T): T = add(widget).also(editor::add)

    private fun tooltip(key: String, vararg args: Any) = Tooltip.create(gui(key, *args))

    override fun refresh() {
        sync()
        val draft = draft
        if (draft == null || targets.isEmpty()) picking = false

        list.rows = drafts.values.toList()
        picker.rows = targets
        picker.visible = picking
        editor.forEach { it.visible = draft != null && !picking }

        val routes = menu.info?.routes.orEmpty()
        val full = routes.size >= Route.MAX_PER_DOCK
        newRoute.active = !full && targets.isNotEmpty() && 0 !in drafts
        newRoute.message = gui("route.new", routes.size, Route.MAX_PER_DOCK)
        newRoute.setTooltip(
            when {
                full -> tooltip("route.full", Route.MAX_PER_DOCK)
                targets.isEmpty() -> tooltip("route.no_targets")
                else -> null
            }
        )
        if (draft != null) refreshEditor(draft)
    }

    private fun refreshEditor(draft: RouteDraft) {
        val dock = targetOf(draft)
        val missing = dock == null
        target.active = targets.isNotEmpty()
        target.message = targetName(draft)
        target.detail = dock?.let { gui("route.distance", it.distance) } ?: Component.empty()
        target.setLabelTextColor(if (missing) Palette.ORANGE_LIGHT else null)
        target.setTooltip(if (missing) tooltip("route.missing.hint") else tooltip("route.target.hint"))

        deny.message = if (draft.deny) gui("route.deny") else gui("route.allow")
        deny.setTooltip(if (draft.deny) tooltip("route.deny.hint") else tooltip("route.allow.hint"))
        exact.message = if (draft.exact) gui("route.exact") else gui("route.any")
        exact.setTooltip(if (draft.exact) tooltip("route.exact.hint") else tooltip("route.any.hint"))
        batch.value = draft.batch
        priority.value = draft.priority
        enabled.message = if (draft.enabled) gui("route.on") else gui("route.off")
        enabled.setTooltip(if (draft.enabled) tooltip("route.on.hint") else tooltip("route.off.hint"))

        delete.message = if (draft.saved != null && draft.changed) gui("route.revert") else gui("route.delete")
        save.active = draft.changed && !missing
        save.accent = save.active
        save.setTooltip(if (missing) tooltip("route.missing.hint") else null)
    }

    // brings the drafts in line with what the server sent last
    private fun sync() {
        val info = menu.info ?: return
        val ids = info.routes.map { it.id }.toSet()

        // a new id after saving is the route that was just added
        val created = if (drafts[0]?.sent == true) (ids - known).firstOrNull() else null
        if (created != null) {
            drafts.remove(0)
            if (selected == 0) selected = created
        }
        known = ids

        val new = drafts.remove(0)
        drafts.keys.retainAll(ids)
        info.routes.forEach { route ->
            drafts.getOrPut(route.id) { RouteDraft(route, route.target) }.update(route)
        }
        if (new != null) drafts[0] = new
        if (selected !in drafts) selected = null
        if (selected == null) selected = drafts.keys.firstOrNull()
    }

    private fun change(edit: RouteDraft.() -> Unit) {
        draft?.edit()
        refresh()
    }

    private fun select(route: RouteDraft) {
        selected = drafts.entries.first { it.value === route }.key
        picking = false
        refresh()
    }

    private fun create() {
        val used = drafts.values.map { it.target }.toSet()
        val target = targets.firstOrNull { it.id !in used } ?: targets.firstOrNull() ?: return
        drafts[0] = RouteDraft(null, target.id)
        selected = 0
        picking = targets.size > 1
        refresh()
    }

    private fun openPicker() {
        picking = true
        refresh()
    }

    private fun pick(target: RouteTarget) {
        picking = false
        change { this.target = target.id }
    }

    private fun save() {
        val draft = draft ?: return
        draft.sent = true
        send(SaveRoute(menu.containerId, draft.route))
    }

    private fun deleteOrDiscard() {
        val draft = draft ?: return
        val saved = draft.saved
        when {
            saved == null -> {
                drafts.remove(0)
                selected = null
            }
            draft.changed -> draft.revert()
            else -> send(DeleteRoute(menu.containerId, saved.id))
        }
        refresh()
    }

    // an item that is listed but empty comes from a mod that is gone, it has to show or the filter looks open
    private fun filterItem(slot: Int): ItemResource {
        val item = draft?.items?.getOrNull(slot) ?: return ItemResource.EMPTY
        return if (item.isEmpty) ItemResource.of(Items.BARRIER) else item
    }

    private fun clickFilter(slot: Int) = change {
        if (menu.carried.isEmpty) clear(slot) else put(slot, ItemResource.of(menu.carried))
    }

    fun quickAdd(stack: ItemStack) = change { put(items.size, ItemResource.of(stack)) }

    private fun targetOf(draft: RouteDraft) = targets.firstOrNull { it.id == draft.target }

    private fun targetName(draft: RouteDraft): Component = targetOf(draft)?.let { Component.literal(it.name) } ?: gui("route.missing")

    override fun extract(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val x = left + EDITOR_X
        val draft = draft
        if (picking) {
            graphics.text(font, gui("route.pick"), x + 1, top + 28, Palette.PALE)
            return
        }
        if (draft == null) {
            val message = if (targets.isEmpty()) gui("route.no_targets") else gui("route.none")
            graphics.sprite(Sprites.INSET, x, top + 26, EDITOR_WIDTH, 99)
            val lines = font.split(message, EDITOR_WIDTH - 20)
            lines.forEachIndexed { index, line ->
                graphics.centeredText(font, line, x + EDITOR_WIDTH / 2, top + 76 - lines.size * 5 + index * 10, Palette.PALE)
            }
            return
        }

        graphics.text(font, gui("route.batch.short"), x + 58, top + 74, Palette.PALE)
        graphics.text(font, gui("route.priority.short"), x + 58, top + 88, Palette.PALE)

        val summary = when {
            draft.items.isEmpty() -> gui("route.everything")
            draft.deny -> gui("route.except", draft.items.size)
            else -> gui("route.only", draft.items.size)
        }
        graphics.label(font, summary, x + 1, top + 100, 92, Palette.PALE)
        if (draft.changed) {
            val text = gui("route.unsaved")
            graphics.text(font, text, x + EDITOR_WIDTH - font.width(text), top + 100, Palette.ORANGE_LIGHT)
        }
    }

    private fun drawRoute(graphics: GuiGraphicsExtractor, route: RouteDraft, row: RowList.Row) {
        graphics.sprite(Sprites.icon(if (route.enabled) "on" else "off"), row.x + 3, row.y, 9, 9)
        val color = when {
            targetOf(route) == null -> Palette.RED
            route.changed -> Palette.ORANGE_LIGHT
            route.enabled -> Palette.CREAM
            else -> Palette.STEEL
        }
        val name = targetName(route).string.let { if (route.changed) "* $it" else it }
        graphics.label(font, name, row.x + 15, row.y + 1, row.width - 25, color)
        graphics.text(font, "${route.priority}", row.x + row.width - 8, row.y + 1, Palette.STEEL)
    }

    private fun drawTarget(graphics: GuiGraphicsExtractor, target: RouteTarget, row: RowList.Row) {
        val distance = gui("route.distance", target.distance)
        graphics.label(font, target.name, row.x + 5, row.y + 2, row.width - 14 - font.width(distance), Palette.CREAM)
        graphics.text(font, distance, row.x + row.width - 4 - font.width(distance), row.y + 2, Palette.STEEL)
    }

    companion object {
        private const val EDITOR_X = 104
        private const val EDITOR_WIDTH = 144
    }
}
