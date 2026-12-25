package dev.riftstrata.world.wayfinding;

import dev.riftstrata.world.reshape.*;
import java.util.HashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Actual north sorting/rail doors to the lift and original tunnel. No guessed doorway or remote chunk loads. */
final class MineNetworkRoute {
    static final BlockPos AREA_MARK=new BlockPos(-35,9,-56);
    static final int[][] SORT={{-35,-56},{-35,-46},{-34,-46},{-34,-39},{-35,-39},{-35,-37},{-19,-37},{-19,-27},{8,-27},{8,-31},{9,-31},{9,-32}};
    static final int[][] RAIL={{50,-56},{50,-54},{49,-54},{49,-28},{12,-28},{12,-31},{10,-31}};
    static final int[][] BASE_W={{10,-31},{10,-6},{8,-6},{8,1}},BASE_E={{10,-31},{10,-6},{12,-6},{12,1}};
    static final int[][] SORT_WORK={{-35,-56},{-35,-46},{-34,-46},{-34,-40},{-37,-40}};
    static final int[][] RAIL_WORK={{50,-56},{50,-54},{49,-54},{49,-41},{39,-41},{39,-40},{38,-40}};
    static @Nullable WayfindingTargets.FieldInteraction cue(ServerLevel level,AdaptiveSurfacePiece p,BlockPos door,BlockPos player){
        if(!source(p.nativeFamily(),p.templateId())||!MineNetworkWing.exact(p.mineWings(),p.nativeFamily().equals("mine_complex_w")?0:1))return null;
        boolean west=p.world(AREA_MARK).equals(door);
        if(!west&&!p.world(new BlockPos(50,17,-56)).equals(door))return null;
        var outside=p.world(west?new BlockPos(-35,8,-57):new BlockPos(50,16,-57));
        boolean open=false;for(var approach:p.approaches()){
            if(approach.external()&&approach.start().equals(outside)&&approach.forward()==p.getRotation().rotate(Direction.NORTH)
                    &&WayfindingTargets.adaptiveRouteOpen(level,p,approach)){open=true;break;}
        }
        if(!open)return null;
        var run=new MineNetworkRoute(level,p);int y=west?9:17;
        if(!run.step(west?-35:50,y,-56))return null;
        var gate=new WayfindingTargets.FieldInteraction(west?"mine.sorting_gate":"mine.rail_gate",door);
        if(player.distSqr(door)>36||!run.walk(y,west?SORT_WORK:RAIL_WORK))return gate;
        var work=p.world(west?new BlockPos(-38,9,-40):new BlockPos(37,17,-40));var s=run.read(work);
        if(s==null)return gate;var face=p.getRotation().rotate(Direction.SOUTH);
        if(west){
            var c=run.chunks.get(new ChunkPos(work).toLong());
            if(!s.is(Blocks.BLAST_FURNACE)||s.getValue(AbstractFurnaceBlock.FACING)!=face||c==null
                    ||!(c.getBlockEntity(work) instanceof net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity))return gate;
        }else if(!s.is(Blocks.ANVIL)||s.getValue(AnvilBlock.FACING)!=face)return gate;
        return new WayfindingTargets.FieldInteraction(west?"mine.sorting_furnace":"mine.rail_anvil",work);
    }
    private final ServerLevel level;private final AdaptiveSurfacePiece piece;private final HashMap<Long,LevelChunk> chunks=new HashMap<>();
    private MineNetworkRoute(ServerLevel level,AdaptiveSurfacePiece p){this.level=level;piece=p;}
    static boolean source(String family,String asset){
        return "mine_complex_w".equals(family)&&"riftstrata:ancient/expansion_mine_0".equals(asset)
            ||"mine_complex_e".equals(family)&&"riftstrata:ancient/expansion_mine_1".equals(asset);
    }
    static @Nullable BlockPos mouth(ServerLevel l,AdaptiveSurfacePiece p,SurfaceRoute r){
        if(!source(p.nativeFamily(),p.templateId())||!r.external()||r.forward()!=p.getRotation().rotate(Direction.NORTH))return null;
        boolean west=p.nativeFamily().equals("mine_complex_w");if(!MineNetworkWing.exact(p.mineWings(),west?0:1))return null;
        boolean sorting=r.start().equals(p.world(new BlockPos(-35,8,-57)));
        if(!sorting&&!r.start().equals(p.world(new BlockPos(50,16,-57))))return null;
        int height=sorting?9:17;var run=new MineNetworkRoute(l,p);var route=sorting?SORT:RAIL;
        if(!run.walk(height,route)||!run.ladder(sorting?10:16)||!run.walk(1,west?BASE_W:BASE_E))return null;
        return p.world(new BlockPos(route[0][0],height,route[0][1]));
    }
    private @Nullable BlockState read(BlockPos p){
        if(level.isOutsideBuildHeight(p)||!level.getWorldBorder().isWithinBounds(p))return null;
        var key=ChunkPos.asLong(p.getX()>>4,p.getZ()>>4);var c=chunks.get(key);
        if(c==null){c=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
            if(c==null||!piece.loadedWitness(level,c))return null;chunks.put(key,c);}
        return c.getBlockState(p);
    }
    private boolean air(BlockPos p){var s=read(p);return s!=null&&s.isAir();}
    private boolean step(int x,int y,int z){
        var p=piece.world(new BlockPos(x,y,z));var floor=read(p.below());
        return floor!=null&&(floor.is(Blocks.DEEPSLATE_TILES)||floor.is(Blocks.DEEPSLATE_BRICKS)
                ||floor.is(Blocks.CRACKED_DEEPSLATE_BRICKS)||floor.is(Blocks.COBBLED_DEEPSLATE)
                ||floor.is(Blocks.CHISELED_DEEPSLATE)||floor.is(Blocks.POLISHED_DEEPSLATE))&&air(p)&&air(p.above());
    }
    private boolean walk(int y,int[][] turns){
        int x=turns[0][0],z=turns[0][1];if(!step(x,y,z))return false;
        for(int i=1;i<turns.length;i++){
            int xx=turns[i][0],zz=turns[i][1],dx=Integer.compare(xx,x),dz=Integer.compare(zz,z);
            while(x!=xx||z!=zz){x+=dx;z+=dz;if(!step(x,y,z))return false;}
        }
        return true;
    }
    private boolean ladder(int through){
        var facing=piece.getRotation().rotate(Direction.SOUTH);
        for(int y=1;y<=through;y++){var q=piece.world(new BlockPos(10,y,-32));var s=read(q);var back=read(q.relative(facing.getOpposite()));
            if(s==null||!s.is(Blocks.LADDER)||s.getValue(LadderBlock.FACING)!=facing||!s.getFluidState().isEmpty()
                    ||back==null||!back.is(Blocks.DEEPSLATE_BRICKS))return false;}
        if(through<16)return true;
        var top=piece.world(new BlockPos(10,16,-32));return air(top.above())&&air(top.above(2));
    }
}
