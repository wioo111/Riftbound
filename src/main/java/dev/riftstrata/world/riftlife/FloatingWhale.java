package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import java.util.Optional;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Passive island fauna. Not related to the Sky Whale boss and never engages a target. */
public final class FloatingWhale extends PathfinderMob implements GeoEntity {
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation CRUISE = RawAnimation.begin().thenLoop("cruise");
    private static final RawAnimation BREATHE = RawAnimation.begin().thenLoop("breathe");
    private static final EntityDataAccessor<Boolean> BREATHING =
            SynchedEntityData.defineId(FloatingWhale.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> BODY_SIZE =
            SynchedEntityData.defineId(FloatingWhale.class, EntityDataSerializers.FLOAT);
    // A legacy whale retains its old core until a genuinely clear adult volume exists.
    // Geometry scale, core dimensions and culling use the same synced value.
    private static final float JUVENILE = .27F;
    private static final float CORE_WIDTH = 5.4F, CORE_HEIGHT = 5.6F;
    private static final int BREATH_TICKS = 32;
    private static final int BREATH_INTERVAL = 280;
    private BlockPos anchor;
    // Transient presentation/behavior; the old CruiseAnchor save contract is unchanged.
    private int breathTicks;
    private Vec3 lastClearance;
    private int clearanceUntil;
    private float clearanceSize;
    private int blockedClearanceUntil;

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(BREATHING, false);
        entityData.define(BODY_SIZE, JUVENILE);
    }

