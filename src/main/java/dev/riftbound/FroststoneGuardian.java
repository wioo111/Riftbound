package dev.riftbound;

import dev.riftbound.combat.Strike;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class FroststoneGuardian extends Monster implements GeoEntity {
    static final Strike SWING = new Strike(10, 22, 18, 3.5, 6, 130);
    static final Strike SLAM = new Strike(20, 36, 32, 5, 10, 360);
    // Positive frames are swings, negative frames are slams. Zero means free movement.
    private static final EntityDataAccessor<Integer> FRAME =
        SynchedEntityData.defineId(FroststoneGuardian.class, EntityDataSerializers.INT);
    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.BLUE,
        BossEvent.BossBarOverlay.PROGRESS);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int cooldown;
    private boolean slamNext;
    private float lockedYaw;

    public FroststoneGuardian(EntityType<? extends FroststoneGuardian> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 40;
    }

    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 240)
            .add(Attributes.MOVEMENT_SPEED, .27).add(Attributes.FOLLOW_RANGE, 36)
            .add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FRAME, 0);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    public int frame() { return entityData.get(FRAME); }

    private void face(float yaw) {
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    private boolean enraged() { return getHealth() <= getMaxHealth() / 2; }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            int age = -frame() - 1;
            if (isAlive() && age >= 0 && age < SLAM.impact()) {
                for (int i = 0; i < 16; i++) {
                    double angle = (i + (age % 4) * .25) * Math.PI / 8;
                    level().addParticle(ParticleTypes.SNOWFLAKE,
                        getX() + Math.cos(angle) * SLAM.radius(), getY() + .12,
                        getZ() + Math.sin(angle) * SLAM.radius(), 0, .02, 0);
                }
            }
            return;
        }
        bar.setName(getDisplayName());
        bar.setProgress(getHealth() / getMaxHealth());
        bar.setColor(enraged() ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.BLUE);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        boolean enraged = enraged();
        int frame = frame();
        if (frame != 0) {
            face(lockedYaw);
            Strike strike = frame < 0 ? SLAM : SWING;
            int age = Math.abs(frame);
            if (age == strike.impact()) {
                strike.resolve(this, lockedYaw);
                level().broadcastEntityEvent(this, (byte)(frame < 0 ? 71 : 70));
                playSound(frame < 0 ? SoundEvents.GENERIC_EXPLODE : SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, .8f);
            }
            if (age >= strike.duration()) {
                cooldown = enraged ? strike.recovery() / 2 : strike.recovery();
                entityData.set(FRAME, 0);
            } else entityData.set(FRAME, frame + Integer.signum(frame));
            return;
        }
        if (cooldown > 0) cooldown--;
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            getNavigation().stop();
            return;
        }
        getLookControl().setLookAt(target, 30, 25);
        if (distanceToSqr(target) > 2.8 * 2.8 || !hasLineOfSight(target)) {
            if (getNavigation().isDone() || tickCount % 8 == 0)
                getNavigation().moveTo(target, enraged ? 1.28 : 1.05);
            return;
        }
        getNavigation().stop();
        lockedYaw = (float)(Mth.atan2(target.getZ()-getZ(), target.getX()-getX()) * Mth.RAD_TO_DEG) - 90;
        face(lockedYaw);
        if (cooldown == 0) {
            entityData.set(FRAME, slamNext ? -1 : 1);
            playSound(SoundEvents.IRON_GOLEM_REPAIR, .7f, slamNext ? .5f : 1f);
            slamNext = !slamNext;
        }
    }

    @Override public void handleEntityEvent(byte event) {
        if (event != 70 && event != 71) {
            super.handleEntityEvent(event);
            return;
        }
        if (event == 70) {
            var dir = getViewVector(1);
            level().addParticle(ParticleTypes.SWEEP_ATTACK, getX()+dir.x*2, getY()+1.4, getZ()+dir.z*2, 0,0,0);
        } else {
            for (int i=0; i<96; i++) {
                double a = i * Math.PI / 48;
                double x = Math.cos(a), z = Math.sin(a);
                level().addParticle(ParticleTypes.SNOWFLAKE, getX()+x*SLAM.radius(), getY()+.2,
                    getZ()+z*SLAM.radius(), x*.12, .22, z*.12);
            }
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("SlamNext", slamNext);
        tag.putInt("Recovery", frame() == 0 ? cooldown : 20);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        slamNext = tag.getBoolean("SlamNext");
        cooldown = Mth.clamp(tag.getInt("Recovery"), 0, 32);
    }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation HIT = RawAnimation.begin().thenPlay("hurt");
    private static final RawAnimation DIE = RawAnimation.begin().thenPlayAndHold("death");
    private static final RawAnimation CUT = RawAnimation.begin().thenPlayAndHold("swing");
    private static final RawAnimation SMASH = RawAnimation.begin().thenPlayAndHold("slam");

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<FroststoneGuardian>(this, "body", 0, state ->
            state.setAndContinue(isDeadOrDying() ? DIE : frame() > 0 ? CUT : frame() < 0 ? SMASH :
                hurtTime > 0 ? HIT : state.isMoving() ? WALK : IDLE)) {
            @Override protected double adjustTick(double tick) {
                double normal = super.adjustTick(tick);
                // GeckoLib consumes the queued clip only at transition time zero.
                if (getAnimationState() != State.RUNNING || isDeadOrDying() || frame() == 0) return normal;
                return Math.abs(frame()) - 1 + (tick - Math.floor(tick));
            }
        });
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
