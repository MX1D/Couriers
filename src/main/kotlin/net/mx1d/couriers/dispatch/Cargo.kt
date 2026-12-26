package net.mx1d.couriers.dispatch

import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.ResourceHandlerUtil
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.Transaction
import net.neoforged.neoforge.transfer.transaction.TransactionContext
import kotlin.math.min

object Cargo {

    // takes up to `amount` matching items that fit into `slots` stacks
    fun load(from: ResourceHandler<ItemResource>, filter: ItemFilter, amount: Int, slots: Int, transaction: TransactionContext): List<ItemStack> {
        val cargo = mutableListOf<ItemStack>()
        var left = amount

        for (index in 0 until from.size()) {
            val resource = from.getResource(index)
            if (resource.isEmpty || !filter.matches(resource)) continue

            val partial = cargo.lastOrNull { resource.matches(it) && it.count < it.maxStackSize }
            val room = (partial?.let { it.maxStackSize - it.count } ?: 0) + (slots - cargo.size) * resource.maxStackSize
            val taken = from.extract(index, resource, min(left, room), transaction)
            add(cargo, resource, taken)

            left -= taken
            if (left == 0) break
        }
        return cargo
    }

    // returns what didn't fit
    fun unload(cargo: List<ItemStack>, into: ResourceHandler<ItemResource>, transaction: TransactionContext): List<ItemStack> =
        cargo.mapNotNull {
            val inserted = ResourceHandlerUtil.insertStacking(into, ItemResource.of(it), it.count, transaction)
            it.copyWithCount(it.count - inserted).takeUnless(ItemStack::isEmpty)
        }

    fun unload(cargo: List<ItemStack>, into: ResourceHandler<ItemResource>): List<ItemStack> =
        Transaction.openRoot().use { transaction ->
            unload(cargo, into, transaction).also { transaction.commit() }
        }

    fun hasMatch(storage: ResourceHandler<ItemResource>, filter: ItemFilter) = (0 until storage.size()).any {
        val resource = storage.getResource(it)
        !resource.isEmpty && filter.matches(resource)
    }

    fun count(cargo: List<ItemStack>) = cargo.sumOf { it.count }

    private fun add(cargo: MutableList<ItemStack>, resource: ItemResource, amount: Int) {
        var left = amount
        cargo.lastOrNull { resource.matches(it) && it.count < it.maxStackSize }?.let {
            val moved = min(left, it.maxStackSize - it.count)
            it.grow(moved)
            left -= moved
        }
        while (left > 0) {
            val size = min(left, resource.maxStackSize)
            cargo.add(resource.toStack(size))
            left -= size
        }
    }
}
