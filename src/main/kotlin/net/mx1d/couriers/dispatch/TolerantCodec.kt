package net.mx1d.couriers.dispatch

import com.mojang.datafixers.util.Pair
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.DynamicOps
import net.mx1d.couriers.Couriers

// one item that can't be read or written, like one from a removed mod, becomes empty instead of breaking the whole file
class TolerantCodec<T : Any>(private val codec: Codec<T>, private val empty: T) : Codec<T> {

    override fun <D : Any> encode(input: T, ops: DynamicOps<D>, prefix: D): DataResult<D> {
        val result = codec.encode(input, ops, prefix)
        if (!result.isError) return result

        result.ifError { Couriers.LOGGER.warn("Could not save {}: {}", input, it.message()) }
        return codec.encode(empty, ops, prefix)
    }

    override fun <D : Any> decode(ops: DynamicOps<D>, input: D): DataResult<Pair<T, D>> {
        val result = codec.decode(ops, input)
        if (!result.isError) return result

        result.ifError { Couriers.LOGGER.warn("Could not read an item: {}", it.message()) }
        return DataResult.success(Pair.of(empty, input))
    }
}
