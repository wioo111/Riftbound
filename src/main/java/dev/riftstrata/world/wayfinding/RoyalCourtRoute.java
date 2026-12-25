package dev.riftstrata.world.wayfinding;

import dev.riftstrata.world.reshape.AdaptiveSurfacePiece;
import dev.riftstrata.world.reshape.RoyalCourtWing;
import dev.riftstrata.world.reshape.SurfaceRoute;
import dev.riftstrata.world.reshape.WaystationChild;
import java.util.HashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.chunk.LevelChunk;

/** Four real court thresholds, continued through their distinct halls to the original railway and shaft. */
final class RoyalCourtRoute {
    static final BlockPos AREA_MARK=new BlockPos(12,32,-52);
    static final int[][] NORTH={{12,32,-52},{12,32,0}};
    static final int[][] WEST={{-50,32,-57},{-50,32,-40},{-30,32,-40},{-30,32,-33},{12,32,-33},{12,32,0}};
    static final int[][] EAST={{72,32,-58},{71,32,-58},{71,32,-33},{12,32,-33},{12,32,0}};
    static final int[][] SOUTH={{12,17,91},{12,17,89},{19,17,89},{19,17,64},{12,17,64},{12,27,54},{12,27,14}};
    private final ServerLevel level;private final AdaptiveSurfacePiece piece;
    private final HashMap<Long,LevelChunk> chunks=new HashMap<>();
    private RoyalCourtRoute(ServerLevel l,AdaptiveSurfacePiece p){level=l;piece=p;}
    static boolean source(String family,String template){return "waystation_court".equals(family)&&"riftstrata:ancient/waystation_living_railway".equals(template);}
    static @Nullable BlockPos mouth(ServerLevel l,AdaptiveSurfacePiece p,SurfaceRoute r){
        if(!source(p.nativeFamily(),p.templateId())||!r.external()||!RoyalCourtWing.exact(p.royalWings())||!WaystationChild.exact(p.waystationChildren()))return null;
        for(var lane:new int[][][]{NORTH,WEST,EAST,SOUTH}){
            boolean north=lane!=SOUTH;var dir=north?Direction.NORTH:Direction.SOUTH;var first=loc(lane[0]);var outside=first.below().relative(dir);
            if(!p.world(outside).equals(r.start())||p.getRotation().rotate(dir)!=r.forward())continue;
            var run=new RoyalCourtRoute(l,p);
            if(!run.open(lane))return null;
            return WayfindingTargets.railInterior(l,p::world,p.getRotation(),q->run.chunk(q)!=null,north)==null?null:p.world(first);
        }
        return null;
    }
    private static BlockPos loc(int[] a){return new BlockPos(a[0],a[1],a[2]);}
    private @Nullable LevelChunk chunk(BlockPos at){
        if(level.isOutsideBuildHeight(at)||!level.getWorldBorder().isWithinBounds(at))return null;
        long key=ChunkPos.asLong(at.getX()>>4,at.getZ()>>4);var c=chunks.get(key);
        if(c==null){
            c=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
            if(c==null||!piece.loadedWitness(level,c))return null;chunks.put(key,c);
        }
        return c;
    }
    private @Nullable BlockState read(BlockPos at){var c=chunk(at);return c==null?null:c.getBlockState(at);}
    private boolean air(BlockPos at){var s=read(at);return s!=null&&s.isAir()&&s.getFluidState().isEmpty();}
    private boolean step(BlockPos local){
        var feet=piece.world(local);var floor=read(feet.below());
        if(floor==null||!floor.getFluidState().isEmpty()||!air(feet)||!air(feet.above()))return false;
        if(floor.is(Blocks.STONE_BRICK_STAIRS))return floor.getValue(StairBlock.HALF)==Half.BOTTOM
                &&floor.getValue(StairBlock.SHAPE)==StairsShape.STRAIGHT
                &&floor.getValue(StairBlock.FACING)==piece.getRotation().rotate(Direction.NORTH);
        return floor.is(Blocks.STONE_BRICKS)||floor.is(Blocks.COBBLED_DEEPSLATE)||floor.is(Blocks.CALCITE)
                ||floor.is(Blocks.CUT_SANDSTONE)||floor.is(Blocks.SMOOTH_SANDSTONE)||floor.is(Blocks.CUT_COPPER)
                ||floor.is(Blocks.POLISHED_ANDESITE)||floor.is(Blocks.POLISHED_DEEPSLATE)||floor.is(Blocks.YELLOW_WOOL);
    }
    private boolean open(int[][] turns){
        var pos=loc(turns[0]);if(!step(pos))return false;
        for(int i=1;i<turns.length;i++){
            var end=loc(turns[i]);int dx=Integer.compare(end.getX(),pos.getX()),dy=Integer.compare(end.getY(),pos.getY()),dz=Integer.compare(end.getZ(),pos.getZ());
            int span=Math.abs(end.getX()-pos.getX())+Math.abs(end.getZ()-pos.getZ());
            if(Math.abs(dx)+Math.abs(dz)!=1||(dy!=0&&Math.abs(end.getY()-pos.getY())!=span))return false;
            for(int j=0;j<span;j++){
                var next=pos.offset(dx,dy,dz);
                if(!step(next)||(dy!=0&&!air(piece.world(dy>0?pos:next).above(2))))return false;
                pos=next;
            }
        }
        return true;
    }
}