    public FloatingWhale(EntityType<? extends FloatingWhale> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public float bodyScale() {
        // Entity's constructor may ask for dimensions before defineSynchedData.
        if (entityData == null || !entityData.hasItem(BODY_SIZE)) return JUVENILE;
        return entityData.get(BODY_SIZE);
    }
    public static float stableAdultScale(long bits) {
        return .90F + .20F * (Math.floorMod(bits, 1001) / 1000F);
    }
    @Override public EntityDimensions getDimensions(Pose pose) {
        float scale = bodyScale();
        if (scale < .8F) return EntityDimensions.scalable(2.4F, 1.25F);
        return EntityDimensions.scalable(CORE_WIDTH * scale, CORE_HEIGHT * scale);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (BODY_SIZE.equals(key)) refreshDimensions();
    }
    @Override public AABB getBoundingBoxForCulling() {
        float radius = 9.5F * bodyScale();
        return getBoundingBox().inflate(radius, 1.8 * bodyScale(), radius);
    }
    // Single read-only ecology signal; follower owns its range, LOS, time and home guard.
    // Signal returns absent while resting, injured, blocked, small, dead or unloading.
    public Optional<Vec3> flightSignal() {
        Vec3 velocity = getDeltaMovement();
        if (!isAlive() || hurtTime > 0 || bodyScale() < .8F || entityData.get(BREATHING)
                || velocity.horizontalDistanceSqr() < .0004 || lastClearance == null
                || tickCount >= clearanceUntil || lastClearance.distanceToSqr(position()) >= .36) return Optional.empty();
        // The old y+.8 trailing point was inside the adult core at diagonal headings.
        // Keep the same short trailing distance, but below the model's hanging belly
        // cues and the native collision hull; each butterfly still checks its swept route.
        Vec3 trail=position().add(velocity.normalize().scale(-3.0 * bodyScale())).add(0,-.8*bodyScale(),0);
        // Vertical motion must not move the nominal under-belly cue back through the body.
        trail=new Vec3(trail.x,getY()-.8*bodyScale(),trail.z);
        var air=BlockPos.containing(trail);
        if(!level().hasChunkAt(air)||level().isOutsideBuildHeight(air)
                || !level().getBlockState(air).isAir() || !level().getFluidState(air).isEmpty())return Optional.empty();
        return Optional.of(trail);
    }
    @Override protected SoundEvent getAmbientSound() { return null; } // explicit staggered cruise call
    @Override protected SoundEvent getHurtSound(DamageSource source) { return WhaleSounds.HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return WhaleSounds.DEATH.get(); }

    static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.FOLLOW_RANGE, 12);
    }

    static boolean canSpawn(EntityType<FloatingWhale> type, ServerLevelAccessor level, MobSpawnType reason,
                            BlockPos pos, RandomSource random) {
        return RiftLifeSpawn.surface(type, level, pos) && level.getBlockState(pos.above(2)).isAir();
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (anchor == null) anchor = blockPosition().immutable();
        float size = stableAdultScale(getUUID().getLeastSignificantBits());
        if (bodyScale() < .8F && tickCount % 40 == 1 && getY() >= anchor.getY()+5 && clearance(size, Vec3.ZERO))
            entityData.set(BODY_SIZE, size);
        // A long, soft call only from a moving adult; one per individual per 480 ticks.
        if (bodyScale() >= .8F && hurtTime == 0 && getDeltaMovement().horizontalDistanceSqr() > .0004
                && Math.floorMod(tickCount + (getUUID().getLeastSignificantBits() & 255), 480) == 0)
            playSound(WhaleSounds.CALL.get(), 2.8F, stableAdultScale(getUUID().getMostSignificantBits()));
        // Fixed speed and radius. UUID phase staggers individuals without scanning their neighbours.
        double phase = tickCount * .0045 + (getUUID().getLeastSignificantBits() & 63) * .1;
        Vec3 center = Vec3.atCenterOf(anchor);
        double lift = Math.min(level().getMaxBuildHeight() - 9, center.y + (bodyScale() < .8F ? 7.5 : 10.5));
        Vec3 target = new Vec3(center.x + 9 * Math.cos(phase), lift + Math.sin(2 * phase), center.z + 9 * Math.sin(phase));
        Vec3 offset = target.subtract(position());
        Vec3 motion = getDeltaMovement();
        int remaining = orbitBreath(tickCount, getUUID().getLeastSignificantBits(), breathTicks,
                offset.lengthSqr(), motion.lengthSqr());
        if (remaining > 0) {
            // Preserve residual motion, and never enter/continue at an unsafe chunk seam.
            Vec3 drift = motion.scale(.5);
            if (safeBreath(drift)) {
                breathTicks = remaining - 1;
                entityData.set(BREATHING, true);
                setDeltaMovement(drift);
                return;
            }
        }
        breathTicks = 0;
        if (entityData.get(BREATHING)) entityData.set(BREATHING, false);
        Vec3 speed = motion.scale(.84).add(offset.normalize().scale(.009));
        if (safe(speed)) {
            setDeltaMovement(speed);
            if (speed.horizontalDistanceSqr() > .0004) {
                float desired = (float) (Mth.atan2(speed.z, speed.x) * 180 / Math.PI) - 90F;
                float heading = getYRot() + Mth.clamp(Mth.wrapDegrees(desired - getYRot()), -2.2F, 2.2F);
                setYRot(heading);
                yBodyRot = heading;
                setYHeadRot(heading);
            }
        } else {
            Vec3 liftOff = new Vec3(0, lift + 1 - getY() > 0 ? .035 : 0, 0);
            setDeltaMovement(safe(liftOff) ? liftOff : Vec3.ZERO);
        }
    }

    static int orbitBreath(int age, long id, int remaining, double distanceSquared, double speedSquared) {
        if (remaining > 0) return speedSquared <= .01 ? remaining : 0;
        // One attempt per cycle, staggered by ID. No waiting or catch-up when travel interrupts it.
        return age > 0 && Math.floorMod(age + (id & 255), BREATH_INTERVAL) == 0
                && distanceSquared <= 2.25 && speedSquared <= .01 ? BREATH_TICKS : 0;
    }

    static boolean safeSweep(AABB sweep, int ceiling, java.util.function.BooleanSupplier loaded,
                             java.util.function.BooleanSupplier clear, java.util.function.BooleanSupplier dry) {
        return sweep.maxY < ceiling && loaded.getAsBoolean() && clear.getAsBoolean() && dry.getAsBoolean();
    }

    private boolean safeBreath(Vec3 speed) {
        AABB sweep = getBoundingBox().expandTowards(speed);
        return safeSweep(sweep, level().getMaxBuildHeight(), () -> RiftLifeSpawn.loaded(level(), sweep),
                () -> level().noCollision(this, sweep), () -> !level().containsAnyLiquid(sweep))
                && (bodyScale() < .8F || cruiseClearance(speed));
    }

    private boolean safe(Vec3 speed) {
        AABB sweep = getBoundingBox().expandTowards(speed);
        return sweep.maxY < level().getMaxBuildHeight() && RiftLifeSpawn.loaded(level(), sweep)
                && level().noCollision(this, sweep) && !level().containsAnyLiquid(sweep)
                && (bodyScale() < .8F || cruiseClearance(speed));
    }

    private boolean cruiseClearance(Vec3 speed) {
        float size = bodyScale();
        if (lastClearance != null && clearanceSize == size && tickCount < clearanceUntil
                && lastClearance.distanceToSqr(position().add(speed)) < .36) return true;
        // Re-sample at most every eight ticks when cruising. A changed block is still
        // handled immediately by the actual core collision, while the outer visual fin
        // envelope has a small reserved motion margin. Never cache a negative to advance.
        if (tickCount < blockedClearanceUntil) return false;
        if (!clearance(size, speed)) {
            lastClearance = null;
            blockedClearanceUntil = tickCount + 8;
            return false;
        }
        lastClearance = position();
        clearanceUntil = tickCount + 8;
        clearanceSize = size;
        return true;
    }

    // The actual solid core is a scaled vanilla AABB; articulated extremities use
    // a conservative, heading-independent swept envelope. It fits at most 3x3 chunks,
    // all checked before terrain queries. No anchor relocation or distant load.
    private boolean clearance(float size, Vec3 speed) {
        double radius = 9.5 * size + .65;
        AABB volume = new AABB(getX()-radius, getY(), getZ()-radius,
                getX()+radius, getY()+6.4*size+.65, getZ()+radius).expandTowards(speed);
        for (int x = Mth.floor(volume.minX) >> 4; x <= Mth.floor(volume.maxX) >> 4; x++)
            for (int z = Mth.floor(volume.minZ) >> 4; z <= Mth.floor(volume.maxZ) >> 4; z++)
                if (!level().hasChunk(x,z)) return false;
        return safeSweep(volume, level().getMaxBuildHeight(), () -> true,
                () -> !level().getBlockCollisions(this, volume).iterator().hasNext(), () -> !level().containsAnyLiquid(volume));
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (anchor != null) tag.putLong("CruiseAnchor", anchor.asLong());
        tag.putBoolean("RiftAdultHull", bodyScale() >= .8F);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("CruiseAnchor", net.minecraft.nbt.Tag.TAG_LONG)) anchor = BlockPos.of(tag.getLong("CruiseAnchor"));
        if (tag.getBoolean("RiftAdultHull")) entityData.set(BODY_SIZE, stableAdultScale(getUUID().getLeastSignificantBits()));
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "cruise", 5, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(5);
            return state.setAndContinue(entityData.get(BREATHING) ? BREATHE : CRUISE);
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
