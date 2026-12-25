package dev.riftstrata.world.abyss;

import com.mojang.serialization.Codec;
import dev.riftstrata.world.reshape.NativeStructureProtection;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import static dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.*;

/** One genuine large wreck in the existing ocean dimension. Protected conflicts can shift its local pose, never its native root or seed. */
public final class LargeWreckStructure extends Structure {
    private static final Codec<LargeWreckStructure> CODEC=simpleCodec(LargeWreckStructure::new);
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,"riftstrata");
    private static final RegistryObject<StructureType<?>> TYPE=TYPES.register("large_wreck",()->(StructureType<LargeWreckStructure>)()->CODEC);
    public static final ResourceLocation ASSET=new ResourceLocation("riftstrata","abyss/large_wreck_hull");
    public LargeWreckStructure(StructureSettings settings){super(settings);}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        var p=nativePlan(c,null);if(p.verdict()!=CLEAR||p.pieces().isEmpty())return Optional.empty();
        return Optional.of(new GenerationStub(p.point(),builder->p.pieces().forEach(builder::addPiece)));
    }
    public static MarineAdaptivePiece.Plan nativePlan(GenerationContext c,ChunkGeneratorStructureState confined){
        try{
            int lo=c.heightAccessor().getMinBuildHeight()+6,hi=c.heightAccessor().getMaxBuildHeight()-1,sea=c.chunkGenerator().getSeaLevel();
            if(hi-lo<34)return MarineAdaptivePiece.Plan.failure(CONFLICT);
            int base=Math.max(lo,Math.min(hi-33,sea-27));var root=c.chunkPos();int cx=root.getMiddleBlockX(),cz=root.getMiddleBlockZ();
            var point=new BlockPos(cx,Math.max(lo,Math.min(hi,sea-12)),cz);
            if(!c.validBiome().test(c.biomeSource().getNoiseBiome(cx>>2,point.getY()>>2,cz>>2,c.randomState().sampler())))return MarineAdaptivePiece.Plan.failure(CONFLICT);
            var first=Rotation.getRandom(c.random());var values=Rotation.values();
            var offsets=new ArrayList<BlockPos>();offsets.add(BlockPos.ZERO);
            for(int r:new int[]{16,32})for(var d:new int[][]{{1,0},{-1,0},{0,1},{0,-1},{1,1},{-1,1},{1,-1},{-1,-1}})offsets.add(new BlockPos(r*d[0],0,r*d[1]));
            var survey=confined==null?NativeStructureProtection.begin(c):NativeStructureProtection.begin(c,confined);boolean unknown=false;var surfaces=new HashMap<Long,Integer>();
            for(var offset:offsets)for(int i=0;i<4;i++){
                var turn=values[(first.ordinal()+i)%4];var inset=StructureTemplate.transform(new BlockPos(43,0,16),Mirror.NONE,turn,BlockPos.ZERO);
                var origin=new BlockPos(cx-inset.getX(),base,cz-inset.getZ()).offset(offset);
                var endpoints=new ArrayList<List<BlockPos>>(4);
                endpoints.add(List.of(new BlockPos(36,0,16),new BlockPos(38,0,16)));
                endpoints.add(List.of(new BlockPos(69,0,16),new BlockPos(71,0,16)));
                var breach=new ArrayList<BlockPos>();for(int x=37;x<=39;x++)for(int z=31;z<=32;z++)breach.add(new BlockPos(x,0,z));endpoints.add(breach);
                var aft=new ArrayList<BlockPos>();for(int x=76;x<=77;x++)for(int z=3;z<=5;z++)aft.add(new BlockPos(x,0,z));endpoints.add(aft);
                int[] levels=new int[4];for(int j=0;j<4;j++){
                    int surface=sea;for(var local:endpoints.get(j)){
                        var q=origin.offset(StructureTemplate.transform(local,Mirror.NONE,turn,BlockPos.ZERO));long key=((long)q.getX()<<32)|Integer.toUnsignedLong(q.getZ());
                        surface=Math.max(surface,surfaces.computeIfAbsent(key,k->c.chunkGenerator().getBaseHeight(q.getX(),q.getZ(),Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState())));
                    }
                    levels[j]=Math.min(hi-1,Math.max(base+27,surface-1));
                }
                var p=MarineAdaptivePiece.createWreck(c,ASSET,origin,turn,levels);if(p.isEmpty()){unknown=true;continue;}
                var pieces=List.of(p.get());var verdict=MarineAdaptivePiece.stock(c,survey,pieces);
                if(verdict==CLEAR)verdict=MarineAdaptivePiece.higher(c,survey,pieces,"riftstrata:abyss_large_wrecks");
                if(verdict==CLEAR)return new MarineAdaptivePiece.Plan(CLEAR,pieces,point);
                if(verdict==UNKNOWN)unknown=true;
            }
            return MarineAdaptivePiece.Plan.failure(unknown?UNKNOWN:CONFLICT);
        }catch(RuntimeException unavailable){return MarineAdaptivePiece.Plan.failure(UNKNOWN);}
    }
}
