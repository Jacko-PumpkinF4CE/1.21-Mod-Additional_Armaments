package net.jacko.additionalarmaments.item.custom;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.jacko.additionalarmaments.item.ModArmorMaterials;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.entity.living.LivingFallEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = AdditionalArmaments.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class HeavyBootsFunction {

    private static final float SMASH_BASE_DAMAGE = 4.0f;
    private static final float SLAM_BASE_DAMAGE = 3.0f;
    private static final float MACE_BASE_DAMAGE = 6.0f;
    private static final float SMASH_MIN_RATIO = 0.70f;
    private static final float SMASH_MAX_RATIO = 0.80f;
    private static final float SMASH_RAMP_DISTANCE = 100.0f;

    private static final float SMASH_KNOCKBACK_STRENGTH = 1.5f;
    private static final double SMASH_MIN_FALL_SPEED = 0.2;
    private static final double FEET_SLICE_HEIGHT = 0.4;
    private static final int SMASH_COOLDOWN_TICKS = 30;
    private static final int SMASH_FALL_COOLDOWN_TICKS = 60;

    private static final float AOE_KNOCKBACK_RADIUS = 3.5f;
    private static final float AOE_KNOCKBACK_POWER = 0.7f;
    private static final float WIND_BURST_POWER_PER_LEVEL = 0.7f;

    private static final float SLAM_FALLBACK_RADIUS = 4.0f;

    private static final Map<UUID, Float> lastFallDistance = new HashMap<>();
    private static final Map<UUID, Double> lastY = new HashMap<>();
    private static final Map<UUID, Double> peakFallSpeed = new HashMap<>();

    private static final Map<UUID, Double> fallStartY = new HashMap<>();
    private static String fallInfo(Player player) {
        double spd = peakFallSpeed.getOrDefault(player.getUUID(), 0.0);
        return String.format("fell %.1f blocks | peak speed %.2f b/tick (%.1f b/s)",
                getFallDistance(player), spd, spd * 20.0);
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!isWearingHeavyBoots(player)) return;

        ItemStack boots = player.getInventory().getArmor(0);
        float distance = event.getDistance();
        if (distance < 20.0f) return; // same threshold as the slam
        if (player.getCooldowns().isOnCooldown(boots.getItem())) return;

        event.setDamageMultiplier(0.0f);
        System.out.println("[HeavyBoots] Fall damage negated | distance " + distance);

        UUID id = player.getUUID();

        // Use the true landing distance for the damage calculation
        lastFallDistance.merge(id, distance, Math::max);

        performGroundSlam(player, player.level());
        player.getCooldowns().addCooldown(boots.getItem(), SMASH_FALL_COOLDOWN_TICKS);

        lastFallDistance.put(id, 0f);
        peakFallSpeed.put(id, 0.0);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Player player = event.player;
        Level level = player.level();

        if (level.isClientSide()) return;
        UUID id = player.getUUID();

        double prevY = lastY.getOrDefault(id, player.getY());
        double vy = player.getY() - prevY;
        lastY.put(id, player.getY());

        if (!isWearingHeavyBoots(player)) {
            lastFallDistance.remove(id);
            peakFallSpeed.remove(id);
            fallStartY.remove(id);
            return;
        }

        ItemStack boots = player.getInventory().getArmor(0);

        if (!player.onGround()) {
            // Track the highest point of this fall; water, lava, ladders etc. restart it
            if (player.isInWater() || player.isInLava() || player.onClimbable()
                    || player.isFallFlying() || player.getAbilities().flying) {
                fallStartY.put(id, player.getY());
            } else {
                fallStartY.merge(id, player.getY(), Math::max);
            }

            if (vy < 2) {
                if (vy < 0) peakFallSpeed.merge(id, -vy, Math::max);
                float current = player.fallDistance;
                float saved = lastFallDistance.getOrDefault(id, 0f);
                if (current > saved) {
                    lastFallDistance.put(id, current);
                } else if (current == 0f && saved > 0f) {
                    // fall was reset by water, cobweb, etc.
                    lastFallDistance.put(id, 0f);
                    peakFallSpeed.put(id, 0.0);
                }
            }
        } else {
            float heightFallen = (float) (fallStartY.getOrDefault(id, player.getY()) - player.getY());
            float peakFall = Math.max(lastFallDistance.getOrDefault(id, 0f), heightFallen);
            boolean onCd = player.getCooldowns().isOnCooldown(boots.getItem());

            if (peakFall >= 20.0f && !onCd) {
                lastFallDistance.put(id, peakFall);   // so the slam damage uses the full distance
                performGroundSlam(player, level);
                player.getCooldowns().addCooldown(boots.getItem(), SMASH_FALL_COOLDOWN_TICKS);
            }

            lastFallDistance.put(id, 0f);
            peakFallSpeed.put(id, 0.0);
            fallStartY.put(id, player.getY());

            if (peakFall >= 20.0f) System.out.println("[HeavyBoots] LANDED | peak " + peakFall
                    + " | height " + heightFallen + " | cooldown " + onCd);
        }

        if (player.getCooldowns().isOnCooldown(boots.getItem())) return;

        if (!isFallingHardEnough(id, vy)) return;

        AABB fullBox = player.getBoundingBox();

        AABB feetBox = new AABB(
                fullBox.minX, fullBox.minY,                    fullBox.minZ,
                fullBox.maxX, fullBox.minY + FEET_SLICE_HEIGHT, fullBox.maxZ
        );

        final AABB preciseFeetBox = feetBox;
        final AABB searchBox = preciseFeetBox.inflate(0.1, 0, 0.1);

        List<Entity> hit = level.getEntities(player, searchBox,
                e -> e instanceof LivingEntity living
                        && !living.isDeadOrDying()
                        && living.getBoundingBox().intersects(preciseFeetBox));

        if (!hit.isEmpty()) {
            performSmash(player, hit, level);
            player.getCooldowns().addCooldown(boots.getItem(), SMASH_COOLDOWN_TICKS);
            lastFallDistance.put(id, 0f);
            fallStartY.put(id, player.getY());   // a stomp restarts the fall
        }
    }

    private static float getFallDistance(Player player) {
        return Math.max(
                lastFallDistance.getOrDefault(player.getUUID(), 0f),
                player.fallDistance
        );
    }

    private static boolean isFallingHardEnough(UUID id, double vy) {
        if (vy >= 0) return false; // must still be moving downward this tick
        double peak = peakFallSpeed.getOrDefault(id, 0.0);
        return Math.max(-vy, peak) >= SMASH_MIN_FALL_SPEED;
    }

    private static float calculateSmashDamage(Player player, LivingEntity target, ServerLevel serverLevel) {
        float fallDistance = getFallDistance(player);

        float bonus;
        if (fallDistance <= 3.0f) {
            bonus = 4.0f * fallDistance;
        } else if (fallDistance <= 8.0f) {
            bonus = 12.0f + 2.0f * (fallDistance - 3.0f);
        } else {
            bonus = 22.0f + (fallDistance - 8.0f);
        }
        float maceTotal = MACE_BASE_DAMAGE + bonus;

        float t = Math.min(fallDistance / SMASH_RAMP_DISTANCE, 1.0f);
        float ratio = SMASH_MIN_RATIO + (SMASH_MAX_RATIO - SMASH_MIN_RATIO) * t;

        float mBonus = Math.max(0f, ratio * maceTotal - SMASH_BASE_DAMAGE);

        ItemStack boots = player.getInventory().getArmor(0);
        var enchantmentRegistry = serverLevel.registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        var densityHolder = enchantmentRegistry
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.DENSITY);
        int densityLevel = EnchantmentHelper.getItemEnchantmentLevel(densityHolder, boots);
        float densityBonus = densityLevel * 0.5f * fallDistance * ratio;


        float total = SMASH_BASE_DAMAGE + mBonus + densityBonus;
        System.out.println(String.format(
                "[HeavyBoots] STOMP calc | %s | mace equiv %.1f | ratio %.1f%% | base %.1f + bonus %.1f + density(%d) %.1f = %.1f",
                fallInfo(player), maceTotal, ratio * 100f, SMASH_BASE_DAMAGE, mBonus, densityLevel, densityBonus, total));
        return total;
    }

    private static float calculateSlamDamage(Player player, ServerLevel serverLevel) {
        float fallDistance = getFallDistance(player);

        ItemStack boots = player.getInventory().getArmor(0);
        var enchantmentRegistry = serverLevel.registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        var densityHolder = enchantmentRegistry
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.DENSITY);
        int densityLevel = EnchantmentHelper.getItemEnchantmentLevel(densityHolder, boots);

        // DB = (BF * (DL / 10)) / BD
        float slamDensityBonus = (fallDistance * (densityLevel / 10f)) / SLAM_BASE_DAMAGE;

        float total = SLAM_BASE_DAMAGE + slamDensityBonus;
        System.out.println(String.format(
                "[HeavyBoots] SLAM calc | %s | base %.1f + density(%d) %.2f = %.2f",
                fallInfo(player), SLAM_BASE_DAMAGE, densityLevel, slamDensityBonus, total));
        return total;
    }

    private static boolean isWearingHeavyBoots(Player player) {
        ItemStack bootsStack = player.getInventory().getArmor(0);
        if (bootsStack.isEmpty() || !(bootsStack.getItem() instanceof ArmorItem boots)) return false;
        return boots.getMaterial() == ModArmorMaterials.HEAVY_BOOTS_MATERIAL;
    }

    private static void performGroundSlam(Player player, Level level) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (!(player instanceof ServerPlayer serverPlayer)) return;

        ItemStack boots = player.getInventory().getArmor(0);
        DamageSource source = serverLevel.damageSources().playerAttack(player);


        var enchantmentRegistry = serverLevel.registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);

        float slamDamage = calculateSlamDamage(player, serverLevel);

        serverLevel.playSound(null,
                serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                SoundEvents.MACE_SMASH_GROUND,
                serverPlayer.getSoundSource(), 1.0f, 1.0f);
        serverLevel.levelEvent(2013, player.getOnPos(), 750);

        List<LivingEntity> nearby = serverLevel.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(SLAM_FALLBACK_RADIUS),
                e -> e != player
                        && !e.isDeadOrDying()
                        && !e.isSpectator()
                        && !player.isAlliedTo(e)
                        && !(e instanceof TamableAnimal tamable
                        && tamable.isTame()
                        && player.getUUID().equals(tamable.getOwnerUUID())));



        var breachHolder = enchantmentRegistry
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.BREACH);
        int breachLevel = EnchantmentHelper.getItemEnchantmentLevel(breachHolder, boots);

        for (LivingEntity target : nearby) {
            float finalDamage = slamDamage;

            if (breachLevel > 0) {
                float armorEffectiveness = EnchantmentHelper.modifyArmorEffectiveness(
                        serverLevel, boots, target, source, 1.0f);
                if (armorEffectiveness < 1.0f) {
                    finalDamage *= 1.0f + (1.0f - armorEffectiveness);
                }
            }

            float healthBefore = target.getHealth() + target.getAbsorptionAmount();
            target.hurt(source, finalDamage);
            float healthLost = healthBefore - (target.getHealth() + target.getAbsorptionAmount());

            System.out.println(String.format(
                    "[HeavyBoots] SLAM hit %s | %s | sent %.2f | health actually lost %.2f",
                    target.getName().getString(), fallInfo(player), finalDamage, healthLost));

            Vec3 knockbackDir = target.position().subtract(player.position());
            double distanceFactor = Math.max(0, SLAM_FALLBACK_RADIUS - knockbackDir.length());
            double knockbackResistance = target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            double power = distanceFactor * AOE_KNOCKBACK_POWER * (1.0 - knockbackResistance);

            if (power > 0.0) {
                Vec3 knockback = knockbackDir.normalize().scale(power);
                target.push(knockback.x, AOE_KNOCKBACK_POWER * 0.5, knockback.z);
                if (target instanceof ServerPlayer hitPlayer) {
                    hitPlayer.connection.send(new ClientboundSetEntityMotionPacket(hitPlayer));
                }
            }
        }

        serverPlayer.currentImpulseImpactPos = serverPlayer.position();
        serverPlayer.setIgnoreFallDamageFromCurrentImpulse(true);
    }

    private static void performSmash(Player player, List<Entity> victims, Level level) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (!(player instanceof ServerPlayer serverPlayer)) return;

        ItemStack boots = player.getInventory().getArmor(0);

        var enchantmentRegistry = serverLevel.registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);

        for (Entity entity : victims) {
            LivingEntity target = (LivingEntity) entity;

            DamageSource source = serverLevel.damageSources().playerAttack(player);
            float damage = calculateSmashDamage(player, target, serverLevel);
            float rawDamage = damage;

            float armorEffectiveness = EnchantmentHelper.modifyArmorEffectiveness(
                    serverLevel, boots, target, source, 1.0f);
            if (armorEffectiveness < 1.0f) {
                damage *= 1.0f + (1.0f - armorEffectiveness);
            }

            float healthBefore = target.getHealth() + target.getAbsorptionAmount();
            target.hurt(source, damage);
            float healthLost = healthBefore - (target.getHealth() + target.getAbsorptionAmount());
            boolean targetDied = target.isDeadOrDying() || target.getHealth() <= 0;

            System.out.println(String.format(
                    "[HeavyBoots] STOMP hit %s | %s | raw %.2f -> sent %.2f | health actually lost %.2f%s",
                    target.getName().getString(), fallInfo(player), rawDamage, damage, healthLost,
                    targetDied ? " | KILLED" : ""));

            if (serverPlayer.isIgnoringFallDamageFromCurrentImpulse()
                    && serverPlayer.currentImpulseImpactPos != null) {
                if (serverPlayer.currentImpulseImpactPos.y > serverPlayer.position().y) {
                    serverPlayer.currentImpulseImpactPos = serverPlayer.position();
                }
            } else {
                serverPlayer.currentImpulseImpactPos = serverPlayer.position();
            }
            serverPlayer.setIgnoreFallDamageFromCurrentImpulse(true);

            serverPlayer.setDeltaMovement(
                    serverPlayer.getDeltaMovement().with(Direction.Axis.Y, 0.01F));
            serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(serverPlayer));

            boolean heavySmash = player.fallDistance > 5.0f;
            if (target.onGround()) {
                serverPlayer.setSpawnExtraParticlesOnFall(true);
                serverLevel.playSound(null,
                        serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                        heavySmash ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND,
                        serverPlayer.getSoundSource(), 1.0f, 1.0f);
            } else {
                serverLevel.playSound(null,
                        serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                        SoundEvents.MACE_SMASH_AIR,
                        serverPlayer.getSoundSource(), 1.0f, 1.0f);
            }

            serverLevel.levelEvent(2013, target.getOnPos(), 750);
            serverLevel.getEntitiesOfClass(LivingEntity.class,
                    target.getBoundingBox().inflate(AOE_KNOCKBACK_RADIUS),
                    aoeTarget -> isValidKnockbackTarget(player, target, aoeTarget)
            ).forEach(aoeTarget -> {
                Vec3 knockbackDir = aoeTarget.position().subtract(target.position());
                double power = getAOEKnockbackPower(player, aoeTarget, knockbackDir);
                if (power > 0.0) {
                    Vec3 knockback = knockbackDir.normalize().scale(power);
                    aoeTarget.push(knockback.x, AOE_KNOCKBACK_POWER, knockback.z);
                    if (aoeTarget instanceof ServerPlayer hitPlayer) {
                        hitPlayer.connection.send(new ClientboundSetEntityMotionPacket(hitPlayer));
                    }
                }
            });

            if (targetDied) {
                var windBurstHolder = enchantmentRegistry
                        .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.WIND_BURST);
                int windBurstLevel = EnchantmentHelper.getItemEnchantmentLevel(windBurstHolder, boots);

                if (windBurstLevel > 0) {
                    float[] lookupValues = {1.2f, 1.75f, 2.2f};
                    float launchPower = windBurstLevel <= lookupValues.length
                            ? lookupValues[windBurstLevel - 1]
                            : lookupValues[lookupValues.length - 1]
                            + (windBurstLevel - lookupValues.length) * 0.35f;

                    serverPlayer.setDeltaMovement(
                            serverPlayer.getDeltaMovement().x,
                            launchPower,
                            serverPlayer.getDeltaMovement().z);
                    serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(serverPlayer));

                    lastFallDistance.put(player.getUUID(), 0f);

                    serverLevel.playSound(null,
                            serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                            SoundEvents.WIND_CHARGE_BURST,
                            serverPlayer.getSoundSource(), 1.0f, 1.0f);

                    serverLevel.sendParticles(
                            net.minecraft.core.particles.ParticleTypes.GUST_EMITTER_SMALL,
                            serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                            1, 0.0, 0.0, 0.0, 0.0);
                    serverLevel.sendParticles(
                            net.minecraft.core.particles.ParticleTypes.GUST_EMITTER_LARGE,
                            serverPlayer.getX(), serverPlayer.getY() + 0.5, serverPlayer.getZ(),
                            1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
    }

    private static boolean isValidKnockbackTarget(Player player, Entity primaryTarget, LivingEntity aoeTarget) {
        if (aoeTarget.isSpectator()) return false;
        if (aoeTarget == player || aoeTarget == primaryTarget) return false;
        if (player.isAlliedTo(aoeTarget)) return false;
        if (aoeTarget instanceof TamableAnimal tamable && tamable.isTame()
                && player.getUUID().equals(tamable.getOwnerUUID())) return false;
        return primaryTarget.distanceToSqr(aoeTarget) <= (AOE_KNOCKBACK_RADIUS * AOE_KNOCKBACK_RADIUS);
    }

    private static double getAOEKnockbackPower(Player player, LivingEntity aoeTarget, Vec3 knockbackDir) {
        double distanceFactor = AOE_KNOCKBACK_RADIUS - knockbackDir.length();
        double heavyMultiplier = player.fallDistance > 5.0f ? 2.0 : 1.0;
        double knockbackResistance = aoeTarget.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        return distanceFactor * AOE_KNOCKBACK_POWER * heavyMultiplier * (1.0 - knockbackResistance);
    }
}