package net.jacko.additionalarmaments.client;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.jacko.additionalarmaments.item.ModItems;
import net.jacko.additionalarmaments.item.custom.CrushingAxeFunction;
import net.jacko.additionalarmaments.item.custom.PiercingAxeFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = AdditionalArmaments.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientEvents {

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();

        // -------------------------------------------------------------------
        // Piercing Axe — energy, what a release would add, and armor penetration.
        // The attack damage line no longer needs overriding: piercing mode adds its
        // +1 damage as a real attribute modifier, so the vanilla tooltip shows 8.
        // -------------------------------------------------------------------
        if (stack.is(ModItems.PIERCING_PILLAGED_AXE.get())) {
            int mode = PiercingAxeFunction.getMode(stack);
            int energy = PiercingAxeFunction.getEnergy(stack);

            List<Component> tooltip = event.getToolTip();
            tooltip.add(1, Component.literal("§6Energy: §f" + energy + "§7/" + PiercingAxeFunction.MAX_ENERGY));

            if (mode == 1 && energy > 0) {
                // The bonus scales with the target's armor, so show the value against full (20) armor.
                float bonus = PiercingAxeFunction.getBonusDamage(energy, 20.0f);
                tooltip.add(2, Component.literal("§7Next hit releases §e" + energy
                        + " §7energy: §cup to +" + String.format("%.1f", bonus) + " §7damage §8(vs. 20 armor)"));
            } else if (mode == 1) {
                tooltip.add(2, Component.literal("§8No energy to release. Hit in Hacking Mode to build it"));
            } else {
                tooltip.add(2, Component.literal("§8Switch to Piercing Mode to release energy"));
            }

            int penetration = Math.round(PiercingAxeFunction.getArmorPenetration(stack) * 100.0f);
            tooltip.add(3, Component.literal("§7Armor Penetration: §f" + penetration + "%"));
        }

        // -------------------------------------------------------------------
        // Crushing Axe — stored energy and what the next hit would release
        // -------------------------------------------------------------------
        if (stack.is(ModItems.CRUSHING_PILLAGED_AXE.get())) {
            int energy = CrushingAxeFunction.getEnergy(stack);
            int release = CrushingAxeFunction.getReleasableEnergy(stack);

            List<Component> tooltip = event.getToolTip();
            tooltip.add(1, Component.literal("§6Rage: §f" + energy + "§7/" + CrushingAxeFunction.MAX_ENERGY));

            if (release > 0) {
                float multiplier = CrushingAxeFunction.getDamageMultiplier(release);

                // The percentage is exact. The absolute number is an estimate for a full-strength,
                // non-critical hit using the axe's listed attack damage (no enchantments or effects).
                int percent = Math.round((multiplier - 1.0f) * 100.0f);
                double estimate = getBaseAttackDamage(stack) * (multiplier - 1.0f);

                tooltip.add(2, Component.literal("§7Next hit releases §e" + release
                        + " §7Rage: §c+" + percent + "% §7damage §8(≈ +" + String.format("%.1f", estimate) + ")"));
            } else {
                tooltip.add(2, Component.literal("§8Needs " + CrushingAxeFunction.TIER_SIZE + " rage to release"));
            }
        }
    }

    /** The player's base attack damage (1.0) plus the item's flat attack damage modifiers. */
    private static double getBaseAttackDamage(ItemStack stack) {
        double[] total = { 1.0 };
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.equals(Attributes.ATTACK_DAMAGE)
                    && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                total[0] += modifier.amount();
            }
        });
        return total[0];
    }
}