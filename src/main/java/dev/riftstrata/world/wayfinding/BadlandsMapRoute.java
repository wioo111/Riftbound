package dev.riftstrata.world.wayfinding;

import dev.riftstrata.world.badlands.BadlandsAdaptiveApproach;
import dev.riftstrata.world.badlands.BadlandsProductionTown;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/** Positive observations only: the exact authored road, adaptive apron, then actual
 * outside terrain. A missing witness, blocked route or engineered terminus proves no OPEN. */
final class BadlandsMapRoute {
    private BadlandsMapRoute(){}
    // Cardinal route traced through the clear, original southern road tiles (ground y34);
    // the source verifier checks every step through the actual 127-part palette/grid.
    static final String ROAD="WWSSSSWWSSWSWSSWSSWSSWSSWSSWWSSSWSSSSS";
    private static BlockState state(ServerLevel level,BlockPos p){
        if(level.isOutsideBuildHeight(p)||!level.getWorldBorder().isWithinBounds(p))return null;
        var c=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        return c==null?null:c.getBlockState(p);
    }
    private static boolean clear(ServerLevel level,BlockPos p){
        var s=state(level,p);
        return s!=null&&s.getFluidState().isEmpty()&&s.getCollisionShape(EmptyBlockGetter.INSTANCE,p).isEmpty()
                &&!s.is(Blocks.FIRE)&&!s.is(Blocks.SOUL_FIRE)&&!s.is(Blocks.POWDER_SNOW)
                &&!s.is(Blocks.WITHER_ROSE)&&!s.is(Blocks.SWEET_BERRY_BUSH);
    }
    private static boolean walk(ServerLevel level,BlockPos feet){
        var p=feet.below();var s=state(level,p);
        return s!=null&&s.getFluidState().isEmpty()&&!s.is(Blocks.MAGMA_BLOCK)&&!s.is(Blocks.CACTUS)
                &&s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,p)&&clear(level,feet)&&clear(level,feet.above());
    }
    private static boolean witnessed(ServerLevel level,BadlandsProductionTown.Instance town,BlockPos p,Set<Long> checked){
        var q=new ChunkPos(p);
        if(!checked.add(q.toLong()))return true;
        var c=level.getChunkSource().getChunkNow(q.x,q.z);
        return c!=null&&BadlandsProductionTown.loadedInstance(level,c).filter(town::equals).isPresent();
    }
    static boolean open(ServerLevel level,BadlandsProductionTown.Instance town){
        int mode=town.adaptiveApproachMode();
        if(mode!=BadlandsAdaptiveApproach.DRY&&mode!=BadlandsAdaptiveApproach.WATER)return false;
        var chunks=new HashSet<Long>();
        BlockPos local=new BlockPos(91,35,198);
        for(int step=0;step<=ROAD.length();step++){
            BlockPos p=town.world(local);
            if(!witnessed(level,town,p,chunks)||!walk(level,p))return false;
            if(step<ROAD.length())local=ROAD.charAt(step)=='S'?local.south():local.west();
        }
        // Only the typed centerline affects access; guard/facade decoration is irrelevant.
        return apron(level,BadlandsAdaptiveApproach.plan(town),mode,local,town::world,town::world,
                p->witnessed(level,town,p,chunks),Blocks.RED_SANDSTONE,Blocks.RED_SANDSTONE_STAIRS);
    }
    /** Both authored towns use this exact native stair/ladder route profile with different masonry. */
    static boolean apron(ServerLevel level,BadlandsAdaptiveApproach.Plan plan,int mode,BlockPos local,
                         java.util.function.UnaryOperator<BlockPos> world,java.util.function.UnaryOperator<Direction> facingWorld,
                         java.util.function.Predicate<BlockPos> witnesses,Block road,Block stairs){
        if(plan.outside().isEmpty())return false;
        var previous=local;
        for(var node:plan.nodes()){
            var feet=node.feet();var p=world.apply(feet);var delta=feet.subtract(previous);
            if(Math.abs(delta.getX())+Math.abs(delta.getZ())>1||Math.abs(delta.getY())>1
                    ||!witnesses.test(p))return false;
            if(node.kind()==BadlandsAdaptiveApproach.Kind.LADDER){
                var s=state(level,p);var head=state(level,p.above());
                var facing=facingWorld.apply(Direction.WEST);
                if(!rung(s,facing)||!rung(head,facing)||!full(level,p.relative(facing.getOpposite())))return false;
            }else if(node.kind()==BadlandsAdaptiveApproach.Kind.WALK){
                var floor=state(level,p.below());
                if(floor==null||!floor.getFluidState().isEmpty()||!clear(level,p)||!clear(level,p.above()))return false;
                if(delta.getY()!=0){
                    var d=facingWorld.apply(delta.getY()>0?Direction.SOUTH:Direction.NORTH);
                    if(!floor.is(stairs)||floor.getValue(StairBlock.FACING)!=d
                            ||floor.getValue(StairBlock.HALF)!=Half.BOTTOM)return false;
                }else if(!floor.is(road))return false;
            }else return false;
            previous=feet;
        }
        var out=plan.outside().get();var outside=world.apply(out.feet());
        if(out.feet().getX()!=previous.getX()||out.feet().getZ()!=previous.getZ()+1)return false;
        if(mode==BadlandsAdaptiveApproach.DRY)
            return out.kind()==BadlandsAdaptiveApproach.Kind.WALK&&out.feet().getY()==previous.getY()&&walk(level,outside);
        var water=state(level,outside);var head=outside.above();
        return out.kind()==BadlandsAdaptiveApproach.Kind.SWIM&&out.feet().getY()==previous.getY()-1
                &&water!=null&&water.getFluidState().is(FluidTags.WATER)&&water.getFluidState().isSource()
                &&water.getCollisionShape(EmptyBlockGetter.INSTANCE,outside).isEmpty()&&clear(level,head)&&clear(level,head.above());
    }
    private static boolean rung(BlockState s,Direction facing){
        return s!=null&&s.is(Blocks.LADDER)&&s.getValue(LadderBlock.FACING)==facing&&s.getFluidState().isEmpty();
    }
    private static boolean full(ServerLevel l,BlockPos p){
        var s=state(l,p);return s!=null&&s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,p);
    }
}
