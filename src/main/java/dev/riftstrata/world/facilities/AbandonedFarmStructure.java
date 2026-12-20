package dev.riftstrata.world.facilities;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.EmptyBlockGetter;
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

/** Uses the authored, single-piece farmhouse only at a bounded, gently walkable dry slope. */
public final class AbandonedFarmStructure extends Structure {
    private static final Codec<AbandonedFarmStructure> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i), StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)
    ).apply(i, AbandonedFarmStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, "riftstrata");
    private static final RegistryObject<StructureType<AbandonedFarmStructure>> TYPE = TYPES.register("abandoned_farm", () -> () -> CODEC);
    private final Holder<StructureTemplatePool> startPool;

    private AbandonedFarmStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
        super(settings);
        this.startPool = startPool;
    }

    public static void register(IEventBus bus) { TYPES.register(bus); }
    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        // Origin is the center-chunk project seed, not the corner of the region grid.
        // Stock single-pool pieces subtract one GroundLevelDelta after surface projection.
        // With deck feet at local y=2, startY=-1 places them at stock first-free height.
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
        if (y < c.heightAccessor().getMinBuildHeight() + 8 || y + 9 >= c.heightAccessor().getMaxBuildHeight())
            return Optional.empty();

        // Nine pre-carver columns: reject liquid near the deck, steep ridges and unsupported farms.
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
        // This sparse template places a cobble deck at local y=1 but does not carve
        // its headroom. Trace one uninterrupted lane across it before choosing a seam.
        int deckFeet = y + 2;
        if (!walkwayClear(z -> column(c, world(root, 8, 0, z)), deckFeet))
            return Optional.empty();
        if (!approachable(c, root, 0, -1, -2, deckFeet)
            && !approachable(c, root, 18, 19, 20, deckFeet))
            return Optional.empty();
        return Optional.of(new GenerationStub(stub.position(), Either.right(builder)));
    }

    static boolean walkwayClear(java.util.function.IntFunction<NoiseColumn> columns, int deckFeet) {
        for (int z=0; z<19; z++) {
            // The nine-column footprint probe already checks these three center cells
            // at exactly deckFeet/above. Do not resample them.
            if ((z != 2 && z != 9 && z != 16) && !headroom(columns.apply(z),deckFeet))
                return false;
        }
        return true;
    }

    private static boolean approachable(GenerationContext c, PoolElementStructurePiece root,
                                         int edgeZ, int nearZ, int farZ, int deckFeet) {
        for (int x : new int[]{7, 8}) {
            var edge = column(c, world(root,x,0,edgeZ));
            var near = column(c, world(root,x,0,nearZ));
            var far = column(c, world(root,x,0,farZ));
            if (!seamWalkable(edge, near, far, deckFeet)) return false;
        }
        return true;
    }

    static boolean seamWalkable(NoiseColumn edge, NoiseColumn near, NoiseColumn far, int deckFeet) {
        // The authored tile supplies the edge support; outside support stays natural.
        if (!headroom(edge, deckFeet)) return false;
        for (int n = deckFeet - 1; n <= deckFeet + 1; n++) {
            if (!footing(near,n) || !stepHeadroom(edge,deckFeet,near,n)) continue;
            for (int f = n - 1; f <= n + 1; f++) {
                if (footing(far,f) && stepHeadroom(near,n,far,f)) return true;
            }
        }
        return false;
    }

    private static boolean stepHeadroom(NoiseColumn a, int ay, NoiseColumn b, int by) {
        return ay == by || (ay < by ? a : b).getBlock(Math.max(ay,by)+1).isAir();
    }

    private static boolean headroom(NoiseColumn column, int feetY) {
        return column.getBlock(feetY).isAir() && column.getBlock(feetY+1).isAir();
    }

    private static boolean footing(NoiseColumn column, int feetY) {
        var state = column.getBlock(feetY-1);
        return state.getFluidState().isEmpty()
            && state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP)
            && headroom(column, feetY);
    }

    private static NoiseColumn column(GenerationContext c, BlockPos p) {
        return c.chunkGenerator().getBaseColumn(p.getX(), p.getZ(), c.heightAccessor(), c.randomState());
    }

    private static BlockPos world(PoolElementStructurePiece root, int x, int y, int z) {
        return root.getPosition().offset(StructureTemplate.transform(
            new BlockPos(x,y,z), Mirror.NONE, root.getRotation(), BlockPos.ZERO));
    }
}
