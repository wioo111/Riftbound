package dev.riftstrata.world.wayfinding;

import dev.riftstrata.world.reshape.AdaptiveSurfacePiece;
import dev.riftstrata.world.reshape.SurfaceRoute;
import java.util.HashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** The native corruption district's actual three doors, two historic shafts and their return landings.
 * Only fixed authored walks are inspected, at most 117 floor positions per door, no flood-fill or world generation. */
final class PurpleComplexRoute {
    static boolean source(String family,String asset){
        return ("purple_complex_w".equals(family)&&"riftstrata:world/corruption/rift_complex_0".equals(asset))
                ||("purple_complex_e".equals(family)&&"riftstrata:world/corruption/rift_complex_1".equals(asset));
    }
    static final BlockPos AREA_MARK=new BlockPos(60,34,0);
    private enum Door{
        NORTH(Direction.NORTH,60,-1,65,64,Direction.WEST,new int[][]{{60,0},{60,42},{36,42},{36,64},{64,64}}),
        WEST(Direction.WEST,-1,42,65,64,Direction.WEST,new int[][]{{0,42},{36,42},{36,64},{64,64}}),
        EAST(Direction.EAST,121,42,55,55,Direction.EAST,new int[][]{{120,42},{84,42},{84,55},{56,55}});
        final Direction outside,ladder;final int px,pz,hx,hz;final int[][] turns;
        Door(Direction out,int px,int pz,int hx,int hz,Direction ladder,int[][] turns){
            this.outside=out;this.px=px;this.pz=pz;this.hx=hx;this.hz=hz;this.ladder=ladder;this.turns=turns;
        }
    }
    private final ServerLevel l;private final AdaptiveSurfacePiece piece;
    private final HashMap<Long,LevelChunk> chunks=new HashMap<>();
    private PurpleComplexRoute(ServerLevel l,AdaptiveSurfacePiece piece){this.l=l;this.piece=piece;}
    @Nullable static BlockPos mouth(ServerLevel l,AdaptiveSurfacePiece p,SurfaceRoute r){
        if(!source(p.nativeFamily(),p.templateId())||!r.external())return null;
        for(var d:Door.values())if(p.world(new BlockPos(d.px,33,d.pz)).equals(r.start())&&p.getRotation().rotate(d.outside)==r.forward()){
            return new PurpleComplexRoute(l,p).walk(d)?p.world(new BlockPos(d.turns[0][0],34,d.turns[0][1])):null;
        }
        return null;
    }
    private @Nullable BlockState get(BlockPos q){
        if(l.isOutsideBuildHeight(q)||!l.getWorldBorder().isWithinBounds(q))return null;
        int cx=q.getX()>>4,cz=q.getZ()>>4;long key=ChunkPos.asLong(cx,cz);var c=chunks.get(key);
        if(c==null){c=l.getChunkSource().getChunkNow(cx,cz);if(c==null||!piece.loadedWitness(l,c))return null;chunks.put(key,c);}
        return c.getBlockState(q);
    }
    private boolean air(BlockPos q){var s=get(q);return s!=null&&s.isAir();}
    private boolean support(BlockPos q){var s=get(q);return s!=null&&s.getFluidState().isEmpty()
            &&!s.is(Blocks.MAGMA_BLOCK)&&!s.is(Blocks.CACTUS)&&s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,q);}
    private boolean road(int x,int z){
        var q=piece.world(new BlockPos(x,33,z));var s=get(q);
        return s!=null&&s.is(Blocks.COBBLED_DEEPSLATE)&&air(q.above())&&air(q.above(2));
    }
    private boolean walk(Door d){
        int x=d.turns[0][0],z=d.turns[0][1];if(!road(x,z))return false;
        for(int i=1;i<d.turns.length;i++){
            int ex=d.turns[i][0],ez=d.turns[i][1],dx=Integer.compare(ex,x),dz=Integer.compare(ez,z);
            while(x!=ex||z!=ez){x+=dx;z+=dz;if(!road(x,z))return false;}
        }
        var top=piece.world(new BlockPos(d.hx,33,d.hz));var facing=piece.getRotation().rotate(d.ladder);
        if(!air(top.above())||!air(top.above(2)))return false;
        for(int y=17;y<=33;y++){
            var q=piece.world(new BlockPos(d.hx,y,d.hz));var s=get(q);
            if(s==null||!s.is(Blocks.LADDER)||!s.getFluidState().isEmpty()||s.getValue(LadderBlock.FACING)!=facing
                    ||!support(q.relative(facing.getOpposite())))return false;
        }
        // Each of these two exits has actual source floor, standing space and headroom in both original variants.
        var exit=piece.world(d.hx==55?new BlockPos(55,17,56):new BlockPos(64,17,64));
        return support(exit.below())&&air(exit)&&air(exit.above());
    }
}
