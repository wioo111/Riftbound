package dev.riftstrata.world.wayfinding;

import java.util.HashMap;
import javax.annotation.Nullable;
import dev.riftstrata.world.reshape.AdaptiveSurfacePiece;
import dev.riftstrata.world.reshape.SurfaceRoute;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Both actual exterior decks, preserved upper shafts and the first accessible deep chamber. No chunk acquisition. */
final class CrimsonComplexRoute {
    static final BlockPos AREA_MARK=new BlockPos(57,111,73);
    private static final int[][] SOUTH={{57,48},{57,57},{51,57},{51,54}};
    private static final int[][] NORTH={{62,68},{60,68},{60,67},{59,67},{59,64},{60,64},{60,62},{63,62},{63,64},{65,64}};
    static boolean source(String f,String a){return "crimson_complex_w".equals(f)&&"riftstrata:world/corruption/nest_complex_0".equals(a)
            ||"crimson_complex_e".equals(f)&&"riftstrata:world/corruption/nest_complex_1".equals(a);}
    private final ServerLevel world;private final AdaptiveSurfacePiece src;private final HashMap<Long,LevelChunk> chunks=new HashMap<>();
    private CrimsonComplexRoute(ServerLevel w,AdaptiveSurfacePiece p){world=w;src=p;}
    static @Nullable BlockPos mouth(ServerLevel l,AdaptiveSurfacePiece p,SurfaceRoute r){
        if(!r.external()||!source(p.nativeFamily(),p.templateId()))return null;
        boolean south=r.start().equals(p.world(new BlockPos(57,110,74)));
        if(!south&&!r.start().equals(p.world(new BlockPos(63,110,42)))||
                r.forward()!=p.getRotation().rotate(south?Direction.SOUTH:Direction.NORTH))return null;
        var path=new CrimsonComplexRoute(l,p);if(!path.complete(south))return null;
        return p.world(south?AREA_MARK:new BlockPos(63,111,43));
    }
    private @Nullable BlockState get(BlockPos q){
        if(world.isOutsideBuildHeight(q)||!world.getWorldBorder().isWithinBounds(q))return null;
        long k=ChunkPos.asLong(q.getX()>>4,q.getZ()>>4);var c=chunks.get(k);
        if(c==null){c=world.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4);if(c==null||!src.loadedWitness(world,c))return null;chunks.put(k,c);}
        return c.getBlockState(q);
    }
    private boolean air(BlockPos p){var s=get(p);return s!=null&&s.isAir();}
    private boolean deck(int x,int z){var q=src.world(new BlockPos(x,110,z));var s=get(q);
        return s!=null&&s.is(Blocks.MUD_BRICKS)&&air(q.above())&&air(q.above(2));}
    private boolean floor(int x,int y,int z){var q=src.world(new BlockPos(x,y,z));var s=get(q.below());
        return s!=null&&(s.is(Blocks.RED_SANDSTONE)||s.is(Blocks.PACKED_MUD)||s.is(Blocks.MUD_BRICKS)
                ||s.is(Blocks.RED_TERRACOTTA)||s.is(Blocks.REDSTONE_LAMP))&&air(q)&&air(q.above());}
    private boolean ladder(int x,int z,int bottom,int top,Direction face){
        face=src.getRotation().rotate(face);
        for(int y=bottom;y<=top;y++){
            var q=src.world(new BlockPos(x,y,z));var s=get(q);var back=q.relative(face.getOpposite());var b=get(back);
            if(s==null||!s.is(Blocks.LADDER)||!s.getFluidState().isEmpty()||s.getValue(LadderBlock.FACING)!=face||
                    b==null||!b.getFluidState().isEmpty()||!b.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,back))return false;
        }return true;
    }
    private boolean complete(boolean south){
        int hx=south?57:63,hz=south?47:68,dx=south?51:65,dz=south?53:63,step=south?1:-1;
        for(int n=1;n<(south?27:26);n++)if(!deck(hx,hz+step*n))return false;
        var head=src.world(new BlockPos(hx,110,hz));
        if(!air(head.above())||!air(head.above(2))||!ladder(hx,hz,94,110,south?Direction.SOUTH:Direction.NORTH))return false;
        int x=hx,z=hz;
        for(var turn:south?SOUTH:NORTH){
            int vx=Integer.compare(turn[0],x),vz=Integer.compare(turn[1],z);
            while(x!=turn[0]||z!=turn[1]){x+=vx;z+=vz;if(!floor(x,94,z))return false;}
        }
        return ladder(dx,dz,85,94,Direction.SOUTH)&&floor(dx,85,dz+1)&&floor(dx,85,dz+2)&&floor(dx,85,dz+3);
    }
}
