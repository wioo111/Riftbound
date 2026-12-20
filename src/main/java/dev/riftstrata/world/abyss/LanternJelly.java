package dev.riftstrata.world.abyss;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A passive wayfinding landmark. Its light is exclusively a client-side material. */
public final class LanternJelly extends WaterAnimal implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("swim");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    private boolean resting; // AI-only; existing idle animation follows actual slowing.

    public LanternJelly(EntityType<? extends WaterAnimal> type, Level level) {
        super(type, level);
        moveControl = new SmoothSwimmingMoveControl(this, 50, 35, 0.34F, 0.05F, false);
        lookControl = new SmoothSwimmingLookControl(this, 10);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6).add(Attributes.MOVEMENT_SPEED, 0.19);
    }

    public static boolean canSpawn(EntityType<LanternJelly> type, ServerLevelAccessor level,
                                   MobSpawnType reason, BlockPos pos, RandomSource random) {
        int depth = level.getSeaLevel() - pos.getY();
        return depth >= 6 && depth <= 30
            && level.getFluidState(pos).is(FluidTags.WATER)
            && level.getFluidState(pos.above()).is(FluidTags.WATER)
            && level.getFluidState(pos.below()).is(FluidTags.WATER);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new ShelfRest());
        goalSelector.addGoal(1, new RandomSwimmingGoal(this, 0.85, 65));
    }

    /** Short drifts near submerged shelves; does not seek or change blocks. */
    private final class ShelfRest extends Goal {
        private final RestWindow window = new RestWindow();

        ShelfRest() { setFlags(java.util.EnumSet.of(Flag.MOVE)); }

        private boolean calm() {
            return isInWater() && !isPassenger() && hurtTime == 0;
        }

        @Override public boolean canUse() {
            return calm() && window.probe(level().getGameTime(), getId()) && localShelf();
        }

        @Override public void start() {
            window.start(level().getGameTime());
            getNavigation().stop();
            setSpeed(0);
            resting = true;
        }

        @Override public boolean canContinueToUse() {
            long now = level().getGameTime();
            return calm() && window.active(now) && (!window.recheck(now) || localShelf());
        }

        @Override public void stop() { resting = false; }

        private boolean localShelf() {
            if (!(level() instanceof ServerLevel server)) return false;
            BlockPos feet = blockPosition();
            var chunk = server.getChunkSource().getChunkNow(feet.getX() >> 4, feet.getZ() >> 4);
            if (chunk == null || server.isOutsideBuildHeight(feet.below()) || server.isOutsideBuildHeight(feet.above()))
                return false;
            var foot = chunk.getBlockState(feet);
            var head = chunk.getBlockState(feet.above());
            // Plain source water only; kelp, bubble columns and flow are not quiet shelf water.
            if (!foot.is(Blocks.WATER) || !foot.getFluidState().isSource()
                    || !head.is(Blocks.WATER) || !head.getFluidState().isSource()) return false;
            BlockPos floorPos = feet.below();
            var floor = chunk.getBlockState(floorPos);
            // Magma can still have ordinary source water above before its bubble column forms.
            return !floor.is(Blocks.MAGMA_BLOCK) && floor.getFluidState().isEmpty()
                    && !floor.getBlock().hasDynamicShape()
                    && floor.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, floorPos);
        }
    }

    static final class RestWindow {
        private long nextProbe = Long.MIN_VALUE;
        private long end;
        private long nextCheck;

        boolean probe(long now, int phase) {
            if (nextProbe == Long.MIN_VALUE) nextProbe = now + Math.floorMod(phase, 29);
            if (now < nextProbe) return false;
            nextProbe = now + 60L + Math.floorMod(phase, 29);
            return true;
        }

        void start(long now) {
            end = now + 30;
            nextCheck = now + 6;
            nextProbe = now + 140;
        }

        boolean active(long now) { return now < end; }

        boolean recheck(long now) {
            if (now < nextCheck) return false;
            nextCheck = now + 6;
            return true;
        }
    }

    @Override protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override public void travel(Vec3 input) {
        if (isEffectiveAi() && isInWater()) {
            if (!resting || hurtTime > 0) moveRelative(getSpeed(), input);
            move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(resting && hurtTime == 0 ? 0.55 : 0.86));
        } else {
            super.travel(input);
        }
    }

    @Override public int getMaxSpawnClusterSize() {
        return 2;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "drift", 2, state -> {
            if (isDeadOrDying()) return state.setAndContinue(DEATH);
            if (hurtTime > 0) return state.setAndContinue(HURT);
            return state.setAndContinue(state.isMoving() ? SWIM : IDLE);
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
