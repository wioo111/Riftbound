package dev.riftstrata.world.reshape;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pools.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

/** Native one-piece original Jigsaw selection. Terrain changes only the
 * local origin Y and typed exterior. Native host biome and pool stay exact. */
public final class AdaptiveStockSurfaceStructure extends Structure {
    private static final Codec<AdaptiveStockSurfaceStructure> CODEC=RecordCodecBuilder.create(i->i.group(settingsCodec(i),
        StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s->s.startPool),Codec.STRING.fieldOf("family").forGetter(s->s.family.name)).apply(i,AdaptiveStockSurfaceStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,"riftstrata");
    private static final RegistryObject<StructureType<AdaptiveStockSurfaceStructure>> TYPE=TYPES.register("adaptive_stock_surface",()->()->CODEC);
    private final Holder<StructureTemplatePool> startPool;private final AdaptiveSurfacePiece.Family family;
    private AdaptiveStockSurfaceStructure(StructureSettings s,Holder<StructureTemplatePool> p,String name){super(s);startPool=p;family=AdaptiveSurfacePiece.Family.parse(name);
        if(!Set.of(AdaptiveSurfacePiece.Family.GATE,AdaptiveSurfacePiece.Family.DECLINING,AdaptiveSurfacePiece.Family.CURSED,AdaptiveSurfacePiece.Family.LOST).contains(family))throw new IllegalArgumentException("use original dedicated surface kind");}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}
    public String nativeFamily(){return family.name;}
    private boolean gate(){return family==AdaptiveSurfacePiece.Family.GATE;}
    private String pool(){return gate()?"far_rift/ruined_ring":"long_night/"+family.name;}
    private boolean canonicalPool(){return startPool.unwrapKey().filter(k->k.location().toString().equals("riftstrata:"+pool())).isPresent()&&startPool.value().size()==1;}
    public boolean matchesFamily(String f){return family.name.equals(f)&&canonicalPool();}
    public static Optional<AdaptiveSurfacePiece> completeStart(StructureStart start){
        if(start==null||!start.isValid()||!(start.getStructure() instanceof AdaptiveStockSurfaceStructure s)||start.getPieces().size()!=1
                ||!(start.getPieces().get(0) instanceof AdaptiveSurfacePiece p)||!p.validSurface()||!p.rootChunk().equals(start.getChunkPos())
                ||!s.matchesFamily(p.nativeFamily())||!p.templateId().equals(s.family.templateId()))return Optional.empty();
        return Optional.of(p);
    }
    public enum Status { COMPLETE, ABSENT, UNKNOWN }
    public record Plan(Status status,BlockPos anchor,AdaptiveSurfacePiece piece,AdaptiveSurfacePiece.Protection protection){
        public static Plan absent(){return new Plan(Status.ABSENT,null,null,null);}
        public static Plan unknown(){return new Plan(Status.UNKNOWN,null,null,null);}
        static Plan complete(GenerationContext c,BlockPos host,AdaptiveSurfacePiece p){return new Plan(Status.COMPLETE,host,p,p.protection(c));}
        public List<BoundingBox> logicalBoxes(){return piece==null?List.of():List.of(piece.getBoundingBox());}
    }
    public Plan nativePreview(GenerationContext c){
        if(!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator n)||!n.stable(NoiseGeneratorSettings.OVERWORLD)||!canonicalPool())return Plan.unknown();
        var raw=JigsawPlacement.addPieces(c,startPool,Optional.empty(),1,new BlockPos(c.chunkPos().getMinBlockX(),gate()?0:-5,c.chunkPos().getMinBlockZ()),false,
                Optional.of(Heightmap.Types.WORLD_SURFACE_WG),gate()?16:48);
        return adapt(c,raw,family);
    }
    /** Exactly the same original stock native source selection may be reused
     * by the existing dedicated watchtower/farm generation callers. */
    public static Plan adapt(GenerationContext c,Optional<GenerationStub> selected,AdaptiveSurfacePiece.Family family){
        try{
            if(selected.isEmpty())return Plan.unknown();var stub=selected.get();var pieces=stub.getPiecesBuilder().build().pieces();
            if(pieces.size()!=1||!(pieces.get(0) instanceof PoolElementStructurePiece r)||!r.getJunctions().isEmpty()
                    ||!(r.getElement() instanceof SinglePoolElement single)||single.getProjection()!=StructureTemplatePool.Projection.RIGID)return Plan.unknown();
            var encoded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()),single).result();
            if(encoded.isEmpty()||!encoded.get().isJsonObject())return Plan.unknown();var data=encoded.get().getAsJsonObject();
            if(!data.has("location")||!data.has("processors")||!data.get("location").getAsString().equals(family.templateId())||!data.get("processors").getAsString().equals(family.processor()))return Plan.unknown();
            var b=r.getBoundingBox();int w=family.size.getX(),h=family.size.getY(),d=family.size.getZ();
            if(b.getYSpan()!=h||!((b.getXSpan()==w&&b.getZSpan()==d)||(b.getXSpan()==d&&b.getZSpan()==w)))return Plan.unknown();
            var host=stub.position();
            if(!c.validBiome().test(c.biomeSource().getNoiseBiome(QuartPos.fromBlock(host.getX()),QuartPos.fromBlock(host.getY()),QuartPos.fromBlock(host.getZ()),c.randomState().sampler())))return Plan.absent();
            int original=r.getPosition().getY(),low=Math.max(c.chunkGenerator().getSeaLevel()+1,c.heightAccessor().getMinBuildHeight()+2),high=c.heightAccessor().getMaxBuildHeight()-h-1;if(low>high)return Plan.unknown();
            int water=c.chunkGenerator().getSeaLevel()-1;
            for(int x:new int[]{1,w/2,w-2})for(int z:new int[]{1,d/2,d-2})water=Math.max(water,SurfaceRoute.exposedWaterTop(c,world(r,new BlockPos(x,0,z))));
            int y=Math.max(low,Math.min(high,Math.max(original,water+1)));if(y!=original)r.move(0,y-original,0);
            var approaches=new ArrayList<SurfaceRoute>();for(var p:family.ports())approaches.add(SurfaceRoute.adapt(c,world(r,p.local()),r.getRotation().rotate(p.direction())));
            return Plan.complete(c,host,new AdaptiveSurfacePiece(c.structureTemplateManager(),r,c.chunkPos(),family,approaches));
        }catch(RuntimeException unavailable){return Plan.unknown();}
    }
    private static BlockPos world(PoolElementStructurePiece p,BlockPos local){return p.getPosition().offset(StructureTemplate.transform(local,Mirror.NONE,p.getRotation(),BlockPos.ZERO));}
    public Plan nativePlan(GenerationContext c){return nativePlan(c,null);}
    public Plan nativePlan(GenerationContext c,ChunkGeneratorStructureState confined){return reserve(c,nativePreview(c),confined);}
    public static Plan reserve(GenerationContext c,Plan plan,ChunkGeneratorStructureState confined){
        if(plan.status()!=Status.COMPLETE)return plan;
        var survey=confined==null?NativeStructureProtection.begin(c):NativeStructureProtection.begin(c,confined);
        var protection=plan.protection();
        for(var e:new TreeMap<>(Map.of("minecraft:villages",9,"minecraft:ruined_portals",5,"minecraft:pillager_outposts",8)).entrySet()){
            var verdict=survey.checkStock(e.getKey(),protection.searchBounds(),e.getValue(),protection::relation);
            if(verdict!=NativeStructureProtection.Verdict.CLEAR)return verdict==NativeStructureProtection.Verdict.CONFLICT?Plan.absent():Plan.unknown();
        }
        String family=plan.piece().nativeFamily();
        String own=switch(family){case "far_rift_gate"->"riftstrata:far_rift_gate";case "watchtower"->"riftstrata:ancient_watchtowers";case "abandoned_farm"->"riftstrata:abandoned_farm";default->"riftstrata:long_night_villages";};
        var higher=new TreeMap<String,Integer>();
        if(!family.equals("far_rift_gate"))higher.putAll(Map.of("riftstrata:wild_badlands_settlement",15,"riftstrata:ancient_waystations",8,"riftstrata:far_rift_gate",6));
        if(own.equals("riftstrata:long_night_villages"))higher.putAll(Map.of("riftstrata:corruption_rift",8,"riftstrata:crimson_nest",8));
        if(family.equals("watchtower")||family.equals("abandoned_farm"))higher.put("riftstrata:long_night_villages",8);
        if(family.equals("abandoned_farm"))higher.putAll(Map.of("riftstrata:ancient_watchtowers",3,"riftstrata:shallow_library",8,"riftstrata:expansion_prison",8,
                "riftstrata:full_ice_temple",8,"riftstrata:shallow_ice_temple",8,"riftstrata:expansion_corrupt_altar",8));
        for(var e:higher.entrySet()){
            var result=survey.checkDirected(own,e.getKey(),protection.searchBounds(),e.getValue(),plan.logicalBoxes(),protection::relation,NativeStructureProtection::knownDirected);
            if(result!=NativeStructureProtection.Verdict.CLEAR)return result==NativeStructureProtection.Verdict.CONFLICT?Plan.absent():Plan.unknown();
        }
        return plan;
    }
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){return stub(nativePlan(c));}
    public static Optional<GenerationStub> stub(Plan plan){
        return plan.status()==Status.COMPLETE?Optional.of(new GenerationStub(plan.anchor(),builder->builder.addPiece(plan.piece()))):Optional.empty();
    }
}
