package dev.riftstrata.world.farrift;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.riftstrata.Riftstrata;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.TreeMap;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** One original rigid village, with no changes to the existing five island placements. */
public final class SuspendedVillageStructure extends Structure {
    static final ResourceLocation VILLAGE = id("far_rift/sites/suspended_village");
    static final int SOURCE_OFFSET_Y = 1;
    private static final String AUTHORED =
        "a242abc876caaa307f7d46294720692e417ee5f2fab6ec2cfea2aefe1bec8910";
    private static final ResourceKey<NoiseGeneratorSettings> FAR_RIFT =
        ResourceKey.create(Registries.NOISE_SETTINGS,id("far_rift"));
    private static final ResourceKey<StructureTemplatePool> POOL =
        ResourceKey.create(Registries.TEMPLATE_POOL,VILLAGE);
    private static final Set<ResourceLocation> BIOMES =
        Set.of(id("far_rift_sky_isles"),id("far_rift_starlit_woods"));
    private record Neighbor(String set,String structure,int spacing,int separation,int salt) {}
    private static final Neighbor[] NEIGHBORS = {
        new Neighbor("far_rift_collapsed_palace","far_rift/sites/collapsed_palace",22,9,116630107),
        new Neighbor("far_rift_starlit_observatory","far_rift/sites/starlit_observatory",30,12,116630149),
        new Neighbor("far_rift_whale_skeleton","far_rift/sites/whale_skeleton",34,14,116630173),
        new Neighbor("far_rift_lost_shipyard","far_rift/sites/lost_shipyard",38,16,116630201),
        new Neighbor("far_rift_gate","far_rift_gate",46,18,18076291)
    };
    private static final Codec<SuspendedVillageStructure> CODEC=RecordCodecBuilder.create(i->i.group(
        settingsCodec(i), StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s->s.pool)
    ).apply(i,SuspendedVillageStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE,Riftstrata.ID);
    private static final RegistryObject<StructureType<SuspendedVillageStructure>> TYPE =
        TYPES.register("suspended_village",()->()->CODEC);

