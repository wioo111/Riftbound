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

/** Original farmhouse and native pool; typed exterior and local source footing adapt ordinary terrain. */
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

    public dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.Plan nativePlan(GenerationContext c,net.minecraft.world.level.chunk.ChunkGeneratorStructureState confined){
        var kind=dev.riftstrata.world.reshape.AdaptiveSurfacePiece.Family.FARM;
        if(!(c.chunkGenerator() instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator n)||!n.stable(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD)
                ||startPool.value().size()!=1||startPool.unwrapKey().filter(k->k.location().toString().equals("riftstrata:facility/abandoned_farm")).isEmpty())
            return new dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.Plan(dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.Status.UNKNOWN,null,null,null);
        var start=new BlockPos(c.chunkPos().getMiddleBlockX(),-1,c.chunkPos().getMiddleBlockZ());
        var result=JigsawPlacement.addPieces(c,startPool,Optional.empty(),1,start,false,Optional.of(Heightmap.Types.WORLD_SURFACE_WG),32);
        return dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.reserve(c,
                dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.adapt(c,result,kind),confined);
    }
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        return dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.stub(nativePlan(c,null));
    }

    // Retained historical diagnostic helpers only; native admission no longer
    // calls these terrain-fit predicates.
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
