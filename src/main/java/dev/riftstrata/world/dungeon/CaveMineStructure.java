package dev.riftstrata.world.dungeon;

import com.mojang.serialization.JsonOps;
import dev.riftstrata.world.reshape.*;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Original double-level mine. It may only start when a dry, supported doorway faces existing space. */
public final class CaveMineStructure extends Structure {
    private static final Codec<CaveMineStructure> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i),
        StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
        HeightProvider.CODEC.fieldOf("start_height").forGetter(s -> s.startHeight)
    ).apply(i, CaveMineStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, "riftstrata");
    private static final RegistryObject<StructureType<CaveMineStructure>> TYPE =
        TYPES.register("cave_mine", () -> () -> CODEC);
    private static final ResourceKey<StructureSet> VANILLA_MINES = ResourceKey.create(
        Registries.STRUCTURE_SET, new ResourceLocation("minecraft", "mineshafts"));
    private static final Optional<StructurePlacement> STOCK_PLACEMENT = StructurePlacement.CODEC.parse(
        JsonOps.INSTANCE, JsonParser.parseString("""
        {"type":"minecraft:random_spread","frequency":0.004,"frequency_reduction_method":"legacy_type_3",
         "salt":0,"separation":0,"spacing":1}
        """)).result();

    private final Holder<StructureTemplatePool> startPool;
    private final HeightProvider startHeight;

    private CaveMineStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool,
                              HeightProvider startHeight) {
        super(settings);
        this.startPool=startPool;
        this.startHeight=startHeight;
    }

    public static void register(IEventBus bus) { TYPES.register(bus); MineCaveApronPiece.register(bus); }
    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){return AdaptiveStockSurfaceStructure.stub(nativePlan(c,null));}
    public AdaptiveStockSurfaceStructure.Plan nativePlan(GenerationContext c,ChunkGeneratorStructureState confined){
        int y=startHeight.sample(c.random(),new WorldGenerationContext(c.chunkGenerator(),c.heightAccessor()));
        if(y<-29||y>-12||!startPool.unwrapKey().map(k->k.location().equals(new ResourceLocation("riftstrata","ancient/expansion_mine"))).orElse(false)
                ||startPool.value().size()!=2)return AdaptiveStockSurfaceStructure.Plan.unknown();
        var optional=JigsawPlacement.addPieces(c,startPool,Optional.empty(),1,new BlockPos(c.chunkPos().getMinBlockX(),y,c.chunkPos().getMinBlockZ()),false,Optional.empty(),28);
        if(optional.isEmpty())return AdaptiveStockSurfaceStructure.Plan.unknown();
        var stub=optional.get();var pieces=stub.getPiecesBuilder().build().pieces();
        if(pieces.size()!=1||!(pieces.get(0) instanceof PoolElementStructurePiece root)||!root.getJunctions().isEmpty()
                ||!(root.getElement() instanceof SinglePoolElement element)||!exactDimensions(root))return AdaptiveStockSurfaceStructure.Plan.unknown();
        var raw=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()),element).result();
        if(raw.isEmpty()||!raw.get().isJsonObject())return AdaptiveStockSurfaceStructure.Plan.unknown();
        var data=raw.get().getAsJsonObject();if(!"minecraft:empty".equals(stringValue(data.get("processors")))||!"rigid".equals(stringValue(data.get("projection"))))return AdaptiveStockSurfaceStructure.Plan.unknown();
        var family=switch(stringValue(data.get("location"))){
            case "riftstrata:ancient/expansion_mine_0"->AdaptiveSurfacePiece.Family.MINE_W;
            case "riftstrata:ancient/expansion_mine_1"->AdaptiveSurfacePiece.Family.MINE_E;
            default->null;
        };
        return family==null?AdaptiveStockSurfaceStructure.Plan.unknown():AdaptiveBuriedSites.deepMine(c,stub,root,family,confined);
    }

    private static Optional<MineCaveApronPiece> sideDoor(GenerationContext c, PoolElementStructurePiece root, String id) {
        if(!MineCaveApronPiece.SIDE_TEMPLATE.toString().equals(id)) return Optional.empty();
        var candidate = new MineCaveApronPiece.Side(root.getPosition(), root.getRotation());
        if(!candidate.bounded()) return Optional.empty();
        var template = c.structureTemplateManager().get(MineCaveApronPiece.SIDE_TEMPLATE);
        if(template.isEmpty()) return Optional.empty();
        var bricks = template.get().filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.DEEPSLATE_BRICKS);
        // Independently bind the four remove positions plus the two sill and lintel cells to template records.
        for(int z=14; z<=15; z++) for(int y=0; y<=3; y++) {
            var local = new BlockPos(18,y,z);
            if(bricks.stream().noneMatch(b -> b.pos().equals(local) && b.nbt()==null)) return Optional.empty();
        }
        return Optional.of(new MineCaveApronPiece(candidate));
    }

    private static String stringValue(com.google.gson.JsonElement e) {
        return e!=null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : "";
    }

    private static boolean exactDimensions(PoolElementStructurePiece p) {
        var b=p.getBoundingBox();
        return b.getYSpan()==12 && ((b.getXSpan()==19 && b.getZSpan()==23) || (b.getXSpan()==23 && b.getZSpan()==19));
    }

    private static boolean dryThreshold(GenerationContext c,PoolElementStructurePiece root,int x0,int z,Map<Long,NoiseColumn> cache) {
        int floor=root.getPosition().getY();
        for(int x=x0;x<x0+3;x++) {
            var column=column(c,root,x,z,cache);
            if(!column.getBlock(floor+1).getFluidState().isEmpty() || !column.getBlock(floor+2).getFluidState().isEmpty())
                return false;
        }
        return true;
    }

    private static NoiseColumn column(GenerationContext c,PoolElementStructurePiece root,int x,int z,Map<Long,NoiseColumn> cache) {
        var p=root.getPosition().offset(StructureTemplate.transform(new BlockPos(x,0,z),Mirror.NONE,root.getRotation(),BlockPos.ZERO));
        long key=((long)p.getX()<<32) | Integer.toUnsignedLong(p.getZ());
        return cache.computeIfAbsent(key,ignored->c.chunkGenerator().getBaseColumn(
            p.getX(),p.getZ(),c.heightAccessor(),c.randomState()));
    }

    private static Optional<MineCaveApronPiece.Apron> usableApron(GenerationContext c,PoolElementStructurePiece root,int x0,int edge,int direction,Map<Long,NoiseColumn> cache) {
        int floor=root.getPosition().getY();
        boolean previous=false;
        for(int u=x0;u<x0+3;u++) {
            boolean clear=true;
            for(int n=1;n<=3 && clear;n++) {
                var column=column(c,root,u,edge+n*direction,cache);
                clear=naturalSupport(column.getBlock(floor)) && dryAir(column.getBlock(floor+1))
                    && dryAir(column.getBlock(floor+2));
            }
            if(previous && clear) {
                var aperture=root.getPosition().offset(StructureTemplate.transform(
                    new BlockPos(u-1,1,edge),Mirror.NONE,root.getRotation(),BlockPos.ZERO));
                var apron=new MineCaveApronPiece.Apron(aperture,root.getRotation().rotate(Direction.EAST),
                    root.getRotation().rotate(direction>0 ? Direction.SOUTH : Direction.NORTH));
                if(apron.bounded()) return Optional.of(apron);
            }
            previous=clear;
        }
        return Optional.empty();
    }

    private static boolean dryAir(BlockState s) {
        return s.isAir() && s.getFluidState().isEmpty();
    }

    static boolean naturalSupport(BlockState s) {
        return s.getFluidState().isEmpty() && (s.is(Blocks.STONE) || s.is(Blocks.DEEPSLATE)
            || s.is(Blocks.TUFF) || s.is(Blocks.CALCITE) || s.is(Blocks.GRANITE) || s.is(Blocks.ANDESITE)
            || s.is(Blocks.DIORITE) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.CLAY)
            || s.is(Blocks.MOSS_BLOCK));
    }

    private static boolean avoidsVanillaMineCandidates(GenerationContext c,RegistryOps<com.google.gson.JsonElement> ops) {
        var registry=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var single=registry.getHolder(VANILLA_MINES);
        if(single.isEmpty() || STOCK_PLACEMENT.isEmpty()) return false;
        var members=single.get().value().structures();
        if(members.size()!=2 || !matches(members.get(0),"mineshaft")
                || !matches(members.get(1),"mineshaft_mesa")) return false;
        var placement=StructurePlacement.CODEC.encodeStart(ops,single.get().value().placement()).result();
        var expected=StructurePlacement.CODEC.encodeStart(ops,STOCK_PLACEMENT.get()).result();
        if(placement.isEmpty() || !placement.equals(expected)) return false;
        var state=ChunkGeneratorStructureState.createForFlat(c.randomState(),c.seed(),
            c.chunkGenerator().getBiomeSource(),Stream.of(single.get()));
        // Vanilla examines starts out to eight chunks when adding structure references.
        // The rotated 19×23 mine footprint extends at most another two chunks from its anchor.
        return !state.hasStructureChunkInRange(single.get(),c.chunkPos().x,c.chunkPos().z,10);
    }

    private static boolean matches(StructureSet.StructureSelectionEntry a,String id) {
        return a.weight()==1 && a.structure().unwrapKey()
            .map(k->new ResourceLocation("minecraft",id).equals(k.location())).orElse(false);
    }
}
