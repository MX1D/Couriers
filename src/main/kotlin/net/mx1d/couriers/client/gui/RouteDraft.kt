package net.mx1d.couriers.client.gui

import net.mx1d.couriers.dispatch.ItemFilter
import net.mx1d.couriers.dispatch.Route
import net.neoforged.neoforge.transfer.item.ItemResource

// a route being edited. `saved` is what the server has, null for a new route
class RouteDraft(saved: Route?, var target: Int) {
    var saved = saved
        private set
    val items = mutableListOf<ItemResource>()
    var deny = false
    var exact = false
    var batch = Route(0, 0).batch
    var priority = 0
    var enabled = true
    var sent = false

    init {
        saved?.let(::load)
    }

    // the server drops components from filters that don't compare them, so do the same here to compare the two
    val route: Route
        get() {
            val listed = items.map { if (exact) it else ItemResource.of(it.item) }.distinct()
            return Route(saved?.id ?: 0, target, ItemFilter(listed, deny, exact), batch, priority, enabled)
        }

    val changed get() = route != saved

    fun revert() = saved?.let(::load)

    // the server sent this route again. Edits that aren't saved yet stay
    fun update(route: Route) {
        if (!changed) load(route)
        saved = route
    }

    fun put(slot: Int, item: ItemResource) {
        if (item.isEmpty || items.any { if (exact) it == item else it.item == item.item }) return
        if (slot < items.size) items[slot] = item else if (items.size < ItemFilter.SIZE) items.add(item)
    }

    fun clear(slot: Int) {
        if (slot < items.size) items.removeAt(slot)
    }

    private fun load(route: Route) {
        target = route.target
        items.clear()
        items.addAll(route.filter.items)
        deny = route.filter.deny
        exact = route.filter.exact
        batch = route.batch
        priority = route.priority
        enabled = route.enabled
    }
}
