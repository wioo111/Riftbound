package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.UUID;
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

public final class CourtGuard extends Monster implements GeoEntity, CourtBellResponse.Receiver {
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(CourtGuard.class,EntityDataSerializers.INT);
    private static final int DORMANT = 3, RISING = 4, KNEELING = 5, STAGGER = 6, WAKE = 48, SINK = 28;
    private static final RawAnimation RECOIL = RawAnimation.begin().thenPlayAndHold("stagger");
    private static final RawAnimation KNEEL = RawAnimation.begin().thenLoop("kneel");
    private static final RawAnimation RISE = RawAnimation.begin().thenPlayAndHold("rise");
    private static final RawAnimation SINK_POSE = RawAnimation.begin().thenPlayAndHold("sink");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("march");
    private static final RawAnimation LIFT = RawAnimation.begin().thenPlayAndHold("lift");
    private static final RawAnimation SLAM = RawAnimation.begin().thenPlayAndHold("slam");
    private static final double CONE = .64;
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private static final int WINDUP = 22, RECOVERY = 32;

    private BlockPos post;
    private long lastBell = Long.MIN_VALUE, wakeDue = Long.MAX_VALUE, quietSince, nextStep;
    private long reactUntil, lastWake;
    private int wakeTicks, sinkTicks;
    private HeavyStrike strike;
    private boolean awake;
    private SoundEvent sound(String cue) {
        return ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("riftstrata", "court_guard." + cue));
    }
    private void cue(String name, float volume) {
        SoundEvent event = sound(name);
        if (event != null && !level().isClientSide) playSound(event,volume,.96F+random.nextFloat()*.08F);
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return sound("hurt"); }
    @Override protected SoundEvent getDeathSound() { return sound("death"); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        super.playStepSound(pos,state);
        if (!level().isClientSide && awake && level().getGameTime() >= nextStep) {
            nextStep=level().getGameTime()+24;
            cue("step",.52F);
        }
    }

    public CourtGuard(EntityType<? extends CourtGuard> type, Level level) { super(type,level); }

    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) { return 2.65F; }
    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 32).add(Attributes.MOVEMENT_SPEED, .185)
                .add(Attributes.ARMOR, 5).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ATTACK_KNOCKBACK,.85)
                .add(Attributes.KNOCKBACK_RESISTANCE,.38).add(Attributes.FOLLOW_RANGE,12);
    }

    static boolean canSpawn(EntityType<CourtGuard> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && RiftLifeSpawn.surface(type,level,pos)
            && level.noCollision(new net.minecraft.world.phys.AABB(pos.getX()+.5-.725,pos.getY(),pos.getZ()+.5-.725,
                pos.getX()+.5+.725,pos.getY()+3,pos.getZ()+.5+.725));
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE,DORMANT);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,strike = new HeavyStrike());
        targetSelector.addGoal(1,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }

    private boolean validPlayer(LivingEntity target) {
        return target instanceof Player player && player.isAlive() && !player.isCreative() && !player.isSpectator()
                && distanceToSqr(player) <= 144 && hasLineOfSight(player)
                && (post == null || player.blockPosition().distSqr(post) <= 196);
    }

    @Override public void receiveKeeperBell(UUID emitter, Vec3 origin, long eventTime, int delayTicks) {
        if (!(level() instanceof ServerLevel server) || !isAlive() || isNoAi() || awake
                || wakeTicks > 0 || wakeDue != Long.MAX_VALUE
                || eventTime <= lastBell || eventTime != server.getGameTime()
                || distanceToSqr(origin) > 196 || delayTicks < 0 || delayTicks > 42
                || server.getDifficulty() == Difficulty.PEACEFUL) return;
        lastBell = eventTime;
        wakeDue = eventTime + delayTicks;
    }

    private void beginWake(long now) {
        if (awake || wakeTicks > 0) return;
        wakeDue = Long.MAX_VALUE;
        wakeTicks = WAKE;
        sinkTicks = 0;
        lastWake = now;
        quietSince = now;
        getNavigation().stop();
        entityData.set(STATE,RISING);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean applied = super.hurt(source,amount);
        if (applied && isAlive() && !level().isClientSide) {
            long now = level().getGameTime();
            quietSince = now;
            reactUntil = now + 20;
            if (wakeTicks == 0 && !awake) beginWake(now);
            if (strike != null) strike.interrupt();
        }
        return applied;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel server) || isNoAi() || !isAlive()) return;
        long now=server.getGameTime();
        if (post == null) post=blockPosition();
        var target=getTarget();
        boolean near=validPlayer(target) && distanceToSqr(target) <= 20.25;
        if (wakeTicks > 0) {
            getNavigation().stop();
            int elapsed=WAKE - --wakeTicks;
            if (elapsed==12) cue("armor_rise",.75F);
            if (elapsed==42) {
                cue("shield_set",.9F);
                server.sendParticles(ParticleTypes.CLOUD,getX(),getY()+.15,getZ(),6,.35,.06,.35,.005);
            }
            if (wakeTicks==0) { awake=true; entityData.set(STATE,0); quietSince=now; }
            return;
        }
        if (!awake) {
            getNavigation().stop();
            if (now >= wakeDue || (wakeDue == Long.MAX_VALUE && near)) beginWake(now);
            else if (sinkTicks>0 && --sinkTicks==0) entityData.set(STATE,DORMANT);
            return;
        }
        if (validPlayer(target)) { quietSince=now; return; }
        if (target!=null) setTarget(null);
        if (blockPosition().distSqr(post)>2.25) {
            if (tickCount%20==0 && getNavigation().isDone() && server.hasChunkAt(post))
                getNavigation().moveTo(post.getX()+.5,post.getY(),post.getZ()+.5,.72);
            return;
        }
        if (now-quietSince>=200 && now-lastWake>=260 && now>=reactUntil) {
            awake=false; sinkTicks=SINK; getNavigation().stop();
            entityData.set(STATE,KNEELING);
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (post != null) tag.putLong("CourtPost",post.asLong());
        tag.putLong("CourtLastBell",lastBell);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        post=tag.contains("CourtPost")?BlockPos.of(tag.getLong("CourtPost")):null;
        lastBell=tag.contains("CourtLastBell")?tag.getLong("CourtLastBell"):Long.MIN_VALUE;
        // Pending cues and attack timing are intentionally ephemeral; never replay a bell on load.
        wakeDue=Long.MAX_VALUE; wakeTicks=sinkTicks=0; awake=false;
        entityData.set(STATE,DORMANT);
    }

    private final class HeavyStrike extends Goal {
        private float yaw;
        private int windup, recovery, nextPath;
        private LivingEntity committed;

        HeavyStrike() { setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK)); }
        @Override public boolean canUse() { return awake && valid(getTarget()); }
        @Override public boolean canContinueToUse() { return awake && (recovery > 0 || windup > 0 || canUse()); }
        @Override public boolean requiresUpdateEveryTick() { return true; }

        private boolean valid(LivingEntity target) {
            return validPlayer(target);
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
                    if (target == committed && valid(committed) && distanceToSqr(committed) <= 7.29 && Math.abs(getY()-committed.getY()) <= 1.6) {
                        Vec3 diff = committed.position().subtract(position()).multiply(1,0,1);
                        Vec3 facing = Vec3.directionFromRotation(0,yaw);
                        if (diff.lengthSqr() < .01 || facing.dot(diff.normalize()) >= CONE) doHurtTarget(committed);
                    }
                    cue("strike", .82F);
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

        private void interrupt() {
            if (windup==0) return;
            windup=0; committed=null; recovery=RECOVERY;
            if (awake) entityData.set(STATE,STAGGER);
        }

        @Override public void stop() {
            windup = recovery = nextPath = 0;
            committed = null;
            getNavigation().stop();
            if (awake) entityData.set(STATE,0);
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 2, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null && (isDeadOrDying() || entityData.get(STATE)!=RISING)) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(2);
            return state.setAndContinue(switch (entityData.get(STATE)) {
                case DORMANT -> KNEEL;
                case RISING -> RISE;
                case KNEELING -> SINK_POSE;
                case STAGGER -> RECOIL;
                case 1 -> LIFT;
                case 2 -> SLAM;
                default -> state.isMoving() ? WALK : IDLE;
            });
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
