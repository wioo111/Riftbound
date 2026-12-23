package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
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
    private static final int BREATH_TICKS = 32;
    private static final int BREATH_INTERVAL = 280;
    private BlockPos anchor;
    // Transient presentation/behavior; the old CruiseAnchor save contract is unchanged.
    private int breathTicks;

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(BREATHING, false);
    }

    public FloatingWhale(EntityType<? extends FloatingWhale> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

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
        // Fixed speed and radius. UUID phase staggers individuals without scanning their neighbours.
        double phase = tickCount * .008 + (getUUID().getLeastSignificantBits() & 63) * .1;
        Vec3 center = Vec3.atCenterOf(anchor);
        double lift = Math.min(level().getMaxBuildHeight() - 4, center.y + 4.5);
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
        Vec3 speed = motion.scale(.78).add(offset.normalize().scale(.021));
        if (safe(speed)) {
            setDeltaMovement(speed);
            if (speed.horizontalDistanceSqr() > .0004) {
                float desired = (float) (Mth.atan2(speed.z, speed.x) * 180 / Math.PI) - 90F;
                float heading = getYRot() + Mth.clamp(Mth.wrapDegrees(desired - getYRot()), -6, 6);
                setYRot(heading);
                yBodyRot = heading;
                setYHeadRot(heading);
            }
        } else {
            Vec3 liftOff = new Vec3(0, lift + 1 - getY() > 0 ? .055 : 0, 0);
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
                () -> level().noCollision(this, sweep), () -> !level().containsAnyLiquid(sweep));
    }

    private boolean safe(Vec3 speed) {
        AABB sweep = getBoundingBox().expandTowards(speed);
        return sweep.maxY < level().getMaxBuildHeight() && RiftLifeSpawn.loaded(level(), sweep)
                && level().noCollision(this, sweep) && !level().containsAnyLiquid(sweep);
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (anchor != null) tag.putLong("CruiseAnchor", anchor.asLong());
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("CruiseAnchor", net.minecraft.nbt.Tag.TAG_LONG)) anchor = BlockPos.of(tag.getLong("CruiseAnchor"));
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
