package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import java.util.function.BiConsumer;
import dev.riftstrata.world.stealth.InvestigateSoundGoal;
import dev.riftstrata.world.stealth.SoundMemory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class BoneStitcher extends WildMonster {
    private static final RawAnimation CROUCH = RawAnimation.begin().thenLoop("crouch");
    private static final EntityDataAccessor<Integer> POSTURE=SynchedEntityData.defineId(BoneStitcher.class,EntityDataSerializers.INT);
    private static final RawAnimation OFFSET=RawAnimation.begin().thenPlayAndHold("weight_shift");
    private static final RawAnimation LEAP=RawAnimation.begin().thenLoop("pounce");
    private static final RawAnimation STUMBLE=RawAnimation.begin().thenPlayAndHold("stumble");
    private static final RawAnimation DEATH_ALT=RawAnimation.begin().thenPlayAndHold("death_alt");
    @Override RawAnimation deathAnimation(){
        return isDeadOrDying()&&(getUUID().getLeastSignificantBits()&1L)!=0?DEATH_ALT:super.deathAnimation();
    }
    private long staggerUntil, nextStep;
    private Leap leap;

    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(POSTURE,0);}
    private int posture(){return entityData.get(POSTURE);}
    private void posture(int phase){entityData.set(POSTURE,phase);}
    /** Dog owns its escape goal. This signal never changes the dog, its target, or its inventory. */
    public boolean threatensCorpseDog(CorpseDog dog){
        return isAlive()&&!isRemoved()&&!isNoAi()&&dog.isAlive()&&dog.level()==level()
                && !level().isClientSide&&distanceToSqr(dog)<=36&&hasLineOfSight(dog);
    }
    @Override protected void playStepSound(BlockPos pos,BlockState floor){
        if(level() instanceof ServerLevel server&&server.getGameTime()>=nextStep){
            nextStep=server.getGameTime()+9+Math.floorMod(tickCount+getId(),5);
            cue("action",.34F);
        }
    }
    private void scatter(){
        if(level() instanceof ServerLevel server){
            // Visual fragments only; no bones are created as items or taken from actual bone piles.
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.BONE_BLOCK.defaultBlockState()),
                    getX(),getY()+.12,getZ(),3,.2,.07,.2,.02);
        }
    }
    private void stumble(){
        staggerUntil=level().getGameTime()+12;nextStep=level().getGameTime()+14;posture(3);
        getNavigation().stop();
        Vec3 motion=getDeltaMovement();setDeltaMovement(motion.x*.45,motion.y,motion.z*.45);
        cue("action",.69F);scatter();
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        if(posture()==3&&level().getGameTime()>=staggerUntil)posture(0);
    }
    @Override public boolean hurt(DamageSource source,float damage){
        boolean hit=super.hurt(source,damage);
        if(hit&&isAlive()&&!level().isClientSide&&leap!=null&&posture()==1)leap.interrupt();
        return hit;
    }
    @Override RawAnimation movementAnimation(boolean moving){
        return switch(posture()){case 1->OFFSET;case 2->LEAP;case 3->STUMBLE;default->super.movementAnimation(moving);};
    }
    @Override public net.minecraft.world.phys.AABB getBoundingBoxForCulling(){
        return super.getBoundingBoxForCulling().inflate(1.15,.75,1.15);
    }
    public BoneStitcher(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(21, .24, 7, 9); }
    @Override protected void registerGoals() { commonGoals(false); visibleTargets(); leap=new Leap();goalSelector.addGoal(2,leap);goalSelector.addGoal(6,new BonePatrol()); }
    @Override RawAnimation resting() { return CROUCH; }
    private final class Leap extends Goal {
        private long ready, spring;
        private Vec3 locked;
        private boolean airborne;
        private LivingEntity lockedVictim;
        void interrupt(){
            locked=null;lockedVictim=null;airborne=false;
            ready=Math.max(ready,level().getGameTime()+43);stumble();
        }
        Leap() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity victim = getTarget();
            long now = level().getGameTime();
            if (victim == null) return;
            if(posture()==3&&now<staggerUntil){getNavigation().stop();return;}
            if (airborne) {
                if(victim==lockedVictim && distanceToSqr(victim)<2.1 && hasLineOfSight(victim)) {
                    if(doHurtTarget(victim)){posture(0);scatter();}
                    else stumble();
                    airborne=false;lockedVictim=null;
                } else if(now>=spring+12||(onGround()&&now>spring+2)){
                    airborne=false;lockedVictim=null;stumble();
                }
                return;
            }
            if(locked!=null && (victim!=lockedVictim||!hasLineOfSight(victim))){interrupt();return;}
            if (locked != null && now >= spring) {
                Vec3 move = locked.subtract(position()).multiply(1, 0, 1).normalize().scale(.65);
                if(!level().hasChunkAt(BlockPos.containing(position().add(move)))){interrupt();return;}
                setDeltaMovement(move.x, .28, move.z); hasImpulse = true;
                locked = null; airborne = true; ready = now + 43;posture(2);
                return;
            }
            if (locked == null && now >= ready && distanceToSqr(victim) < 26 && hasLineOfSight(victim) && onGround()) {
                getNavigation().stop();
                locked = victim.position();lockedVictim=victim;
                spring = now + 13;posture(1);
                cue("alert", .81F);
            } else if (locked == null && (tickCount + getId()) % 10 == 0) getNavigation().moveTo(victim, .86);
            getLookControl().setLookAt(victim, 32, 35);
        }
        @Override public void stop() {
            if(locked!=null||airborne)interrupt();
            locked=null;lockedVictim=null;airborne=false;getNavigation().stop();
        }
    }

    /** Only real existing bone objects/blocks are local den anchors; no scavenging or block mutation. */
    private final class BonePatrol extends Goal{
        private long next, deadline;
        private ItemEntity dropped;
        private BlockPos bone;
        private Path route;
        BonePatrol(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean calm(){return getTarget()==null&&posture()==0&&onGround();}
        private boolean boneAt(BlockPos p){return p!=null&&level().hasChunkAt(p)&&level().getBlockState(p).is(Blocks.BONE_BLOCK);}
        private boolean chooseRoute(BlockPos place){
            Direction[] cards={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
            int turn=Math.floorMod((int)(level().getGameTime()/80)+getId(),4);
            for(int i=0;i<8;i++){
                BlockPos stand=place.relative(cards[(i+turn)&3]).above(i/4);
                if(stand.distSqr(blockPosition())<.25)continue;
                if(!level().hasChunkAt(stand)||!level().getBlockState(stand).isAir()
                        ||!level().getBlockState(stand.above()).isAir()
                        ||!level().getBlockState(stand.below()).isFaceSturdy(level(),stand.below(),Direction.UP))continue;
                Path candidate=getNavigation().createPath(stand,0);
                if(candidate==null||!candidate.canReach()||candidate.getNodeCount()>18)continue;
                boolean loaded=true;
                for(int n=0;n<candidate.getNodeCount();n++)if(!level().hasChunkAt(candidate.getNode(n).asBlockPos())){loaded=false;break;}
                if(loaded){route=candidate;return true;}
            }
            return false;
        }
        @Override public boolean canUse(){
            long now=level().getGameTime();
            if(now<next||!calm())return false;
            next=now+80+Math.floorMod(getId(),25);bone=null;dropped=null;route=null;
            // Known local drops are never consumed. Only two bone blocks in the bounded nearby volume count as a den.
            for(ItemEntity item:level().getEntitiesOfClass(ItemEntity.class,getBoundingBox().inflate(5,2,5),
                    i->i.isAlive()&&i.getItem().is(Items.BONE))){
                if(chooseRoute(item.blockPosition())){dropped=item;return true;}
            }
            BlockPos center=blockPosition(),near=null;
            int found=0;double closest=Double.MAX_VALUE;
            for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++)for(int dy=-1;dy<=1;dy++){
                BlockPos p=center.offset(dx,dy,dz);
                if(boneAt(p)){
                    found++;
                    double dist=p.distSqr(center);
                    if(dist<closest){closest=dist;near=p;}
                }
            }
            if(found>=2&&chooseRoute(near)){bone=near;return true;}
            return false;
        }
        private boolean present(){return dropped!=null?dropped.isAlive()&&dropped.getItem().is(Items.BONE)
                &&distanceToSqr(dropped)<=64:boneAt(bone);}
        @Override public void start(){deadline=level().getGameTime()+70;getNavigation().moveTo(route,.62);}
        @Override public boolean canContinueToUse(){return calm()&&level().getGameTime()<deadline&&present();}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void tick(){
            Vec3 target=dropped!=null?dropped.position():Vec3.atCenterOf(bone);
            getLookControl().setLookAt(target.x,target.y,target.z,20,25);
            if(getNavigation().isDone())deadline=Math.min(deadline,level().getGameTime()+12);
        }
        @Override public void stop(){getNavigation().stop();dropped=null;bone=null;route=null;}
    }

    @Override public void registerControllers(software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar c){
        var controller=new software.bernie.geckolib.core.animation.AnimationController<WildMonster>(this,"body",2,state->{
            RawAnimation death=deathAnimation();
            if(death!=null){state.getController().transitionLength(0);return state.setAndContinue(death);}
            if(posture()!=0){state.getController().transitionLength(0);return state.setAndContinue(movementAnimation(state.isMoving()));}
            state.getController().transitionLength(2);
            if(state.getController().isPlayingTriggeredAnimation())return software.bernie.geckolib.core.object.PlayState.CONTINUE;
            return state.setAndContinue(movementAnimation(state.isMoving()));
        }).receiveTriggeredAnimations();
        for(String name:new String[]{"attack","hurt","listen","action"})
            controller.triggerableAnim(name,RawAnimation.begin().thenPlay(name));
        c.add(controller);
    }
}
