package net.jacko.additionalarmaments.item.custom;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.util.UUID;

public class PiercingAxeFunction {

    // Energy: +1 per hacking-mode hit, capped at MAX_ENERGY. A piercing-mode hit releases all of it.
    public static final int MAX_ENERGY = 10;

    private static final String MODE_KEY = "PiercingMode";
    private static final String ENERGY_KEY = "Energy";

    // Flat armor penetration per mode (fraction of the target's armor that is ignored).
    private static final float HACKING_ARMOR_PEN = 0.05f;
    private static final float PIERCING_ARMOR_PEN = 0.10f;

    // Hacking mode is the item's normal attack damage (7). Piercing mode adds this on top (8).
    // It is applied as an attribute modifier on the stack, so swing charge, crits and
    // enchantments scale it like any other weapon damage, and the tooltip shows the right number.
    private static final float PIERCING_EXTRA_DAMAGE = 1.0f;
    private static final ResourceLocation PIERCING_DAMAGE_ID =
            ResourceLocation.fromNamespaceAndPath(AdditionalArmaments.MOD_ID, "piercing_mode_damage");

    // The bonus damage formula treats this much armor as "full" (MA / 20).
    private static final float MAX_ARMOR_FOR_BONUS = 20.0f;

    // Cooldown after releasing energy: 1.5 seconds per energy released.
    private static final int COOLDOWN_PER_ENERGY_TICKS = 30;

    // -------------------------------------------------------------------------
    // Right-click: switch mode
    // -------------------------------------------------------------------------

    public static void onRightClick(Player player, ItemStack stack) {
        if (player.level().isClientSide()) return;

        int newMode = (getMode(stack) == 0) ? 1 : 0;
        setMode(stack, newMode);

        String modeName = (newMode == 0) ? "§fHacking Mode" : "§6Piercing Mode";
        player.displayClientMessage(
                Component.literal("§7[Piercing Axe] Switched to " + modeName + "§7."), true);

        System.out.println("[PiercingAxe] Mode switched to: " + (newMode == 0 ? "HACKING" : "PIERCING"));
    }

    // -------------------------------------------------------------------------
    // Melee hit (call only for the axe's own melee hits)
    // -------------------------------------------------------------------------

    public static void onHit(LivingHurtEvent event, Player attacker, LivingEntity target, ItemStack stack) {
        // Read this first: a release flips the axe back to hacking mode below,
        // but the hit that released it still counts as a piercing hit.
        float armorPen = getArmorPenetration(stack);

        if (getMode(stack) == 0) {
            // Hacking mode: build energy.
            addEnergy(stack, 1);
            System.out.println("[PiercingAxe] HACKING HIT | Energy now: " + getEnergy(stack) + "/" + MAX_ENERGY);
        } else {
            int energy = getEnergy(stack);
            if (energy > 0) {
                float armor = (float) target.getAttributeValue(Attributes.ARMOR);
                float chargeFactor = getChargeFactor(attacker, target);
                float bonus = getBonusDamage(energy, armor) * chargeFactor;

                event.setAmount(event.getAmount() + bonus);

                setEnergy(stack, 0);
                setMode(stack, 0);
                attacker.displayClientMessage(Component.literal("§7[Piercing Axe] Released §e" + energy
                        + " §7energy. Returned to §fHacking Mode§7."), true);

                attacker.getCooldowns().addCooldown(stack.getItem(), energy * COOLDOWN_PER_ENERGY_TICKS);

                System.out.println("[PiercingAxe] PIERCING RELEASE | Energy: " + energy
                        + " | Target armor: " + armor
                        + " | Charge factor: " + chargeFactor
                        + " | Bonus damage: " + bonus
                        + " | Damage before armor pen: " + event.getAmount());
            } else {
                System.out.println("[PiercingAxe] PIERCING HIT | No energy to release.");
            }
        }

        applyArmorPenetration(event, target, armorPen);
    }

    // -------------------------------------------------------------------------
    // Release formula: BD = (e / 2)^0.4 * (MA / 20) * (4.0 * TB^0.6)   (max ~11.54 at 10 energy vs 20 armor)
    // -------------------------------------------------------------------------

    public static float getTierBonus(int energy) {
        if (energy <= 3) return 0.5f;
        if (energy <= 6) return 1.0f;
        if (energy <= 9) return 1.5f;
        return 2.0f;
    }

    /**
     * Bonus damage for releasing {@code energy} against a target with {@code maxArmor} armor points.
     * Armor counts up to MAX_ARMOR_FOR_BONUS (20), so MA / 20 never exceeds 1.
     */
    public static float getBonusDamage(int energy, float maxArmor) {
        if (energy <= 0) return 0.0f;

        double armorFactor = Math.min(maxArmor, MAX_ARMOR_FOR_BONUS) / MAX_ARMOR_FOR_BONUS;
        double tierBonus = getTierBonus(energy);

        return (float) (Math.pow(energy / 2.0, 0.4) * armorFactor * (4.0 * Math.pow(tierBonus, 0.6)));
    }

    // -------------------------------------------------------------------------
    // Armor penetration
    // -------------------------------------------------------------------------

    /** Fraction of the target's armor ignored by the current mode (0.05 hacking, 0.10 piercing). */
    public static float getArmorPenetration(ItemStack stack) {
        return getMode(stack) == 1 ? PIERCING_ARMOR_PEN : HACKING_ARMOR_PEN;
    }

