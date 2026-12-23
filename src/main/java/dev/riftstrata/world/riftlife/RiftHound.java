package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class RiftHound extends Monster implements GeoEntity {
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation BOUND = RawAnimation.begin().thenLoop("bound");
    private static final RawAnimation BITE = RawAnimation.begin().thenPlay("bite");
    private int alarmDelay;

    public RiftHound(EntityType<? extends RiftHound> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 14).add(Attributes.MOVEMENT_SPEED, .275)
                .add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 12);
    }

    static boolean canSpawn(EntityType<RiftHound> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && RiftLifeSpawn.surface(type, level, pos);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1, false));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, .72));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !level().isClientSide) triggerAnim("body", "bite");
        return hit;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean applied = super.hurt(source, amount);
        if (!level().isClientSide && applied && isAlive() && alarmDelay == 0 && source.getEntity() instanceof Player player
                && !player.isCreative() && !player.isSpectator() && distanceToSqr(player) <= 100 && hasLineOfSight(player)) {
            alarmDelay = 100;
            setTarget(player);
            int alerted = 0;
            for (RiftHound ally : level().getEntitiesOfClass(RiftHound.class, getBoundingBox().inflate(6, 3, 6),
                    ally -> ally != this && ally.isAlive() && ally.getTarget() == null)) {
                if (ally.alarmDelay == 0 && ally.hasLineOfSight(this) && ally.hasLineOfSight(player)
                        && ally.distanceToSqr(player) <= 100) {
                    ally.setTarget(player);
                    ally.alarmDelay = 100;
                    if (++alerted == 2) break;
                }
            }
        }
        return applied;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (alarmDelay > 0) --alarmDelay;
        LivingEntity target = getTarget();
        if (target != null && (distanceToSqr(target) > 169 || !hasLineOfSight(target))) {
            setTarget(null);
            getNavigation().stop();
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 2, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(2);
            if (state.getController().isPlayingTriggeredAnimation())
                return software.bernie.geckolib.core.object.PlayState.CONTINUE;
            return state.setAndContinue(state.isMoving() ? BOUND : IDLE);
        }).triggerableAnim("bite", BITE).receiveTriggeredAnimations());
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
