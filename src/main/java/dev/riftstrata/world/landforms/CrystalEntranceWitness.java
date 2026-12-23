package dev.riftstrata.world.landforms;

import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Evidence of an accessible authored entrance, not proof of its historical provenance. */
public final class CrystalEntranceWitness {
    private CrystalEntranceWitness() {}
    public enum Check { OPEN, BLOCKED, DEMOLISHED, UNKNOWN }

    private record Mouth(BlockPos base, int turn) {
        BlockPos at(int x, int y, int z) {
            return switch (turn) {
                case 1 -> base.offset(15-z,y,x);
                case 2 -> base.offset(15-x,y,15-z);
                case 3 -> base.offset(z,y,15-x);
                default -> base.offset(x,y,z);
            };
        }
        BlockPos anchor() { return at(7,1,11); }
    }

    @Nullable private static Mouth local(BlockPos p, boolean exact) {
        if (p.getY() < -44 || p.getY() > 18) return null;
        int x=p.getX() & 15, z=p.getZ() & 15;
        var base=new BlockPos(p.getX() & ~15,p.getY()-1,p.getZ() & ~15);
        // Four arithmetic coordinate inverses; dry footprint never reads across the owning chunk.
        for (int turn=0;turn<4;turn++) {
            int u=switch(turn){case 1 -> z;case 2 -> 15-x;case 3 -> 15-z;default -> x;};
            int v=switch(turn){case 1 -> 15-x;case 2 -> 15-z;case 3 -> x;default -> z;};
            if (exact ? u==7&&v==11 : (u==7||u==8)&&v>=10&&v<=13)
                return new Mouth(base,turn);
        }
        return null;
    }

    @Nullable public static BlockPos approachAnchor(BlockPos p) {
        var mouth = local(p,false);
        return mouth == null ? null : mouth.anchor();
    }

    @Nullable public static BlockPos observe(ServerLevel level, BlockPos p) {
        var m=local(p,false);
        if(m==null)return null;
        var read=loadedReader(level,m);
        return read==null ? null : observe(p,read);
    }

    public static Check recheck(ServerLevel level,BlockPos p) {
        var m=local(p,true);
        if(m==null)return Check.UNKNOWN;
        var read=loadedReader(level,m);
        return read==null ? Check.UNKNOWN : recheck(p,read);
    }

    @Nullable private static Function<BlockPos,BlockState> loadedReader(ServerLevel level,Mouth m) {
        var chunk=level.getChunkSource().getChunkNow(m.base().getX()>>4,m.base().getZ()>>4);
        if(chunk==null)return null;
        return p -> level.isOutsideBuildHeight(p)||!level.getWorldBorder().isWithinBounds(p)
                ? null : chunk.getBlockState(p);
    }

    @Nullable static BlockPos observe(BlockPos p, Function<BlockPos,BlockState> read) {
        var m=local(p,false);
        if(m==null || shell(m,read)!=Check.OPEN)return null;
        for(int x=7;x<=8;x++)for(int y=1;y<=3;y++)
            if(!at(read,m.at(x,y,11),Blocks.CAVE_AIR))return null;
        boolean gallery=CrystalRoomShape.gallery(m.base().getX()>>4,m.base().getZ()>>4,m.base().getY());
        for(int z:new int[]{4,9}) {
            int x=CrystalRoomShape.lightWall(gallery,z);
            if(!at(read,m.at(x,0,z),Blocks.CALCITE) || !at(read,m.at(x,1,z),Blocks.CALCITE) || !at(read,m.at(x,2,z),Blocks.SHROOMLIGHT)
                    || !at(read,m.at(x,3,z),Blocks.TUFF))return null;
        }
        int columns=0;
        for(int x:new int[]{3,12})for(int z:new int[]{3,6,9}) {
            int h=CrystalRoomShape.crystalBaseHeight(gallery,x,z);
            if(!at(read,m.at(x,0,z),Blocks.CALCITE)||!at(read,m.at(x,1,z),Blocks.AMETHYST_BLOCK)
                    || h==2&&!at(read,m.at(x,2,z),Blocks.AMETHYST_BLOCK))continue;
            var tip=read.apply(m.at(x,h+1,z));
            if(tip!=null&&tip.is(Blocks.AMETHYST_CLUSTER)&&tip.getValue(BlockStateProperties.FACING)==Direction.UP)columns++;
        }
        return columns==6 ? m.anchor() : null;
    }

    static Check recheck(BlockPos p,Function<BlockPos,BlockState> read) {
        var m=local(p,true);
        return m==null ? Check.UNKNOWN : shell(m,read);
    }

    private static Check shell(Mouth m,Function<BlockPos,BlockState> read) {
        var a=read.apply(m.at(7,0,11));
        var b=read.apply(m.at(8,0,11));
        if(a==null||b==null)return Check.UNKNOWN;
        // Both supports absent is positive demolition evidence. Replacement/one removed and ordinary
        // obstruction are temporarily invalid; decorative ribs and columns do not enter rechecks.
        if(a.isAir()&&b.isAir())return Check.DEMOLISHED;
        boolean blocked=!a.is(Blocks.CALCITE)||!b.is(Blocks.CALCITE);
        for(int x=7;x<=8;x++)for(int z=10;z<=13;z++) {
            var foot=read.apply(m.at(x,1,z));
            var head=read.apply(m.at(x,2,z));
            var floor=read.apply(m.at(x,0,z));
            if(foot==null||head==null||floor==null)return Check.UNKNOWN;
            blocked|=!dryAir(foot)||!dryAir(head)||!footing(floor);
        }
        return blocked ? Check.BLOCKED : Check.OPEN;
    }

    private static boolean at(Function<BlockPos,BlockState> read,BlockPos p,Block wanted) {
        var s=read.apply(p);
        return s!=null&&s.is(wanted)&&s.getFluidState().isEmpty();
    }

    private static boolean dryAir(BlockState s) { return s.isAir()&&s.getFluidState().isEmpty(); }
    private static boolean footing(BlockState s) {
        return s.getFluidState().isEmpty()&&!s.is(Blocks.MAGMA_BLOCK)&&!s.is(Blocks.CACTUS)
                &&Block.isShapeFullBlock(s.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO));
    }
}
