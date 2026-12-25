package dev.riftstrata.world.reshape;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pools.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

/** Original native purple pool and deep crimson pool; their large authored
 * ladders keep their source, with real owned top walkways and exterior access. */
public final class NativeCorruptionRifts extends Structure {
    private static final Codec<NativeCorruptionRifts> CODEC=RecordCodecBuilder.create(i->i.group(settingsCodec(i),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s->s.pool)).apply(i,NativeCorruptionRifts::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,"riftstrata");
    private static final RegistryObject<StructureType<NativeCorruptionRifts>> TYPE=TYPES.register("adaptive_corruption_rift",()->()->CODEC);
    private final Holder<StructureTemplatePool> pool;
    private NativeCorruptionRifts(StructureSettings s,Holder<StructureTemplatePool> pool){super(s);this.pool=pool;}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){return AdaptiveStockSurfaceStructure.stub(nativePlan(c,null));}
    public AdaptiveStockSurfaceStructure.Plan nativePlan(GenerationContext c,ChunkGeneratorStructureState confined){return plan(c,pool,-24,true,confined);}
    public static AdaptiveStockSurfaceStructure.Plan plan(GenerationContext c,Holder<StructureTemplatePool> pool,int startY,boolean purple,ChunkGeneratorStructureState confined){
        if(startY!=(purple?-24:-110)||pool.unwrapKey().filter(k->k.location().toString().equals("riftstrata:world/corruption/"+(purple?"rift":"nest"))).isEmpty()||pool.value().size()!=2)
            return AdaptiveStockSurfaceStructure.Plan.unknown();
        try{
            var selected=JigsawPlacement.addPieces(c,pool,Optional.empty(),1,new BlockPos(c.chunkPos().getMinBlockX(),startY,c.chunkPos().getMinBlockZ()),false,Optional.of(Heightmap.Types.WORLD_SURFACE_WG),48);
            if(selected.isEmpty())return AdaptiveStockSurfaceStructure.Plan.unknown();
            var stub=selected.get();var pieces=stub.getPiecesBuilder().build().pieces();
            if(pieces.size()!=1||!(pieces.get(0) instanceof PoolElementStructurePiece source)||!source.getJunctions().isEmpty()
                    ||!(source.getElement() instanceof SinglePoolElement element))return AdaptiveStockSurfaceStructure.Plan.unknown();
            var encoded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()),element).result();
            if(encoded.isEmpty()||!encoded.get().isJsonObject())return AdaptiveStockSurfaceStructure.Plan.unknown();
            var data=encoded.get().getAsJsonObject();
            if(!data.get("processors").getAsString().equals("riftstrata:world/corruption/preserve")||!data.get("projection").getAsString().equals("rigid"))return AdaptiveStockSurfaceStructure.Plan.unknown();
            var family=switch(data.get("location").getAsString()){
                case "riftstrata:world/corruption/rift_0"->AdaptiveSurfacePiece.Family.PURPLE_W;
                case "riftstrata:world/corruption/rift_1"->AdaptiveSurfacePiece.Family.PURPLE_E;
                case "riftstrata:world/corruption/nest_deep_0"->AdaptiveSurfacePiece.Family.CRIMSON_W;
                case "riftstrata:world/corruption/nest_deep_1"->AdaptiveSurfacePiece.Family.CRIMSON_E;
                default->null;
            };
            if(family==null||family.purple()!=purple)return AdaptiveStockSurfaceStructure.Plan.unknown();
            // Use the original Jigsaw-selected source, rotation, host and weight.
            // Only new starts get the expanded shell; the original templates and
            // serialized adaptive-piece family names remain valid for old worlds.
            family=switch(family){
                case PURPLE_W -> AdaptiveSurfacePiece.Family.PURPLE_COMPLEX_W;
                case PURPLE_E -> AdaptiveSurfacePiece.Family.PURPLE_COMPLEX_E;
                case CRIMSON_W -> AdaptiveSurfacePiece.Family.CRIMSON_COMPLEX_W;
                case CRIMSON_E -> AdaptiveSurfacePiece.Family.CRIMSON_COMPLEX_E;
                default -> throw new IllegalStateException("unexpected native corruption family");
            };
            data.addProperty("location",family.templateId());
            var alias=SinglePoolElement.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()),data).result();
            if(alias.isEmpty())return AdaptiveStockSurfaceStructure.Plan.unknown();
            var turn=source.getRotation();var offset=purple?new BlockPos(45,8,48):new BlockPos(43,0,43);
            var origin=source.getPosition().subtract(StructureTemplate.transform(offset,Mirror.NONE,turn,BlockPos.ZERO));
            var box=alias.get().getBoundingBox(c.structureTemplateManager(),origin,turn);
            source=new PoolElementStructurePiece(c.structureTemplateManager(),alias.get(),origin,source.getGroundLevelDelta(),turn,box);
            return AdaptiveBuriedSites.corruption(c,stub,source,family,confined);
        }catch(RuntimeException unavailable){return AdaptiveStockSurfaceStructure.Plan.unknown();}
    }
}
