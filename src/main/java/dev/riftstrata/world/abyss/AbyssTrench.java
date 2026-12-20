package dev.riftstrata.world.abyss;

import com.mojang.serialization.Codec;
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
        var g = c.chunkGenerator();
        int sea = g.getSeaLevel();
        if (sea - BOTTOM < c.heightAccessor().getMinBuildHeight() + 8
            || sea + 5 >= c.heightAccessor().getMaxBuildHeight()) return Optional.empty();
        var center = c.chunkPos().getMiddleBlockPosition(0);
        int cx = center.getX(), cz = center.getZ();
        for (int dx : new int[]{-HALF_X, 0, HALF_X}) {
            for (int dz : new int[]{-HALF_Z, 0, HALF_Z}) {
                int x = cx + dx, z = cz + dz;
                int depth = continuousWaterDepth(g.getBaseColumn(x, z, c.heightAccessor(), c.randomState()), sea);
                if (depth < 18 || depth > 39) return Optional.empty();
            }
        }

        var pool = c.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).getHolder(POOL);
        if (pool.isEmpty() || pool.get().value().size() == 0) return Optional.empty();
        var element = pool.get().value().getRandomTemplate(c.random());
        if (element == EmptyPoolElement.INSTANCE) return Optional.empty();
        var anchor = new BlockPos(cx - HALF_X, sea - BOTTOM, cz - HALF_Z);
        var box = element.getBoundingBox(c.structureTemplateManager(), anchor, Rotation.NONE);
        if (box.getXSpan() != HALF_X * 2 + 1 || box.getZSpan() != HALF_Z * 2 + 1 || box.getYSpan() != 53)
            return Optional.empty();
        return Optional.of(new GenerationStub(new BlockPos(cx, sea - 12, cz), builder ->
            builder.addPiece(new PoolElementStructurePiece(c.structureTemplateManager(), element, anchor,
                element.getGroundLevelDelta(), Rotation.NONE, box))));
    }
}
