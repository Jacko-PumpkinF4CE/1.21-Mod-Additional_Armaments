package net.jacko.additionalarmaments.mixin;

import net.minecraft.core.HolderSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Optional;

@Mixin(Enchantment.EnchantmentDefinition.class)
public interface EnchantmentDefinitionAccessor {

    @Accessor("supportedItems")
    HolderSet<Item> getSupportedItems();

    @Accessor("supportedItems")
    void setSupportedItems(HolderSet<Item> supportedItems);

    @Accessor("primaryItems")
    Optional<HolderSet<Item>> getPrimaryItems();

    @Accessor("primaryItems")
    void setPrimaryItems(Optional<HolderSet<Item>> primaryItems);
}
