package net.mx1d.couriers.datagen

import net.minecraft.core.HolderLookup
import net.minecraft.data.PackOutput
import net.minecraft.tags.BlockTags as VanillaTags
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.registry.ModBlocks
import net.neoforged.neoforge.common.Tags
import net.neoforged.neoforge.common.data.BlockTagsProvider
import java.util.concurrent.CompletableFuture

class BlockTags(output: PackOutput, lookup: CompletableFuture<HolderLookup.Provider>) : BlockTagsProvider(output, lookup, Couriers.ID) {

    override fun addTags(registries: HolderLookup.Provider) {
        val dock = requireNotNull(ModBlocks.DOCK.key)
        tag(VanillaTags.MINEABLE_WITH_PICKAXE).add(dock).add(requireNotNull(ModBlocks.SOLAR_PANEL.key))
        // docks hold other people's things, bosses shouldn't be able to open them either
        tag(VanillaTags.WITHER_IMMUNE).add(dock)
        tag(VanillaTags.DRAGON_IMMUNE).add(dock)
        // the storage belongs to the position, so other mods must not carry the block away
        tag(Tags.Blocks.RELOCATION_NOT_SUPPORTED).add(dock)
    }
}
