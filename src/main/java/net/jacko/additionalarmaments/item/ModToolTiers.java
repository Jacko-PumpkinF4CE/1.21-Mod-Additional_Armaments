package net.jacko.additionalarmaments.item;

import net.minecraft.references.Blocks;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.ForgeTier;

public class ModToolTiers {
    public static final Tier PILLAGED_BASE = new ForgeTier(1561, 6, 3f, 22,
            BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.of(Items.DIAMOND),
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL);
}
