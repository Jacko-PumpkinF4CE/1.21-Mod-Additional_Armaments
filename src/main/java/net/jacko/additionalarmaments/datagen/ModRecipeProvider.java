package net.jacko.additionalarmaments.datagen;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.jacko.additionalarmaments.item.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.conditions.IConditionBuilder;

import java.util.concurrent.CompletableFuture;

public class ModRecipeProvider extends RecipeProvider implements IConditionBuilder {
    public ModRecipeProvider(PackOutput pOutput, CompletableFuture<HolderLookup.Provider> pRegistries) {
        super(pOutput, pRegistries);
    }

    @Override
    protected void buildRecipes(RecipeOutput pRecipeOutput) {

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.OMINOUS_UPGRADE_TEMPLATE.get(), 2)
                .pattern("CAC")
                .pattern("CBC")
                .pattern("CCC")
                .define('A', ModItems.OMINOUS_UPGRADE_TEMPLATE.get())
                .define('B', Items.OXIDIZED_COPPER)
                .define('C', Items.DIAMOND)
                .unlockedBy(getHasName(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), has(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)).save(pRecipeOutput);

        SmithingTransformRecipeBuilder.smithing(
                        Ingredient.of(ModItems.OMINOUS_UPGRADE_TEMPLATE.get()),
                        Ingredient.of(Items.NETHERITE_BOOTS),
                        Ingredient.of(Items.HEAVY_CORE),
                        RecipeCategory.COMBAT, ModItems.HEAVY_BOOTS.get()
                )
                .unlocks("has_heavy_core", has(Items.HEAVY_CORE))
                .save(pRecipeOutput, AdditionalArmaments.MOD_ID + ":heavy_boots_smithing");
    }
}
