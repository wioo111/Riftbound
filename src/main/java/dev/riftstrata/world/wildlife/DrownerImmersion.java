package dev.riftstrata.world.wildlife;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

/**
 * Local sensory and ecology state for the existing Drowner. No additional
 * scheduler, world state, damage, entity spawning or permanent terrain marks.
 * Integration owns the single Drowner AI and renderer delegation.
 */
final class DrownerImmersion {
    /** Low-priority local water drift; the existing Hunt and Float goals retain
     * authority. The actual motion is integrated and clipped by entity physics. */
    static Goal swimIdleGoal(LongNightBeast.Drowner mob) {
        return new Goal() {
            private BlockPos destination;
            private int ticks;
            { setFlags(EnumSet.of(Flag.MOVE)); }
            @Override public boolean canUse() {
                if(!(mob.level() instanceof ServerLevel world) || !mob.isInWater() || mob.getTarget()!=null
                        || mob.preparing() || mob.recovering() || mob.getRandom().nextInt(40)!=0)return false;
                for(int tries=0;tries<8;tries++) {
                    BlockPos p=mob.blockPosition().offset(mob.getRandom().nextInt(7)-3,mob.getRandom().nextInt(3)-1,mob.getRandom().nextInt(7)-3);
                    if (!world.hasChunkAt(p) || !world.getFluidState(p).is(FluidTags.WATER) || p.equals(mob.blockPosition()))continue;
                    if(!world.noCollision(mob,mob.getBoundingBox().move(Vec3.atBottomCenterOf(p).subtract(mob.position()))))continue;
                    destination=p;return true;
                }
                return false;
            }
            @Override public boolean canContinueToUse() {
                if(!(mob.level() instanceof ServerLevel world) || destination==null || ticks>=35 || !mob.isInWater()
                        || mob.getTarget()!=null || mob.preparing() || mob.recovering() || !world.hasChunkAt(destination))return false;
                return world.getFluidState(destination).is(FluidTags.WATER)
                        && mob.distanceToSqr(Vec3.atBottomCenterOf(destination))>.55;
            }
            @Override public void start(){ticks=0;mob.getNavigation().stop();}
            @Override public void stop(){destination=null;}
            @Override public boolean requiresUpdateEveryTick(){return true;}
            @Override public void tick(){
                if(destination==null)return;ticks++;
                Vec3 aim=Vec3.atBottomCenterOf(destination).subtract(mob.position());
                Vec3 current=mob.getDeltaMovement();
                double h=aim.horizontalDistance();
                if(h<.01)return;
                Vec3 move=new Vec3(aim.x/h*.045,Math.max(-.035,Math.min(.025,aim.y*.035)),aim.z/h*.045);
                BlockPos next=BlockPos.containing(mob.position().add(move));
                if(!mob.level().hasChunkAt(next) || !mob.level().getFluidState(next).is(FluidTags.WATER))return;
                if(!mob.level().noCollision(mob,mob.getBoundingBox().move(move)))return;
                mob.setDeltaMovement(current.x*.65+move.x,Math.max(-.08,Math.min(.08,current.y*.5+move.y)),current.z*.65+move.z);
                mob.getLookControl().setLookAt(destination.getX()+.5,destination.getY()+.5,destination.getZ()+.5,20,15);
            }
        };
    }

    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("swim");
    private static final RawAnimation PEEK = RawAnimation.begin().thenLoop("surface_peek");
    private static final RawAnimation SUBMERGED = RawAnimation.begin().thenLoop("submerged_idle");
    private static final RawAnimation CRAWL = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation LAND_IDLE = RawAnimation.begin().thenLoop("idle");
    private record Flee(AbstractFish fish, Path path, long until) {}
    private final List<Flee> fled = new ArrayList<>(3);
    private boolean observed, wasWet;
    private int wetAfter;
    private long audioAt = Long.MIN_VALUE / 2;
    private long transitionAt = Long.MIN_VALUE / 2;
    private Vec3 lastFoot, lastObserved;

