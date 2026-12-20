package dev.riftstrata.world.facilities;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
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

/** A standalone shallow mountain station with two prevalidated dry surface egresses. */
public final class WaterLiftStationStructure extends Structure {
    private static final Codec<WaterLiftStationStructure> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i), StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)
    ).apply(i, WaterLiftStationStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, "riftstrata");
    private static final RegistryObject<StructureType<WaterLiftStationStructure>> TYPE = TYPES.register("water_lift_station", () -> () -> CODEC);
    private final Holder<StructureTemplatePool> startPool;

    private WaterLiftStationStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
        super(settings);
        this.startPool = startPool;
    }

    public static void register(IEventBus bus) { TYPES.register(bus); }
    @Override public StructureType<?> type() { return TYPE.get(); }

    static boolean dryFit(int min,int max,IntPredicate dry) {
        if(min>max) return false;
        for(int y=min;y<=max;y++) if(!dry.test(y)) return false;
        return true;
    }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        // Origin is the center-chunk project seed, not the corner of the region grid.
        var start = new BlockPos(c.chunkPos().getMiddleBlockX(), -9, c.chunkPos().getMiddleBlockZ());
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
        if (y < c.heightAccessor().getMinBuildHeight() + 8 || y + 13 >= c.heightAccessor().getMaxBuildHeight())
            return Optional.empty();

        // Cover both attached vestibules and the module. Only nine bounded columns are considered.
        for(int[] p:new int[][]{{7,3},{8,7},{9,10},{4,13},{7,15},{11,16},{12,13},{15,13},{18,13}}) {
            var col=column(c,world(root,p[0],0,p[1]));
            if(!stableFloor(col.getBlock(y-1)) || !dryFit(y-1,y+11,h->col.getBlock(h).getFluidState().isEmpty()))
                return Optional.empty();
        }
        // Every column under the intact 9×9 lift module needs a non-falling full support
        // face. A few dry sample columns alone still admit gaps under the shaft.
        for (int x = 4; x <= 12; x++) for (int z = 11; z <= 19; z++) {
            if (!stableFloor(column(c, world(root, x, 0, z)).getBlock(y - 1))) return Optional.empty();
        }
        // Lower module route rises to grade toward north. Its upper balcony exits east.
        // Both are mandatory; a one-sided candidate may not create a sealed underground trap.
        if (!approachable(c,root,false,y+8) || !approachable(c,root,true,y+8)) return Optional.empty();
        return Optional.of(new GenerationStub(stub.position(),Either.right(builder)));
    }

    private static boolean approachable(GenerationContext c,PoolElementStructurePiece root,boolean east,int floorY) {
        for(int lane=0;lane<2;lane++) {
            var near=column(c,east?world(root,20,0,12+lane):world(root,7+lane,0,-1));
            var far=column(c,east?world(root,21,0,12+lane):world(root,7+lane,0,-2));
            boolean clear=false;
            for(int y=floorY;y<=floorY+2;y++) for(int z=y-1;z<=y+1;z++) {
                boolean clearOverStep=y==z || (y>z?far:near).getBlock(Math.max(y,z)+1).isAir();
                clear|=footing(near,y)&&footing(far,z)&&clearOverStep
                    &&(y>=floorY+1||near.getBlock(floorY+2).isAir());
            }
            if(!clear)return false;
        }
        return true;
    }

    private static boolean footing(NoiseColumn column, int feetY) {
        var state = column.getBlock(feetY-1);
        return stableFloor(state)
            && column.getBlock(feetY).isAir() && column.getBlock(feetY+1).isAir();
    }

    private static boolean stableFloor(BlockState state) {
        return !(state.getBlock() instanceof FallingBlock) && state.getFluidState().isEmpty()
            && state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP);
    }

    private static NoiseColumn column(GenerationContext c, BlockPos p) {
        return c.chunkGenerator().getBaseColumn(p.getX(), p.getZ(), c.heightAccessor(), c.randomState());
    }

    private static BlockPos world(PoolElementStructurePiece root, int x, int y, int z) {
        return root.getPosition().offset(StructureTemplate.transform(
            new BlockPos(x,y,z), Mirror.NONE, root.getRotation(), BlockPos.ZERO));
    }
}
