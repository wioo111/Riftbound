package dev.riftstrata.world.underground;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Shared bounded ground continuity for the two actual excavation listeners.
 * Supercover includes both orthogonal cells at a diagonal corner, so holes
 * between sampled endpoints cannot falsely transmit. No chunk requests. */
public final class GroundVibration {
    private GroundVibration(){}
    public static boolean connected(ServerLevel world,Vec3 listener,Vec3 source,double range){
        Vec3 delta=source.subtract(listener);
        double bound=Math.min(8,Math.max(0,range));
        if(delta.horizontalDistanceSqr()>bound*bound||Math.abs(delta.y)>1.05)return false;
        int layer=BlockPos.containing(0,listener.y-.08,0).getY();
        // Conservative same-stratum support: adjacent upward/downward corner
        // contact alone is not proof that a continuous solid surface connects.
        if(layer!=BlockPos.containing(0,source.y-.08,0).getY())return false;
        int x=BlockPos.containing(listener).getX(),z=BlockPos.containing(listener).getZ();
        int endX=BlockPos.containing(source).getX(),endZ=BlockPos.containing(source).getZ();
        int sx=Double.compare(delta.x,0),sz=Double.compare(delta.z,0);
        double tx=sx==0?Double.POSITIVE_INFINITY:((sx>0?x+1:x)-listener.x)/delta.x;
        double tz=sz==0?Double.POSITIVE_INFINITY:((sz>0?z+1:z)-listener.z)/delta.z;
        double stepX=sx==0?Double.POSITIVE_INFINITY:1/Math.abs(delta.x);
        double stepZ=sz==0?Double.POSITIVE_INFINITY:1/Math.abs(delta.z);
        boolean xBoundary=sx==0 && Math.abs(listener.x-Math.rint(listener.x))<1e-9;
        boolean zBoundary=sz==0 && Math.abs(listener.z-Math.rint(listener.z))<1e-9;
        if(!supportColumn(world,x,z,listener.y,xBoundary,zBoundary))return false;
        for(int visited=0;visited<24 && (x!=endX||z!=endZ);visited++){
            if(x==endX)tx=Double.POSITIVE_INFINITY;
            if(z==endZ)tz=Double.POSITIVE_INFINITY;
            double t=Math.max(0,Math.min(1,Math.min(tx,tz)));
            double y=listener.y+t*delta.y;
            if(Math.abs(tx-tz)<1e-9){
                if(!support(world,x+sx,z,y)||!support(world,x,z+sz,y))return false;
                x+=sx;z+=sz;tx+=stepX;tz+=stepZ;
            }else if(tx<tz){x+=sx;tx+=stepX;}
            else{z+=sz;tz+=stepZ;}
            if(!supportColumn(world,x,z,y,xBoundary,zBoundary))return false;
        }
        return x==endX&&z==endZ&&supportColumn(world,endX,endZ,source.y,xBoundary,zBoundary);
    }
    private static boolean supportColumn(ServerLevel world,int x,int z,double y,boolean bx,boolean bz){
        return support(world,x,z,y)&&(!bx||support(world,x-1,z,y))
                &&(!bz||support(world,x,z-1,y))&&(!(bx&&bz)||support(world,x-1,z-1,y));
    }
    private static boolean support(ServerLevel world,int x,int z,double y){
        BlockPos p=BlockPos.containing(x,y-.08,z);
        if(!world.hasChunkAt(p)||world.isOutsideBuildHeight(p))return false;
        var state=world.getBlockState(p);
        if(!state.getFluidState().isEmpty()||state.hasBlockEntity()||!state.isFaceSturdy(world,p,Direction.UP))return false;
        return CragBurrower.diggable(state)||state.is(BlockTags.BASE_STONE_OVERWORLD)
                ||state.is(Blocks.BLACKSTONE)||state.is(Blocks.END_STONE)||state.is(Blocks.SMOOTH_BASALT)
                ||state.is(Blocks.COBBLED_DEEPSLATE)||state.is(Blocks.DEEPSLATE_BRICKS)||state.is(Blocks.DEEPSLATE_TILES)
                ||state.is(Blocks.COBBLESTONE)||state.is(Blocks.POLISHED_ANDESITE);
    }
}
