package net.mx1d.couriers.dispatch

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.neoforged.neoforge.transfer.item.ItemResource

// empty means everything is allowed, exact also compares components like enchantments or names
data class ItemFilter(val items: List<ItemResource> = emptyList(), val deny: Boolean = false, val exact: Boolean = false) {

    fun matches(resource: ItemResource): Boolean {
        if (items.isEmpty()) return true
        val listed = items.any { if (exact) it == resource else it.item == resource.item }
        return listed != deny
    }

    companion object {
        const val SIZE = 9

        // unreadable items stay in the list as empty ones, a filter that lost its last item would let everything through
        private val ITEM_CODEC = TolerantCodec(ItemResource.OPTIONAL_CODEC, ItemResource.EMPTY)

        val CODEC: Codec<ItemFilter> = RecordCodecBuilder.create {
            it.group(
                ITEM_CODEC.listOf(0, SIZE).fieldOf("items").forGetter(ItemFilter::items),
                Codec.BOOL.fieldOf("deny").forGetter(ItemFilter::deny),
                Codec.BOOL.fieldOf("exact").forGetter(ItemFilter::exact)
            ).apply(it, ::ItemFilter)
        }

        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, ItemFilter> = StreamCodec.composite(
            ItemResource.STREAM_CODEC.apply(ByteBufCodecs.list(SIZE)), ItemFilter::items,
            ByteBufCodecs.BOOL, ItemFilter::deny,
            ByteBufCodecs.BOOL, ItemFilter::exact,
            ::ItemFilter
        )
    }
}

data class Route(
    val id: Int,
    val target: Int,
    val filter: ItemFilter = ItemFilter(),
    val batch: Int = 16,
    val priority: Int = 0,
    val enabled: Boolean = true
) {
    companion object {
        const val MAX_BATCH = 512
        const val MAX_PRIORITY = 9
        const val MAX_PER_DOCK = 8

        val CODEC: Codec<Route> = RecordCodecBuilder.create {
            it.group(
                Codec.INT.fieldOf("id").forGetter(Route::id),
                Codec.INT.fieldOf("target").forGetter(Route::target),
                ItemFilter.CODEC.fieldOf("filter").forGetter(Route::filter),
                Codec.intRange(1, MAX_BATCH).fieldOf("batch").forGetter(Route::batch),
                Codec.intRange(0, MAX_PRIORITY).fieldOf("priority").forGetter(Route::priority),
                Codec.BOOL.fieldOf("enabled").forGetter(Route::enabled)
            ).apply(it, ::Route)
        }

        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, Route> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Route::id,
            ByteBufCodecs.VAR_INT, Route::target,
            ItemFilter.STREAM_CODEC, Route::filter,
            ByteBufCodecs.VAR_INT, Route::batch,
            ByteBufCodecs.VAR_INT, Route::priority,
            ByteBufCodecs.BOOL, Route::enabled,
            ::Route
        )
    }
}
