package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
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
    private static final RawAnimation SIGNAL = RawAnimation.begin().thenPlay("answer_alarm");
    private static final EntityDataAccessor<Byte> POSTURE=SynchedEntityData.defineId(RiftHound.class,EntityDataSerializers.BYTE);
    private static final RawAnimation STALK=RawAnimation.begin().thenLoop("stalk");
    private static final RawAnimation GATHER=RawAnimation.begin().thenPlayAndHold("gather");
    private static final RawAnimation POUNCE=RawAnimation.begin().thenPlayAndHold("pounce");
    private static final RawAnimation RECOVER=RawAnimation.begin().thenPlayAndHold("recover");
    private static final RawAnimation AIR=RawAnimation.begin().thenLoop("air");
    private int alarmDelay, attackAge;
    private long motionCueReady;
    private LivingEntity attackTarget;
    private long nextHunt, huntStarted;
    private Vec3 huntOrigin;
    private boolean wasMoving;

    @Override protected void defineSynchedData(){
        super.defineSynchedData();
        entityData.define(POSTURE,(byte)0);
    }
    private int posture(){return entityData.get(POSTURE);}
    private void posture(int value){entityData.set(POSTURE,(byte)value);}
    private SoundEvent voice(String cue){
        return ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("riftstrata","rift.rift_hound."+cue));
    }
    private void accent(String cue,float volume){
        SoundEvent sound=voice(cue);
        if(sound!=null)playSound(sound,volume,.96f+.08f*getRandom().nextFloat());
    }
    @Override protected SoundEvent getHurtSound(DamageSource source){return voice("hurt");}
    @Override protected SoundEvent getDeathSound(){return voice("death");}
    @Override protected void playStepSound(BlockPos pos,net.minecraft.world.level.block.state.BlockState state){
        if(!level().isClientSide)accent("claw",.25f);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);
        // Native targets and huntOrigin do not survive a cold entity load. Reserve
        // the same retreat cooldown when saving a live pursuit, without restoring a target.
        tag.putLong("RiftHoundHuntReady",huntOrigin==null ? nextHunt :
                Math.max(nextHunt,level().getGameTime()+600));
    }
    @Override public void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);
        nextHunt=tag.getLong("RiftHoundHuntReady");
    }

    private boolean isolatedPrey(StarDeer deer){
        return deer.isAlive() && deer.level()==level() && distanceToSqr(deer)<=100
             && hasLineOfSight(deer) && deer.separatedFromHerd();
    }
    private void endHunt(){
        if(getTarget() instanceof StarDeer)setTarget(null);
        nextHunt=Math.max(nextHunt,level().getGameTime()+600);
        huntOrigin=null;getNavigation().stop();
    }
    /** Keep vanilla horizontal reach exactly. A committed vertical pounce can already be
     * in physical body contact with the target while their two feet heights differ.
     * Test the actual body intervals, allowing at most a narrow eighth-block gap at
     * a single step or edge. Distant/above/below bodies still cannot be struck. */
    static boolean pounceContact(double dx,double dz,float width,float targetWidth,
                                  double minY,double maxY,double targetMinY,double targetMaxY){
        float reach=width*2;
        return dx*dx+dz*dz<=reach*reach+targetWidth
                && minY<=targetMaxY+.125 && targetMinY<=maxY+.125;
    }
    private boolean inReach(LivingEntity target){
        var body=getBoundingBox();var other=target.getBoundingBox();
        return pounceContact(getX()-target.getX(),getZ()-target.getZ(),getBbWidth(),target.getBbWidth(),
                body.minY,body.maxY,other.minY,other.maxY);
    }
    private void beginAttack(LivingEntity target){
        attackTarget=target;attackAge=0;posture(2);getNavigation().stop();
        accent("close",.64f);
    }
    private void recover(){attackTarget=null;posture(4);attackAge=0;getNavigation().stop();}
    /** Retain vanilla pursuit and range; native damage is committed once after the readable windup. */
    private final class RiftPounceGoal extends MeleeAttackGoal {
        RiftPounceGoal(){super(RiftHound.this,1,false);}
        @Override public void tick(){
            if(posture()>=2){getNavigation().stop();return;}
            super.tick();
            if(getTarget() instanceof StarDeer deer && posture()==1 && tickCount%26==0
                    && distanceToSqr(deer)>16 && distanceToSqr(deer)<81){
                Vec3 toward=deer.position().subtract(position());
                double side=(getUUID().getLeastSignificantBits()&1L)==0L?1:-1;
                Vec3 across=new Vec3(-toward.z,0,toward.x).normalize().scale(side*1.35);
                Vec3 step=position().add(new Vec3(toward.x,0,toward.z).normalize().scale(2)).add(across);
                BlockPos at=BlockPos.containing(step);
                if(level().hasChunkAt(at) && level().getBlockState(at.below()).isFaceSturdy(level(),at.below(),Direction.UP))
                    getNavigation().moveTo(step.x,step.y,step.z,.84);
            }
        }
        @Override protected void checkAndPerformAttack(LivingEntity target,double distanceSquared){
            if(posture()>=2 || distanceSquared>getAttackReachSqr(target)||!hasLineOfSight(target))return;
            if(target instanceof StarDeer deer && !isolatedPrey(deer)){endHunt();return;}
            beginAttack(target);
        }
    }

    private void attackStep(ServerLevel server){
        if(posture()<2)return;
        ++attackAge;
        if(posture()==4){
            if(attackAge>=9){posture(0);attackAge=0;}
            return;
        }
        LivingEntity target=attackTarget;
        if(target==null || target!=getTarget() || !target.isAlive() || !hasLineOfSight(target)
                || distanceToSqr(target)>169 || target instanceof StarDeer deer&&!isolatedPrey(deer)){
            recover();return;
        }
        getNavigation().stop();
        getLookControl().setLookAt(target,30,30);
        if(posture()==2 && attackAge>=8){
            posture(3);attackAge=0;accent("tear",.74f);
            // Vanilla vertical jump only at a supported, loaded approach point; no extra reach.
            Vec3 v=target.position().subtract(position());
            if(v.horizontalDistanceSqr()>.01 && onGround()){
                Vec3 ahead=position().add(new Vec3(v.x,0,v.z).normalize().scale(.65));
                BlockPos foot=BlockPos.containing(ahead);
                if(server.hasChunkAt(foot)&&server.getBlockState(foot.below()).isFaceSturdy(server,foot.below(),Direction.UP))
                    getJumpControl().jump();
            }
        } else if(posture()==3 && attackAge>=3){
            if(inReach(target))doHurtTarget(target);
            if(target instanceof StarDeer)endHunt(); // at most one attempted strike per hunt, no chain killing
            accent("close",.38f);recover();
        }
    }

    public RiftHound(EntityType<? extends RiftHound> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .275)
                .add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.FOLLOW_RANGE, 12);
    }

    static boolean canSpawn(EntityType<RiftHound> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && RiftLifeSpawn.surface(type, level, pos);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new RiftPounceGoal());
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, .72));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !level().isClientSide) accent("bite",.4f);
        return hit;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean applied = super.hurt(source, amount);
        if (!level().isClientSide && applied && isAlive() && posture()>=2 && posture()!=4) recover();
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
                    // Acknowledge only this existing accepted relay, never ordinary aggro or a blocked attempt.
                    ally.triggerAnim("signal", "answer_alarm");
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
        if (!(level() instanceof ServerLevel server))return;
        long now=server.getGameTime();
        // A target can be cleared by vanilla target selection before our own retreat check.
        // Close that pursuit before the staggered search can select prey again.
        if(huntOrigin!=null && !(target instanceof StarDeer)){
            if(target==null)endHunt();
            else{nextHunt=Math.max(nextHunt,now+600);huntOrigin=null;}
        }
        if(target instanceof StarDeer deer && (!isolatedPrey(deer) || huntOrigin==null
                || position().distanceToSqr(huntOrigin)>144 || now-huntStarted>=180)){
            endHunt();target=null;
        }
        if(target==null && posture()<2 && now>=nextHunt && tickCount%40==Math.floorMod(getId(),40)){
            // Local, staggered and optional: native player target selection remains higher priority.
            for(StarDeer deer:server.getEntitiesOfClass(StarDeer.class,getBoundingBox().inflate(10,3,10),this::isolatedPrey)){
                // Every eligible hunter lies within ten blocks of this prey, even
                // when contenders approach from opposite sides of the deer.
                boolean shared=!server.getEntitiesOfClass(RiftHound.class,deer.getBoundingBox().inflate(10),
                        other->other!=this && other.isAlive() && other.getTarget()==deer).isEmpty();
                if(!shared){setTarget(deer);target=deer;huntOrigin=position();huntStarted=now;nextHunt=now+600;break;}
            }
        }
        if (target != null && (distanceToSqr(target) > 169 || !hasLineOfSight(target))) {
            setTarget(null);
            getNavigation().stop();
        }
        attackStep(server);
        if(posture()<2 && posture()!=(getTarget() instanceof StarDeer?1:0))
            posture(getTarget() instanceof StarDeer?1:0);
        boolean moving=getDeltaMovement().horizontalDistanceSqr()>.016;
        if(posture()<2 && wasMoving!=moving && tickCount%4==0 && now>=motionCueReady){
            accent(moving?"tear":"close",.31f);wasMoving=moving;motionCueReady=now+18;
        }
        if(moving && onGround() && tickCount%7==0) {
            // Brief footprints and separated shimmer at actual feet, never block modifications.
            server.sendParticles(ParticleTypes.ASH,getX(),getY()+.04,getZ(),2,.19,.02,.19,.006);
            server.sendParticles(ParticleTypes.PORTAL,getX(),getY()+.44,getZ(),1,.11,.06,.18,.01);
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
            return state.setAndContinue(switch(posture()){
                case 1 -> STALK;
                case 2 -> GATHER;
                case 3 -> POUNCE;
                case 4 -> RECOVER;
                default -> !onGround()?AIR:state.isMoving()?BOUND:IDLE;
            });
        }).triggerableAnim("bite", BITE).receiveTriggeredAnimations());
        // Dedicated ears/hackle bones only: never override movement, attack or death pose.
        controllers.add(new AnimationController<>(this,"signal",0,state ->
            isDeadOrDying() ? software.bernie.geckolib.core.object.PlayState.STOP :
            state.getController().isPlayingTriggeredAnimation()
                ? software.bernie.geckolib.core.object.PlayState.CONTINUE
                : software.bernie.geckolib.core.object.PlayState.STOP)
            .triggerableAnim("answer_alarm", SIGNAL).receiveTriggeredAnimations());
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
