package net.jacko.additionalarmaments.mixin;

import net.jacko.additionalarmaments.item.ModArmorMaterials;
import net.minecraft.server.commands.EnchantCommand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.core.Holder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.Set;

@Mixin(EnchantCommand.class)
public class EnchantCommandMixin {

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

    @Inject(
            method = "enchant",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void additionalarmaments_enchant(
            net.minecraft.commands.CommandSourceStack source,
            Collection<? extends Entity> targets,
            Holder<Enchantment> enchantment,
            int level,
            CallbackInfoReturnable<Integer> cir) {

        String enchantName = enchantment.value().description().getString();

        if (!BOOT_ENCHANTMENT_KEYS.contains(enchantName)) return;

        // Clamp level to the enchantment's actual max level
        int maxLevel = enchantment.value().getMaxLevel();
        if (level > maxLevel) {
            System.out.println("[EnchantCmdDebug] Level " + level + " exceeds max " + maxLevel + " for " + enchantName + ", clamping.");
            level = maxLevel;
        }

        int count = 0;
        for (Entity entity : targets) {
            if (entity instanceof LivingEntity living) {
                ItemStack held = living.getMainHandItem();
                if (isHeavyBoots(held)) {
                    held.enchant(enchantment, level);
                    count++;
                    System.out.println("[EnchantCmdDebug] Applied " + enchantName + " level " + level + " to heavy boots");
                }
            }
        }

        if (count > 0) {
            cir.setReturnValue(count);
        }
    }

    private static boolean isHeavyBoots(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!(stack.getItem() instanceof ArmorItem armor)) return false;
        return armor.getMaterial() == ModArmorMaterials.HEAVY_BOOTS_MATERIAL;
    }
}