    static boolean waterSurface(LongNightBeast.Drowner mob) {
        if (!mob.isInWater()) return false;
        double water = mob.getFluidHeight(FluidTags.WATER);
        return water >= .30 && water < Math.min(mob.getBbHeight()-.08,1.16);
    }

    static RawAnimation movement(LongNightBeast.Drowner mob, boolean moving) {
        if (!mob.isInWater()) return moving ? CRAWL : LAND_IDLE;
        if (moving) return SWIM;
        return waterSurface(mob) ? PEEK : SUBMERGED;
    }

    /** The same stable visual variants after save/relog; never changes collision. */
    static int variant(LongNightBeast.Drowner mob) {
        return Math.floorMod(mob.getUUID().hashCode(),3);
    }

    /** Model units: align the eyes with actual water height instead of moving the entity. */
    static float peekOffset(LongNightBeast.Drowner mob) {
        if (!waterSurface(mob) || mob.isDeadOrDying()) return 0;
        return (float)Math.max(-15.0,Math.min(0.0,mob.getFluidHeight(FluidTags.WATER)*16.0-18.5));
    }

    void tick(LongNightBeast.Drowner mob) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        if(!mob.isAlive() || mob.isNoAi()){clearFlee();lastObserved=null;observed=false;wetAfter=0;return;}
        long now=level.getGameTime();
        boolean wet=mob.isInWater();
        Vec3 position=mob.position();
        Vec3 motion=lastObserved==null?Vec3.ZERO:position.subtract(lastObserved);
        lastObserved=position;
        double motionSq=motion.horizontalDistanceSqr();
        boolean moving=motionSq>.0025 && motionSq<=1.0;
        if (!observed || motionSq>1.0) {
            observed=true;wasWet=wet;lastFoot=position;
            if(motionSq>1.0){wetAfter=0;clearFlee();}
        }
        if (wet!=wasWet) {
            if(now>=transitionAt && !mob.preparing() && !mob.recovering()) {
                mob.cue(wet?"enter":"leave",.52f);transitionAt=now+8;audioAt=now+12;
            }
            wetAfter=wet?0:100;
            wasWet=wet;
            if (!wet) clearFlee();
        }
        if (!wet && wetAfter>0) wetAfter--;

        // Local transient paths only. End our own path if still current;
        // never cancel a different path belonging to ordinary fish AI.
        if (mob.tickCount%10==0) {
            var it=fled.iterator();
            while(it.hasNext()) {
                var f=it.next();
                if(!wet || now>=f.until() || f.fish().isRemoved() || !f.fish().isInWater() || f.fish().distanceToSqr(mob)>36) {
                    stopOwn(f);it.remove();
                }
            }
        }

