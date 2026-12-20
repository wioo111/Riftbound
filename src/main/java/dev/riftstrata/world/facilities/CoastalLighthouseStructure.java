package dev.riftstrata.world.facilities;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Verifies bounded dry access and actual ocean water beside a shore lighthouse. */
public final class CoastalLighthouseStructure extends Structure {
    private static final Codec<CoastalLighthouseStructure> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i), StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)
    ).apply(i, CoastalLighthouseStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, "riftstrata");
    private static final RegistryObject<StructureType<CoastalLighthouseStructure>> TYPE = TYPES.register("coastal_lighthouse", () -> () -> CODEC);
    private final Holder<StructureTemplatePool> startPool;

    private CoastalLighthouseStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
        super(settings);
        this.startPool = startPool;
    }

    public static void register(IEventBus bus) { TYPES.register(bus); }
    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        // Origin is the center-chunk project seed, not the corner of the region grid.
        var start = new BlockPos(c.chunkPos().getMiddleBlockX(), -1, c.chunkPos().getMiddleBlockZ());
        // Forge 1.20.1 only inserts the root into the output builder for positive depth.
        // These authored roots contain no jigsaw connector blocks, so depth one still places one piece.
        var result = JigsawPlacement.addPieces(c, startPool, Optional.empty(), 1, start, false,
            Optional.of(Heightmap.Types.WORLD_SURFACE_WG), 32);
        if (result.isEmpty()) return Optional.empty();

        var stub = result.get();
        var builder = stub.getPiecesBuilder();
        var pieces = builder.build().pieces();
        if (pieces.size() != 1 || !(pieces.get(0) instanceof PoolElementStructurePiece root)) return Optional.empty();
        int y = root.getPosition().getY();
        int sea = c.chunkGenerator().getSeaLevel();
        if (y < sea-3 || y > sea+5 || y + 21 >= c.heightAccessor().getMaxBuildHeight())
            return Optional.empty();

        // Nine pre-carver columns: reject liquid near the deck, steep ridges and unsupported shore decks.
        for (int x : new int[]{2, 8, 14}) for (int z : new int[]{2, 9, 16}) {
            var p = world(root,x,0,z);
            var column = column(c,p);
            boolean under = false;
            for (int i = -2; i <= 1; i++) {
                var s = column.getBlock(y+i);
                if (!s.getFluidState().isEmpty()) return Optional.empty();
                if (!s.isAir()) under = true;
            }
            if (!under || !column.getBlock(y+2).isAir() || !column.getBlock(y+3).isAir()) return Optional.empty();
        }
        boolean north = oceanSide(c, root, -5, sea) && approachable(c, root, 19, 20, y+1);
        boolean south = oceanSide(c, root, 23, sea) && approachable(c, root, -1, -2, y+1);
        if (!north && !south) return Optional.empty();
        return Optional.of(new GenerationStub(stub.position(), Either.right(builder)));
    }

    private static boolean oceanSide(GenerationContext c, PoolElementStructurePiece root, int z, int sea) {
        // Outside the roofed pad: at least two probes are actual two-deep ocean water.
        int wet = 0;
        for (int x : new int[]{5, 8, 11}) {
            BlockPos p = world(root,x,0,z);
            var biome = c.chunkGenerator().getBiomeSource().getNoiseBiome(
                QuartPos.fromBlock(p.getX()), QuartPos.fromBlock(sea), QuartPos.fromBlock(p.getZ()), c.randomState().sampler());
            if (!biome.is(BiomeTags.IS_OCEAN)) continue;
            var column = column(c,p);
            if (column.getBlock(sea-1).getFluidState().is(FluidTags.WATER)
                && column.getBlock(sea-2).getFluidState().is(FluidTags.WATER)) wet++;
        }
        return wet>=2;
    }

    private static boolean approachable(GenerationContext c, PoolElementStructurePiece root, int nearZ, int farZ, int floorY) {
        // At most eight extra columns, both route lanes; changes of one block preserve ordinary walk/jump access.
        for (int x : new int[]{7, 8}) {
            var near = column(c, world(root,x,0,nearZ));
            var far = column(c, world(root,x,0,farZ));
            boolean clear = false;
            for (int y = floorY; y <= floorY+2; y++) for (int z = y-1; z <= y+1; z++) {
                boolean transitionClear = y == z || (y > z ? far : near).getBlock(Math.max(y,z)+1).isAir();
                clear |= footing(near,y) && footing(far,z) && transitionClear
                    && (y >= floorY+1 || near.getBlock(floorY+2).isAir());
            }
            if (!clear) return false;
        }
        return true;
    }

    private static boolean footing(NoiseColumn column, int feetY) {
        var state = column.getBlock(feetY-1);
        return !state.isAir() && state.getFluidState().isEmpty()
            && column.getBlock(feetY).isAir() && column.getBlock(feetY+1).isAir();
    }

    private static NoiseColumn column(GenerationContext c, BlockPos p) {
        return c.chunkGenerator().getBaseColumn(p.getX(), p.getZ(), c.heightAccessor(), c.randomState());
    }

    private static BlockPos world(PoolElementStructurePiece root, int x, int y, int z) {
        return root.getPosition().offset(StructureTemplate.transform(
            new BlockPos(x,y,z), Mirror.NONE, root.getRotation(), BlockPos.ZERO));
    }
}
