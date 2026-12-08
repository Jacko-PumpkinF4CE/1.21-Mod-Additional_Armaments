package net.jacko.additionalarmaments.entity;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.jacko.additionalarmaments.item.ModItems;
import net.jacko.additionalarmaments.item.custom.CrushingAxeFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Optional;

public class CrushingAxeEntity extends Projectile implements ItemSupplier, GeoEntity {

    public static final float THROW_DAMAGE = 9.0f;

    // Straight outbound range in blocks (path length).
    private static final double MAX_DISTANCE = 8.0;
    // Rebound-pass damage relative to the outbound hit. 1.0 = same damage both ways.
    private static final float REBOUND_DAMAGE_MULTIPLIER = 1.0f;

    // Speeds in blocks per tick (20 ticks = 1 second).
    // THROW_SPEED is public so CrushingAxeFunction can use it for shootFromRotation.
    public static final float THROW_SPEED = 1.0f;
    private static final double RETURN_SPEED = 0.9;

    private static final EntityDataAccessor<Boolean> RETURNING =
            SynchedEntityData.defineId(CrushingAxeEntity.class, EntityDataSerializers.BOOLEAN);

    private int thrownFromSlot = -1;
    private double distanceTraveled = 0.0;

    // The ACTUAL stack that was thrown (a copy of the held item), so enchantments,
    // durability, custom name and every other data component survive the round trip.
    // Server-side only; it is saved to NBT but not synced to clients.
    private ItemStack axeStack = ItemStack.EMPTY;

    // Facing direction from the previous tick; used to snap rotation at the turnaround.
    private Vec3 lastDir = Vec3.ZERO;

    // Entities already damaged during the current phase (outbound or return).
    // Cleared when the axe turns around, which is what allows rebound damage.
    private final IntOpenHashSet hitThisPhase = new IntOpenHashSet();

    // GeckoLib animation cache
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    // -------------------------------------------------------------------------
    // Constructors
    // -------------------------------------------------------------------------

    public CrushingAxeEntity(EntityType<? extends CrushingAxeEntity> type, Level level) {
        super(type, level);
    }

    public CrushingAxeEntity(Level level, Player thrower, int slot, ItemStack thrownStack) {
        super(ModEntities.CRUSHING_AXE_ENTITY.get(), level);
        this.setOwner(thrower);
        this.setPos(thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ());
        this.thrownFromSlot = slot;
        this.axeStack = thrownStack;
        this.setNoGravity(true);
    }

    // -------------------------------------------------------------------------
    // GeckoLib animation setup
    // -------------------------------------------------------------------------

