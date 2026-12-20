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
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;
/** A single rigid pool piece with its own bounded stair aperture; no carve-stage dependencies. */
public final class ShallowPrisonStructure extends Structure {
    private static final int SALT = 1104661428; // CRC32 of riftstrata:shallow_prison
    private static final String MOD = "riftstrata";
    private static final Codec<ShallowPrisonStructure> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i),
        StructureTemplatePool.CODEC.fieldOf("west_pool").forGetter(s -> s.west),
        StructureTemplatePool.CODEC.fieldOf("east_pool").forGetter(s -> s.east)
    ).apply(i, ShallowPrisonStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, MOD);
    private static final RegistryObject<StructureType<ShallowPrisonStructure>> TYPE = TYPES.register("shallow_prison", () -> () -> CODEC);
    private static final Map<String, Integer> STOCK = Map.of("mineshafts",10,"ancient_cities",8,"villages",7,
        "pillager_outposts",7,"woodland_mansions",8,"trail_ruins",6,"ruined_portals",4,"ocean_monuments",6,"strongholds",10);
    private static final Map<String, Integer> NEARBY = Map.of("abandoned_farm",4,"ancient_waystations",5,
        "expansion_mine",5,"corruption_rift",8,"crimson_nest",8,"far_rift_gate",5,
        "abyss_trench",6,"shallow_supply",5,"expansion_dungeons_ocean",5);
    private final Holder<StructureTemplatePool> west,east;
    private ShallowPrisonStructure(StructureSettings settings, Holder<StructureTemplatePool> west, Holder<StructureTemplatePool> east) {
        super(settings); this.west=west; this.east=east;
    }
    public static void register(IEventBus bus) { TYPES.register(bus); }
    @Override public StructureType<?> type() { return TYPE.get(); }
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        if (!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator generator)) return Optional.empty();
        var chunk=c.chunkPos();
        int x=chunk.getMiddleBlockX(),z=chunk.getMiddleBlockZ();
        if (!host(c,x,80,z)) return Optional.empty();
        var random=new WorldgenRandom(new LegacyRandomSource(0));
        random.setLargeFeatureWithSalt(c.seed(),chunk.x,chunk.z,SALT^0x0102aba3);
        int arm=random.nextInt(2),first=random.nextInt(4),front=arm==0?9:14;
        int grade=generator.getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState())-1;
        if (grade<64 || grade>128 || !host(c,x,grade,z) || !avoids(c)) return Optional.empty();
        var holder=arm==0?west:east;
        String name="ancient/expansion_prison_"+arm;
        if (holder.unwrapKey().filter(k->k.location().equals(new ResourceLocation(MOD,name))).isEmpty()
            || holder.value().size()!=1) return Optional.empty();
        var element=holder.value().getRandomTemplate(random);
        if (!(element instanceof SinglePoolElement) || element.getProjection()!=StructureTemplatePool.Projection.RIGID) return Optional.empty();
        for (int a=0;a<4;a++) {
            int direction=(first+a)%4;
            if (!fits(c,generator,x,grade,z,front,direction)) continue;
            Rotation r=Rotation.values()[direction];
            BlockPos origin=new BlockPos(x+dx(-front,1,direction),grade-7,z+dz(-front,1,direction));
            var bounds=element.getBoundingBox(c.structureTemplateManager(),origin,r);
            if (bounds.getYSpan()!=10 || (direction%2==0 ? bounds.getXSpan()!=19||bounds.getZSpan()!=23 : bounds.getXSpan()!=23||bounds.getZSpan()!=19)) return Optional.empty();
            return Optional.of(new GenerationStub(new BlockPos(x,grade+1,z), builder -> builder.addPiece(
                new PoolElementStructurePiece(c.structureTemplateManager(),element,origin,element.getGroundLevelDelta(),r,bounds))));
        }
        return Optional.empty();
    }
    private static boolean host(GenerationContext c,int x,int y,int z) {
        return c.validBiome().test(c.biomeSource().getNoiseBiome(x>>2,y>>2,z>>2,c.randomState().sampler()));
    }
    private static boolean avoids(GenerationContext c) {
        var reg=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        int x=c.chunkPos().x,z=c.chunkPos().z;
        for (var entry:NEARBY.entrySet()) {
            var key=ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation(MOD,entry.getKey()));
            var h=reg.getHolder(key);
            if (h.isEmpty() || !(h.get().value().placement() instanceof RandomSpreadStructurePlacement p)) return false;
            int radius=entry.getValue();
            for (int rx=Math.floorDiv(x-radius,p.spacing());rx<=Math.floorDiv(x+radius,p.spacing());rx++) {
                for (int rz=Math.floorDiv(z-radius,p.spacing());rz<=Math.floorDiv(z+radius,p.spacing());rz++) {
                    var candidate=p.getPotentialStructureChunk(c.seed(),rx*p.spacing(),rz*p.spacing());
                    if (Math.abs(x-candidate.x)<=radius && Math.abs(z-candidate.z)<=radius) return false;
                }
            }
        }
        var loaded=new ArrayList<Holder<StructureSet>>();
        for (String key:STOCK.keySet()) {
            var h=reg.getHolder(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("minecraft",key)));
            if (h.isEmpty()) return false;
            loaded.add(h.get());
        }
        var s=ChunkGeneratorStructureState.createForFlat(c.randomState(),c.seed(),c.biomeSource(),loaded.stream());
        for (var h:loaded) if (s.hasStructureChunkInRange(h,x,z,STOCK.get(h.unwrapKey().orElseThrow().location().getPath()))) return false;
        return true;
    }
    private static int dx(int u,int v,int r) { return switch(r){case 0->u;case 1->-v;case 2->-u;default->v;}; }
    private static int dz(int u,int v,int r) { return switch(r){case 0->v;case 1->u;case 2->-v;default->-u;}; }
    private static boolean footing(BlockState q) {
        return q.getFluidState().isEmpty() && (q.is(Blocks.STONE)||q.is(Blocks.DEEPSLATE)||q.is(Blocks.GRANITE)||
            q.is(Blocks.ANDESITE)||q.is(Blocks.DIORITE)||q.is(Blocks.TUFF)||q.is(Blocks.DIRT)||q.is(Blocks.GRASS_BLOCK)||
            q.is(Blocks.CLAY)||q.is(Blocks.SANDSTONE)||q.is(Blocks.COARSE_DIRT)||q.is(Blocks.ROOTED_DIRT));
    }
    private static boolean fits(GenerationContext c,NoiseBasedChunkGenerator gen,int x,int y,int z,int front,int r) {
        var cols=new HashMap<Long,NoiseColumn>();
        java.util.function.BiFunction<Integer,Integer,NoiseColumn> col=(u,v)->{
            int xx=x+dx(u,v,r),zz=z+dz(u,v,r);
            return cols.computeIfAbsent(((long)xx<<32)^Integer.toUnsignedLong(zz),k->gen.getBaseColumn(xx,zz,c.heightAccessor(),c.randomState()));};
        if (!footing(col.apply(0,0).getBlock(y))) return false;
        for (int u=-1;u<=1;u++) for (int v=-1;v<=0;v++) for (int h=1;h<=3;h++)
            if (!col.apply(u,v).getBlock(y+h).isAir()) return false;
        if (!col.apply(0,1).getBlock(y+3).isAir()) return false;
        for (int u=-front;u<=18-front;u+=3) for (int v=1;v<=23;v+=3)
            if (gen.getBaseHeight(x+dx(u,v,r),z+dz(u,v,r),Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState())-1<y-2) return false;
        for (int u=-front-1;u<=19-front;u++) for (int v=0;v<=24;v++) {
            var column=col.apply(u,v);
            if (u>=-front&&u<=18-front&&v>=1&&v<=23&&!footing(column.getBlock(y-8))) return false;
            for (int h=-7;h<=1;h++) {
                var q=column.getBlock(y+h);
                if (!q.getFluidState().isEmpty()||q.is(Blocks.BEDROCK)) return false;
            }
        }
        return true;
    }
}
