package net.mx1d.couriers.client.gui

import net.minecraft.network.chat.Component
import net.mx1d.couriers.dispatch.DockStatus

val DockStatus.title: Component get() = gui("status.$serializedName")
val DockStatus.hint: Component get() = gui("status.$serializedName.hint")

// teal runs by itself, orange only has to wait, red needs the player
val DockStatus.color
    get() = when (this) {
        DockStatus.IDLE, DockStatus.AIRBORNE -> Palette.TEAL
        DockStatus.NO_ITEMS, DockStatus.CHARGING, DockStatus.TARGET_FULL -> Palette.ORANGE_LIGHT
        else -> Palette.RED
    }
