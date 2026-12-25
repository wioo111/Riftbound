package dev.riftstrata.world.abyss;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Local, nonpersistent shark approach and existing fish movement. Nothing is
 * spawned; each owned native navigation route has a bounded lifetime. */
final class AbyssSharkEcology {
    private record Flee(AbstractFish fish, Path path,long until){}
    private final List<Flee> fled=new ArrayList<>(3);
    private long nextFish;
    static boolean waterLine(ServerLevel level,LivingEntity from,LivingEntity to){
        Vec3 a=from.getBoundingBox().getCenter(),b=to.getBoundingBox().getCenter();
        var ctx=CollisionContext.of(from);
        return BlockGetter.traverseBlocks(a,b,level,(world,at)->{
            if(!world.hasChunkAt(at))return Boolean.FALSE;
            var state=world.getBlockState(at);
            var fluid=state.getFluidState();
            if(!fluid.is(FluidTags.WATER)||state.is(Blocks.BUBBLE_COLUMN))return Boolean.FALSE;
            if(state.getCollisionShape(world,at,ctx).clip(a,b,at)!=null)return Boolean.FALSE;
            double surface=(double)at.getY()+fluid.getHeight(world,at);
            // Actual native liquid level, including the same-column water above it.
            // DDA may visit a grazing cell; only a positive-length segment is new evidence.
            return surface+1.0e-7<at.getY()+1.0 && crossesDry(a,b,at,surface)?Boolean.FALSE:null;
        },world->Boolean.TRUE);
    }
    private static boolean crossesDry(Vec3 a,Vec3 b,BlockPos cell,double surface){
        double enter=0,exit=1;
        for(int axis=0;axis<3;axis++){
            double start=axis==0?a.x:axis==1?a.y:a.z;
            double end=axis==0?b.x:axis==1?b.y:b.z;
            double min=axis==0?cell.getX():axis==1?cell.getY():cell.getZ();
            double delta=end-start;
            if(delta==0){if(start<min||start>min+1)return false;continue;}
            double lo=(min-start)/delta,hi=(min+1-start)/delta;
            enter=Math.max(enter,Math.min(lo,hi));exit=Math.min(exit,Math.max(lo,hi));
            if(exit-enter<=1.0e-9)return false;
        }
        // Maximum within the finite visited-cell interval, including descending rays.
        double dy=b.y-a.y;
        return exit-enter>1.0e-9 && Math.max(a.y+dy*enter,a.y+dy*exit)>surface+1.0e-7;
    }
    void clear(){
        for(Flee f:fled)stop(f);
        fled.clear();
    }
    private static void stop(Flee f){if(f.fish.isAlive()&&f.fish.getNavigation().getPath()==f.path)f.fish.getNavigation().stop();}
    void tick(AbyssStalker shark){
        if(!(shark.level() instanceof ServerLevel level)||!shark.isEcologyThreat()){clear();return;}
        long now=level.getGameTime();
        if(shark.tickCount%5==0){
            var it=fled.iterator();
            while(it.hasNext()){
                Flee f=it.next();
                if(!f.fish.isAlive()||!f.fish.isInWater()||f.fish.level()!=level||shark.distanceToSqr(f.fish)>100
                    ||f.fish.isNoAi()||f.fish.isLeashed()||f.fish.hasCustomName()||f.fish.getTarget()!=null||f.fish.hurtTime>0
                    ||f.fish.getNavigation().getPath()!=f.path||now>=f.until){
                    stop(f);it.remove();
                }
            }
        }
        if(now<nextFish)return;
        nextFish=now+45;
        if(fled.size()>=3)return;
        var fish=new ArrayList<AbstractFish>(16);
        level.getEntities(EntityTypeTest.forClass(AbstractFish.class),shark.getBoundingBox().inflate(7,4,7),
                f->f.isAlive()&&!f.isNoAi()&&f.isInWater()&&!f.isLeashed()&&!f.hasCustomName()
                    &&f.distanceToSqr(shark)<=49&&f.getTarget()==null&&f.hurtTime==0,fish,16);
        fish.sort(Comparator.comparingDouble(shark::distanceToSqr));
        for(var f:fish){
            if(fled.stream().anyMatch(p->p.fish==f)||!waterLine(level,shark,f))continue;
            Vec3 dir=f.position().subtract(shark.position()).normalize();
            if(dir.lengthSqr()<.1)dir=Vec3.directionFromRotation(0,shark.getYRot()+90);
            for(int sign:new int[]{1,-1}){
                Vec3 candidate=f.position().add(dir.scale(4.5)).add(-dir.z*sign*1.2,0,dir.x*sign*1.2);
                BlockPos at=BlockPos.containing(candidate);
                if(!level.hasChunkAt(at)||!level.getFluidState(at).is(FluidTags.WATER)
                        ||level.getBlockState(at).is(Blocks.BUBBLE_COLUMN))continue;
                Path path=f.getNavigation().createPath(at,0);
                if(path==null||!path.canReach()||path.getNodeCount()>16)continue;
                boolean safe=true;
                for(int i=0;i<path.getNodeCount();i++){
                    var node=path.getNode(i);BlockPos p=new BlockPos(node.x,node.y,node.z);
                    if(!level.hasChunkAt(p)||!level.getFluidState(p).is(FluidTags.WATER)){safe=false;break;}
                }
                if(!safe||!f.getNavigation().moveTo(path,1.3))continue;
                fled.add(new Flee(f,path,now+32));break;
            }
            if(fled.size()>=3)break;
        }
    }
}
