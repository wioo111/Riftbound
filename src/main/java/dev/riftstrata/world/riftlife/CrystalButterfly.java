package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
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
    private static final RawAnimation FLIGHT = RawAnimation.begin().thenLoop("fly");
    private BlockPos waypoint, anchor;

    public CrystalButterfly(EntityType<? extends CrystalButterfly> type, Level level) {
        super(type, level);
        setNoGravity(true);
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
        if (tickCount % 16 == 0) {
            boolean rechecked = waypoint != null && waypoint.distSqr(anchor) <= 144 && valid(waypoint);
            int retained = rechecked ? nearbyEmission(waypoint) : 0;
            BlockPos best = retained > 0 ? waypoint : null;
            int score = retained > 0 ? retained : -1;
            // Recheck an existing lamp within the original six-candidate budget. A weaker light
            // or an empty sample cannot interrupt a genuine lure, and extinguishing it releases it.
            for (int i = 0; i < lightProbeCount(rechecked); i++) {
                BlockPos pos = blockPosition().offset(random.nextInt(9) - 4, random.nextInt(5) - 2, random.nextInt(9) - 4);
                if (pos.distSqr(anchor) > 144 || !valid(pos)) continue;
                int emission = nearbyEmission(pos);
                if (preferLight(score, emission)) {
                    score = emission;
                    best = pos;
                }
            }
            waypoint = best != null ? best : valid(anchor) ? anchor : null;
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

    static int lightProbeCount(boolean rechecked) { return rechecked ? 5 : 6; }

    static boolean preferLight(int chosen, int candidate) { return candidate > chosen; }

    private int nearbyEmission(BlockPos pos) {
        BlockPos below = pos.below();
        int emission = level().getBlockState(below).getLightEmission(level(), below);
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos adjacent = pos.relative(dir);
            if (level().hasChunkAt(adjacent)) emission = Math.max(emission,
                    level().getBlockState(adjacent).getLightEmission(level(), adjacent));
        }
        return emission;
    }

    private boolean valid(BlockPos pos) {
        return level().hasChunkAt(pos) && !level().isOutsideBuildHeight(pos)
                && pos.getY() > level().getMinBuildHeight() + 4
                && level().getBlockState(pos).isAir() && level().getFluidState(pos).isEmpty();
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }

    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (anchor != null) tag.putLong("RiftButterflyAnchor", anchor.asLong());
    }

    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        anchor = readRiftAnchor(tag, blockPosition(), level()::isOutsideBuildHeight,
                level().getWorldBorder()::isWithinBounds);
        waypoint = null;
    }

    static BlockPos readRiftAnchor(net.minecraft.nbt.CompoundTag tag, BlockPos current,
            java.util.function.Predicate<BlockPos> outsideBuild, java.util.function.Predicate<BlockPos> insideBorder) {
        if (!tag.contains("RiftButterflyAnchor", net.minecraft.nbt.Tag.TAG_LONG)) return null;
        BlockPos candidate = BlockPos.of(tag.getLong("RiftButterflyAnchor"));
        // Keep normal 12-block home range and small movement overshoot, but reject relocated saves.
        if (candidate.distSqr(current) > 256 || outsideBuild.test(candidate) || !insideBorder.test(candidate)) return null;
        return candidate; // Chunk availability is deliberately irrelevant to restoring home.
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "wings", 0, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(0);
            return state.setAndContinue(FLIGHT);
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
