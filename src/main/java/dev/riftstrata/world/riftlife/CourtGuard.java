package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class CourtGuard extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(CourtGuard.class,EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("march");
    private static final RawAnimation LIFT = RawAnimation.begin().thenPlayAndHold("lift");
    private static final RawAnimation SLAM = RawAnimation.begin().thenPlayAndHold("slam");
    private static final double CONE = .64;
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private static final int WINDUP = 22, RECOVERY = 32;

    public CourtGuard(EntityType<? extends CourtGuard> type, Level level) { super(type,level); }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 32).add(Attributes.MOVEMENT_SPEED, .185)
                .add(Attributes.ARMOR, 5).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ATTACK_KNOCKBACK,.85)
                .add(Attributes.KNOCKBACK_RESISTANCE,.38).add(Attributes.FOLLOW_RANGE,12);
    }

    static boolean canSpawn(EntityType<CourtGuard> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && RiftLifeSpawn.surface(type,level,pos);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE,0);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new HeavyStrike());
        goalSelector.addGoal(2,new WaterAvoidingRandomStrollGoal(this,.62));
        targetSelector.addGoal(1,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }

    private final class HeavyStrike extends Goal {
        private float yaw;
        private int windup, recovery, nextPath;
        private LivingEntity committed;

        HeavyStrike() { setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK)); }
        @Override public boolean canUse() { return valid(getTarget()); }
        @Override public boolean canContinueToUse() { return recovery > 0 || windup > 0 || canUse(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }

        private boolean valid(LivingEntity target) {
            return target != null && target.isAlive() && distanceToSqr(target) <= 144 && hasLineOfSight(target)
                    && !(target instanceof Player player && (player.isCreative() || player.isSpectator()));
        }

        @Override public void tick() {
            LivingEntity target = getTarget();
            if (recovery > 0) {
                if (--recovery == 0) entityData.set(STATE,0);
                return;
            }
            if (windup > 0) {
                setYRot(yaw);
                setYBodyRot(yaw);
                setYHeadRot(yaw);
                if (--windup == 0) {
                    if (valid(committed) && distanceToSqr(committed) <= 7.29 && Math.abs(getY()-committed.getY()) <= 1.6) {
                        Vec3 diff = committed.position().subtract(position()).multiply(1,0,1);
                        Vec3 facing = Vec3.directionFromRotation(0,yaw);
                        if (diff.lengthSqr() < .01 || facing.dot(diff.normalize()) >= CONE) doHurtTarget(committed);
                    }
                    recovery = RECOVERY;
                    entityData.set(STATE,2);
                    committed = null;
                }
                return;
            }
            if (!valid(target)) { setTarget(null); getNavigation().stop(); return; }
            if (distanceToSqr(target) <= 6.25 && Math.abs(getY()-target.getY()) <= 1.6) {
                Vec3 diff = target.position().subtract(position());
                yaw = (float)(Mth.atan2(diff.z,diff.x)*180/Math.PI)-90;
                getNavigation().stop();
                setYRot(yaw);
                setYBodyRot(yaw);
                setYHeadRot(yaw);
                committed = target;
                windup = WINDUP;
                entityData.set(STATE,1);
            } else if (--nextPath <= 0) {
                nextPath = 10;
                getNavigation().moveTo(target,.96);
                getLookControl().setLookAt(target);
            }
        }

        @Override public void stop() {
            windup = recovery = nextPath = 0;
            committed = null;
            getNavigation().stop();
            entityData.set(STATE,0);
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
            return state.setAndContinue(switch (entityData.get(STATE)) {
                case 1 -> LIFT;
                case 2 -> SLAM;
                default -> state.isMoving() ? WALK : IDLE;
            });
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
