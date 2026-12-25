package dev.riftstrata.world.farrift;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.riftstrata.Riftstrata;
import java.util.Optional;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import com.mojang.serialization.JsonOps;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import java.util.HashSet;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Narrow dedicated site: a naturally supported dry yard with no authored floor. */
public final class LostShipyardStructure extends Structure {
    private static final ResourceLocation YARD=new ResourceLocation(Riftstrata.ID,"far_rift/sites/lost_shipyard");
    private static final ResourceLocation COMPACT=YARD.withSuffix("_compact");
    private static final ResourceLocation RUPTURED=YARD.withSuffix("_ruptured");
    private static final ResourceKey<NoiseGeneratorSettings> FAR_RIFT=ResourceKey.create(
        Registries.NOISE_SETTINGS,new ResourceLocation(Riftstrata.ID,"far_rift"));
    private static final ResourceKey<StructureTemplatePool> POOL=ResourceKey.create(Registries.TEMPLATE_POOL,YARD);
    private static final Set<String> BIOMES=Set.of("riftstrata:far_rift_shattered_court","riftstrata:far_rift_void_wastes");
    private static final Map<BlockPos,String> FIXTURES=outline(false);
    private static final Map<BlockPos,String> RUPTURED_FIXTURES=outline(true);
    private static Map<BlockPos,String> outline(boolean ruptured){
        var map=new java.util.HashMap<BlockPos,String>();
        map.put(new BlockPos(4,1,10),"barrel:supply");
        map.put(new BlockPos(11,1,6),"barrel:treasure");
        map.put(new BlockPos(6,1,8),"sea_lantern");
        for(int z:new int[]{7,11}){
            for(int x:new int[]{5,11})for(int y=1;y<=4;y++)map.put(new BlockPos(x,y,z),"stripped_spruce_log:y");
            for(int x=5;x<=11;x++)map.put(new BlockPos(x,5,z),"stripped_spruce_log:x");
            map.put(new BlockPos(8,4,z),"chain:y");
        }
        for(int z=8;z<=10;z++)map.put(new BlockPos(8,5,z),"stripped_spruce_log:z");
        for(int x:new int[]{6,10})for(int z:new int[]{9,10})map.put(new BlockPos(x,1,z),"spruce_planks");
        if(ruptured){
            for(int x=5;x<=11;x++)map.remove(new BlockPos(x,5,7));
            for(int x:new int[]{5,11})map.remove(new BlockPos(x,4,7));
            for(int z=8;z<=10;z++)map.remove(new BlockPos(8,5,z));
            map.remove(new BlockPos(8,4,7));
        }
        return Map.copyOf(map);
    }
    static final RandomSpreadStructurePlacement COURT=new RandomSpreadStructurePlacement(22,9,RandomSpreadType.LINEAR,116630107);
    static final RandomSpreadStructurePlacement GATE=new RandomSpreadStructurePlacement(46,18,RandomSpreadType.LINEAR,18076291);
    static final RandomSpreadStructurePlacement OBS=new RandomSpreadStructurePlacement(30,12,RandomSpreadType.LINEAR,116630149);
    static final RandomSpreadStructurePlacement WHALE=new RandomSpreadStructurePlacement(34,14,RandomSpreadType.LINEAR,116630173);
    static final int RESERVATION=4;
    private static final Codec<LostShipyardStructure> CODEC=RecordCodecBuilder.create(i->i.group(
        settingsCodec(i),StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s->s.pool)
    ).apply(i,LostShipyardStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,Riftstrata.ID);
    private static final RegistryObject<StructureType<LostShipyardStructure>> TYPE=
        TYPES.register("lost_shipyard",()->()->CODEC);

