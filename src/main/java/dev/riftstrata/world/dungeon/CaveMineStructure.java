package dev.riftstrata.world.dungeon;

import com.mojang.serialization.JsonOps;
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
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        int y=startHeight.sample(c.random(),new WorldGenerationContext(c.chunkGenerator(),c.heightAccessor()));
        if(y<-29 || y>-12) return Optional.empty();
        BlockPos anchor=new BlockPos(c.chunkPos().getMinBlockX(),y,c.chunkPos().getMinBlockZ());
        if(!startPool.unwrapKey().map(k->k.location().equals(
            new ResourceLocation("riftstrata","ancient/expansion_mine"))).orElse(false)) return Optional.empty();
        var optional=JigsawPlacement.addPieces(c,startPool,Optional.empty(),1,anchor,false,Optional.empty(),28);
        if(optional.isEmpty()) return Optional.empty();
        var stub=optional.get();
        var builder=stub.getPiecesBuilder();
        var pieces=builder.build().pieces();
        if(pieces.size()!=1 || !(pieces.get(0) instanceof PoolElementStructurePiece root)
                || !(root.getElement() instanceof SinglePoolElement element)) return Optional.empty();
        var ops=RegistryOps.create(JsonOps.INSTANCE,c.registryAccess());
        var serialized=SinglePoolElement.CODEC.encodeStart(ops,element).result();
        if(serialized.isEmpty() || !serialized.get().isJsonObject()) return Optional.empty();
        var object=serialized.get().getAsJsonObject();
        var id=object.get("location");
        if(id==null || !id.isJsonPrimitive() || !id.getAsJsonPrimitive().isString()) return Optional.empty();
        int front=switch(id.getAsString()) {
            case "riftstrata:ancient/expansion_mine_0" -> 7;
            case "riftstrata:ancient/expansion_mine_1" -> 11;
            default -> -1;
        };
        if(front<0 || !exactDimensions(root) || !root.getJunctions().isEmpty()
                || !"minecraft:empty".equals(stringValue(object.get("processors")))
                || !"rigid".equals(stringValue(object.get("projection")))) return Optional.empty();
        // Keep the original orientation when it is viable. Otherwise try just the
        // three other orientations of that same template at the same anchor and Y.
        Rotation original=root.getRotation();
        // A locate request checks many candidates. Do not build terrain columns for
        // a center that fails the original cave-biome rule.
        boolean stockMineChecked=false;
        Map<Long,NoiseColumn> sampledColumns=new HashMap<>();
        for(Rotation offset:new Rotation[]{Rotation.NONE,Rotation.CLOCKWISE_90,
                Rotation.CLOCKWISE_180,Rotation.COUNTERCLOCKWISE_90}) {
            Rotation facing=original.getRotated(offset);
            var alt=facing==original ? root : new PoolElementStructurePiece(c.structureTemplateManager(),
                element,root.getPosition(),root.getGroundLevelDelta(),facing,
                element.getBoundingBox(c.structureTemplateManager(),root.getPosition(),facing));
            var box=alt.getBoundingBox();
            if(!exactDimensions(alt)) continue;
            var center=new BlockPos((box.minX()+box.maxX())/2,stub.position().getY(),(box.minZ()+box.maxZ())/2);
            if(!c.validBiome().test(c.biomeSource().getNoiseBiome(center.getX()>>2,
                center.getY()>>2,center.getZ()>>2,c.randomState().sampler()))) continue;
            if(!stockMineChecked) {
                stockMineChecked=true;
                if(!avoidsVanillaMineCandidates(c,ops)) return Optional.empty();
            }
            var apron=usableApron(c,alt,front,0,-1,sampledColumns)
                .or(()->usableApron(c,alt,7,22,1,sampledColumns));
            if(apron.isEmpty() || !dryThreshold(c,alt,front,-1,sampledColumns)
                    || !dryThreshold(c,alt,7,23,sampledColumns)) continue;
            // Proof candidate only: attach a side door to a start already admitted by the unchanged original gate.
            // No fallback admission, extra candidate rotation, or terrain write is introduced here.
            var side = sideDoor(c, alt, id.getAsString());
            if(facing==original) {
                builder.addPiece(new MineCaveApronPiece(apron.get()));
                side.ifPresent(builder::addPiece);
                return Optional.of(new GenerationStub(stub.position(),Either.right(builder)));
            }
            return Optional.of(new GenerationStub(center,piecesBuilder -> {
                piecesBuilder.addPiece(alt);
                piecesBuilder.addPiece(new MineCaveApronPiece(apron.get()));
                side.ifPresent(piecesBuilder::addPiece);
            }));
        }
        return Optional.empty();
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
