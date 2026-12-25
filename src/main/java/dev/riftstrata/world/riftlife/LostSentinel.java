package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.world.ancient.CopperSentinel;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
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

public final class LostSentinel extends Monster implements GeoEntity, CourtBellResponse.Receiver {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("patrol");
    private static final int NORMAL=0, CHECK=1, ALERT=2, WINDUP=3, IMPACT=4, RECOIL=5;
    private static final EntityDataAccessor<Integer> STATE=SynchedEntityData.defineId(LostSentinel.class,EntityDataSerializers.INT);
    private static final RawAnimation CHECK_POSE=RawAnimation.begin().thenPlayAndHold("check");
    private static final RawAnimation ALERT_POSE=RawAnimation.begin().thenLoop("alert");
    private static final RawAnimation LIFT=RawAnimation.begin().thenPlayAndHold("lift");
    private static final RawAnimation HIT=RawAnimation.begin().thenPlayAndHold("hit");
    private static final RawAnimation STAGGER=RawAnimation.begin().thenPlayAndHold("stagger");
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private BlockPos post;
    private int patrolPhase;
    private BlockPos destination;
    private boolean returning;
    private long patrolDeadline, pauseUntil, nextPlan, nextYield, nextStep;
    private long lastBell=Long.MIN_VALUE, alertDue=Long.MAX_VALUE, alertUntil;
    private Vec3 alarmOrigin;
    private Strike strike;
    private boolean alternateStep;

    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(STATE,NORMAL); }

    public boolean isKeepingWatch() {
        int pose=entityData.get(STATE);
        return pose==CHECK || pose==ALERT;
    }

    private SoundEvent sound(String cue) {
        return ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("riftstrata","lost_sentinel."+cue));
    }
    private void cue(String name,float volume) {
        SoundEvent sound=sound(name);
        if (sound!=null && !level().isClientSide) playSound(sound,volume,.95F+random.nextFloat()*.10F);
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return sound("hurt"); }
    @Override protected SoundEvent getDeathSound() { return sound("death"); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        super.playStepSound(pos,state);
        if (!level().isClientSide && level().getGameTime()>=nextStep) {
            nextStep=level().getGameTime()+20;
            alternateStep=!alternateStep;
            cue(alternateStep?"plate":"cloth",alternateStep?.45F:.24F);
        }
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        boolean hit=super.hurt(source,amount);
        if (hit && !level().isClientSide && strike!=null) strike.interrupt();
        return hit;
    }

    public LostSentinel(EntityType<? extends LostSentinel> type, Level level) { super(type,level); }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 27).add(Attributes.MOVEMENT_SPEED, .20)
                .add(Attributes.ARMOR, 3).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.FOLLOW_RANGE, 11);
    }

    static boolean canSpawn(EntityType<LostSentinel> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && RiftLifeSpawn.surface(type,level,pos);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,strike=new Strike());
        targetSelector.addGoal(1,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }

    @Override public void receiveKeeperBell(UUID emitter,Vec3 origin,long eventTime,int delayTicks) {
        if (!(level() instanceof ServerLevel server) || !isAlive() || isNoAi()
                || server.getDifficulty()==Difficulty.PEACEFUL || distanceToSqr(origin)>196
                || eventTime!=server.getGameTime() || eventTime<=lastBell || alertDue!=Long.MAX_VALUE
                || eventTime<alertUntil || delayTicks<0 || delayTicks>42) return;
        lastBell=eventTime; alertDue=eventTime+delayTicks; alarmOrigin=origin;
    }

    private boolean alarmActive(long now) { return now<alertUntil; }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel server) || !isAlive() || isNoAi()) return;
        long now=server.getGameTime();
        if (post==null) post=blockPosition();
        if (now>=alertDue) {
            alertDue=Long.MAX_VALUE; alertUntil=now+100;
            destination=null; returning=true;
            strike.interrupt(); getNavigation().stop();
            entityData.set(STATE,ALERT); cue("alert",.72F);
            server.sendParticles(ParticleTypes.WAX_OFF,getX(),getY()+1.5,getZ(),3,.13,.2,.13,.01);
        }
        if (alarmActive(now)) {
            getNavigation().stop();
            if (alarmOrigin!=null) getLookControl().setLookAt(alarmOrigin.x,alarmOrigin.y,alarmOrigin.z,30,30);
            return;
        }
        if (entityData.get(STATE)==ALERT) {
            alarmOrigin=null; pauseUntil=now+18;
            entityData.set(STATE,CHECK);
        }
        if (getTarget()!=null && !validTarget(getTarget())) {
            setTarget(null); getNavigation().stop(); returning=true; destination=null;
        }
        if (getTarget()!=null || strike.busy()) { destination=null; returning=true; return; }
        if (now<pauseUntil) {
            getNavigation().stop();
            // The observation pose still has real body orientation and local post.
            getLookControl().setLookAt(post.getX()+.5,post.getY()+1,post.getZ()+.5,20,20);
            return;
        }
        if (entityData.get(STATE)==CHECK) entityData.set(STATE,NORMAL);
        if (destination!=null) {
            if (now%8==0 && !safePatrolStop(destination)) { getNavigation().stop(); returning=true; destination=null; }
            else if (getNavigation().isDone() || now>=patrolDeadline) {
                boolean reached=destination.closerToCenterThan(position(),1.15);
                getNavigation().stop(); destination=null;
                returning=returning ? !atSafePost() : !reached;
                pause(now);
            } else {
                if (now>=nextYield && tickCount%12==0) tryYield(server,now);
                return;
            }
        }
        if (now<pauseUntil || now<nextPlan || !getNavigation().isDone()) return;
        nextPlan=now+28;
        if (returning || blockPosition().distSqr(post)>64) {
            returning=true;
            if (atSafePost()) { returning=false; pause(now); }
            else {
                int attempts=0;
                if (returnCandidate(post)) {
                    attempts++;
                    if (follow(post,.8,now)) return;
                }
                // A broken post does not permanently relocate its identity. Reuse the
                // existing one-block arrival tolerance and the existing 28-tick cadence.
                Direction[] sides={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
                int first=(int)Math.floorMod(now/28L,4L);
                for(int i=0;i<4 && attempts<4;i++) {
                    var adjacent=post.relative(sides[(first+i)&3]);
                    if(!returnCandidate(adjacent)) continue;
                    attempts++;
                    if(follow(adjacent,.8,now)) return;
                }
                pause(now);
            }
            return;
        }
        Direction course=Direction.from2DDataValue(patrolPhase++ & 3);
        BlockPos oldStop=post.relative(course,5);
        // Existing ruined paving wins, if the same local cardinal station is accessible.
        // Only nine loaded-state probes, at most four native path attempts. No block writes.
        var candidates=new java.util.ArrayList<BlockPos>(9);
        for (int side:new int[]{0,1,-1}) for(int dy:new int[]{0,1,-1}) {
            var p=oldStop.relative(course.getClockWise(),side).offset(0,dy,0);
            if (safePatrolStop(p) && paved(server,p)) candidates.add(p);
        }
        for (int dy:new int[]{0,1,-1}) {
            BlockPos p=oldStop.offset(0,dy,0);
            if (!candidates.contains(p) && safePatrolStop(p)) candidates.add(p);
        }
        for (int i=0;i<Math.min(4,candidates.size());i++) if (follow(candidates.get(i),.75,now)) return;
        returning=true; pause(now);
    }

    private static boolean paved(ServerLevel server,BlockPos feet) {
        var chunk=server.getChunkSource().getChunkNow(feet.getX()>>4,feet.getZ()>>4);
        if (chunk==null) return false;
        var floor=chunk.getBlockState(feet.below());
        return floor.is(net.minecraft.world.level.block.Blocks.SMOOTH_BASALT)
            || floor.is(net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE_BRICKS)
            || floor.is(net.minecraft.world.level.block.Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS)
            || floor.is(net.minecraft.world.level.block.Blocks.CHISELED_POLISHED_BLACKSTONE);
    }
    private void pause(long now) {
        pauseUntil=now+18;
        entityData.set(STATE,CHECK);
        cue("cloth",.32F);
    }
    private boolean follow(BlockPos feet,double speed,long now) {
        if (!safePatrolStop(feet)) return false;
        var route=getNavigation().createPath(feet,0);
        if (route==null || !route.canReach() || !getNavigation().moveTo(route,speed)) return false;
        destination=feet; patrolDeadline=now+160; return true;
    }

    /** Two local side options only when an actual approaching copper patrol is visible. */
    private void tryYield(ServerLevel server,long now) {
        if (destination==null) return;
        Vec3 heading=Vec3.atBottomCenterOf(destination).subtract(position()).multiply(1,0,1);
        if (heading.lengthSqr()<1) return;
        for (CopperSentinel other:server.getEntitiesOfClass(CopperSentinel.class,getBoundingBox().inflate(2.5,1,2.5),
                x->x.isAlive() && x.isPatrolling() && !x.getNavigation().isDone())) {
            Vec3 toward=other.position().subtract(position()).multiply(1,0,1);
            if (toward.lengthSqr()>6.25 || toward.lengthSqr()<.01 || !hasLineOfSight(other)
                    || heading.normalize().dot(toward.normalize())<.55
                    || heading.normalize().dot(other.getLookAngle().multiply(1,0,1).normalize())>-.45) continue;
            nextYield=now+80;
            Direction side=Direction.getNearest(-heading.z,0,heading.x);
            BlockPos feet=blockPosition();
            returning=true;
            if (follow(feet.relative(side,2),.72,now) || follow(feet.relative(side.getOpposite(),2),.72,now)) return;
            getNavigation().stop();destination=null;pause(now);return;
        }
    }

    private boolean validTarget(LivingEntity target) {
        return target instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator()
            && hasLineOfSight(p) && distanceToSqr(p)<=121
            && (post==null || p.blockPosition().distSqr(post)<=196);
    }

    private final class Strike extends Goal {
        private LivingEntity committed;
        private int windup,recovery,nextPath;
        Strike(){setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK));}
        boolean busy(){return windup>0||recovery>0;}
        @Override public boolean canUse(){return !alarmActive(level().getGameTime()) && validTarget(getTarget());}
        @Override public boolean canContinueToUse(){return !alarmActive(level().getGameTime()) && (busy()||canUse());}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        private boolean reach(LivingEntity target){
            float width=getBbWidth()*2;
            return distanceToSqr(target)<=width*width+target.getBbWidth();
        }
        @Override public void tick(){
            var target=getTarget();
            if (recovery>0){if(--recovery==0)entityData.set(STATE,NORMAL);return;}
            if (windup>0){
                getNavigation().stop();
                if (--windup==0){
                    if (target==committed && validTarget(target) && reach(target)) doHurtTarget(target);
                    cue("strike",.68F); committed=null;recovery=20;entityData.set(STATE,IMPACT);
                }
                return;
            }
            if(!validTarget(target))return;
            getLookControl().setLookAt(target);
            if(reach(target)){
                getNavigation().stop();committed=target;windup=8;entityData.set(STATE,WINDUP);
            }else if(--nextPath<=0){nextPath=10;getNavigation().moveTo(target,.94);}
        }
        void interrupt(){
            if(windup>0){windup=0;committed=null;recovery=20;entityData.set(STATE,RECOIL);}
        }
        @Override public void stop(){windup=recovery=nextPath=0;committed=null;getNavigation().stop();
            if(!alarmActive(level().getGameTime()))entityData.set(STATE,NORMAL);}
    }

    private boolean returnCandidate(BlockPos feet) {
        return level().getWorldBorder().isWithinBounds(feet) && safePatrolStop(feet);
    }
    private boolean atSafePost() {
        var feet=blockPosition();
        return post!=null && feet.getY()==post.getY() && post.distSqr(feet)<=1
                && onGround() && returnCandidate(feet);
    }
    private boolean safePatrolStop(BlockPos feet) {
        if (!(level() instanceof ServerLevel server) || server.isOutsideBuildHeight(feet.below())
                || server.isOutsideBuildHeight(feet.above(2))) return false;
        var chunk=server.getChunkSource().getChunkNow(feet.getX() >> 4, feet.getZ() >> 4);
        if (chunk == null) return false;
        BlockPos below=feet.below();
        var floor=chunk.getBlockState(below);
        // Native support shape reads only local state for ordinary terrain, but
        // the empty view also prevents custom support-state neighbor loads.
        return SentinelPatrolFooting.canStop(true, floor.getBlock().hasDynamicShape(),
            () -> floor.getFluidState().isEmpty() && floor.isFaceSturdy(EmptyBlockGetter.INSTANCE,below,Direction.UP),
            chunk.getBlockState(feet).isAir(), chunk.getBlockState(feet.above()).isAir(),
            chunk.getBlockState(feet.above(2)).isAir());
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (post != null) tag.putLong("PatrolPost",post.asLong());
        tag.putInt("PatrolPhase",patrolPhase & 3);
        tag.putLong("SentinelLastBell",lastBell);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("PatrolPost",Tag.TAG_LONG)) post = BlockPos.of(tag.getLong("PatrolPost"));
        patrolPhase = tag.getInt("PatrolPhase") & 3;
        lastBell=tag.contains("SentinelLastBell")?tag.getLong("SentinelLastBell"):Long.MIN_VALUE;
        alertDue=Long.MAX_VALUE;alertUntil=0;alarmOrigin=null;destination=null;returning=post!=null;
        entityData.set(STATE,NORMAL);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 3, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(3);
            return state.setAndContinue(switch(entityData.get(STATE)){
                case CHECK -> CHECK_POSE;
                case ALERT -> ALERT_POSE;
                case WINDUP -> LIFT;
                case IMPACT -> HIT;
                case RECOIL -> STAGGER;
                default -> state.isMoving()?WALK:IDLE;
            });
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
