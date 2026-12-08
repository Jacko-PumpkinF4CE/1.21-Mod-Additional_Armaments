package net.jacko.additionalarmaments.item.custom;

import net.jacko.additionalarmaments.entity.CrushingAxeEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingHurtEvent;


public class CrushingAxeFunction {

    // Energy: +1 per entity hit while thrown, capped at MAX_ENERGY.
    // Only multiples of TIER_SIZE can be released.
    public static final int MAX_ENERGY = 30;
    public static final int TIER_SIZE = 5;
    // Total damage multiplier at full energy. Total hit = base * MAX_MULTIPLIER^(e / MAX_ENERGY)
    public static final double MAX_MULTIPLIER = 3.0;

    // Cooldown applied when the axe is back in the thrower's hands (20 ticks = 1 second).
    // The entity starts it in onReturnedToPlayer, so nothing ticks down while the axe is in flight.
    public static final int RETURN_COOLDOWN_TICKS = 40;

    // Crit smash: on a melee crit, entities near the target take this fraction of the
    // hit's final damage (the target itself takes the full hit).
    public static final float AOE_DAMAGE_RATIO = 0.25f;
    public static final double AOE_RADIUS = 3.0;

    // True only while the crit smash is dealing its own area damage, so those hits
    // can't trigger an energy release or another smash.
    private static boolean applyingAreaDamage = false;

    private static final String ENERGY_KEY = "Energy";
    private static final int OFFHAND_SLOT = 40;

    // -------------------------------------------------------------------------
    // Right-click: throw the axe
    // -------------------------------------------------------------------------

    public static void onRightClick(Player player, ItemStack stack, InteractionHand hand) {
        Level level = player.level();
        if (level.isClientSide()) return;

        int slot = (hand == InteractionHand.OFF_HAND) ? OFFHAND_SLOT : player.getInventory().selected;

        // Throw a copy of the REAL held stack. copy() keeps every data component
        // (enchantments, durability, custom name, energy, ...), and the entity hands this
        // exact stack back when the axe returns, instead of creating a fresh item.
        ItemStack thrownStack = stack.copy();

        CrushingAxeEntity projectile = new CrushingAxeEntity(level, player, slot, thrownStack);
        projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, CrushingAxeEntity.THROW_SPEED, 0.0f);
        level.addFreshEntity(projectile);

        player.getInventory().setItem(slot, ItemStack.EMPTY);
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
                tag.remove(ENERGY_KEY); // keep the stack's data clean when empty
            }
        });
    }

    public static void addEnergy(ItemStack stack, int amount) {
        setEnergy(stack, getEnergy(stack) + amount);
    }

    /** Highest releasable amount: the stored energy rounded down to a multiple of TIER_SIZE. */
    public static int getReleasableEnergy(ItemStack stack) {
        return (getEnergy(stack) / TIER_SIZE) * TIER_SIZE;
    }

    /**
     * Total-damage multiplier for releasing {@code energy}: 3^(e / me).
     * 1.0 at 0 energy, exactly 3.0 at MAX_ENERGY. Bonus damage BD = base * (multiplier - 1).
     */
    public static float getDamageMultiplier(int energy) {
        return (float) Math.pow(MAX_MULTIPLIER, energy / (double) MAX_ENERGY);
    }

    // -------------------------------------------------------------------------
    // Melee hit: automatic release of the highest full tier
    // -------------------------------------------------------------------------

    /**
     * Call this from your LivingHurtEvent handler for MELEE hits made with the axe in the
     * main hand. Releases the highest full 5-energy tier; leftover energy (e.g. 2 of 17) stays.
     */
    public static void onHit(LivingHurtEvent event, Player attacker, ItemStack stack) {
        int release = getReleasableEnergy(stack);
        if (release <= 0) return;

        float base = event.getAmount();
        float multiplier = getDamageMultiplier(release);
        event.setAmount(base * multiplier); // = base + BD, where BD = base * (multiplier - 1)

        setEnergy(stack, getEnergy(stack) - release);

        attacker.level().playSound(null, attacker.blockPosition(),
                SoundEvents.PLAYER_ATTACK_CRIT,
                SoundSource.PLAYERS, 1.0f, 0.9f);

        System.out.println("[CrushingAxe] RELEASE | Energy released: " + release
                + " | Base damage: " + base
                + " | Multiplier: " + multiplier
                + " | Total damage: " + (base * multiplier)
                + " | Energy left: " + getEnergy(stack));
    }

    // -------------------------------------------------------------------------
    // Crit smash: area damage around the target
    // -------------------------------------------------------------------------

    /** True while the crit smash is dealing its own area damage (used to stop it re-triggering). */
    public static boolean isApplyingAreaDamage() {
        return applyingAreaDamage;
    }

    /**
     * On a melee crit, deals AOE_DAMAGE_RATIO of the hit's final damage to every other living
     * entity within AOE_RADIUS blocks of the target. The target already takes the full hit.
     * Skips the attacker, the target, spectators, allies and the attacker's own pets.
     */
    public static void applyCritSmash(Player attacker, LivingEntity target, float finalDamage) {
        if (!(attacker.level() instanceof ServerLevel level)) return;

        float areaDamage = finalDamage * AOE_DAMAGE_RATIO;
        if (areaDamage <= 0.0f) return;

        double radiusSqr = AOE_RADIUS * AOE_RADIUS;

        applyingAreaDamage = true;
        try {
            for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class,
                    target.getBoundingBox().inflate(AOE_RADIUS),
                    e -> e != attacker && e != target && e.isAlive() && !e.isSpectator()
                            && !attacker.isAlliedTo(e)
                            && !(e instanceof OwnableEntity pet && attacker.getUUID().equals(pet.getOwnerUUID())))) {

                if (nearby.distanceToSqr(target) > radiusSqr) continue;
                nearby.hurt(level.damageSources().playerAttack(attacker), areaDamage);
            }
        } finally {
            applyingAreaDamage = false;
        }

        level.playSound(null, target.blockPosition(),
                SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1.0f, 1.0f);
    }
}