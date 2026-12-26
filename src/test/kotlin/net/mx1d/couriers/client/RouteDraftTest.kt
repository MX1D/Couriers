package net.mx1d.couriers.client

import net.mx1d.couriers.client.gui.RouteDraft
import net.mx1d.couriers.dispatch.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RouteDraftTest {
    private val route = Route(3, 7, batch = 32)

    @Test
    fun `a new route counts as unsaved`() = assertTrue(RouteDraft(null, 7).changed)

    @Test
    fun `undoing an edit makes it saved again`() {
        val draft = RouteDraft(route, 7)
        assertFalse(draft.changed)
        draft.batch = 64
        assertTrue(draft.changed)
        draft.revert()
        assertEquals(route, draft.route)
        assertFalse(draft.changed)
    }

    @Test
    fun `edits survive an update from the server`() {
        val draft = RouteDraft(route, 7)
        draft.priority = 5
        draft.update(route.copy(enabled = false))
        assertEquals(5, draft.priority)
        assertTrue(draft.changed)
    }

    @Test
    fun `an untouched draft follows the server`() {
        val draft = RouteDraft(route, 7)
        draft.update(route.copy(batch = 128))
        assertEquals(128, draft.batch)
        assertFalse(draft.changed)
    }
}
