package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class AshFeatherHunter extends WildMonster {
    private static final int CROUCH=0, OBSERVE=1, DRAW_L=2, DRAW_R=3, RELEASE=4, RETREAT=5, RELEASE_R=6;
    private static final EntityDataAccessor<Integer> POSE=SynchedEntityData.defineId(AshFeatherHunter.class,EntityDataSerializers.INT);
    private static final RawAnimation LOW=RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation STALK=RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation WATCH=RawAnimation.begin().thenPlayAndHold("listen");
    private static final RawAnimation LEFT=RawAnimation.begin().thenPlayAndHold("draw_left");
    private static final RawAnimation RIGHT=RawAnimation.begin().thenPlayAndHold("draw_right");
    private static final RawAnimation SHOT=RawAnimation.begin().thenPlayAndHold("attack");
    private static final RawAnimation SHOT_R=RawAnimation.begin().thenPlayAndHold("attack_right");
    private static final RawAnimation BACK=RawAnimation.begin().thenLoop("retreat");
    private Crossbow crossbow;
    private long reloadUntil, nextFeather;
    public AshFeatherHunter(EntityType<? extends Monster> type, Level level) { super(type, level); }
    static AttributeSupplier.Builder attributes() { return basic(22, .24, 4, 16); }
    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(POSE,CROUCH);}
    @Override protected void registerGoals() {
        commonGoals(true); visibleTargets();
        goalSelector.addGoal(2,crossbow=new Crossbow());
        goalSelector.addGoal(5,new PreyWatch());
    }
    @Override RawAnimation movementAnimation(boolean moving){
        return switch(entityData.get(POSE)){
            case OBSERVE->WATCH;
            case DRAW_L->LEFT;
            case DRAW_R->RIGHT;
            case RELEASE->SHOT;
            case RELEASE_R->SHOT_R;
            case RETREAT->moving?BACK:LOW;
            default->moving?STALK:LOW;
        };
    }
    @Override protected void playStepSound(BlockPos pos,BlockState state){
        super.playStepSound(pos,state);
        if(!level().isClientSide && level().getGameTime()>=nextFeather){
            nextFeather=level().getGameTime()+20;
            cue("feather",.24F);
        }
    }
    @Override public boolean hurt(DamageSource source,float amount){
        boolean applied=super.hurt(source,amount);
        if(applied && !level().isClientSide && crossbow!=null)crossbow.cancelDraw();
        return applied;
    }
    private boolean visible(LivingEntity target){
        return target instanceof Player p && validPlayer(p) && distanceToSqr(p)<=169 && hasLineOfSight(p);
    }

    /** Only a real visible, recently hurt and actually moving animal can turn our head.
     * No attacker/owner is read, and no new attack target is selected.
     */
    private final class PreyWatch extends Goal {
        private Animal prey;
        private long nextCheck,until;
        PreyWatch(){setFlags(EnumSet.of(Flag.LOOK,Flag.MOVE));}
        @Override public boolean canUse(){
            long now=level().getGameTime();
            if(getTarget()!=null || now<nextCheck)return false;
            nextCheck=now+40;
            prey=level().getEntitiesOfClass(Animal.class,getBoundingBox().inflate(6,2,6),
                a->a.isAlive() && distanceToSqr(a)<=36 && a.hurtTime>0
                    && a.getDeltaMovement().horizontalDistanceSqr()>.015 && hasLineOfSight(a))
                .stream().min(java.util.Comparator.comparingDouble(AshFeatherHunter.this::distanceToSqr)).orElse(null);
            return prey!=null;
        }
        @Override public void start(){
            getNavigation().stop(); until=level().getGameTime()+16;
            entityData.set(POSE,OBSERVE);cue("feather",.45F);
        }
        @Override public boolean canContinueToUse(){
            return prey!=null&&prey.isAlive()&&getTarget()==null&&level().getGameTime()<until
                && distanceToSqr(prey)<=36&&hasLineOfSight(prey);
        }
        @Override public void tick(){if(prey!=null)getLookControl().setLookAt(prey,25,25);}
        @Override public void stop(){prey=null;entityData.set(POSE,CROUCH);}
    }

    private final class Crossbow extends Goal {
        private long fireAt, releaseAt, lastSeenAt, nextApproach, peekUntil;
        private int side=1;
        private Player committed;
        private Vec3 lastSeen;
        private boolean soughtCover, soughtPeek;
        Crossbow(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse(){return getTarget() instanceof Player p&&validPlayer(p);}
        @Override public boolean canContinueToUse(){return canUse()||level().getGameTime()<reloadUntil;}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        void cancelDraw(){
            if(fireAt==0)return;
            fireAt=0;committed=null;soughtCover=false;releaseAt=0;peekUntil=0;soughtPeek=false;
            reloadUntil=Math.max(reloadUntil,level().getGameTime()+12);
            entityData.set(POSE,CROUCH);
            getNavigation().stop();
        }
        @Override public void tick(){
            if(!(level() instanceof ServerLevel server))return;
            var target=getTarget();
            long now=server.getGameTime();
            boolean clear=visible(target);
            if(clear){
                lastSeen=target.getEyePosition();lastSeenAt=now;
                getLookControl().setLookAt(target,30,32);
            }
            if(fireAt>0 && (!clear || target!=committed)){
                cancelDraw();
            }
            if(now<reloadUntil){
                if(releaseAt>0 && now-releaseAt<6)return;
                if(!soughtCover && lastSeen!=null){
                    soughtCover=true;
                    if(findCover(server,lastSeen)){entityData.set(POSE,RETREAT);return;}
                }
                if(getNavigation().isDone())entityData.set(POSE,CROUCH);
                return;
            }
            if(!clear){
                // Never follow a hidden player's current coordinates. Only brief, bounded
                // approach to the already visible last point, with native navigation.
                if(target instanceof Player p && validPlayer(p) && distanceToSqr(p)<=256 && hasLineOfSight(p)){
                    lastSeen=p.getEyePosition();lastSeenAt=now;
                    if(now>=nextApproach){nextApproach=now+10;followLoaded(server,p.blockPosition(),.95,16);}
                }else if(lastSeen!=null && now-lastSeenAt<=40 && now>=nextApproach){
                    nextApproach=now+10;
                    BlockPos p=BlockPos.containing(lastSeen.x,lastSeen.y-1.5,lastSeen.z);
                    followLoaded(server,p,.95,16);
                }else if(lastSeen!=null && now-lastSeenAt>40){
                    setTarget(null);getNavigation().stop();lastSeen=null;
                }else if(target!=null&&hasLineOfSight(target)&&now>=nextApproach){
                    nextApproach=now+10;
                    getNavigation().moveTo(target,.95);
                }
                entityData.set(POSE,CROUCH);
                return;
            }
            if (fireAt==0 && !soughtPeek) {
                soughtPeek=true;
                if (findPeek(server,lastSeen)) {peekUntil=now+16;return;}
            }
            if (fireAt==0 && now<peekUntil && !getNavigation().isDone()) return;
            getNavigation().stop();
            if(fireAt==0){
                side=-side;committed=(Player)target;fireAt=now+12;
                entityData.set(POSE,side<0?DRAW_L:DRAW_R);
                cue("draw",.7F);return;
            }
            if(now<fireAt)return;
            if(target!=committed||!visible(target)){cancelDraw();return;}
            // Preserve original projectile and release math; actual vanilla arrow/shield/collision.
            var arrow=new net.minecraft.world.entity.projectile.Arrow(level(),AshFeatherHunter.this);
            Vec3 delta=target.getEyePosition().subtract(arrow.position());
            double flightTicks=Math.min(10,delta.length()/1.8);
            Vec3 lead=target.getDeltaMovement().scale(flightTicks);
            if(lead.lengthSqr()>4)lead=lead.normalize().scale(2);
            delta=delta.add(lead).add(0,delta.horizontalDistance()*.07,0);
            arrow.setBaseDamage(3.25);arrow.setShotFromCrossbow(true);
            arrow.shoot(delta.x,delta.y,delta.z,1.85F,3.5F);
            boolean spawned=server.addFreshEntity(arrow);
            fireAt=0;committed=null;reloadUntil=now+42;releaseAt=now;soughtCover=false;soughtPeek=false;peekUntil=0;
            if(spawned){
                cue("release",.75F);entityData.set(POSE,side<0?RELEASE:RELEASE_R);
                server.sendParticles(ParticleTypes.CLOUD,getX(),getY()+1.1,getZ(),2,.13,.09,.13,.006);
            }else entityData.set(POSE,CROUCH);
        }
        private boolean blockedAt(ServerLevel world,Vec3 observedEye,Vec3 point){
            return loadedLine(world,observedEye,point) && world.clip(new ClipContext(observedEye,point,
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,AshFeatherHunter.this)).getType()==HitResult.Type.BLOCK;
        }
        private boolean findPeek(ServerLevel world,Vec3 observedEye){
            Vec3 tangent=observedEye.subtract(position()).multiply(1,0,1).normalize();
            if(tangent.lengthSqr()<.1)return false;
            tangent=new Vec3(-tangent.z,0,tangent.x);
            // Prefer this firing point if it already borders a real obstruction. Otherwise
            // at most two candidate paths to a nearby visible firing point next to concealment.
            for(int side:new int[]{-1,1}){
                Vec3 nearby=getEyePosition().add(tangent.scale(side));
                if(blockedAt(world,observedEye,nearby))return false;
            }
            int paths=0;
            for(int offset:new int[]{1,-1,2,-2}){
                var at=BlockPos.containing(position().add(tangent.scale(offset)));
                if(!safeFoot(world,at))continue;
                Vec3 eye=Vec3.atBottomCenterOf(at).add(0,getEyeHeight(),0);
                if(!loadedLine(world,observedEye,eye)||blockedAt(world,observedEye,eye))continue;
                Vec3 conceal=eye.add(tangent.scale(Math.signum(offset)));
                if(!blockedAt(world,observedEye,conceal))continue;
                if(++paths>2)return false;
                if(followLoaded(world,at,.72,3))return true;
            }
            return false;
        }
        private boolean findCover(ServerLevel world,Vec3 observedEye){
            Vec3 toward=observedEye.subtract(position()).multiply(1,0,1).normalize();
            if(toward.lengthSqr()<.1)return false;
            Vec3 tangent=new Vec3(-toward.z,0,toward.x);
            int tries=0;
            for(int offset:new int[]{2,-2,3,-3,1,-1}){
                var at=BlockPos.containing(position().add(tangent.scale(offset)).subtract(toward.scale(.6)));
                if(!safeFoot(world,at))continue;
                Vec3 eye=Vec3.atBottomCenterOf(at).add(0,getEyeHeight(),0);
                // Are we actually behind an existing collider relative to the observed point?
                // No foliage or wall creation. Reject endpoints whose ray crosses an unloaded chunk.
                if(!blockedAt(world,observedEye,eye))continue;
                if(++tries>2)return false;
                if(followLoaded(world,at,.82,5))return true;
            }
            return false;
        }
        private boolean safeFoot(ServerLevel world,BlockPos feet){
            var chunk=world.getChunkSource().getChunkNow(feet.getX()>>4,feet.getZ()>>4);
            if(chunk==null||world.isOutsideBuildHeight(feet.below())||world.isOutsideBuildHeight(feet.above()))return false;
            var floor=chunk.getBlockState(feet.below());
            return !floor.getBlock().hasDynamicShape()&&floor.getFluidState().isEmpty()
                && floor.isFaceSturdy(EmptyBlockGetter.INSTANCE,feet.below(),Direction.UP)
                && chunk.getBlockState(feet).isAir()&&chunk.getBlockState(feet.above()).isAir();
        }
        private boolean loadedLine(ServerLevel world,Vec3 a,Vec3 b){
            BlockPos x=BlockPos.containing(a), y=BlockPos.containing(b);
            int minX=Math.min(x.getX(),y.getX())>>4,maxX=Math.max(x.getX(),y.getX())>>4;
            int minZ=Math.min(x.getZ(),y.getZ())>>4,maxZ=Math.max(x.getZ(),y.getZ())>>4;
            if(maxX-minX>2||maxZ-minZ>2)return false;
            for(int i=minX;i<=maxX;i++)for(int j=minZ;j<=maxZ;j++)
                if(world.getChunkSource().getChunkNow(i,j)==null)return false;
            return true;
        }
        private boolean followLoaded(ServerLevel world,BlockPos at,double speed,double range){
            if(!safeFoot(world,at)||!at.closerToCenterThan(position(),range))return false;
            var path=getNavigation().createPath(at,0);
            if(path==null||!path.canReach()||path.getNodeCount()>32)return false;
            for(int i=0;i<path.getNodeCount();i++){
                BlockPos node=path.getNode(i).asBlockPos();
                if(world.getChunkSource().getChunkNow(node.getX()>>4,node.getZ()>>4)==null
                    || !node.closerToCenterThan(position(),range+.5))return false;
            }
            return getNavigation().moveTo(path,speed);
        }
        @Override public void stop(){
            fireAt=0;committed=null;releaseAt=0;lastSeen=null;soughtCover=false;soughtPeek=false;peekUntil=0;
            getNavigation().stop();entityData.set(POSE,CROUCH);
        }
    }
}
