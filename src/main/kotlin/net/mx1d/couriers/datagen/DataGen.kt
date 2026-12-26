package net.mx1d.couriers.datagen

import net.minecraft.data.loot.LootTableProvider
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.data.event.GatherDataEvent
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent

object DataGen {
    fun register(bus: IEventBus) {
        bus.addListener(::gatherEntries)
        bus.addListener(::gather)
    }

    private fun gatherEntries(event: GatherDataRegistryEntriesEvent) {
        event.lootTable(LootTableProvider.SubProviderEntry(::Loot, LootContextParamSets.BLOCK))
            .advancement(::Advancements)
            .recipe(::Recipes)
    }

    private fun gather(event: GatherDataEvent.Client) {
        event.createProvider(::Models)
        event.createProvider(::Sounds)
        event.createProvider(::Particles)
        event.createProvider(::EnglishLang)
        event.createProvider(::BlockTags)
    }
}
