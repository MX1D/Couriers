package net.mx1d.couriers.client.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.Identifier
import net.mx1d.couriers.Couriers

object Palette {
    const val INK = 0xFF1B1F2A.toInt()
    const val SLATE_DARK = 0xFF2A3040.toInt()
    const val SLATE = 0xFF3C4459.toInt()
    const val SLATE_LIGHT = 0xFF566079.toInt()
    const val STEEL = 0xFF8A94A8.toInt()
    const val PALE = 0xFFC9CFDA.toInt()
    const val CREAM = 0xFFF1EFE6.toInt()
    const val ORANGE_DARK = 0xFFB4501E.toInt()
    const val ORANGE = 0xFFE8792B.toInt()
    const val ORANGE_LIGHT = 0xFFFFB454.toInt()
    const val TEAL = 0xFF5BD6C8.toInt()
    const val RED = 0xFFD24B4B.toInt()
}

object Sprites {
    val PANEL = Couriers.id("panel")
    val INSET = Couriers.id("inset")
    val STRIPES = Couriers.id("stripes")
    val SLOT = Couriers.id("slot")
    val FILTER_SLOT = Couriers.id("filter_slot")
    val BUTTON = Couriers.id("button")
    val BUTTON_HOVER = Couriers.id("button_hover")
    val BUTTON_DISABLED = Couriers.id("button_disabled")
    val BUTTON_ACCENT = Couriers.id("button_accent")
    val BUTTON_ACCENT_HOVER = Couriers.id("button_accent_hover")
    val FIELD = Couriers.id("field")
    val FIELD_FOCUSED = Couriers.id("field_focused")
    val TAB = Couriers.id("tab")
    val TAB_HOVER = Couriers.id("tab_hover")
    val TAB_SELECTED = Couriers.id("tab_selected")
    val SCROLLER = Couriers.id("scroller")
    val SCROLLER_BACKGROUND = Couriers.id("scroller_background")
    val GAUGE_ENERGY = Couriers.id("gauge_energy")
    val GAUGE_BATTERY = Couriers.id("gauge_battery")

    fun icon(name: String): Identifier = Couriers.id("icon/$name")

    fun map(name: String): Identifier = Couriers.id("map/$name")
}

fun gui(key: String, vararg args: Any): MutableComponent = Component.translatable("gui.couriers.$key", *args)

fun GuiGraphicsExtractor.sprite(sprite: Identifier, x: Int, y: Int, width: Int, height: Int, color: Int = -1) =
    blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height, color)

// cuts the text so it never leaves its box
fun GuiGraphicsExtractor.label(font: Font, text: String, x: Int, y: Int, width: Int, color: Int) =
    text(font, font.fit(text, width), x, y, color)

fun GuiGraphicsExtractor.label(font: Font, text: Component, x: Int, y: Int, width: Int, color: Int) =
    label(font, text.string, x, y, width, color)

fun Font.fit(text: String, width: Int): String =
    if (width(text) <= width) text else plainSubstrByWidth(text, width - width("...")).trimEnd() + "..."

// a click also leaves the focus behind, only keyboard users need to see it
val AbstractWidget.isKeyboardFocused get() = isFocused && Minecraft.getInstance().lastInputType.isKeyboard
