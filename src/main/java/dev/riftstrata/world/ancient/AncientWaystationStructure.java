package dev.riftstrata.world.ancient;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.riftstrata.Riftstrata;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * The one Ancient template has two marked, stair-sized approaches. Use
 * vanilla Jigsaw for its geometry, and reject origins where neither short
 * approach meets the undisturbed mountain. Never inspect a loaded chunk.
 */
public final class AncientWaystationStructure extends Structure {
    public static final Codec<AncientWaystationStructure> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i),
        StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)
    ).apply(i, AncientWaystationStructure::new));

    private static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, Riftstrata.ID);
    private static final RegistryObject<StructureType<AncientWaystationStructure>> TYPE =
        TYPES.register("ancient_waystation", () -> () -> CODEC);
    private static final int SUBFLOOR = 10;
    private static final int START_Y_OFFSET = -19 - SUBFLOOR;
    private static final int MAX_FROM_CENTER = 40;

    private final Holder<StructureTemplatePool> startPool;

    private AncientWaystationStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
        super(settings);
        this.startPool = startPool;
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var original = JigsawPlacement.addPieces(
            context, startPool, Optional.empty(), 1,
            new BlockPos(context.chunkPos().getMinBlockX(), START_Y_OFFSET, context.chunkPos().getMinBlockZ()),
            false, Optional.of(Heightmap.Types.WORLD_SURFACE_WG), MAX_FROM_CENTER);
        if (original.isEmpty()) return Optional.empty();

        var stub = original.get();
        BlockPos center = stub.position().above(SUBFLOOR);
        var biome = context.chunkGenerator().getBiomeSource().getNoiseBiome(
            QuartPos.fromBlock(center.getX()), QuartPos.fromBlock(center.getY()),
            QuartPos.fromBlock(center.getZ()), context.randomState().sampler());
        if (!context.validBiome().test(biome)) return Optional.empty();
        var builder = stub.getPiecesBuilder();
        var pieces = builder.build().pieces();
        if (pieces.isEmpty() || !(pieces.get(0) instanceof PoolElementStructurePiece root)
                || !(approach(context, root, 15, 16, 17 + SUBFLOOR) || approach(context, root, -1, -2, 22 + SUBFLOOR))
                || !suitableSubgrade(context, root) || !hasConnectedLivingRooms(root, pieces)
                || !suitableLivingRooms(context, root)) {
            return Optional.empty();
        }

        // The original stub could rebuild the piece list and advance RNG again.
        return Optional.of(new GenerationStub(center, Either.right(builder)));
    }

    private static boolean suitableSubgrade(GenerationContext c, PoolElementStructurePiece root) {
        // Sixteen pre-carver checks inside the bounded, sealed rail cellar.
        // Bad cuts reject the candidate before placement; never cut through
        // lava or turn a sampled cavern into a hanging tunnel. No force-loads.
        for (int x : new int[]{2, 8, 14, 20}) {
            for (int z : new int[]{2, 6, 10, 13}) {
                BlockPos floor = world(root, x, 0, z);
                if (!drySupportedRailColumn(naturalColumn(c, floor), floor.getY())) return false;
            }
        }
        return true;
    }

    static boolean hasConnectedLivingRooms(PoolElementStructurePiece root, List<? extends StructurePiece> pieces) {
        // An unmatched socket would leave a two-block opening in the root.
        // Reject such candidates before any template is placed. Both probes
        // are inside the child volume at opposite ends of the entry line.
        for (int x : new int[]{5, 12, 19}) {
            BlockPos threshold = world(root, x, 2, -1);
            BlockPos interior = world(root, x, 2, -7);
            boolean joined = pieces.stream().anyMatch(piece -> piece != root && piece instanceof PoolElementStructurePiece
                && piece.getBoundingBox().isInside(threshold) && piece.getBoundingBox().isInside(interior));
            if (!joined) return false;
        }
        return true;
    }

    private static boolean suitableLivingRooms(GenerationContext context, PoolElementStructurePiece root) {
        // Nine additional columns, confined to the optional room strip.
        // The coordinates rotate with the root; height is the room height.
        for (int x : new int[]{5, 12, 19}) {
            for (int z : new int[]{-2, -5, -8}) {
                BlockPos floor = world(root, x, 1, z);
                if (!drySupportedColumn(naturalColumn(context, floor), floor.getY(), 5)) return false;
            }
        }
        return true;
    }

    static boolean drySupportedRailColumn(NoiseColumn column, int y) {
        return drySupportedColumn(column, y, SUBFLOOR);
    }

    private static boolean drySupportedColumn(NoiseColumn column, int y, int height) {
        int gap = 0;
        for (int i = -1; i < height; i++) {
            var state = column.getBlock(y+i);
            if (!state.getFluidState().isEmpty() || state.is(Blocks.BEDROCK)
                    || state.is(Blocks.REINFORCED_DEEPSLATE)) return false;
            if (i < 1 && state.isAir()) return false; // Both natural footing layers support the shell.
            if (state.isAir()) {
                if (++gap >= 4) return false;
            } else {
                gap = 0;
            }
        }
        return true;
    }

    private static boolean approach(GenerationContext c, PoolElementStructurePiece root, int nearZ, int farZ, int apronY) {
        // These coordinates are template-local, including after 90/180° turns.
        // At most 2 edges × 2 lanes × 2 columns are sampled per candidate.
        for (int x = 11; x <= 12; x++) {
            BlockPos near = world(root, x, apronY, nearZ);
            BlockPos far = world(root, x, apronY, farZ);
            var closeColumn = naturalColumn(c, near);
            var farColumn = naturalColumn(c, far);
            if (walkable(closeColumn, farColumn, near.getY())) return true;
        }
        return false;
    }

    private static BlockPos world(PoolElementStructurePiece root, int x, int y, int z) {
        return root.getPosition().offset(StructureTemplate.transform(
            new BlockPos(x, y, z), Mirror.NONE, root.getRotation(), BlockPos.ZERO));
    }

    private static NoiseColumn naturalColumn(GenerationContext c, BlockPos pos) {
        return c.chunkGenerator().getBaseColumn(pos.getX(), pos.getZ(), c.heightAccessor(), c.randomState());
    }

    static boolean walkable(NoiseColumn near, NoiseColumn far, int apronY) {
        for (int y = apronY - 1; y <= apronY + 1; y++) {
            if (!footing(near, y)) continue;
            for (int yy = y - 1; yy <= y + 1; yy++) {
                if (footing(far, yy)
                        && (y == yy || (y > yy ? far : near).getBlock(Math.max(y, yy) + 1).isAir())
                        && (y >= apronY || near.getBlock(apronY + 1).isAir())) return true;
            }
        }
        return false;
    }

    private static boolean footing(NoiseColumn column, int feetY) {
        var ground = column.getBlock(feetY - 1);
        return !ground.isAir() && ground.getFluidState().isEmpty()
            && !ground.is(Blocks.POWDER_SNOW) && !ground.is(Blocks.WATER) && !ground.is(Blocks.LAVA)
            && column.getBlock(feetY).isAir() && column.getBlock(feetY + 1).isAir();
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }
}
