package dev.riftstrata.world.wildlife;

import dev.riftstrata.encounter.BloodNight;
import dev.riftstrata.world.longnight.LongNightVillages;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

/** Dedicated local rest and woodland story state. Nothing persists outside this Hag. */
final class NightHagImmersion {
    private static final RawAnimation SIT=RawAnimation.begin().thenLoop("sit");
    private static final RawAnimation RISE=RawAnimation.begin().thenPlayAndHold("rise");
    private static final RawAnimation WALK=RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation IDLE=RawAnimation.begin().thenLoop("idle");
    private long nextSit, nextHum, nextBasket, nextAvoid;
    private boolean wasPreparing;
    private BlockPos tree;
    private long traceUntil;

    static int variant(LongNightBeast.Hag mob){return Math.floorMod(mob.getUUID().hashCode(),3);}
    static RawAnimation movement(LongNightBeast.Hag mob,boolean walking){
        return mob.immersionPose()==1?SIT:mob.immersionPose()==2?RISE:walking?WALK:IDLE;
    }

    private static boolean floor(ServerLevel level,BlockPos p) {
        return level.hasChunkAt(p) && level.getBlockState(p).getCollisionShape(level,p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level,p.above()).isEmpty()
                && level.getFluidState(p).isEmpty() && level.getFluidState(p.above()).isEmpty()
                && level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP);
    }
    private static BlockPos nearbyTree(ServerLevel level, BlockPos pos){
        for(int radius=1;radius<=4;radius++) for(int x=-radius;x<=radius;x++) for(int z=-radius;z<=radius;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=radius)continue;
            BlockPos p=pos.offset(x,0,z);
            if(level.hasChunkAt(p) && (level.getBlockState(p).is(BlockTags.LOGS)
                        || level.getBlockState(p.above()).is(BlockTags.LOGS)))return p;
        }
        return null;
    }
    /** Retain prior village habitat, and admit loaded wooded ruined-house edges only.
     * No locate operation, generation or unconditional map scanning. */
    static boolean woodedRuin(ServerLevel level,BlockPos pos) {
        if (!level.hasChunkAt(pos) || nearbyTree(level,pos)==null)return false;
        if(LongNightVillages.isLostVillage(level,pos) || LongNightVillages.isCursedVillage(level,pos))return true;
        // On a real loaded hut edge: old timber/stone next to an actual cobweb or broken window.
        int wood=0, wall=0; boolean decay=false;
        for(int x=-5;x<=5;x+=2) for(int z=-5;z<=5;z+=2) {
            BlockPos p=pos.offset(x,0,z);
            if(!level.hasChunkAt(p))continue;
            var a=level.getBlockState(p);var b=level.getBlockState(p.above());
            if(a.is(BlockTags.PLANKS)||b.is(BlockTags.PLANKS))wood++;
            if(a.is(Blocks.MOSSY_COBBLESTONE)||b.is(Blocks.MOSSY_COBBLESTONE))wall++;
            if(a.is(Blocks.COBWEB)||b.is(Blocks.COBWEB))decay=true;
        }
        return wood>=2 && wall>=1 && decay;
    }

    private boolean needsRise(LongNightBeast.Hag mob){
        if(mob.isInWater() || mob.isOnFire() || mob.hurtTime>0 || mob.preparing() || BloodNight.isEventSpawn(mob))return true;
        for(Player p:mob.level().players()){
            if(mob.validPlayer(p) && mob.distanceToSqr(p)<100) return true;
        }
        return mob.getTarget()!=null && mob.distanceToSqr(mob.getTarget())<100;
    }
    Goal sitGoal(LongNightBeast.Hag mob){
        return new Goal(){
            private Path route;
            private BlockPos seat;
            private long riseUntil, restUntil, routeUntil;
            private int seatCursor;
            {setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
            @Override public boolean canUse(){
                if(!(mob.level() instanceof ServerLevel level) || needsRise(mob) || mob.recovering()
                        || !mob.onGround() || level.getGameTime()<nextSit || !level.isNight())return false;
                nextSit=level.getGameTime()+80;
                // A real nearby trunk can have no safe seat. Keep the same
                // four-block loaded search, filtering footing before path work.
                // Spread at most four attempts across distinct trunks first.
                tree=null;seat=null;route=null;
                var candidates=new java.util.ArrayList<java.util.List<BlockPos>>();
                var trunks=new java.util.ArrayList<BlockPos>();
                BlockPos origin=mob.blockPosition();
                for(int radius=1;radius<=4;radius++) for(int x=-radius;x<=radius;x++) for(int z=-radius;z<=radius;z++){
                    if(Math.max(Math.abs(x),Math.abs(z))!=radius)continue;
                    BlockPos trunk=origin.offset(x,0,z);
                    if(!level.hasChunkAt(trunk)||!(level.getBlockState(trunk).is(BlockTags.LOGS)
                            ||level.getBlockState(trunk.above()).is(BlockTags.LOGS)))continue;
                    var seats=new java.util.ArrayList<BlockPos>(4);
                    for(Direction dir:Direction.Plane.HORIZONTAL){
                        BlockPos p=trunk.relative(dir);
                        if(!floor(level,p))continue;
                        if(mob.distanceToSqr(Vec3.atBottomCenterOf(p))<=.7){
                            tree=trunk;seat=p;seatCursor=0;return true;
                        }
                        seats.add(p);
                    }
                    if(!seats.isEmpty()){trunks.add(trunk);candidates.add(seats);}
                }
                var ordered=new java.util.LinkedHashMap<BlockPos,BlockPos>();
                for(int round=0;round<4;round++)for(int index=0;index<candidates.size();index++){
                    var seats=candidates.get(index);
                    if(round<seats.size())ordered.putIfAbsent(seats.get(round),trunks.get(index));
                }
                if(ordered.isEmpty()){seatCursor=0;return false;}
                var entries=new java.util.ArrayList<>(ordered.entrySet());
                int start=Math.floorMod(seatCursor,entries.size());
                int attempts=Math.min(4,entries.size());
                for(int i=0;i<attempts;i++){
                    var choice=entries.get((start+i)%entries.size());
                    BlockPos p=choice.getKey();
                    // Vanilla PathNavigationRegion uses getChunkNow, and
                    // every realized path node must still be loaded.
                    Path path=mob.getNavigation().createPath(p,0);
                    if(path==null || !path.canReach() || path.getNodeCount()>16)continue;
                    boolean loaded=true;
                    for(int j=0;j<path.getNodeCount();j++){
                        var n=path.getNode(j); if(!level.hasChunkAt(new BlockPos(n.x,n.y,n.z))){loaded=false;break;}
                    }
                    if(loaded){tree=choice.getValue();seat=p;route=path;seatCursor=0;return true;}
                }
                // Failed scans advance through every distinct seat over time.
                seatCursor=(start+attempts)%entries.size();
                return false;
            }
            @Override public boolean canContinueToUse(){
                if(!mob.isAlive() || seat==null || mob.isInWater() || mob.isOnFire()
                        || !(mob.level() instanceof ServerLevel level) || !floor(level,seat))return false;
                // A seat invalidated by a real fall, push or broken support cannot
                // keep the body in the sitting pose for the old rest timer.
                return mob.immersionPose()==0 || mob.onGround() &&
                        mob.distanceToSqr(Vec3.atBottomCenterOf(seat))<=.8;
            }
            @Override public boolean requiresUpdateEveryTick(){return true;}
            @Override public void start(){
                long now=mob.level().getGameTime();riseUntil=0;restUntil=0;routeUntil=now+80;
                if(route!=null)mob.getNavigation().moveTo(route,.74);
                else sit(now);
            }
            private void sit(long now){
                mob.getNavigation().stop();mob.setImmersionPose(1);restUntil=now+160+mob.getRandom().nextInt(120);
                // Face tree: the player sees the bowed back, rather than a frontal idle.
                Vec3 direction=Vec3.atCenterOf(tree).subtract(mob.position());
                float yaw=(float)(Math.atan2(direction.z,direction.x)*180/Math.PI)-90;
                mob.setYRot(yaw);mob.yBodyRot=yaw;mob.setYHeadRot(yaw);
                mob.getLookControl().setLookAt(tree.getX()+.5,tree.getY()+.8,tree.getZ()+.5,40,25);
                if(mob.level() instanceof ServerLevel l){
                    for(Direction side:Direction.Plane.HORIZONTAL){
                        BlockPos p=seat.relative(side);
                        if(!p.equals(tree) && floor(l,p)){
                            mob.setImmersionBasket(java.util.Optional.of(p));traceUntil=now+300;break;
                        }
                    }
                }
            }
            private void rise(long now){
                if(riseUntil!=0)return;
                mob.getNavigation().stop();mob.setImmersionPose(2);mob.cue("basket",.52f);riseUntil=now+18;
            }
            @Override public void tick(){
                long now=mob.level().getGameTime();
                if(riseUntil!=0){
                    if(now>=riseUntil){seat=null;mob.setImmersionPose(0);}
                    return;
                }
                if(needsRise(mob)||!mob.level().isNight()||!(mob.level() instanceof ServerLevel level)
                        || !level.hasChunkAt(tree) || !(level.getBlockState(tree).is(BlockTags.LOGS)
                        || level.getBlockState(tree.above()).is(BlockTags.LOGS))){
                    if(mob.immersionPose()==1)rise(now);else seat=null;
                    return;
                }
                if(mob.immersionPose()==1){
                    if(!floor(level,seat)||!mob.onGround()||mob.distanceToSqr(Vec3.atBottomCenterOf(seat))>.8){
                        mob.setImmersionPose(0);seat=null;mob.getNavigation().stop();return;
                    }
                    if(now>=restUntil)rise(now);
                    else if(now>=nextHum){mob.cue("hum",.52f);nextHum=now+65+mob.getRandom().nextInt(50);}
                    return;
                }
                if(mob.distanceToSqr(Vec3.atBottomCenterOf(seat))<=.6)sit(now);
                else if(now>=routeUntil || mob.getNavigation().isDone())seat=null;
            }
            @Override public void stop(){
                mob.getNavigation().stop();mob.setImmersionPose(0);seat=null;tree=null;route=null;
                nextSit=mob.level().getGameTime()+140;
            }
        };
    }

    void beginWindup(){wasPreparing=true;}
    void windup(LongNightBeast.Hag mob){
        // Short 2-tick consonant pulses; no client loop or long queued cast sound.
        if(mob.tickCount%5==0)mob.cue("curse",.66f);
        wasPreparing=true;
    }
    void tick(LongNightBeast.Hag mob){
        if(!(mob.level() instanceof ServerLevel level)||!mob.isAlive()||mob.isNoAi())return;
        long now=level.getGameTime();
        if(wasPreparing && !mob.preparing()){
            mob.stopTriggeredAnimation("body","listen");wasPreparing=false;
        }
        if(mob.immersionBasket().isPresent()){
            BlockPos b=mob.immersionBasket().get();
            if(now>=traceUntil || !level.hasChunkAt(b)||!floor(level,b)||mob.distanceToSqr(Vec3.atBottomCenterOf(b))>144)
                mob.setImmersionBasket(java.util.Optional.empty());
        }
        if(mob.getDeltaMovement().horizontalDistanceSqr()>.003 && now>=nextBasket && !mob.preparing()){
            nextBasket=now+25;mob.cue("basket",.27f);
        }
        if(now<nextAvoid)return;
        nextAvoid=now+100;
        if(BloodNight.isEventSpawn(mob)||mob.immersionPose()!=0||!mob.onGround())return;
        int count=0;
        for(Villager v:level.getEntitiesOfClass(Villager.class,mob.getBoundingBox().inflate(6,2,6),
                v->v.isAlive()&&!v.isSleeping()&&!v.isTrading()&&v.onGround()&&v.distanceToSqr(mob)<36&&v.hasLineOfSight(mob))){
            var brain=v.getBrain();
            if(level.getRaidAt(v.blockPosition())!=null||(!brain.isActive(Activity.IDLE)&&!brain.isActive(Activity.MEET))
                    || brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)||brain.hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE)
                    || brain.hasMemoryValue(MemoryModuleType.HURT_BY)||brain.hasMemoryValue(MemoryModuleType.HURT_BY_ENTITY))continue;
            Vec3 away=v.position().subtract(mob.position()).multiply(1,0,1).normalize();
            for(int i=5;i>=3;i--){
                BlockPos p=BlockPos.containing(v.position().add(away.scale(i)));
                if(!floor(level,p))continue;
                var path=v.getNavigation().createPath(p,0);
                if(path==null||!path.canReach()||path.getNodeCount()>14)continue;
                boolean safe=true;
                for(int n=0;n<path.getNodeCount();n++){var node=path.getNode(n);
                    if(!level.hasChunkAt(new BlockPos(node.x,node.y,node.z))){safe=false;break;}}
                if(!safe)continue;
                brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,new WalkTarget(p,.62f,1),45);
                count++;break;
            }
            if(count>=3)break;
        }
    }
}
