package dev.riftstrata.world.abyss;

import com.mojang.serialization.Codec;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

/** A bounded terrain eligibility check, followed by one ordinary vanilla pool piece. */
public final class AbyssTrench extends Structure {
    private static final String MOD = "riftstrata";
    private static final Codec<AbyssTrench> CODEC = simpleCodec(AbyssTrench::new);
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, MOD);
    private static final net.minecraftforge.registries.RegistryObject<StructureType<?>> TYPE =
        TYPES.register("abyss_trench", () -> (StructureType<AbyssTrench>) () -> CODEC);
    private static final ResourceKey<StructureTemplatePool> POOL = ResourceKey.create(Registries.TEMPLATE_POOL,
        new ResourceLocation(MOD, "abyss/trench"));
    private static final ResourceLocation WRECK_POCKET = new ResourceLocation(MOD,"abyss/trench_living_wreck_pocket");
    private static final long POCKET_SALT = 0x575245434bL;
    private static final int HALF_X = 15, HALF_Z = 14, BOTTOM = 48;

    public static void register(IEventBus bus) { TYPES.register(bus); }

    public AbyssTrench(StructureSettings settings) { super(settings); }

    @Override public StructureType<?> type() { return TYPE.get(); }

    // Noise columns read no live chunk. Use block states directly and require an uninterrupted
    // sea-to-floor column below exposed water, rather than accepting a heightmap-only guess.
    static int continuousWaterDepth(NoiseColumn column, int sea) {
        if (!column.getBlock(sea).isAir()) return -1;
        for (int depth = 0; depth <= 39; depth++) {
            var state = column.getBlock(sea - 1 - depth);
            if (!state.is(Blocks.WATER)) {
                return !state.isAir() && !(state.getBlock() instanceof LiquidBlock) && state.getFluidState().isEmpty() ? depth : -1;
            }
        }
        return -1;
    }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        var plan=nativePlan(c,null);
        if(plan.verdict()!=dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.CLEAR||plan.pieces().isEmpty())return Optional.empty();
        return Optional.of(new GenerationStub(plan.point(),builder->plan.pieces().forEach(builder::addPiece)));
    }
    public static MarineAdaptivePiece.Plan nativePlan(GenerationContext c,net.minecraft.world.level.chunk.ChunkGeneratorStructureState confined){
        var unknown=dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.UNKNOWN;
        var conflict=dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.CONFLICT;
        var clear=dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.CLEAR;
        try{
            var g=c.chunkGenerator();int sea=g.getSeaLevel(),lo=c.heightAccessor().getMinBuildHeight()+1,hi=c.heightAccessor().getMaxBuildHeight()-1;
            if(hi-lo<54)return MarineAdaptivePiece.Plan.failure(conflict); // real world bounds only
            int base=Math.max(lo,Math.min(hi-52,sea-BOTTOM));
            int cx=c.chunkPos().getMiddleBlockX(),cz=c.chunkPos().getMiddleBlockZ();
            var point=new BlockPos(cx,Math.max(lo,Math.min(hi,sea-12)),cz);
            if(!c.validBiome().test(c.biomeSource().getNoiseBiome(cx>>2,point.getY()>>2,cz>>2,c.randomState().sampler())))return MarineAdaptivePiece.Plan.failure(conflict);
            var pool=c.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).getHolder(POOL);
            if(pool.isEmpty()||pool.get().value().size()==0)return MarineAdaptivePiece.Plan.failure(unknown);
            var elem=pool.get().value().getRandomTemplate(c.random());
            var enc=StructurePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()),elem).result();
            if(enc.isEmpty()||!enc.get().isJsonObject())return MarineAdaptivePiece.Plan.failure(unknown);
            var j=enc.get().getAsJsonObject();
            if(!matches(j.get("element_type"),"minecraft:single_pool_element")||!matches(j.get("processors"),"minecraft:empty")||!matches(j.get("projection"),"rigid"))return MarineAdaptivePiece.Plan.failure(unknown);
            String root;
            if(matches(j.get("location"),"riftstrata:abyss/trench_living"))root=RandomSource.create(c.seed()^c.chunkPos().toLong()^POCKET_SALT).nextInt(4)==0?"abyss/trench_living_wreck_pocket_route":"abyss/trench_living_route";
            else if(matches(j.get("location"),"riftstrata:abyss/thermal_living"))root="abyss/thermal_living_route";
            else return MarineAdaptivePiece.Plan.failure(unknown);
            var center=new BlockPos(cx,base,cz);var survey=confined==null?dev.riftstrata.world.reshape.NativeStructureProtection.begin(c):dev.riftstrata.world.reshape.NativeStructureProtection.begin(c,confined);
            int first=RandomSource.create(c.seed()^c.chunkPos().toLong()^0x4d4152494e45L).nextBoolean()?1:-1;boolean unresolved=false;
            // Original deterministic sign and unrotated layout first; retain
            // all 62 pieces and try its rigid quarter turns before reversing
            // the old signed district arrangement. No new native root or seed.
            for(int sign:new int[]{first,-first})for(var quarter:new Rotation[]{Rotation.NONE,Rotation.CLOCKWISE_90,Rotation.CLOCKWISE_180,Rotation.COUNTERCLOCKWISE_90}){
                // Every orientation samples its actual transformed 3×3 wet
                // surface mouth, not the original asymmetric x/z coordinates.
                int surface=Integer.MIN_VALUE;
                for(int x=3;x<=5;x++)for(int z=7;z<=9;z++){
                    var q=center.offset(OceanDistrictLayout.rotate(new BlockPos(x-15,0,z-14),quarter));
                    surface=Math.max(surface,g.getBaseHeight(q.getX(),q.getZ(),net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState()));
                }
                int upper=Math.min(hi,Math.max(base+48,surface-1));
                var p=OceanDistrictLayout.build(c,center,root,sign,upper,quarter);if(p.isEmpty()){unresolved=true;continue;}
                var v=MarineAdaptivePiece.stockCity(c,survey,p.get());
                if(v==clear)v=MarineAdaptivePiece.higher(c,survey,p.get(),"riftstrata:abyss_trench");
                if(v==clear)return new MarineAdaptivePiece.Plan(clear,p.get(),point);
                if(v==unknown)unresolved=true;
            }
            return MarineAdaptivePiece.Plan.failure(unresolved?unknown:conflict);
        }catch(RuntimeException unavailable){return MarineAdaptivePiece.Plan.failure(unknown);}
    }
    private static boolean originalExtent(BoundingBox box) {
        return box.getXSpan() == HALF_X * 2 + 1 && box.getZSpan() == HALF_Z * 2 + 1 && box.getYSpan() == 53;
    }

    private static StructurePoolElement wreckPocketOrOriginal(GenerationContext c, BlockPos anchor,
                                                               StructurePoolElement original) {
        // Do not consume the legacy draw. Reject all non-stock or modified-processor selections.
        if (RandomSource.create(c.seed() ^ c.chunkPos().toLong() ^ POCKET_SALT).nextInt(4) != 0)
            return original;
        var serialized = StructurePoolElement.CODEC
            .encodeStart(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()), original).result();
        if (serialized.isEmpty() || !serialized.get().isJsonObject()) return original;
        var obj = serialized.get().getAsJsonObject();
        if (!matches(obj.get("location"),"riftstrata:abyss/trench_living")
            || !matches(obj.get("element_type"),"minecraft:single_pool_element")
            || !matches(obj.get("processors"),"minecraft:empty")
            || !matches(obj.get("projection"),"rigid")) return original;

        // 36 box columns and 6 short approach columns; no live chunks, lava/air/rock never pass.
        for (int x=9; x<=17; x++) for (int z=0; z<=3; z++)
            if (!waterBand(c,anchor,x,z,24,29)) return original;
        for (int x : new int[]{12,15}) for (int z=4; z<=6; z++)
            if (!waterBand(c,anchor,x,z,27,28)) return original;
        if (c.structureTemplateManager().get(WRECK_POCKET).isEmpty()) return original;
        var alternate = StructurePoolElement.single(WRECK_POCKET.toString()).apply(StructureTemplatePool.Projection.RIGID);
        var box = alternate.getBoundingBox(c.structureTemplateManager(),anchor,Rotation.NONE);
        return originalExtent(box) ? alternate : original;
    }

    private static boolean matches(JsonElement e, String expected) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()
            && expected.equals(e.getAsString());
    }

    private static boolean waterBand(GenerationContext c, BlockPos anchor, int x, int z, int low, int high) {
        var column = c.chunkGenerator().getBaseColumn(anchor.getX()+x,anchor.getZ()+z,c.heightAccessor(),c.randomState());
        for (int y=low; y<=high; y++)
            if (!column.getBlock(anchor.getY()+y).is(Blocks.WATER)) return false;
        return true;
    }
}
