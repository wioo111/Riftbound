package dev.riftbound.world.farrift.structures;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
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

/** Vanilla jigsaw buildings that accept only natural, walkable island approaches. */
public final class FarRiftSite extends Structure {
    private static final Codec<FarRiftSite> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i), StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)
    ).apply(i, FarRiftSite::new));
    private static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, "riftbound");
    private static final RegistryObject<StructureType<FarRiftSite>> TYPE = TYPES.register("far_rift_site", () -> () -> CODEC);
    private static final ResourceKey<StructureTemplatePool> COLLAPSED_PALACE_POOL = ResourceKey.create(
        Registries.TEMPLATE_POOL, new ResourceLocation("riftbound", "far_rift/sites/collapsed_palace"));
    private static final ResourceKey<StructureTemplatePool> SUSPENDED_VILLAGE_POOL = ResourceKey.create(
        Registries.TEMPLATE_POOL, new ResourceLocation("riftbound", "far_rift/sites/suspended_village"));
    private final Holder<StructureTemplatePool> startPool;

    private FarRiftSite(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
        super(settings);
        this.startPool = startPool;
    }

    public static void register(IEventBus bus) { TYPES.register(bus); }
    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        // Both audited 17x19 roots use the midpoint as a required clearance column. Project the floor onto the
        // top solid block, not one below it: Jigsaw subtracts the stock element's ground delta 1.
        int startY = startPool.is(COLLAPSED_PALACE_POOL) || startPool.is(SUSPENDED_VILLAGE_POOL) ? 0 : -1;
        var start = new BlockPos(c.chunkPos().getMiddleBlockX(), startY, c.chunkPos().getMiddleBlockZ());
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
        if (y < c.heightAccessor().getMinBuildHeight() + 8 || y + 15 >= c.heightAccessor().getMaxBuildHeight())
            return Optional.empty();

        // Nine pre-carver columns: guard against hovering over void, buried floors or bad ridges.
        for (int x : new int[]{2, 8, 14}) for (int z : new int[]{2, 9, 16}) {
            var p = world(root,x,0,z);
            var column = column(c,p);
            boolean under = false;
            for (int i = -2; i <= 0; i++) {
                var s = column.getBlock(y+i);
                if (!s.getFluidState().isEmpty()) return Optional.empty();
                if (!s.isAir()) under = true;
            }
            if (!under || !column.getBlock(y+1).isAir() || !column.getBlock(y+2).isAir()) return Optional.empty();
        }
        if (!approachable(c, root, -1, -2, y) && !approachable(c, root, 19, 20, y))
            return Optional.empty();
        return Optional.of(new GenerationStub(stub.position(), Either.right(builder)));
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
