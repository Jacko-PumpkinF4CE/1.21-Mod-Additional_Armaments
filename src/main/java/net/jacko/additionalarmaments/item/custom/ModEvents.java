package net.jacko.additionalarmaments.item.custom;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.jacko.additionalarmaments.item.ModItems;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AdditionalArmaments.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ModEvents {

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();

        if (stack.is(ModItems.PIERCING_PILLAGED_AXE.get())) {
            PiercingAxeFunction.onRightClick(player, stack);
            event.setCanceled(true);
        }

        if (stack.is(ModItems.CRUSHING_PILLAGED_AXE.get())) {
            CrushingAxeFunction.onRightClick(player, stack, event.getHand());
            event.setCanceled(true);
        }
    }

    /**
     * Captures the swing charge at the start of a melee attack. By the time LivingHurtEvent
     * fires, the game has already reset it, so the piercing axe reads it from here.
     */
    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) return;

        if (player.getMainHandItem().is(ModItems.PIERCING_PILLAGED_AXE.get())) {
            PiercingAxeFunction.recordAttack(player, event.getTarget());
        }
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        DamageSource source = event.getSource();

        // Melee only. For a swing, the direct entity is the player. Arrows, the thrown
        // crushing axe and other projectiles have a different direct entity, so they
        // can no longer trigger the piercing axe just because it's in the main hand.
        if (!(source.getDirectEntity() instanceof Player player) || source.getEntity() != player) return;

        LivingEntity target = event.getEntity();
        ItemStack heldItem = player.getMainHandItem();

        if (heldItem.is(ModItems.PIERCING_PILLAGED_AXE.get())) {
            PiercingAxeFunction.onHit(event, player, target, heldItem);
        }
    }
}