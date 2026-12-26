package net.mx1d.couriers.datagen

import net.minecraft.data.PackOutput
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.registry.ModBlocks
import net.mx1d.couriers.registry.ModEntities
import net.mx1d.couriers.registry.ModItems
import net.neoforged.neoforge.common.data.LanguageProvider

class EnglishLang(output: PackOutput) : LanguageProvider(output, Couriers.ID, "en_us") {

    override fun addTranslations() {
        add("itemGroup.couriers", "Couriers")
        addBlock(ModBlocks.DOCK, "Drone Dock")
        addBlock(ModBlocks.SOLAR_PANEL, "Solar Panel")
        addEntityType(ModEntities.DRONE, "Courier Drone")

        addItem(ModItems.DRONE, "Courier Drone")
        add("item.couriers.drone.battery", "Battery: %s%%")
        addItem(ModItems.ROUTE_MAP, "Route Map")
        addItem(ModItems.ROTOR, "Rotor")
        upgrade("speed", "Speed Upgrade", "Flies 50% faster, uses 25% more energy")
        upgrade("cargo", "Cargo Upgrade", "Carries 2 more stacks")
        upgrade("range", "Range Upgrade", "Adds another full battery")

        add("message.couriers.no_access", "This dock belongs to %s")
        add("message.couriers.dock_limit", "You can't own more than %s docks here")
        add("message.couriers.dock_limit.one", "You can't own more than %s dock here")

        subtitle("hum", "Drone hums")
        subtitle("takeoff", "Drone takes off")
        subtitle("land", "Drone lands")
        subtitle("unload", "Drone unloads")
        subtitle("crash", "Drone crashes")

        advancement("root", "Couriers", "Build a dock and give the postman a day off")
        advancement("drone", "Batteries Not Included", "Build a drone. It still needs a charge")
        advancement("solar_panel", "Paid in Sunshine", "Build a solar panel to keep the drones fed")
        advancement("first_delivery", "You've Got Mail", "Have a drone deliver its first cargo")
        advancement("long_haul", "Are We There Yet?", "Send cargo to a dock at least 256 blocks away")
        advancement("upgrades", "Fully Loaded", "Hold one of each drone upgrade")
        advancement("heavy_lifting", "Overweight Baggage", "Deliver 512 items in a single flight")

        add("couriers.configuration.title", "Couriers")
        config("droneSpeed", "Drone speed", "Blocks per tick a drone flies without speed upgrades")
        config("energyPerBlock", "Energy per block", "FE a drone uses per block flown without speed upgrades")
        config("solarOutput", "Solar panel output", "FE per tick a solar panel makes in full daylight")
        config("maxDocksPerPlayer", "Docks per player", "How many docks one player can own in each dimension")
        config("strangersCanShootDrones", "Strangers can shoot drones", "Off: nobody without access can destroy a dock's drones, and cargo of a drone lost to anything else goes back to its dock")

        addScreens()
    }

    private fun upgrade(kind: String, name: String, description: String) {
        add("item.couriers.${kind}_upgrade", name)
        add("item.couriers.${kind}_upgrade.desc", description)
    }

    private fun subtitle(name: String, text: String) = add("subtitles.couriers.drone.$name", text)

    private fun advancement(name: String, title: String, description: String) {
        add("advancements.couriers.$name.title", title)
        add("advancements.couriers.$name.description", description)
    }

    private fun config(key: String, name: String, tooltip: String) {
        add("couriers.configuration.$key", name)
        add("couriers.configuration.$key.tooltip", tooltip)
    }
}
