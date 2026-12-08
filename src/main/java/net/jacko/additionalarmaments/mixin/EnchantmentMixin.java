package net.jacko.additionalarmaments.mixin;

import net.jacko.additionalarmaments.item.ModArmorMaterials;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Mixin(Enchantment.class)
public abstract class EnchantmentMixin {

    @Shadow
    public abstract Component description();

    private static final Set<String> BOOT_ENCHANTMENT_KEYS = Set.of(
            "Protection",
            "Fire Protection",
            "Feather Falling",
            "Blast Protection",
            "Projectile Protection",
            "Thorns",
            "Depth Strider",
            "Frost Walker",
            "Binding Curse",
            "Vanishing Curse",
            "Soul Speed",
            "Unbreaking",
            "Mending",
            "Density",
            "Breach",
            "Wind Burst"
    );

    @Inject(method = "isSupportedItem", at = @At("HEAD"), cancellable = true)
    private void additionalarmaments_isSupportedItem(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!isHeavyBoots(stack)) return;
        String name = description().getString();
        System.out.println("[MixinDebug] isSupportedItem called | enchantment: " + name + " | contains: " + BOOT_ENCHANTMENT_KEYS.contains(name));
        if (BOOT_ENCHANTMENT_KEYS.contains(name)) {
            System.out.println("[MixinDebug] isSupportedItem Returning TRUE for: " + name);
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "isPrimaryItem", at = @At("HEAD"), cancellable = true)
    private void additionalarmaments_isPrimaryItem(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        System.out.println("[MixinDebug] isPrimaryItem called | item: " + stack.getItem()
                + " | enchantment: " + description().getString()
                + " | isHeavyBoots: " + isHeavyBoots(stack));

        if (!isHeavyBoots(stack)) return;
        if (BOOT_ENCHANTMENT_KEYS.contains(description().getString())) {
            System.out.println("[MixinDebug] Returning TRUE for: " + description().getString());
            cir.setReturnValue(true);
        }
    }

    private static boolean isHeavyBoots(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!(stack.getItem() instanceof ArmorItem armor)) return false;
        return armor.getMaterial() == ModArmorMaterials.HEAVY_BOOTS_MATERIAL;
    }
}