    /**
     * Vanilla has no armor penetration attribute, so this raises the damage until the target's
     * REAL armor leaves it taking exactly what it would take with its armor reduced by
     * {@code penetration}. LivingHurtEvent fires before armor is applied, so the boosted number
     * is then reduced by the real armor as usual.
     *
     * Vanilla absorbs a smaller fraction of a bigger hit, so a simple multiplier overshoots.
     * Instead this solves for the damage x where  x * (1 - realFraction(x)) == target,
     * using bisection. That function only ever increases with x, so the solve always converges.
     */
    private static void applyArmorPenetration(LivingHurtEvent event, LivingEntity target, float penetration) {
        if (penetration <= 0.0f) return;

        float armor = (float) target.getAttributeValue(Attributes.ARMOR);
        if (armor <= 0.0f) return;

        float toughness = (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        float amount = event.getAmount();

        // What the target should take: this hit against its armor reduced by the penetration.
        float reducedFraction = armorFraction(armor * (1.0f - penetration), toughness, amount);
        float wanted = amount * (1.0f - reducedFraction);

        // Bounds: at x = amount the real armor leaves less than wanted. Armor never absorbs more
        // than 80%, so x = wanted / 0.2 always leaves at least wanted.
        float lo = amount;
        float hi = wanted / 0.2f;

        for (int i = 0; i < 20; i++) {
            float mid = (lo + hi) * 0.5f;
            float taken = mid * (1.0f - armorFraction(armor, toughness, mid));
            if (taken < wanted) {
                lo = mid;
            } else {
                hi = mid;
            }
        }

        event.setAmount((lo + hi) * 0.5f);
    }

    /** Vanilla's armor formula: the fraction of damage that armor absorbs. */
    private static float armorFraction(float armor, float toughness, float damage) {
        float f = 2.0f + toughness / 4.0f;
        float f1 = Mth.clamp(armor - damage / f, armor * 0.2f, 20.0f);
        return f1 / 25.0f;
    }

    // -------------------------------------------------------------------------
    // Swing charge
    // -------------------------------------------------------------------------

    // Player.attack resets the swing charge before LivingHurtEvent fires, so the charge has to
    // be captured earlier, from AttackEntityEvent. Both events fire in the same tick for the
    // same player and target, which is what getChargeFactor checks.
    private static UUID lastAttacker = null;
    private static int lastTargetId = -1;
    private static long lastGameTime = -1L;
    private static float lastStrength = 1.0f;

    /** Call from AttackEntityEvent (server side only). */
    public static void recordAttack(Player player, Entity target) {
        lastAttacker = player.getUUID();
        lastTargetId = target.getId();
        lastGameTime = player.level().getGameTime();
        lastStrength = player.getAttackStrengthScale(0.5f);
    }

    /** Same scaling vanilla applies to base damage: 0.2 + 0.8 * charge^2. 1.0 if unknown. */
    private static float getChargeFactor(Player player, LivingEntity target) {
        if (player.getUUID().equals(lastAttacker)
                && target.getId() == lastTargetId
                && player.level().getGameTime() == lastGameTime) {
            return 0.2f + lastStrength * lastStrength * 0.8f;
        }
        return 1.0f;
    }

    // -------------------------------------------------------------------------
    // Energy storage (item data)
    // -------------------------------------------------------------------------

    public static int getEnergy(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return 0;
        return Math.min(MAX_ENERGY, data.copyTag().getInt(ENERGY_KEY));
    }

    public static void setEnergy(ItemStack stack, int energy) {
        int clamped = Math.max(0, Math.min(MAX_ENERGY, energy));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (clamped > 0) {
                tag.putInt(ENERGY_KEY, clamped);
            } else {
                tag.remove(ENERGY_KEY);
            }
        });
    }

    public static void addEnergy(ItemStack stack, int amount) {
        setEnergy(stack, getEnergy(stack) + amount);
    }

    // -------------------------------------------------------------------------
    // Mode storage
    // -------------------------------------------------------------------------

    public static int getMode(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return 0;
        CompoundTag tag = customData.copyTag();
        return tag.contains(MODE_KEY) ? tag.getInt(MODE_KEY) : 0;
    }

    private static void setMode(ItemStack stack, int mode) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(MODE_KEY, mode));
        updateDamageModifier(stack, mode == 1);
    }

    /**
     * Rebuilds the stack's attribute modifiers from the item's DEFAULTS (so toggling can never
     * drift), with +PIERCING_EXTRA_DAMAGE added to the item's base attack damage while in
     * piercing mode.
     *
     * The bonus is folded into the base attack damage modifier (same id) instead of added as a
     * separate one. Vanilla's tooltip merges only the base modifier into the "N Attack Damage"
     * line, so a separate modifier would show up as an extra blue "+1 Attack Damage" line.
     */
    private static void updateDamageModifier(ItemStack stack, boolean piercing) {
        ItemAttributeModifiers defaults = stack.getItem().components()
                .getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);

        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        boolean merged = false;

        for (ItemAttributeModifiers.Entry entry : defaults.modifiers()) {
            AttributeModifier modifier = entry.modifier();

            if (piercing
                    && entry.attribute().equals(Attributes.ATTACK_DAMAGE)
                    && modifier.id().equals(Item.BASE_ATTACK_DAMAGE_ID)) {
                modifier = new AttributeModifier(modifier.id(),
                        modifier.amount() + PIERCING_EXTRA_DAMAGE, modifier.operation());
                merged = true;
            }

            builder.add(entry.attribute(), modifier, entry.slot());
        }

        // Fallback: the item doesn't use the standard base attack damage id, so there was
        // nothing to merge into. Add the bonus as its own modifier so the damage still works
        // (the tooltip will show it as a separate line).
        if (piercing && !merged) {
            builder.add(Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(PIERCING_DAMAGE_ID, PIERCING_EXTRA_DAMAGE,
                            AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }

        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, builder.build());
    }
}