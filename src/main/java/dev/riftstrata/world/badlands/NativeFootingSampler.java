package dev.riftstrata.world.badlands;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/**
 * Exact native noise sampler. Same constructor, full world height,
 * noise settings, fluid picker, empty beard and Blender as the pinned Forge
 * 1.20.1 NoiseBasedChunkGenerator.iterateNoiseColumn. We do not generate or
 * acquire any real chunk. Reuses at most four native 1-cell interpolation
 * regions, and can select only the necessary Y cells. Production admission uses a scoped sampler after three-seed native parity;
 * unsupported generators retain the original native column path.
 */
public final class NativeFootingSampler implements AutoCloseable {
    private static final class NativeAccess {
        static final java.lang.reflect.Field FLUIDS;
        static final MethodHandle STATE;
        static final DensityFunctions.BeardifierOrMarker EMPTY_BEARDIFIER;
        static {
            java.lang.reflect.Field field=null;MethodHandle handle=null;DensityFunctions.BeardifierOrMarker marker=null;
            try{
                field=ObfuscationReflectionHelper.findField(NoiseBasedChunkGenerator.class,"f_188607_");
                handle=MethodHandles.lookup().unreflect(ObfuscationReflectionHelper.findMethod(NoiseChunk.class,"m_209247_"));
                // The pinned Forge bytecode takes the unique protected enum
                // INSTANCE; its public interface is the native constructor ABI.
                Class<?> enumType=Class.forName("net.minecraft.world.level.levelgen.DensityFunctions$BeardifierMarker",true,DensityFunctions.class.getClassLoader());
                Object[] constants=enumType.getEnumConstants();
                if(constants==null||constants.length!=1||!(constants[0] instanceof Enum<?> e)||!e.name().equals("INSTANCE")
                        ||!(constants[0] instanceof DensityFunctions.BeardifierOrMarker m))throw new IllegalStateException("native empty beardifier unavailable");
                marker=m;
            }catch(ReflectiveOperationException|RuntimeException unavailable){field=null;handle=null;marker=null;}
            FLUIDS=field;STATE=handle;EMPTY_BEARDIFIER=marker;
        }
    }
    private record Cell(NoiseChunk chunk,int startX,int startZ){}
    private final Structure.GenerationContext context;
    private final NoiseGeneratorSettings generatorSettings;
    private final NoiseSettings noise;
    private final Aquifer.FluidPicker fluids;
    private final int width,height,minY,maxY;
    private boolean unavailable;
    private final LinkedHashMap<Long,Cell> cache=new LinkedHashMap<>(8,.75f,true);
    private NativeFootingSampler(Structure.GenerationContext c,Aquifer.FluidPicker f){
        context=c;fluids=f;generatorSettings=((NoiseBasedChunkGenerator)c.chunkGenerator()).generatorSettings().value();
        noise=generatorSettings.noiseSettings().clampToHeightAccessor(c.heightAccessor());
        width=noise.getCellWidth();height=noise.getCellHeight();minY=noise.minY();maxY=minY+noise.height();
        if(width<=0||height<=0||noise.height()<=0||minY%height!=0||noise.height()%height!=0)throw new IllegalArgumentException("unsupported native noise height");
    }
    public static java.util.Optional<NativeFootingSampler> open(Structure.GenerationContext c){
        if(c.chunkGenerator().getClass()!=NoiseBasedChunkGenerator.class||NativeAccess.FLUIDS==null||NativeAccess.STATE==null||NativeAccess.EMPTY_BEARDIFIER==null)return java.util.Optional.empty();
        try{
            var supplier=(Supplier<?>)NativeAccess.FLUIDS.get(c.chunkGenerator());
            if(!(supplier.get() instanceof Aquifer.FluidPicker fluids))return java.util.Optional.empty();
            return java.util.Optional.of(new NativeFootingSampler(c,fluids));
        }catch(ReflectiveOperationException|RuntimeException unavailable){return java.util.Optional.empty();}
    }
    private Cell region(int x,int z){
        int sx=Math.floorDiv(x,width)*width,sz=Math.floorDiv(z,width)*width;long key=ChunkPos.asLong(sx,sz);
        var cell=cache.get(key);if(cell!=null)return cell;
        if(cache.size()==4){
            var it=cache.entrySet().iterator();var old=it.next();it.remove();old.getValue().chunk().stopInterpolation();
        }
        var chunk=new NoiseChunk(1,context.randomState(),sx,sz,noise,NativeAccess.EMPTY_BEARDIFIER,generatorSettings,fluids,Blender.empty());
        chunk.initializeForFirstCellX();chunk.advanceCellX(0);cell=new Cell(chunk,sx,sz);cache.put(key,cell);return cell;
    }
    private int layer(int y){return Math.floorDiv(y-minY,height);}
    private BlockState inCell(Cell cell,int x,int y,int z){
        var chunk=cell.chunk();
        chunk.updateForY(y,(double)Math.floorMod(y,height)/height);
        chunk.updateForX(x,(double)(x-cell.startX())/width);
        chunk.updateForZ(z,(double)(z-cell.startZ())/width);
        try{
            var state=(BlockState)NativeAccess.STATE.invokeExact(chunk);
            return state==null?generatorSettings.defaultBlock():state;
        }catch(Error failure){throw failure;}catch(Throwable failure){throw new IllegalStateException("exact native state sampler unavailable",failure);}
    }
    /** Diagnostic arbitrary actual block-state reads. */
    public BlockState sample(int x,int y,int z){
        if(y<minY||y>=maxY)return Blocks.AIR.defaultBlockState();
        var cell=region(x,z);cell.chunk().selectCellYZ(layer(y),0);
        return inCell(cell,x,y,z);
    }
    /** Same exact stable predicate as the original detached town footing. */
    public int bearingBottom(BlockPos p){
        int x=p.getX(),z=p.getZ(),start=Math.min(p.getY()-1,maxY-1),selected=-1;
        if(start<minY)return context.heightAccessor().getMinBuildHeight();
        var cell=region(x,z);
        for(int y=start;y>=minY;y--){
            int layer=layer(y);if(selected!=layer){cell.chunk().selectCellYZ(layer,0);selected=layer;}
            if(BadlandsProductionPiece.stable(inCell(cell,x,y,z),p.atY(y)))return y+1;
        }
        return context.heightAccessor().getMinBuildHeight();
    }
    public boolean available(){return !unavailable;}
    public void disable(){unavailable=true;close();}
    @Override public void close(){
        for(var cell:cache.values()){
            try{cell.chunk().stopInterpolation();}catch(RuntimeException unavailable){/* Detached cache is discarded. */}
        }
        cache.clear();
    }
}
