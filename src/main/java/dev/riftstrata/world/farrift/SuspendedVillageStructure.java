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

/** One split deck and bounded stock pier pieces; no changes to sibling placements. */
public final class SuspendedVillageStructure extends Structure {
    static final ResourceLocation VILLAGE = id("far_rift/sites/suspended_village");
    private static final ResourceLocation DECK = id("far_rift/sites/village_split/deck");
    private static final ResourceLocation COURTYARD = id("far_rift/sites/village_split/deck_courtyard");
    static final int SOURCE_OFFSET_Y = 1;
    private static final String AUTHORED =
        "c59986f05c25f9df7d7af4f3155d4d10bb1159ec4e00bb9da95a315f0e9bd959";
    private static final String AUTHORED_COURTYARD =
        "7ef664929481bdc06ad98f4c6720e4cff5032091de3ab53fc02979985becfc68";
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
        new Neighbor("far_rift_gate","far_rift_gate",46,18,18076291),
        new Neighbor("far_rift_relay","far_rift_relay",37,14,127384133)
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
        // Keep the original random spread, Jigsaw rotation and projected start as the datum.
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
            || !row.getString("processors").equals("minecraft:empty")
            || !row.getString("projection").equals("rigid"))return Optional.empty();
        String name=row.getString("location");
        boolean courtyard=COURTYARD.toString().equals(name);
        if(!courtyard&&!DECK.toString().equals(name))return Optional.empty();
        var template=c.structureTemplateManager().get(courtyard?COURTYARD:DECK);
        if(template.isEmpty())return Optional.empty();
        var blocks=authoredBlocks(template.get().save(new CompoundTag()),courtyard);
        if(blocks.isEmpty())return Optional.empty();
        var clearance=reservedClearance(blocks.get(),courtyard);

        // This performs no level read/write: fixed native rotation, one bounded height choice.
        var columns=new java.util.HashMap<Long,NoiseColumn>();
        java.util.function.BiFunction<Integer,Integer,NoiseColumn> load=(x,z)->columns.computeIfAbsent(
            BlockPos.asLong(x,0,z),key->generator.getBaseColumn(x,z,c.heightAccessor(),c.randomState()));
        for(int rise=0;rise<=2;rise++) {
            var deck=p.above(rise);
            if(deck.getY()+13>=c.heightAccessor().getMaxBuildHeight())return Optional.empty();
            var shiftedBiome=generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(at.getX()),
                QuartPos.fromBlock(at.getY()+rise),QuartPos.fromBlock(at.getZ()),c.randomState().sampler());
            if(shiftedBiome.unwrapKey().filter(k->BIOMES.contains(k.location())).isEmpty()
                || !c.validBiome().test(shiftedBiome))continue;
            var posts=plan(deck,root.getRotation(),clearance,load);
            if(posts.isEmpty())continue;
            var placed=new ArrayList<PoolElementStructurePiece>();
            for(var pier:posts.get()){
                if(pier.depth()==0)continue;
                var location=id("far_rift/sites/village_split/pier_"+pier.depth());
                var body=c.structureTemplateManager().get(location);
                if(body.isEmpty()||!validPier(body.get().save(new CompoundTag()),pier.depth()))return Optional.empty();
                var tag=new CompoundTag();
                tag.putString("location",location.toString());
                tag.putString("processors","minecraft:empty");
                tag.putString("projection","rigid");
                var element=SinglePoolElement.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE,c.registryAccess()),tag).result();
                if(element.isEmpty())return Optional.empty();
                var bottom=CollapsedPalaceStructure.world(deck,root.getRotation(),pier.x(),0,pier.z())
                    .below(pier.depth());
                var box=element.get().getBoundingBox(c.structureTemplateManager(),bottom,Rotation.NONE);
                if(box.minX()!=bottom.getX()||box.maxX()!=bottom.getX()
                    ||box.minZ()!=bottom.getZ()||box.maxZ()!=bottom.getZ()
                    ||box.minY()!=bottom.getY()||box.maxY()!=deck.getY()-1)return Optional.empty();
                // Native PIECE saved under the same StructureStart as the deck, rotated XZ above.
                // Every vertical piece is exactly one column and the stock piece clips to its target chunk.
                placed.add(new PoolElementStructurePiece(c.structureTemplateManager(),element.get(),bottom,1,
                    Rotation.NONE,box));
            }
            root.move(0,rise,0);
            for(var piece:placed)builder.addPiece(piece);
            return Optional.of(new GenerationStub(stub.position().above(rise),Either.right(builder)));
        }
        return Optional.empty();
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
        return authoredBlocks(source,false);
    }

    static Optional<Set<BlockPos>> authoredBlocks(CompoundTag source,boolean courtyard) {
        if(source.contains("palettes") || !source.contains("entities",Tag.TAG_LIST)
            ||!source.getList("entities",Tag.TAG_COMPOUND).isEmpty())return Optional.empty();
        var size=source.getList("size",Tag.TAG_INT);
        if(size.size()!=3||size.getInt(0)!=17||size.getInt(1)!=14||size.getInt(2)!=19)return Optional.empty();
        var palette=source.getList("palette",Tag.TAG_COMPOUND);
        var blocks=source.getList("blocks",Tag.TAG_COMPOUND);
        if(blocks.size()!=(courtyard?299:318))return Optional.empty();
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
            return HexFormat.of().formatHex(hash.digest()).equals(courtyard?AUTHORED_COURTYARD:AUTHORED)
                ?Optional.of(Set.copyOf(seen)):Optional.empty();
        } catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }

    static Set<BlockPos> reservedClearance(Set<BlockPos> authored,boolean courtyard){
        if(!courtyard)return authored;
        var reserved=new HashSet<>(authored);
        // The missing west roof exposes sky; it does not admit a hillside or
        // change deck height, footing or overlap acceptance. No blocks are written here.
        for(int z=2;z<=6;z++){
            reserved.add(new BlockPos(3,5,z));
            reserved.add(new BlockPos(4,6,z));
            reserved.add(new BlockPos(5,5,z));
        }
        for(int x:new int[]{2,6})for(int z:new int[]{2,6})reserved.add(new BlockPos(x,5,z));
        return Set.copyOf(reserved);
    }

    static record Pier(int x,int z,int depth) {}
    private static final int[][] BEARINGS={{3,3},{3,6},{8,0},{8,6},{8,12},{8,18},{13,12},{13,15}};

    static Optional<java.util.List<Pier>> plan(BlockPos p,Rotation r,Set<BlockPos> writes,
                           java.util.function.BiFunction<Integer,Integer,NoiseColumn> columns) {
        java.util.function.BiFunction<Integer,Integer,NoiseColumn> load=(x,z)->{
            var w=CollapsedPalaceStructure.world(p,r,x,0,z);
            return columns.apply(w.getX(),w.getZ());
        };
        int y=p.getY();
        for(var b:writes)if(!load.apply(b.getX(),b.getZ()).getBlock(y+b.getY()).isAir())return Optional.empty();
        for(var b:writes)if(b.getY()==0&&!writes.contains(b.above())&&!writes.contains(b.above(2))) {
            var col=load.apply(b.getX(),b.getZ());
            if(!col.getBlock(y+1).isAir()||!col.getBlock(y+2).isAir())return Optional.empty();
        }
        var posts=new ArrayList<Pier>(8);
        for(var at:BEARINGS){
            var col=load.apply(at[0],at[1]);
            int d=0;while(d<3&&col.getBlock(y-1-d).isAir())d++;
            if(!ground(col,y-1-d)||!ground(col,y-2-d))return Optional.empty();
            posts.add(new Pier(at[0],at[1],d));
        }
        int[][] grade=new int[2][4];
        int[] ends={-2,-1,19,20};
        for(int i=0;i<2;i++)for(int j=0;j<4;j++){
            var col=load.apply(7+i,ends[j]);boolean found=false;
            for(int dy=1;dy>=-1;dy--)if(ground(col,y+dy)&&col.getBlock(y+dy+1).isAir()
                    &&col.getBlock(y+dy+2).isAir()){
                grade[i][j]=dy;found=true;break;
            }
            if(!found)return Optional.empty();
        }
        for(int i=0;i<2;i++){
            if(!stepClear(load,7+i,ends[0],grade[i][0],7+i,ends[1],grade[i][1],y)
                ||!stepClear(load,7+i,ends[1],grade[i][1],7+i,0,0,y)
                ||!stepClear(load,7+i,18,0,7+i,ends[2],grade[i][2],y)
                ||!stepClear(load,7+i,ends[2],grade[i][2],7+i,ends[3],grade[i][3],y))return Optional.empty();
        }
        for(int j=0;j<4;j++)if(Math.abs(grade[0][j]-grade[1][j])>1)return Optional.empty(); // No lateral step is part of either accepted lane.
        return Optional.of(java.util.List.copyOf(posts));
    }

    private static boolean stepClear(java.util.function.BiFunction<Integer,Integer,NoiseColumn> load,
                          int ax,int az,int ay,int bx,int bz,int by,int deck){
        if(Math.abs(ay-by)>1)return false;
        if(ay==by)return true;
        return ay<by?load.apply(ax,az).getBlock(deck+ay+3).isAir()
            :load.apply(bx,bz).getBlock(deck+by+3).isAir();
    }

    private static boolean validPier(CompoundTag n,int depth){
        if(depth<1||depth>3||n.contains("palettes")||!n.contains("entities",Tag.TAG_LIST)
             ||!n.getList("entities",Tag.TAG_COMPOUND).isEmpty())return false;
        var size=n.getList("size",Tag.TAG_INT);
        if(size.size()!=3||size.getInt(0)!=1||size.getInt(1)!=depth||size.getInt(2)!=1)return false;
        var palette=n.getList("palette",Tag.TAG_COMPOUND);
        if(palette.size()!=1)return false;
        var state=palette.getCompound(0);
        if(!state.getString("Name").equals("minecraft:stripped_spruce_log")
            ||state.size()!=2||!state.contains("Properties",Tag.TAG_COMPOUND)
            ||state.getCompound("Properties").size()!=1
            ||!state.getCompound("Properties").getString("axis").equals("y"))return false;
        var blocks=n.getList("blocks",Tag.TAG_COMPOUND);
        if(blocks.size()!=depth)return false;
        int bits=0;
        for(int i=0;i<blocks.size();i++){
            var row=blocks.getCompound(i);var pos=row.getList("pos",Tag.TAG_INT);
            if(row.size()!=2||!row.contains("state",Tag.TAG_INT)||row.getInt("state")!=0
                ||pos.size()!=3||pos.getInt(0)!=0||pos.getInt(2)!=0
                ||pos.getInt(1)<0||pos.getInt(1)>=depth)return false;
            bits|=1<<pos.getInt(1);
        }
        return bits==(1<<depth)-1;
    }

    private static boolean ground(NoiseColumn c,int y) {
        var b=c.getBlock(y);
        return b.getFluidState().isEmpty()&&(b.is(Blocks.END_STONE)||b.is(Blocks.SMOOTH_BASALT)||b.is(Blocks.MOSS_BLOCK));
    }
}
