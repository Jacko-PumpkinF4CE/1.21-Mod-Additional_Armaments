package net.jacko.additionalarmaments.enchantment;

import com.mojang.serialization.MapCodec;
import net.jacko.additionalarmaments.AdditionalArmaments;
import net.jacko.additionalarmaments.enchantment.custom.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModEnchantmentEffects {
    public static final DeferredRegister<MapCodec<? extends EnchantmentEntityEffect>> ENTITY_ENCHANTMENT_EFFECTS =
            DeferredRegister.create(Registries.ENCHANTMENT_ENTITY_EFFECT_TYPE, AdditionalArmaments.MOD_ID);

    public static final RegistryObject<MapCodec<? extends EnchantmentEntityEffect>> BANE_OF_OMENS =
            ENTITY_ENCHANTMENT_EFFECTS.register("bane_of_omens", () -> BaneOfOmensEnchantmentEffect.CODEC);
    public static final RegistryObject<MapCodec<? extends EnchantmentEntityEffect>> CAPACITANCE =
            ENTITY_ENCHANTMENT_EFFECTS.register("capacitance", () -> CapacitanceEnchantmentEffect.CODEC);
    public static final RegistryObject<MapCodec<? extends EnchantmentEntityEffect>> INCREMENT =
            ENTITY_ENCHANTMENT_EFFECTS.register("increment", () -> IncrementEnchantmentEffect.CODEC);
    public static final RegistryObject<MapCodec<? extends EnchantmentEntityEffect>> RECUPERATE =
            ENTITY_ENCHANTMENT_EFFECTS.register("recuperate", () -> RecuperateEnchantmentEffect.CODEC);
    public static final RegistryObject<MapCodec<? extends EnchantmentEntityEffect>> RICOCHET =
            ENTITY_ENCHANTMENT_EFFECTS.register("ricochet", () -> RicochetEnchantmentEffect.CODEC);

    public static void register(IEventBus eventBus) {
        ENTITY_ENCHANTMENT_EFFECTS.register(eventBus);
    }
}
