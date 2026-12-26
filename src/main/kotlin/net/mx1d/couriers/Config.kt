package net.mx1d.couriers

import net.neoforged.neoforge.common.ModConfigSpec

object Config {
    private val builder = ModConfigSpec.Builder()

    val droneSpeed: ModConfigSpec.DoubleValue = builder
        .comment("Blocks per tick a drone flies without speed upgrades")
        .defineInRange("droneSpeed", 0.4, 0.05, 2.0)

    val energyPerBlock: ModConfigSpec.IntValue = builder
        .comment("FE a drone uses per block flown without speed upgrades")
        .defineInRange("energyPerBlock", 40, 0, 10000)

    val solarOutput: ModConfigSpec.IntValue = builder
        .comment("FE per tick a solar panel makes in full daylight")
        .defineInRange("solarOutput", 20, 0, 10000)

    val maxDocksPerPlayer: ModConfigSpec.IntValue = builder
        .comment("How many docks one player can own in each dimension")
        .defineInRange("maxDocksPerPlayer", 32, 1, 10000)

    val strangersCanShootDrones: ModConfigSpec.BooleanValue = builder
        .comment("Lets players without access to a dock destroy its drones")
        .define("strangersCanShootDrones", false)

    val spec: ModConfigSpec = builder.build()
}
