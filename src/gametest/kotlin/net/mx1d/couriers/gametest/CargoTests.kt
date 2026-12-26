package net.mx1d.couriers.gametest

import net.minecraft.core.component.DataComponents
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.mx1d.couriers.dispatch.Cargo
import net.mx1d.couriers.dispatch.ItemFilter
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler
import net.neoforged.neoforge.transfer.transaction.Transaction
import kotlin.random.Random

object CargoTests {
    private val pool = listOf(Items.DIAMOND, Items.ENDER_PEARL, Items.DIAMOND_SWORD, Items.DIRT)

    private fun ItemStacksResourceHandler.totals() = (0 until size())
        .filterNot { getResource(it).isEmpty }
        .groupBy({ getResource(it) }, { getAmountAsInt(it) })
        .mapValues { it.value.sum() }

    private fun List<ItemStack>.totals() = groupBy({ ItemResource.of(it) }, { it.count }).mapValues { it.value.sum() }

    private fun sum(vararg parts: Map<ItemResource, Int>) =
        parts.flatMap { it.entries }.groupBy({ it.key }, { it.value }).mapValues { it.value.sum() }

    // random docks and cargo sizes, nothing may appear or vanish
    fun cargoIsConserved(helper: GameTestHelper) {
        val random = Random(42)
        fun randomStorage() = ItemStacksResourceHandler(18).apply {
            for (slot in 0 until 18) {
                if (random.nextBoolean()) continue
                val item = ItemResource.of(pool.random(random))
                set(slot, item, random.nextInt(1, item.maxStackSize + 1))
            }
        }

        repeat(300) {
            val from = randomStorage()
            val into = randomStorage()
            val before = sum(from.totals(), into.totals())
            val (amount, slots) = random.nextInt(1, 513) to random.nextInt(1, 9)

            val cargo = Transaction.openRoot().use { transaction ->
                Cargo.load(from, ItemFilter(), amount, slots, transaction).also { transaction.commit() }
            }
            helper.assertTrue(cargo.size <= slots && Cargo.count(cargo) <= amount, "took too much")
            helper.assertTrue(cargo.all { it.count <= it.maxStackSize }, "made an oversized stack")
            helper.assertTrue(sum(from.totals(), into.totals(), cargo.totals()) == before, "loading changed the total")

            val rest = Cargo.unload(cargo, into)
            helper.assertTrue(sum(from.totals(), into.totals(), rest.totals()) == before, "unloading changed the total")
        }
        helper.succeed()
    }

    fun filtersMatch(helper: GameTestHelper) {
        val plain = ItemResource.of(Items.DIAMOND)
        val named = ItemResource.of(ItemStack(Items.DIAMOND).apply { set(DataComponents.CUSTOM_NAME, Component.literal("Shiny")) })
        val dirt = ItemResource.of(Items.DIRT)

        helper.assertTrue(ItemFilter().matches(dirt), "an empty filter should let everything through")
        helper.assertTrue(ItemFilter(listOf(plain)).let { it.matches(named) && !it.matches(dirt) }, "allow list")
        helper.assertTrue(ItemFilter(listOf(plain), deny = true).let { !it.matches(named) && it.matches(dirt) }, "deny list")
        helper.assertTrue(ItemFilter(listOf(named), exact = true).let { it.matches(named) && !it.matches(plain) }, "exact match")
        helper.assertTrue(!ItemFilter(listOf(ItemResource.EMPTY)).matches(dirt), "a filter whose item is gone should not open up")
        helper.succeed()
    }
}