    private final Holder<StructureTemplatePool> pool;
    private SuspendedVillageStructure(StructureSettings s,Holder<StructureTemplatePool> p){super(s);pool=p;}
    private static ResourceLocation id(String name){return new ResourceLocation(Riftstrata.ID,name);}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        if (!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator generator)
            || !generator.stable(FAR_RIFT) || !pool.is(POOL) || !neighborsClear(c)) return Optional.empty();
        // Neither cut nor bury the original floor. Its y=0 blocks must replace air.
        var anchor=new BlockPos(c.chunkPos().getMiddleBlockX(),SOURCE_OFFSET_Y,c.chunkPos().getMiddleBlockZ());
        var layout=JigsawPlacement.addPieces(c,pool,Optional.empty(),1,anchor,false,
            Optional.of(Heightmap.Types.WORLD_SURFACE_WG),32);
        if(layout.isEmpty())return Optional.empty();
        var stub=layout.get();
        var at=stub.position();
        var biome=generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(at.getX()),
            QuartPos.fromBlock(at.getY()),QuartPos.fromBlock(at.getZ()),c.randomState().sampler());
        if(biome.unwrapKey().filter(k->BIOMES.contains(k.location())).isEmpty()||!c.validBiome().test(biome))
            return Optional.empty();
        var builder=stub.getPiecesBuilder();
        var pieces=builder.build().pieces();
        if(pieces.size()!=1 || !(pieces.get(0) instanceof PoolElementStructurePiece root)
            ||root.getElement().getClass()!=SinglePoolElement.class
            ||!CollapsedPalaceStructure.matches(root.getBoundingBox(),root.getPosition(),root.getRotation()))
            return Optional.empty();
        var p=root.getPosition();
        var cent=CollapsedPalaceStructure.world(p,root.getRotation(),8,0,9);
        int start=generator.getBaseHeight(cent.getX(),cent.getZ(),Heightmap.Types.WORLD_SURFACE_WG,
            c.heightAccessor(),c.randomState());
        if(p.getY()!=start || start<c.heightAccessor().getMinBuildHeight()+8
            || start+13>=c.heightAccessor().getMaxBuildHeight())return Optional.empty();
        var encoded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE,c.registryAccess()),
            (SinglePoolElement)root.getElement()).result();
        if(encoded.isEmpty() || !(encoded.get() instanceof CompoundTag row)
            || !row.getString("location").equals(VILLAGE.toString())
            || !row.getString("processors").equals("minecraft:empty")
            || !row.getString("projection").equals("rigid"))return Optional.empty();
        var template=c.structureTemplateManager().get(VILLAGE);
        if(template.isEmpty())return Optional.empty();
        var blocks=authoredBlocks(template.get().save(new CompoundTag()));
        if(blocks.isEmpty() || !terrain(p,root.getRotation(),blocks.get(),
            (x,z)->generator.getBaseColumn(x,z,c.heightAccessor(),c.randomState())))return Optional.empty();
        return Optional.of(new GenerationStub(stub.position(),Either.right(builder)));
    }

    private static boolean neighborsClear(GenerationContext c) {
        var sets=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        if(sets.containsKey(id("far_rift_sites")))return false;
        for(var spec:NEIGHBORS) {
            var set=sets.get(id(spec.set()));
            if(set==null || set.structures().size()!=1 || set.structures().get(0).weight()!=1
                || !set.structures().get(0).structure().is(ResourceKey.create(Registries.STRUCTURE,id(spec.structure())))
                || !(set.placement() instanceof RandomSpreadStructurePlacement actual))return false;
            var stock=new RandomSpreadStructurePlacement(spec.spacing(),spec.separation(),RandomSpreadType.LINEAR,spec.salt());
            var encoded=RandomSpreadStructurePlacement.CODEC.encodeStart(JsonOps.INSTANCE,actual).result();
            if(encoded.isEmpty()||!encoded.equals(RandomSpreadStructurePlacement.CODEC.encodeStart(JsonOps.INSTANCE,stock).result())
                ||StarlitObservatoryStructure.reserved(c.seed(),c.chunkPos(),stock))return false;
        }
        return true;
    }

    private record Row(BlockPos pos,String canonical) {}
    // A datapack cannot swap the known footprint, block states or two vanilla barrels under the same template ID.
    static Optional<Set<BlockPos>> authoredBlocks(CompoundTag source) {
        if(source.contains("palettes") || !source.contains("entities",Tag.TAG_LIST)
            ||!source.getList("entities",Tag.TAG_COMPOUND).isEmpty())return Optional.empty();
        var size=source.getList("size",Tag.TAG_INT);
        if(size.size()!=3||size.getInt(0)!=17||size.getInt(1)!=14||size.getInt(2)!=19)return Optional.empty();
        var palette=source.getList("palette",Tag.TAG_COMPOUND);
        var blocks=source.getList("blocks",Tag.TAG_COMPOUND);
        if(blocks.size()!=669)return Optional.empty();
        var seen=new HashSet<BlockPos>();
        var rows=new ArrayList<Row>();
        for(int i=0;i<blocks.size();i++){
            var b=blocks.getCompound(i);
            var xyz=b.getList("pos",Tag.TAG_INT);
            var state=b.getInt("state");
            if(xyz.size()!=3||!b.contains("state",Tag.TAG_INT)||state<0||state>=palette.size())return Optional.empty();
            var p=new BlockPos(xyz.getInt(0),xyz.getInt(1),xyz.getInt(2));
            if(!seen.add(p))return Optional.empty();
            var s=palette.getCompound(state);
            var name=s.getString("Name");
            var props=s.getCompound("Properties");
            var line=new StringBuilder().append(p.getX()).append(',').append(p.getY()).append(',')
                .append(p.getZ()).append('|').append(name).append('|');
            // Template load fills omitted stock defaults; compare both exact authored and
            // engine-serialized representations without tolerating any changed state.
            var canonical=new TreeMap<String,String>();
            if(name.equals("minecraft:dark_oak_fence"))
                for(var key:new String[]{"east","north","south","waterlogged","west"}) canonical.put(key,"false");
            if(name.equals("minecraft:stripped_spruce_log")) canonical.put("axis","y");
            for(var key:props.getAllKeys()) {
                if(!props.contains(key,Tag.TAG_STRING))return Optional.empty();
                canonical.put(key,props.getString(key));
            }
            canonical.forEach((key,value)->line.append(key).append('=').append(value).append(','));
            var n=b.getCompound("nbt");
            if(b.contains("nbt") && (!name.equals("minecraft:barrel")||n.size()!=2
                ||!n.getString("id").equals("minecraft:barrel")
                ||!n.getString("LootTable").equals("minecraft:chests/village/village_plains_house")))return Optional.empty();
            rows.add(new Row(p,line.append('|').append(n.getString("id")).append('|')
                .append(n.getString("LootTable")).append('\n').toString()));
        }
        rows.sort(Comparator.comparingInt((Row r)->r.pos().getX()).thenComparingInt(r->r.pos().getY())
            .thenComparingInt(r->r.pos().getZ()));
        try {
            var hash=MessageDigest.getInstance("SHA-256");
            for(var row:rows)hash.update(row.canonical().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash.digest()).equals(AUTHORED)?Optional.of(Set.copyOf(seen)):Optional.empty();
        } catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }

    static boolean terrain(BlockPos p,Rotation r,Set<BlockPos> writes,
                           java.util.function.BiFunction<Integer,Integer,NoiseColumn> columns) {
        var cached=new java.util.HashMap<Long,NoiseColumn>();
        java.util.function.BiFunction<Integer,Integer,NoiseColumn> load=(x,z)->{
            var w=CollapsedPalaceStructure.world(p,r,x,0,z);
            return cached.computeIfAbsent(BlockPos.asLong(w.getX(),0,w.getZ()),q->columns.apply(w.getX(),w.getZ()));
        };
        for(var b:writes) {
            var col=load.apply(b.getX(),b.getZ());
            if(!col.getBlock(p.getY()+b.getY()).isAir()||(b.getY()==0&&!ground(col,p.getY()-1)))return false;
        }
        for(int x=7;x<=8;x++)for(int z=-2;z<=20;z++){
            var col=load.apply(x,z);
            if(!col.getBlock(p.getY()+1).isAir()||!col.getBlock(p.getY()+2).isAir())return false;
            if((z<0||z>18)&&!ground(col,p.getY()))return false;
        }
        return true;
    }

    private static boolean ground(NoiseColumn c,int y) {
        var b=c.getBlock(y);
        return b.getFluidState().isEmpty()&&(b.is(Blocks.END_STONE)||b.is(Blocks.SMOOTH_BASALT)||b.is(Blocks.MOSS_BLOCK));
    }
}
