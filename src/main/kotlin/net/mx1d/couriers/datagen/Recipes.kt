package net.mx1d.couriers.datagen

import net.minecraft.advancements.Advancement
import net.minecraft.data.recipes.RecipeCategory
import net.minecraft.data.recipes.RecipeProvider
import net.minecraft.data.worldgen.BootstrapContext
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.level.ItemLike
import net.mx1d.couriers.registry.ModItems
import net.neoforged.neoforge.common.Tags

class Recipes(recipes: BootstrapContext<Recipe<*>>, advancements: BootstrapContext<Advancement>) : RecipeProvider(recipes, advancements) {

    override fun buildRecipes() {
        shaped(RecipeCategory.REDSTONE, ModItems.ROTOR, 2)
            .pattern("ICI")
            .define('I', Tags.Items.INGOTS_IRON)
            .define('C', Tags.Items.INGOTS_COPPER)
            .unlockedBy("has_copper", has(Tags.Items.INGOTS_COPPER))
            .save(output)

        shaped(RecipeCategory.TRANSPORTATION, ModItems.DRONE)
            .pattern("RGR")
            .pattern("IBI")
            .pattern("RCR")
            .define('R', ModItems.ROTOR)
            .define('G', Tags.BlockItems.GLASS_PANES.item())
            .define('I', Tags.Items.INGOTS_IRON)
            .define('B', Tags.BlockItems.STORAGE_BLOCKS_REDSTONE.item())
            .define('C', Tags.BlockItems.CHESTS_WOODEN.item())
            .unlockedBy("has_rotor", has(ModItems.ROTOR))
            .save(output)

        shaped(RecipeCategory.TRANSPORTATION, ModItems.DOCK)
            .pattern("SSS")
            .pattern("CBC")
            .pattern("IRI")
            .define('S', Items.SMOOTH_STONE_SLAB)
            .define('C', Tags.Items.INGOTS_COPPER)
            .define('B', Tags.BlockItems.BARRELS_WOODEN.item())
            .define('I', Tags.Items.INGOTS_IRON)
            .define('R', Tags.Items.DUSTS_REDSTONE)
            .unlockedBy("has_rotor", has(ModItems.ROTOR))
            .save(output)

        shaped(RecipeCategory.REDSTONE, ModItems.SOLAR_PANEL)
            .pattern("GGG")
            .pattern("LLL")
            .pattern("CRC")
            .define('G', Tags.BlockItems.GLASS_BLOCKS_COLORLESS.item())
            .define('L', Tags.Items.GEMS_LAPIS)
            .define('C', Tags.Items.INGOTS_COPPER)
            .define('R', Tags.Items.DUSTS_REDSTONE)
            .unlockedBy("has_dock", has(ModItems.DOCK))
            .save(output)

        shaped(RecipeCategory.TOOLS, ModItems.ROUTE_MAP)
            .pattern("PRP")
            .pattern("PCP")
            .pattern("PRP")
            .define('P', Items.PAPER)
            .define('R', Tags.Items.DUSTS_REDSTONE)
            .define('C', Items.COMPASS)
            .unlockedBy("has_dock", has(ModItems.DOCK))
            .save(output)

        upgrade(ModItems.SPEED_UPGRADE, ModItems.ROTOR)
        upgrade(ModItems.CARGO_UPGRADE, Items.CHEST)
        upgrade(ModItems.RANGE_UPGRADE, Items.LIGHTNING_ROD.weathering().unaffected())
    }

    private fun upgrade(result: ItemLike, part: ItemLike) =
        shaped(RecipeCategory.REDSTONE, result)
            .pattern("CPC")
            .pattern("RDR")
            .pattern("CCC")
            .define('C', Tags.Items.INGOTS_COPPER)
            .define('P', part)
            .define('R', Tags.Items.DUSTS_REDSTONE)
            .define('D', Tags.Items.GEMS_DIAMOND)
            .unlockedBy("has_drone", has(ModItems.DRONE))
            .save(output)
}