    private final Holder<StructureTemplatePool> pool;
    private LostShipyardStructure(StructureSettings settings,Holder<StructureTemplatePool> pool){super(settings);this.pool=pool;}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        if(!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator generator)||!generator.stable(FAR_RIFT)||!pool.is(POOL))
            return Optional.empty();
        // Seat the gantry above continuous existing ground; its floor is entirely natural.
        var anchor=new BlockPos(c.chunkPos().getMiddleBlockX(),0,c.chunkPos().getMiddleBlockZ());
        var layout=JigsawPlacement.addPieces(c,pool,Optional.empty(),1,anchor,false,
            Optional.of(Heightmap.Types.WORLD_SURFACE_WG),32);
        if(layout.isEmpty())return Optional.empty();
        var stub=layout.get();
        var biome=c.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(stub.position().getX()),
            QuartPos.fromBlock(stub.position().getY()),QuartPos.fromBlock(stub.position().getZ()),c.randomState().sampler());
        if(biome.unwrapKey().filter(k->BIOMES.contains(k.location().toString())).isEmpty()||!c.validBiome().test(biome))return Optional.empty();
        var builder=stub.getPiecesBuilder();
        var pieces=builder.build().pieces();
        if(pieces.size()!=1||!(pieces.get(0) instanceof PoolElementStructurePiece root)
            ||root.getElement().getClass()!=SinglePoolElement.class
            ||!CollapsedPalaceStructure.matches(root.getBoundingBox(),root.getPosition(),root.getRotation()))return Optional.empty();
        var p=root.getPosition();
        if(p.getY()<c.heightAccessor().getMinBuildHeight()+8 || p.getY()+15>=c.heightAccessor().getMaxBuildHeight())
            return Optional.empty();
        if(!stockNeighbors(c)||reserved(c.seed(),c.chunkPos(),COURT)||reserved(c.seed(),c.chunkPos(),GATE)||reserved(c.seed(),c.chunkPos(),OBS)||reserved(c.seed(),c.chunkPos(),WHALE)
            ||terrain(p,root.getRotation(),(x,z)->generator.getBaseColumn(x,z,c.heightAccessor(),c.randomState()))!=Terrain.CLEAR)
            return Optional.empty();
        var elem=(SinglePoolElement)root.getElement();
        var encoded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE,c.registryAccess()),elem).result();
        if(encoded.isEmpty()||!(encoded.get() instanceof CompoundTag row)
            ||!row.getString("processors").equals("minecraft:empty")||!row.getString("projection").equals("rigid"))return Optional.empty();
        String name=row.getString("location");
        boolean ruptured=RUPTURED.toString().equals(name);
        if(!ruptured&&!COMPACT.toString().equals(name))return Optional.empty();
        var template=c.structureTemplateManager().get(ruptured?RUPTURED:COMPACT);
        if(template.isEmpty()||!authoredFootprint(template.get().save(new CompoundTag()),ruptured))return Optional.empty();
        return Optional.of(new GenerationStub(stub.position(),Either.right(builder)));
    }


    private static boolean stockNeighbors(GenerationContext c){
        var sets=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        if(sets.containsKey(new ResourceLocation(Riftstrata.ID,"far_rift_sites")))return false;
        return stockSet(sets.get(new ResourceLocation(Riftstrata.ID,"far_rift_collapsed_palace")),
            "far_rift/sites/collapsed_palace",COURT)
            &&stockSet(sets.get(new ResourceLocation(Riftstrata.ID,"far_rift_gate")),"far_rift_gate",GATE)
            &&stockSet(sets.get(new ResourceLocation(Riftstrata.ID,"far_rift_starlit_observatory")),
                "far_rift/sites/starlit_observatory",OBS)
            &&stockSet(sets.get(new ResourceLocation(Riftstrata.ID,"far_rift_whale_skeleton")),
                "far_rift/sites/whale_skeleton",WHALE);
    }

    private static boolean stockSet(net.minecraft.world.level.levelgen.structure.StructureSet set,
                                    String name,RandomSpreadStructurePlacement stock){
        if(set==null||set.structures().size()!=1||set.structures().get(0).weight()!=1
           ||!set.structures().get(0).structure().is(ResourceKey.create(Registries.STRUCTURE,
                new ResourceLocation(Riftstrata.ID,name)))
           ||!(set.placement() instanceof RandomSpreadStructurePlacement actual))return false;
        var encoded=RandomSpreadStructurePlacement.CODEC.encodeStart(JsonOps.INSTANCE,actual).result();
        return encoded.isPresent()&&encoded.equals(
            RandomSpreadStructurePlacement.CODEC.encodeStart(JsonOps.INSTANCE,stock).result());
    }

    // Reservation against the four pinned neighboring spreads, not a block/chunk scan.
    // 4 chunks conservatively encompass their anchor offsets, <=20-block authored
    // envelopes and vanilla ruined-ring beard padding. Farther cells cannot touch.
    static boolean reserved(long seed,ChunkPos at,RandomSpreadStructurePlacement placement){
        int spacing=placement.spacing();
        for(int x=Math.floorDiv(at.x-RESERVATION,spacing);x<=Math.floorDiv(at.x+RESERVATION,spacing);x++)
        for(int z=Math.floorDiv(at.z-RESERVATION,spacing);z<=Math.floorDiv(at.z+RESERVATION,spacing);z++){
            var q=placement.getPotentialStructureChunk(seed,x*spacing,z*spacing);
            if(Math.abs(q.x-at.x)<=RESERVATION&&Math.abs(q.z-at.z)<=RESERVATION)return true;
        }
        return false;
    }

    enum Terrain { CLEAR, PAD_UNSUPPORTED, PAD_BLOCKED, TERRACE_BLOCKED }
    static Terrain terrain(BlockPos p,Rotation r,BiFunction<Integer,Integer,NoiseColumn> reader) {
        int floor=p.getY();
        // Entire approach apron + gantry feet stand on the actual island. Exact
        // equality at floor level avoids inventing a flat path above stepped void.
        for(int x=4;x<=11;x++)for(int z=6;z<=12;z++){
            var at=CollapsedPalaceStructure.world(p,r,x,0,z);
            var column=reader.apply(at.getX(),at.getZ());
            if(!natural(column,floor))return Terrain.PAD_UNSUPPORTED;
            int top=x==8?6:3;
            if((z==7||z==11)&&x>=5)top=Math.max(top,6);
            for(int y=1;y<=top;y++)if(!column.getBlock(floor+y).isAir())return Terrain.PAD_BLOCKED;
        }
        return (approach(p,r,reader,false)||approach(p,r,reader,true))?Terrain.CLEAR:Terrain.TERRACE_BLOCKED;
    }
    static boolean approach(BlockPos p,Rotation r,BiFunction<Integer,Integer,NoiseColumn> reader,boolean north){
        return CollapsedPalaceStructure.terrace(p,r,reader,north);
    }
    private static boolean natural(NoiseColumn c,int y){
        var state=c.getBlock(y);
        return state.getFluidState().isEmpty()&&(state.is(Blocks.END_STONE)||state.is(Blocks.SMOOTH_BASALT));
    }

    static boolean authoredFootprint(CompoundTag source){
        return authoredFootprint(source,false);
    }
    static boolean authoredFootprint(CompoundTag source,boolean ruptured){
        var expectedLayout=ruptured?RUPTURED_FIXTURES:FIXTURES;
        if(source.contains("palettes")||!source.getList("entities",Tag.TAG_COMPOUND).isEmpty())return false;
        var palette=source.getList("palette",Tag.TAG_COMPOUND);
        var blocks=source.getList("blocks",Tag.TAG_COMPOUND);
        if(blocks.size()!=expectedLayout.size())return false;
        var seen=new HashSet<BlockPos>();
        for(int i=0;i<blocks.size();i++){
            var block=blocks.getCompound(i);var pos=block.getList("pos",Tag.TAG_INT);int state=block.getInt("state");
            if(pos.size()!=3||state<0||state>=palette.size())return false;
            var p=new BlockPos(pos.getInt(0),pos.getInt(1),pos.getInt(2));
            if(!seen.add(p))return false;
            String expected=expectedLayout.get(p);
            if(expected==null)return false;
            var stateTag=palette.getCompound(state);
            String[] fields=expected.split(":");
            if(!stateTag.getString("Name").equals("minecraft:"+fields[0]))return false;
            if(fields.length==2&&!fields[0].equals("barrel")&&!stateTag.getCompound("Properties").getString("axis").equals(fields[1]))return false;
            var props=stateTag.getCompound("Properties");
            if(fields[0].equals("chain")&&!props.getString("waterlogged").equals("false"))return false;
            if(fields[0].equals("barrel")){
                if(!props.getString("facing").equals("up")||!props.getString("open").equals("false"))return false;
                var n=block.getCompound("nbt");
                if(n.size()!=2||!n.getString("id").equals("minecraft:barrel")
                    ||(!n.getString("LootTable").equals("minecraft:chests/shipwreck_"+fields[1])
                        &&!n.getString("LootTable").equals("riftstrata:chests/wilderness/shipyard_"+fields[1])))return false;
            }else if(block.contains("nbt"))return false;
        }
        return true;
    }
}