        // Environmental signals only originate at real water / real movement.
        // No fake water blocks, decals or traces persisting into another chunk.
        if(wet && mob.tickCount%12==0) {
            BlockPos at=mob.blockPosition();
            BlockPos surface=null;
            for(int dy=0;dy<=2;dy++) {
                BlockPos q=at.above(dy);
                if (!level.hasChunkAt(q) || !level.hasChunkAt(q.above())) break;
                var fluid=level.getFluidState(q);
                if(fluid.is(FluidTags.WATER) && !level.getFluidState(q.above()).is(FluidTags.WATER)) {surface=q;break;}
            }
            if(surface!=null) {
                var fluid=level.getFluidState(surface);
                double y=surface.getY()+fluid.getHeight(level,surface)+.01;
                Vec3 back=motion.multiply(-1,0,-1);
                if(back.horizontalDistanceSqr()<.0001) back=mob.getLookAngle().multiply(-1,0,-1);
                back=back.normalize();
                // Each small ripple particle is emitted with a reverse horizontal
                // velocity (count zero uses exact delta rather than random spread).
                for(int i=0;i<3;i++) {
                    double side=(i-1)*.19;
                    level.sendParticles(ParticleTypes.BUBBLE_POP,mob.getX()+side*back.z,y,mob.getZ()-side*back.x,
                            0,back.x*.12,.015,back.z*.12,1);
                }
                sound(mob,moving?"swim":"reverse",now,.34f,40);
            }
        }
        if(!wet && mob.onGround() && wetAfter>0 && moving && mob.tickCount%8==0 && lastFoot.distanceToSqr(mob.position())>.12) {
            BlockPos floor=mob.blockPosition().below();
            if (level.hasChunkAt(floor) && level.getBlockState(floor).isFaceSturdy(level,floor,net.minecraft.core.Direction.UP)) {
                Vec3 dir=motion.multiply(1,0,1).normalize();
                double side=(mob.tickCount%16==0?.17:-.17);
                double x=mob.getX()-dir.x*.15+dir.z*side,z=mob.getZ()-dir.z*.15-dir.x*side;
                level.sendParticles(ParticleTypes.SPLASH,x,mob.getY()+.04,z,2,.05,.015,.07,.02);
                level.sendParticles(ParticleTypes.FALLING_WATER,x,mob.getY()+.12,z,1,0,0,0,0);
                lastFoot=mob.position();sound(mob,"shore",now,.45f,20);
            }
        }

        // Small fish in water react to an actual close predator. Limited query
        // and maximum three owned native paths every 40 ticks, not each tick.
        if(wet && moving && (mob.tickCount+mob.getId())%40==0 && fled.isEmpty()) {
            var fish=level.getEntitiesOfClass(AbstractFish.class,mob.getBoundingBox().inflate(3.5,1.5,3.5),
                    f->f.isAlive() && f.isInWater() && f.getNavigation().isDone()
                        && f.distanceToSqr(mob)<=12.25 && f.hasLineOfSight(mob));
            fish.sort(Comparator.comparingDouble(f->f.distanceToSqr(mob)));
            for(var f:fish) {
                BlockPos center=f.blockPosition();
                if(!level.hasChunksAt(center.offset(-4,0,-4),center.offset(4,0,4)))continue;
                Vec3 away=f.position().subtract(mob.position()).multiply(1,0,1);
                if(away.horizontalDistanceSqr()<.04) continue;
                away=away.normalize();
                for(int dist=3;dist>=1;dist--) {
                    BlockPos dest=BlockPos.containing(f.position().add(away.scale(dist)));
                    if(!level.hasChunkAt(dest) || !level.getFluidState(dest).is(FluidTags.WATER))continue;
                    Path candidate=f.getNavigation().createPath(dest,0);
                    if(candidate==null || !candidate.canReach() || candidate.getNodeCount()>10)continue;
                    boolean safe=true;
                    for(int n=0;n<candidate.getNodeCount();n++){
                        var node=candidate.getNode(n);BlockPos at=new BlockPos(node.x,node.y,node.z);
                        if(!level.hasChunkAt(at) || !level.getFluidState(at).is(FluidTags.WATER)){safe=false;break;}
                    }
                    if(!safe)continue;
                    if(f.getNavigation().moveTo(candidate,1.15)) {
                        Path path=f.getNavigation().getPath();
                        if(path!=null)fled.add(new Flee(f,path,now+30));
                        break;
                    }
                }
                if(fled.size()>=3)break;
            }
        }
    }
    private void sound(LongNightBeast.Drowner mob,String cue,long now,float volume,int cooldown) {
        if(now<audioAt || mob.preparing() || mob.recovering()) return;
        // Existing alert/action/hurt/death lanes own combat audio at the same ticks.
        mob.cue(cue,volume);audioAt=now+cooldown;
    }
    void clearFlee(){for(var f:fled)stopOwn(f);fled.clear();}
    private void stopOwn(Flee f){
        if(!f.fish().isRemoved() && f.fish().getNavigation().getPath()==f.path())
            f.fish().getNavigation().stop();
    }
}
