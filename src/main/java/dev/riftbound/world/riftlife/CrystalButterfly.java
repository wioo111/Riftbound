package dev.riftbound.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.block.Blocks;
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

public final class CrystalButterfly extends PathfinderMob implements GeoEntity {
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private static final EntityDataAccessor<Boolean> PERCHED=SynchedEntityData.defineId(CrystalButterfly.class,EntityDataSerializers.BOOLEAN);
    private static final RawAnimation REST = RawAnimation.begin().thenLoop("perch");
    private final CrystalPerchWindow perch = new CrystalPerchWindow();
    private BlockPos restingCell;
    private static final RawAnimation FLIGHT = RawAnimation.begin().thenLoop("fly");
    private BlockPos waypoint, anchor;

    public CrystalButterfly(EntityType<? extends CrystalButterfly> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PERCHED,false);
    }

    static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 4).add(Attributes.FOLLOW_RANGE, 12);
    }
    static boolean canSpawn(EntityType<CrystalButterfly> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return RiftLifeSpawn.surface(type, level, pos);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (anchor == null) anchor = blockPosition();
        if (tryPerch()) return;
        if (tickCount % 16 == 0) {
            BlockPos best = null;
            int score = -1;
            // Six bounded candidate checks per interval. Prefer actual nearby light emitters.
            for (int i = 0; i < 6; i++) {
                BlockPos pos = blockPosition().offset(random.nextInt(9) - 4, random.nextInt(5) - 2, random.nextInt(9) - 4);
                if (pos.distSqr(anchor) > 144 || !valid(pos)) continue;
                int emission = level().getBlockState(pos.below()).getLightEmission(level(), pos.below());
                for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    BlockPos adjacent = pos.relative(dir);
                    if (level().hasChunkAt(adjacent)) emission = Math.max(emission,
                            level().getBlockState(adjacent).getLightEmission(level(), adjacent));
                }
                if (emission > score) { score = emission; best = pos; }
            }
            if (best != null) waypoint = best;
            else if (waypoint == null && valid(anchor)) waypoint = anchor;
        }
        Vec3 velocity = getDeltaMovement().scale(.62);
        if (waypoint != null) {
            Vec3 offset = Vec3.atCenterOf(waypoint).subtract(position());
            if (offset.lengthSqr() > .18) velocity = velocity.add(offset.normalize().scale(.044));
        }
        AABB travel = getBoundingBox().expandTowards(velocity);
        if (RiftLifeSpawn.loaded(level(), travel) && level().noCollision(this, travel)) {
            setDeltaMovement(velocity);
            if (velocity.horizontalDistanceSqr() > .00012) {
                float heading = (float) (Mth.atan2(velocity.z, velocity.x) * 180 / Math.PI) - 90F;
                setYRot(heading);
                yBodyRot = heading;
                setYHeadRot(heading);
            }
        } else {
            setDeltaMovement(Vec3.ZERO);
            waypoint = null;
        }
    }

    private boolean tryPerch() {
        long now=level().getGameTime();
        if (restingCell==null) {
            if (!perch.takeProbe(now,getId()) || getDeltaMovement().lengthSqr()>.018) return false;
            BlockPos candidate=blockPosition();
            if (candidate.distSqr(anchor)>144 || !safePerch(candidate)) return false;
            restingCell=candidate;
            perch.begin(now);
        }
        Vec3 offset=Vec3.atBottomCenterOf(restingCell).add(0,.025,0).subtract(position());
        boolean close=offset.lengthSqr()<=.009;
        boolean bumped=getDeltaMovement().lengthSqr()>.027 || hurtTime>0;
        var state=perch.tick(now,safePerch(restingCell),close,bumped);
        if (state==CrystalPerchWindow.State.FLIGHT) return clearPerch();
        if (state==CrystalPerchWindow.State.REST) {
            entityData.set(PERCHED,true);
            setDeltaMovement(Vec3.ZERO);
            return true;
        }
        Vec3 next=offset.normalize().scale(Math.min(.092,offset.length()));
        AABB travel=getBoundingBox().expandTowards(next);
        if (!RiftLifeSpawn.loaded(level(),travel) || !level().noCollision(this,travel)
                || level().containsAnyLiquid(travel)) return clearPerch();
        setDeltaMovement(next);
        return true;
    }

    private boolean clearPerch() {
        restingCell=null;
        perch.cancel();
        if (entityData.get(PERCHED)) entityData.set(PERCHED,false);
        return false;
    }

    private boolean safePerch(BlockPos pos) {
        if (!valid(pos) || isInWaterOrBubble()) return false;
        BlockPos floor=pos.below();
        // Natural Far Rift Court blocks only. Do not try to settle at all on a shelf edge or liquid.
        if (!level().getBlockState(floor).is(Blocks.SMOOTH_BASALT)
                || !level().getBlockState(floor).isFaceSturdy(level(),floor,Direction.UP)) return false;
        Vec3 target=Vec3.atBottomCenterOf(pos).add(0,.025,0);
        AABB destination=getBoundingBox().move(target.subtract(position()));
        return RiftLifeSpawn.loaded(level(),destination) && level().noCollision(this,destination)
                && !level().containsAnyLiquid(destination);
    }

    private boolean valid(BlockPos pos) {
        return level().hasChunkAt(pos) && !level().isOutsideBuildHeight(pos)
                && pos.getY() > level().getMinBuildHeight() + 4
                && level().getBlockState(pos).isAir() && level().getFluidState(pos).isEmpty();
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "wings", 3, state -> state.setAndContinue(entityData.get(PERCHED) ? REST : FLIGHT)));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
