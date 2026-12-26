package net.mx1d.couriers.datagen

import net.minecraft.data.loot.BlockLootSubProvider
import net.minecraft.data.loot.LootTableSubProvider
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.level.block.Block
import net.mx1d.couriers.registry.ModBlocks

class Loot(context: LootTableSubProvider.Context) : BlockLootSubProvider(emptySet(), FeatureFlags.REGISTRY.allFlags(), context) {

    override fun generate() = knownBlocks.forEach(::dropSelf)

    override fun getKnownBlocks(): Iterable<Block> = ModBlocks.BLOCKS.entries.map { it.get() }
}
