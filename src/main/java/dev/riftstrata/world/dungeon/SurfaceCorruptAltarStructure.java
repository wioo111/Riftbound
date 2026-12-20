package dev.riftstrata.world.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.*;
import net.minecraft.world.level.levelgen.structure.pools.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

/** A single bounded vanilla block altar, apart from rather than placed over the original corruption rift. */
public final class SurfaceCorruptAltarStructure extends Structure {
    static final int SALT = 17452085; // CRC32 & 0x7fffffff of riftstrata:corrupt_altar, fixed before seed inspection
    private static final String MOD = "riftstrata";
    private static final String NAME = "expansion_corrupt_altar";
    private static final Codec<SurfaceCorruptAltarStructure> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i),
        StructureTemplatePool.CODEC.fieldOf("west_pool").forGetter(s -> s.west),
        StructureTemplatePool.CODEC.fieldOf("east_pool").forGetter(s -> s.east)
    ).apply(i, SurfaceCorruptAltarStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, MOD);
    private static final RegistryObject<StructureType<SurfaceCorruptAltarStructure>> TYPE =
        TYPES.register("surface_corrupt_altar", () -> () -> CODEC);
    private static final Map<String, Integer> STOCK = Map.of("mineshafts",8,"ancient_cities",8,"villages",7,
        "pillager_outposts",7,"woodland_mansions",8,"trail_ruins",6,"ruined_portals",4,"ocean_monuments",6);
    private static final Map<String, Integer> MOD_SETS = Map.of("ancient_waystations",8,"corruption_rift",8,"crimson_nest",8,
        "expansion_mine",6,"far_rift_gate",5,"abandoned_farm",4,"abyss_trench",6,"shallow_supply",5,"expansion_dungeons_ocean",5);
    private static final Map<String, Integer> OPTIONAL_DUNGEONS = Map.of("expansion_prison",6,"expansion_library",6,"expansion_ice_temple",6);
    // The completed value does not retain the world's RandomState, generator, or registry.
    private record Rings(long seed,List<ChunkPos> points) {}
    private static final Map<RandomState,Rings> RINGS = new WeakHashMap<>();
    private final Holder<StructureTemplatePool> west,east;

    private SurfaceCorruptAltarStructure(StructureSettings settings, Holder<StructureTemplatePool> west, Holder<StructureTemplatePool> east) {
        super(settings); this.west=west; this.east=east;
    }
    public static void register(IEventBus bus) { TYPES.register(bus); }
    @Override public StructureType<?> type() { return TYPE.get(); }
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        if (!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator gen) || !gen.stable(NoiseGeneratorSettings.OVERWORLD)
                || !(c.biomeSource() instanceof net.minecraft.world.level.biome.MultiNoiseBiomeSource source)
                || !source.stable(net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists.OVERWORLD))
            return Optional.empty();
        var chunk=c.chunkPos();
        int x=chunk.getMiddleBlockX(),z=chunk.getMiddleBlockZ();
        int grade=gen.getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState())-1;
        if (grade<64 || grade>120 || !c.validBiome().test(c.biomeSource().getNoiseBiome(x>>2,(grade+1)>>2,z>>2,c.randomState().sampler()))
                || !avoids(c)) return Optional.empty();
        var random=new WorldgenRandom(new LegacyRandomSource(0));
        random.setLargeFeatureWithSalt(c.seed(),chunk.x,chunk.z,SALT^0x19cab401);
        int arm=random.nextInt(2),first=random.nextInt(4),front=arm==0?5:13;
        var holder=arm==0?west:east;
        if (holder.unwrapKey().filter(k->k.location().equals(new ResourceLocation(MOD,"ancient/"+NAME+"_"+arm))).isEmpty()
                || holder.value().size()!=1) return Optional.empty();
        var element=holder.value().getRandomTemplate(random);
        if (!(element instanceof SinglePoolElement) || element.getProjection()!=StructureTemplatePool.Projection.RIGID) return Optional.empty();
        for (int a=0;a<4;a++) {
            int direction=(first+a)%4;
            if (!fits(c,gen,x,grade,z,front,direction)) continue;
            Rotation r=Rotation.values()[direction];
            BlockPos origin=new BlockPos(x+dx(-front,1,direction),grade-13,z+dz(-front,1,direction));
            var bounds=element.getBoundingBox(c.structureTemplateManager(),origin,r);
            if (bounds.getYSpan()!=17 || (direction%2==0 ? bounds.getXSpan()!=19||bounds.getZSpan()!=23
                    : bounds.getXSpan()!=23||bounds.getZSpan()!=19)) return Optional.empty();
            return Optional.of(new GenerationStub(new BlockPos(x,grade+1,z), builder -> builder.addPiece(
                new PoolElementStructurePiece(c.structureTemplateManager(),element,origin,element.getGroundLevelDelta(),r,bounds))));
        }
        return Optional.empty();
    }
    static boolean avoids(GenerationContext c) {
        var reg=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        int x=c.chunkPos().x,z=c.chunkPos().z;
        if (!avoidsVanilla(c.randomState(),c.seed(),c.biomeSource(),reg.asLookup(),x,z)
            || !avoidsSpread(c.seed(),x,z,reg,MOD,MOD_SETS,false)
            || !avoidsSpread(c.seed(),x,z,reg,MOD,OPTIONAL_DUNGEONS,true)) return false;
        var strong=reg.getHolder(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("minecraft","strongholds")));
        if (strong.isEmpty() || !(strong.get().value().placement() instanceof ConcentricRingsStructurePlacement ring)
                || ring.count()<1 || ring.count()>128) return false;
        List<ChunkPos> points;
        synchronized (RINGS) {
            var cached=RINGS.get(c.randomState());
            if (cached==null || cached.seed()!=c.seed()){
                var filtered=reg.asLookup().filterElements(set->set==strong.get().value());
                var normal=ChunkGeneratorStructureState.createForNormal(c.randomState(),c.seed(),c.biomeSource(),filtered);
                var result=normal.getRingPositionsFor(ring);
                if (result==null || result.size()!=ring.count()) return false;
                cached=new Rings(c.seed(),List.copyOf(result));
                RINGS.put(c.randomState(),cached);
            }
            points=cached.points();
        }
        return points.stream().noneMatch(q->Math.abs(x-q.x)<=10 && Math.abs(z-q.z)<=10);
    }
    static boolean avoidsVanilla(RandomState random,long seed,net.minecraft.world.level.biome.BiomeSource source,
                                 HolderLookup<StructureSet> sets,int x,int z) {
        var spread=sets.filterElements(set->set.placement() instanceof RandomSpreadStructurePlacement);
        var state=ChunkGeneratorStructureState.createForNormal(random,seed,source,spread);
        for(var e:STOCK.entrySet()){
            var placement=sets.get(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("minecraft",e.getKey())));
            if(placement.isEmpty() || !(placement.get().value().placement() instanceof RandomSpreadStructurePlacement))return false;
            // Native frequencies matter: raw potential positions for the vanilla mineshaft cover every chunk.
            if(state.hasStructureChunkInRange(placement.get(),x,z,e.getValue()))return false;
        }
        return true;
    }
    private static boolean avoidsSpread(long seed,int x,int z,Registry<StructureSet> reg,String ns,
                                       Map<String,Integer> gates,boolean optional){
        for(var e:gates.entrySet()){
            var held=reg.getHolder(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation(ns,e.getKey())));
            if(held.isEmpty() && optional)continue;
            if(held.isEmpty() || !(held.get().value().placement() instanceof RandomSpreadStructurePlacement p))return false;
            int radius=e.getValue();
            for(int gx=Math.floorDiv(x-radius,p.spacing());gx<=Math.floorDiv(x+radius,p.spacing());gx++)
                for(int gz=Math.floorDiv(z-radius,p.spacing());gz<=Math.floorDiv(z+radius,p.spacing());gz++){
                    var pos=p.getPotentialStructureChunk(seed,gx*p.spacing(),gz*p.spacing());
                    if(Math.abs(x-pos.x)<=radius&&Math.abs(z-pos.z)<=radius)return false;
                }
        }
        return true;
    }
    static int dx(int u,int v,int r) { return switch(r){case 0->u;case 1->-v;case 2->-u;default->v;}; }
    static int dz(int u,int v,int r) { return switch(r){case 0->v;case 1->u;case 2->-v;default->-u;}; }
    static boolean solid(BlockState q) {
        return q.getFluidState().isEmpty() && (q.is(Blocks.STONE)||q.is(Blocks.DEEPSLATE)||q.is(Blocks.GRANITE)||
            q.is(Blocks.ANDESITE)||q.is(Blocks.DIORITE)||q.is(Blocks.TUFF)||q.is(Blocks.DIRT)||q.is(Blocks.GRASS_BLOCK)||
            q.is(Blocks.CLAY)||q.is(Blocks.SANDSTONE)||q.is(Blocks.COARSE_DIRT)||q.is(Blocks.ROOTED_DIRT));
    }
    static boolean fits(GenerationContext c,NoiseBasedChunkGenerator gen,int x,int y,int z,int front,int r) {
        return fits(gen,c.heightAccessor(),c.randomState(),x,y,z,front,r);
    }
    // Shared by native source-set and the offline QA; no live chunks are consulted or requested.
    static boolean fits(NoiseBasedChunkGenerator gen,LevelHeightAccessor height,RandomState random,int x,int y,int z,int front,int r) {
        var cols=new HashMap<Long,NoiseColumn>();
        java.util.function.BiFunction<Integer,Integer,NoiseColumn> col=(u,v)->{
            int xx=x+dx(u,v,r),zz=z+dz(u,v,r);
            return cols.computeIfAbsent(((long)xx<<32)^Integer.toUnsignedLong(zz),k->gen.getBaseColumn(xx,zz,height,random));};
        if (!solid(col.apply(0,0).getBlock(y))) return false;
        // The authored stair is only one block wide. Check the reversible centerline and its headroom;
        // neighboring banks need not be traversable or level with that working lane.
        int previous=y;
        for (int v=0;v>=-3;v--){
            int exterior=gen.getBaseHeight(x+dx(0,v,r),z+dz(0,v,r),Heightmap.Types.WORLD_SURFACE_WG,height,random)-1;
            if(Math.abs(exterior-previous)>1 || !solid(col.apply(0,v).getBlock(exterior)))return false;
            for (int h=1;h<=3;h++)if(!col.apply(0,v).getBlock(exterior+h).isAir())return false;
            if(exterior>previous && !col.apply(0,v+1).getBlock(exterior+2).isAir())return false;
            if(exterior<previous && !col.apply(0,v).getBlock(previous+2).isAir())return false;
            previous=exterior;
        }
        // Sample side/roof contour; the full wet/foundation sweep below is stricter.
        for (int u=-front;u<=18-front;u+=3) for (int v=1;v<=23;v+=3)
            if (gen.getBaseHeight(x+dx(u,v,r),z+dz(u,v,r),Heightmap.Types.WORLD_SURFACE_WG,height,random)-1<y-2) return false;
        for (int u=-front-1;u<=19-front;u++) for (int v=0;v<=24;v++) {
            var column=col.apply(u,v);
            if (u>=-front&&u<=18-front&&v>=1&&v<=23&&!solid(column.getBlock(y-14)))return false;
            for (int h=-13;h<=3;h++) {
                var q=column.getBlock(y+h);
                if (!q.getFluidState().isEmpty()||q.is(Blocks.BEDROCK)) return false;
            }
        }
        return true;
    }
}
