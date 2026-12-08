package net.jacko.additionalarmaments.effect;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, AdditionalArmaments.MOD_ID);

    public static final RegistryObject<MobEffect> ARMOR_BREAK_EFFECT = MOB_EFFECTS.register("armor_break",
            () -> new ArmorBreakEffect(MobEffectCategory.NEUTRAL, 0xB05010)
                    .addAttributeModifier(Attributes.ARMOR, ResourceLocation.fromNamespaceAndPath(AdditionalArmaments.MOD_ID, "armor_break"),
            -1f, AttributeModifier.Operation.ADD_VALUE));

    public static void register(IEventBus eventBus) {
        MOB_EFFECTS.register(eventBus);
    }
}
