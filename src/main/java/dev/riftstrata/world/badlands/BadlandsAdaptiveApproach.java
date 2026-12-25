package dev.riftstrata.world.badlands;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** One owned continuation, or a second on the legal positive native reference side.
 * Exact original three-wide southern seam; steep grades receive a backed ladder instead of an impossible staircase.
 * Mode 3/4 is an owned engineered landing, never proof of an accessible natural outside bank. */
public final class BadlandsAdaptiveApproach {
    public static final int DRY=1,WATER=2,ENGINEERED_EXTENDED=3,ENGINEERED_SHORT=4;
    public enum Kind { WALK, LADDER, SWIM }
    public record Cell(BlockPos local,BlockState state,boolean foundation){}
    public record Node(BlockPos feet,Kind kind){}
    public record Plan(List<Cell> cells,List<Node> nodes,Optional<Node> outside,int lastZ){}
    private static final BlockState FLOOR=Blocks.RED_SANDSTONE.defaultBlockState(),AIR=Blocks.AIR.defaultBlockState();
    private static final BlockState FENCE=Blocks.SPRUCE_FENCE.defaultBlockState();
    private static void put(Map<BlockPos,Cell> cells,int x,int y,int z,BlockState state,boolean base){
        var p=new BlockPos(x,y,z);cells.put(p,new Cell(p,state,base));
    }
    private static void tread(Map<BlockPos,Cell> cells,Set<BlockPos> floors,int x,int y,int z,BlockState s){
        var p=new BlockPos(x,y,z);floors.add(p);put(cells,x,y,z,s,true);
        for(int k=1;k<=3;k++)put(cells,x,y+k,z,AIR,false);
    }
    private static void lane(Map<BlockPos,Cell> cells,Set<BlockPos> floors,int x,int y,int z,BlockState s){
        for(int dx=-1;dx<=1;dx++)tread(cells,floors,x+dx,y,z,s);
    }
    public static Plan plan(int endGrade,int mode,int endX){
        if(mode<1||mode>4||endX<66||endX>77||endGrade< -384||endGrade>384)throw new IllegalArgumentException("invalid approach");
        var cells=new LinkedHashMap<BlockPos,Cell>();var floors=new LinkedHashSet<BlockPos>();var nodes=new ArrayList<Node>();
        final int lastZ=mode==3?254:238,exitZ=lastZ+1;
        // Authored road floor at local z223, x77..79, y34.
        for(int z=224;z<=227;z++){lane(cells,floors,78,34,z,FLOOR);nodes.add(new Node(new BlockPos(78,35,z),Kind.WALK));}
        for(int x=78;x>=endX;x--){
            for(int dz=-1;dz<=1;dz++)tread(cells,floors,x,34,227+dz,FLOOR);
            if(x<78)nodes.add(new Node(new BlockPos(x,35,227),Kind.WALK));
        }
        int delta=endGrade-34;
        if(Math.abs(delta)<=10){
            int previous=34;
            for(int z=228;z<=exitZ;z++){
                int y=34+Integer.signum(delta)*Math.min(Math.abs(delta),Math.max(0,z-228));
                BlockState state=y==previous?FLOOR:Blocks.RED_SANDSTONE_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,delta>0?Direction.SOUTH:Direction.NORTH);
                lane(cells,floors,endX,y,z,state);nodes.add(new Node(new BlockPos(endX,y+1,z),Kind.WALK));previous=y;
            }
        }else{
            // One real vertical shaft with continuous same-column backing, no unsupported rungs.
            lane(cells,floors,endX,34,228,FLOOR);lane(cells,floors,endX,34,229,FLOOR);
            nodes.add(new Node(new BlockPos(endX,35,228),Kind.WALK));nodes.add(new Node(new BlockPos(endX,35,229),Kind.WALK));
            int lo=Math.min(34,endGrade),hi=Math.max(34,endGrade);
            lane(cells,floors,endX,lo,230,FLOOR);
            for(int y=lo+1;y<=hi+2;y++){
                put(cells,endX+1,y,230,FLOOR,false);
                put(cells,endX-1,y,230,FLOOR,false);
                put(cells,endX,y,230,Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.WEST),false);
            }
            for(int y=34+1;;y+=Integer.signum(delta)){
                nodes.add(new Node(new BlockPos(endX,y,230),Kind.LADDER));if(y==endGrade+1)break;
            }
            for(int z=231;z<=exitZ;z++){lane(cells,floors,endX,endGrade,z,FLOOR);nodes.add(new Node(new BlockPos(endX,endGrade+1,z),Kind.WALK));}
        }
        // Guard actual deck edge cells, not a cosmetic floating fence; never occupy reserved travel/head or ladder.
        for(var f:List.copyOf(floors)){
            for(var d:Direction.Plane.HORIZONTAL){
                var adjacent=f.relative(d);
                if(adjacent.getX()<64||adjacent.getX()>79||adjacent.getZ()<224||adjacent.getZ()>exitZ)continue;
                if(floors.stream().anyMatch(s->s.getX()==adjacent.getX()&&s.getZ()==adjacent.getZ()&&Math.abs(s.getY()-adjacent.getY())<=1))continue;
                if(cells.containsKey(adjacent)||cells.containsKey(adjacent.above())||cells.containsKey(adjacent.above(2)))continue;
                put(cells,adjacent.getX(),adjacent.getY(),adjacent.getZ(),FLOOR,true);
                put(cells,adjacent.getX(),adjacent.getY()+1,adjacent.getZ(),FENCE,false);
            }
        }
        // At engineered termination provide a real openable gate, not an assertion of natural approach.
        if(mode==3||mode==4){
            for(int dx=-1;dx<=1;dx++)put(cells,endX+dx,endGrade+1,exitZ,
                dx==0?Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.SOUTH):FENCE,false);
        }
        Optional<Node> outside=mode==DRY?Optional.of(new Node(new BlockPos(endX,endGrade+1,240),Kind.WALK)):
            mode==WATER?Optional.of(new Node(new BlockPos(endX,endGrade,240),Kind.SWIM)):Optional.empty();
        return new Plan(List.copyOf(cells.values()),List.copyOf(nodes),outside,exitZ);
    }
    public static Plan plan(BadlandsProductionTown.Instance i){return plan(i.adaptiveApproachEnd(),i.adaptiveApproachMode(),i.adaptiveApproachEndX());}
    public static boolean fits(BadlandsProductionTown.Instance i,int min,int max){
        if(!i.valid())return false;
        int lo=i.origin().getY()+Math.min(34,i.adaptiveApproachEnd());
        int hi=i.origin().getY()+Math.max(34,i.adaptiveApproachEnd())+3;
        if(lo<=min||hi>=max)return false;
        int last=i.adaptiveApproachMode()==3?255:239;
        for(int x:new int[]{64,79})for(int z:new int[]{224,last}){
            var q=new net.minecraft.world.level.ChunkPos(i.world(new BlockPos(x,34,z)));
            if(Math.abs(q.x-i.root().x)>8||Math.abs(q.z-i.root().z)>8)return false;
        }
        return true;
    }
}
