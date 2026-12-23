package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.level.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class RockShell extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Boolean> TUCKED = SynchedEntityData.defineId(RockShell.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation GUARD = RawAnimation.begin().thenLoop("guard");
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private int guardTicks, recovery;

    public RockShell(EntityType<? extends RockShell> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 18).add(Attributes.MOVEMENT_SPEED, .18)
                .add(Attributes.KNOCKBACK_RESISTANCE, .36);
    }

    static boolean canSpawn(EntityType<RockShell> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return RiftLifeSpawn.surface(type, level, pos);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(TUCKED, false);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new Goal() {
            { setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.JUMP)); }
            @Override public boolean canUse() { return guardTicks > 0 && !isInWater(); }
            @Override public void start() { getNavigation().stop(); }
            @Override public void tick() { getNavigation().stop(); }
        });
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, .73));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean combat = source.getEntity() instanceof LivingEntity;
        boolean applied = super.hurt(source, combat && guardTicks > 0 ? amount * .55F : amount);
        if (!level().isClientSide && applied && combat && isAlive() && !isInWater() && guardTicks == 0 && recovery == 0) {
            guardTicks = 35;
            entityData.set(TUCKED, true);
        }
        return applied;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (recovery > 0) --recovery;
        if (guardTicks > 0 && (--guardTicks == 0 || isInWater())) {
            guardTicks = 0;
            recovery = 75;
            entityData.set(TUCKED, false);
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "pose", 4, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(4);
            return state.setAndContinue(entityData.get(TUCKED) ? GUARD : state.isMoving() ? WALK : IDLE);
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
