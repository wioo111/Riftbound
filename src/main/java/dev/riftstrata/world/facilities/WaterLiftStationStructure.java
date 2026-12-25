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
        var plan=nativePlan(c,null);
        if(plan.verdict()!=dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.CLEAR||plan.pieces().isEmpty())return Optional.empty();
        return Optional.of(new GenerationStub(plan.point(),builder->plan.pieces().forEach(builder::addPiece)));
    }
    public dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan nativePlan(GenerationContext c,net.minecraft.world.level.chunk.ChunkGeneratorStructureState confined){
        return FacilityAdaptiveAdmission.plan(c,startPool,dev.riftstrata.world.abyss.MarineAdaptivePiece.Role.LIFT,confined);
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