    private static final RawAnimation SPIN_ANIM = RawAnimation.begin().thenLoop("idle");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "spin_controller", 0, this::spinPredicate));
    }

    private PlayState spinPredicate(software.bernie.geckolib.animation.AnimationState<CrushingAxeEntity> state) {
        // Always spin while the entity exists (whether flying out or returning)
        state.getController().setAnimation(SPIN_ANIM);
        return PlayState.CONTINUE;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // -------------------------------------------------------------------------
    // SynchedEntityData
    // -------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RETURNING, false);
    }

    public boolean isReturning() {
        return entityData.get(RETURNING);
    }

    /** Server-side: flips to the return phase and resets the per-phase hit list. */
    private void startReturn() {
        if (isReturning()) return;
        entityData.set(RETURNING, true);
        hitThisPhase.clear(); // entities hit on the way out can be hit again on the way back
    }

    // -------------------------------------------------------------------------
    // ItemSupplier — kept as fallback, though GeoEntity rendering takes priority
    // -------------------------------------------------------------------------

    @Override
    public ItemStack getItem() {
        return axeStack.isEmpty() ? new ItemStack(ModItems.CRUSHING_PILLAGED_AXE.get()) : axeStack;
    }

    // -------------------------------------------------------------------------
    // Tick
    // -------------------------------------------------------------------------

    @Override
    public void tick() {
        Vec3 pos = position();
        this.xOld = pos.x;
        this.yOld = pos.y;
        this.zOld = pos.z;

        super.tick();

        Vec3 motion = getDeltaMovement();
        double stepScale = 1.0;

        if (!isReturning()) {
            // Constant outbound speed. shootFromRotation adds the thrower's own momentum
            // to the velocity, so without this the speed varies with how you were moving.
            // Runs on both sides so the client matches the server.
            if (motion.lengthSqr() > 1.0E-6) {
                motion = motion.normalize().scale(THROW_SPEED);
                setDeltaMovement(motion);
            }

            if (!level().isClientSide()) {
                checkCollision();

                if (isReturning()) {
                    // Hit a block: onHitBlock already parked the axe at the wall,
                    // so don't move it any further this tick.
                    pos = position();
                    stepScale = 0.0;
                } else if (distanceTraveled >= MAX_DISTANCE) {
                    startReturn();
                }
            }
        } else {
            noPhysics = true;

            Entity owner = getOwner();
            if (owner == null || !owner.isAlive()) {
                // Owner died, logged out or changed dimension: drop the real stack
                // (enchantments and all) instead of deleting it.
                if (!level().isClientSide() && !axeStack.isEmpty()) {
                    spawnAtLocation(axeStack);
                    axeStack = ItemStack.EMPTY;
                }
                discard();
                return;
            }

            Vec3 toOwner = owner.getEyePosition().subtract(position());
            double dist = toOwner.length();

            if (dist < 1.0) {
                if (!level().isClientSide()) {
                    onReturnedToPlayer((Player) owner);
                }
                return;
            }

            Vec3 velocity = toOwner.normalize().scale(Math.min(RETURN_SPEED, dist));
            setDeltaMovement(velocity);
            motion = velocity;

            // Rebound pass: entities along the return path take damage too.
            if (!level().isClientSide()) {
                checkEntityHits(pos, pos.add(motion));
            }
        }

        setPos(pos.x + motion.x * stepScale, pos.y + motion.y * stepScale, pos.z + motion.z * stepScale);

        if (!level().isClientSide() && !isReturning()) {
            distanceTraveled += motion.length() * stepScale;
        }

        // Turnaround (outbound -> return) is a sharp direction change. The 0.2 easing below
        // only covers 20% of the gap per tick, so snap the rotation instead of letting the
        // axe face the wrong way for several ticks.
        Vec3 dir = motion.lengthSqr() > 1.0E-6 ? motion.normalize() : lastDir;
        boolean sharpTurn = lastDir.lengthSqr() > 0.0 && lastDir.dot(dir) < 0.5; // > ~60 degrees
        lastDir = dir;

        // Note: yRot/xRot here are for general facing direction (used by vanilla
        // systems like tracking), NOT the spin animation — that's handled entirely
        // by GeckoLib's "idle" animation independent of entity rotation.
        float f = (float) motion.horizontalDistance();
        setYRot((float) (Mth.atan2(motion.x, motion.z) * (180F / (float) Math.PI)));
        setXRot((float) (Mth.atan2(motion.y, f) * (180F / (float) Math.PI)));

        if (sharpTurn) {
            // Set the "old" rotation too, so the renderer doesn't interpolate the long way round.
            xRotO = getXRot();
            yRotO = getYRot();
        } else {
            while (getXRot() - xRotO < -180F) xRotO -= 360F;
            while (getXRot() - xRotO >= 180F) xRotO += 360F;
            while (getYRot() - yRotO < -180F) yRotO -= 360F;
            while (getYRot() - yRotO >= 180F) yRotO += 360F;
            setXRot(Mth.lerp(0.2F, xRotO, getXRot()));
            setYRot(Mth.lerp(0.2F, yRotO, getYRot()));
        }
    }

    // -------------------------------------------------------------------------
    // Collision (outbound phase)
    // -------------------------------------------------------------------------

    private void checkCollision() {
        Vec3 from = position();
        Vec3 to = from.add(getDeltaMovement());

        BlockHitResult blockHit = level().clip(new ClipContext(
                from, to,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                this
        ));
        boolean blocked = blockHit.getType() != HitResult.Type.MISS;

        // Pierce: damage every entity along the path, but only up to the wall.
        // Anything behind a block is shielded by it.
        checkEntityHits(from, blocked ? blockHit.getLocation() : to);

        if (blocked) {
            onHitBlock(blockHit);
        }
    }

    /**
     * Hits every not-yet-hit entity along the segment from -> to. Never changes phase,
     * so the axe keeps flying through whatever it hits.
     */
    private void checkEntityHits(Vec3 from, Vec3 to) {
        AABB sweep = getBoundingBox().expandTowards(to.subtract(from)).inflate(1.0);

        for (Entity e : level().getEntities(this, sweep,
                (entity) -> !entity.isSpectator()
                        && entity.isAlive()
                        && entity.isPickable()
                        && entity != getOwner())) {

            if (hitThisPhase.contains(e.getId())) continue;

            AABB box = e.getBoundingBox().inflate(e.getPickRadius() + 0.3);
            Optional<Vec3> hit = box.clip(from, to);

            if (hit.isPresent() || box.contains(from)) {
                hitThisPhase.add(e.getId());
                onHitEntity(new EntityHitResult(e, hit.orElse(from)));
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level().isClientSide()) return;

        level().playSound(null, blockPosition(),
                SoundEvents.WOOD_HIT, SoundSource.PLAYERS, 1.0f, 0.8f);

        // Park the axe on the wall (nudged out along the face) and head straight back.
        Vec3 n = Vec3.atLowerCornerOf(result.getDirection().getNormal());
        distanceTraveled += result.getLocation().distanceTo(position());
        setPos(result.getLocation().add(n.scale(0.1)));
        this.hasImpulse = true; // ask the server to sync the new position to clients

        startReturn();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (level().isClientSide()) return;

        Entity target = result.getEntity();
        Entity owner = getOwner();

        if (target == owner) return;
        if (!(target instanceof LivingEntity living)) return;

        // Flat damage dealt by the throw itself
        float throwDamage = 8.0f;

        boolean rebound = isReturning();
        float dealt = rebound ? throwDamage * REBOUND_DAMAGE_MULTIPLIER : throwDamage;

        // Short throws can bring the axe back inside the target's hurt-cooldown window,
        // which would silently eat the rebound hit. Clear it for the rebound pass.
        if (rebound) {
            living.invulnerableTime = 0;
        }

        living.hurt(
                level().damageSources().thrown(this, owner),
                dealt
        );

        level().playSound(null, living.blockPosition(),
                SoundEvents.PLAYER_ATTACK_STRONG,
                SoundSource.PLAYERS, 1.0f, 1.0f);

        // +1 energy per entity hit while thrown. Outbound and rebound hits both count,
        // so a single-target throw is worth 2 and piercing a group is worth more.
        if (!axeStack.isEmpty()) {
            CrushingAxeFunction.addEnergy(axeStack, 1);
        }

        // Hitting an entity doesn't turn the axe around.
    }

    // -------------------------------------------------------------------------
    // Return to player
    // -------------------------------------------------------------------------

    private void onReturnedToPlayer(Player player) {
        // Hand back the exact stack that was thrown. The fallback only covers a missing
        // stack (e.g. an entity saved before this change).
        ItemStack returned = axeStack.isEmpty()
                ? new ItemStack(ModItems.CRUSHING_PILLAGED_AXE.get())
                : axeStack;
        axeStack = ItemStack.EMPTY; // handed over, so nothing can drop it a second time

        if (thrownFromSlot >= 0 && player.getInventory().getItem(thrownFromSlot).isEmpty()) {
            player.getInventory().setItem(thrownFromSlot, returned);
        } else {
            if (!player.getInventory().add(returned)) {
                player.drop(returned, false);
            }
        }

        // Start the cooldown now that the axe is back. Cooldowns are tracked per item type,
        // and the item is read from the registry because Inventory.add can empty the
        // returned stack, which would make returned.getItem() report air.
        player.getCooldowns().addCooldown(ModItems.CRUSHING_PILLAGED_AXE.get(),
                CrushingAxeFunction.RETURN_COOLDOWN_TICKS);

        level().playSound(null, player.blockPosition(),
                SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5f, 1.2f);

        discard();
    }

    // -------------------------------------------------------------------------
    // NBT
    // -------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Returning", isReturning());
        tag.putInt("ThrownFromSlot", thrownFromSlot);
        tag.putDouble("DistanceTraveled", distanceTraveled);
        if (!axeStack.isEmpty()) {
            tag.put("AxeStack", axeStack.save(registryAccess()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getBoolean("Returning")) entityData.set(RETURNING, true);
        thrownFromSlot = tag.getInt("ThrownFromSlot");
        distanceTraveled = tag.getDouble("DistanceTraveled");
        if (tag.contains("AxeStack")) {
            ItemStack.parse(registryAccess(), tag.getCompound("AxeStack"))
                    .ifPresent(stack -> axeStack = stack);
        }
    }

    // -------------------------------------------------------------------------
    // Misc
    // -------------------------------------------------------------------------

    @Override
    public boolean isPushedByFluid() {
        return false;
    }
}