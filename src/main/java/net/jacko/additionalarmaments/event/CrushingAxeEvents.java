package net.jacko.additionalarmaments.event;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.jacko.additionalarmaments.item.ModItems;
import net.jacko.additionalarmaments.item.custom.CrushingAxeFunction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * Melee handling for the Crushing Axe: energy release and the crit smash.
 * These are separate listeners, so they work alongside any other LivingHurtEvent
 * handlers you already have (for example the piercing axe's).
 */
@Mod.EventBusSubscriber(modid = AdditionalArmaments.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class CrushingAxeEvents {

    /**
     * A crit that CriticalHitEvent has seen but the matching LivingHurtEvent hasn't used yet.
     * Both events fire inside the same Player.attack call, so the game time, player and target
     * all have to match; anything else is a stale leftover and gets ignored.
     */
    private record PendingCrit(UUID player, int targetId, long gameTime) {
        boolean matches(Player p, Entity target) {
            return player.equals(p.getUUID())
                    && targetId == target.getId()
                    && gameTime == p.level().getGameTime();
        }
    }

    private static PendingCrit pendingCrit = null;

    /** Step 1: remember that this melee swing is a crit. */
    @SubscribeEvent
    public static void onCriticalHit(CriticalHitEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) return;
        if (!player.getMainHandItem().is(ModItems.CRUSHING_PILLAGED_AXE.get())) return;

        // Same rule vanilla uses: forced by a mod (ALLOW), or the normal falling crit with no override.
        boolean crit = event.getResult() == Event.Result.ALLOW
                || (event.getResult() == Event.Result.DEFAULT && event.isVanillaCritical());
        if (!crit) return;

        pendingCrit = new PendingCrit(player.getUUID(), event.getTarget().getId(), player.level().getGameTime());
    }

    /** Step 2: release energy, then, if it was a crit, smash the area around the target. */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        // The smash's own area hits come through here too. They must not release energy or chain.
        if (CrushingAxeFunction.isApplyingAreaDamage()) return;

        DamageSource source = event.getSource();

        // Melee only. For a swing, the direct entity is the player. The thrown axe's hits
        // come from the projectile entity instead, so they never trigger a release or a smash.
        if (!(source.getDirectEntity() instanceof Player player) || source.getEntity() != player) return;

        ItemStack held = player.getMainHandItem();
        if (!held.is(ModItems.CRUSHING_PILLAGED_AXE.get())) return;

        // Energy release first, so the area damage is based on the final damage number.
        CrushingAxeFunction.onHit(event, player, held);

        PendingCrit crit = pendingCrit;
        pendingCrit = null;
        if (crit != null && crit.matches(player, event.getEntity())) {
            CrushingAxeFunction.applyCritSmash(player, event.getEntity(), event.getAmount());
        }
    }
}