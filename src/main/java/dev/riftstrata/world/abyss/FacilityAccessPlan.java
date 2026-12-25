package dev.riftstrata.world.abyss;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import static dev.riftstrata.world.abyss.MarineAdaptivePiece.Role.*;

/** Finite owned facility extension. Endpoint height is deterministic actual surface, never a terrain veto. */
public final class FacilityAccessPlan {
    private FacilityAccessPlan(){}
    public record Port(BlockPos sill,Direction out,Direction across){
        public BlockPos at(int lane,int d,int y){return sill.atY(y).relative(out,d).relative(across,lane);}
        public BlockPos probe(){return at(0,9,sill.getY());}
    }
    public static boolean facility(MarineAdaptivePiece.Role role){return role==SUPPLY||role==LIGHTHOUSE||role==LIFT;}
    public static List<Port> ports(MarineAdaptivePiece.Role role){return switch(role){
        case SUPPLY->List.of(new Port(new BlockPos(4,1,0),Direction.NORTH,Direction.EAST),new Port(new BlockPos(4,1,10),Direction.SOUTH,Direction.EAST));
        case LIGHTHOUSE->List.of(new Port(new BlockPos(2,1,0),Direction.NORTH,Direction.EAST),new Port(new BlockPos(2,1,6),Direction.SOUTH,Direction.EAST));
        case LIFT->List.of(new Port(new BlockPos(7,9,0),Direction.NORTH,Direction.EAST),new Port(new BlockPos(19,9,12),Direction.EAST,Direction.SOUTH));
        default->List.of();};}
    private static final BlockState STONE=Blocks.DEEPSLATE_BRICKS.defaultBlockState(),FLOOR=Blocks.DEEPSLATE_TILES.defaultBlockState(),AIR=Blocks.AIR.defaultBlockState(),WATER=Blocks.WATER.defaultBlockState(),WET_STONE=Blocks.PRISMARINE_BRICKS.defaultBlockState();
    private static void set(Map<BlockPos,BlockState> cells,Port p,int lane,int d,int y,BlockState s){cells.put(p.at(lane,d,y),s);}
    private static void dryRow(Map<BlockPos,BlockState> cells,Port p,int d,int foot){
        for(int lane=0;lane<=1;lane++){
            set(cells,p,lane,d,foot-1,FLOOR);for(int y=foot;y<=foot+3;y++)set(cells,p,lane,d,y,AIR);set(cells,p,lane,d,foot+4,STONE);
        }
        for(int lane:new int[]{-1,2})for(int y=foot-1;y<=foot+4;y++)set(cells,p,lane,d,y,STONE);
    }
    private static void dry(Map<BlockPos,BlockState> cells,Port p,int end){
        int start=p.sill().getY(),delta=end-start;
        if(Math.abs(delta)<=7){for(int d=1;d<=8;d++)dryRow(cells,p,d,start+Integer.signum(delta)*Math.min(Math.abs(delta),d-1));return;}
        for(int d=1;d<=3;d++)dryRow(cells,p,d,start);
        for(int d=6;d<=8;d++)dryRow(cells,p,d,end);
        int lo=Math.min(start,end),hi=Math.max(start,end);var ladder=Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,p.across());
        // Two adjacent climbing cells face the same continuous lateral backing. Both landings have four-block headroom.
        for(int d=4;d<=5;d++){
            for(int lane=-1;lane<=2;lane++)set(cells,p,lane,d,lo-1,STONE);
            for(int y=lo;y<=hi+3;y++){
                set(cells,p,-1,d,y,STONE);set(cells,p,0,d,y,y<=hi+1?ladder:AIR);set(cells,p,1,d,y,AIR);set(cells,p,2,d,y,STONE);
            }
            for(int lane=-1;lane<=2;lane++)set(cells,p,lane,d,hi+4,STONE);
        }
        for(int d:new int[]{3,6}){int foot=d==3?start:end;for(int y=lo;y<=hi+3;y++)if(y<foot||y>foot+3)for(int lane=0;lane<=1;lane++)set(cells,p,lane,d,y,STONE);}
    }
    private static void wet(Map<BlockPos,BlockState> cells,Port p,int top){
        // Existing wet mouth stays intact. A paired circulation column at d3 rises through the owned cut to real exterior height.
        for(int d=1;d<=4;d++)for(int lane=-1;lane<=3;lane++){
            set(cells,p,lane,d,0,d==3&&lane==0?Blocks.MAGMA_BLOCK.defaultBlockState():d==3&&lane==2?Blocks.SOUL_SAND.defaultBlockState():WET_STONE);
            for(int y=1;y<=3;y++)set(cells,p,lane,d,y,lane==-1||lane==3?WET_STONE:WATER);
            if(d<=2)for(int l=-1;l<=3;l++)set(cells,p,l,d,4,WET_STONE);
        }
        for(int d=3;d<=4;d++)for(int lane=-1;lane<=3;lane++)for(int y=1;y<top;y++){
            BlockState state=lane==-1||lane==3?WET_STONE:WATER;
            if(d==3&&(lane==0||lane==2))state=Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN,lane==0);
            set(cells,p,lane,d,y,state);
        }
        // Keep actual upper entry uncluttered, and distinguish the two bubble directions with native materials.
        for(int lane=0;lane<=2;lane++)for(int d=3;d<=4;d++)for(int y=top;y<=top+1;y++)set(cells,p,lane,d,y,AIR);
        set(cells,p,-1,3,top-1,Blocks.SEA_LANTERN.defaultBlockState());set(cells,p,3,3,top-1,Blocks.SHROOMLIGHT.defaultBlockState());
    }
    private static Map<BlockPos,BlockState> routeCells(MarineAdaptivePiece.Role role,int a,int b){
        if(!facility(role)||Math.abs((long)a)>383||Math.abs((long)b)>383)throw new IllegalArgumentException("facility grade");
        var ports=ports(role);var cells=new LinkedHashMap<BlockPos,BlockState>();
        if(role==SUPPLY){if(a<5||b<5)throw new IllegalArgumentException("wet shaft top");wet(cells,ports.get(0),a);wet(cells,ports.get(1),b);}
        else{dry(cells,ports.get(0),a);dry(cells,ports.get(1),b);}
        if(role==LIGHTHOUSE){
            // Preserve the two other stock doorways with owned threshold, never a claim about unowned natural terrain.
            for(var p:List.of(new Port(new BlockPos(0,1,2),Direction.WEST,Direction.SOUTH),new Port(new BlockPos(6,1,2),Direction.EAST,Direction.SOUTH)))dryRow(cells,p,1,1);
        }
        return Collections.unmodifiableMap(cells);
    }
    public static Map<BlockPos,BlockState> cells(MarineAdaptivePiece.Role role,int a,int b){
        var route=new LinkedHashMap<>(routeCells(role,a,b));
        if(role==LIFT)for(int q:FacilityLiftSealMask.CELLS){
            var p=new BlockPos(q&31,(q>>>5)&31,(q>>>10)-1);
            // The two exact native owned approach portals and their shell take precedence.
            route.putIfAbsent(p,Blocks.GLASS.defaultBlockState());
        }
        return Collections.unmodifiableMap(route);
    }
    public static Set<BlockPos> feet(MarineAdaptivePiece.Role role,int a,int b){return feet(routeCells(role,a,b));}
    public static Set<BlockPos> feet(Map<BlockPos,BlockState> cells){
        var by=new LinkedHashMap<Long,BlockPos>();
        for(var e:cells.entrySet()){
            var p=e.getKey();var s=e.getValue();if(s.isAir()||!s.getFluidState().isEmpty()||s.is(Blocks.LADDER))continue;
            long k=((long)p.getX()<<32)|Integer.toUnsignedLong(p.getZ());var old=by.get(k);if(old==null||p.getY()<old.getY())by.put(k,p);
        }
        return Collections.unmodifiableSet(new LinkedHashSet<>(by.values()));
    }
}
