package dev.riftbound.world.dungeons;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.Optional;

/** Standalone prison pilot. Checks bounded noise columns without reading or loading any saved chunks. */
public final class PrisonMouthStructure extends Structure {
    private static final Codec<PrisonMouthStructure> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i), StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)
    ).apply(i, PrisonMouthStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, "riftbound");
    private static final RegistryObject<StructureType<PrisonMouthStructure>> TYPE =
        TYPES.register("prison_mouth", () -> () -> CODEC);
    private final Holder<StructureTemplatePool> startPool;

    private PrisonMouthStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
        super(settings);
        this.startPool = startPool;
    }

    public static void register(IEventBus bus) { TYPES.register(bus); }

    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        int start = c.random().nextInt(18);
        int x = c.chunkPos().getMinBlockX(), z = c.chunkPos().getMinBlockZ();
        // Three candidates from the already intended original depth window. No connector children.
        for (int index = 0; index < 3; index++) {
            int y = -29 + (start + index * 6) % 18;
            var result = JigsawPlacement.addPieces(c, startPool, Optional.empty(), 1,
                new BlockPos(x,y,z), false, Optional.empty(), 28);
            if (result.isEmpty()) continue;

            var stub = result.get();
            var builder = stub.getPiecesBuilder();
            var list = builder.build().pieces();
            if (list.size() != 1 || !(list.get(0) instanceof PoolElementStructurePiece root)) continue;
            var nearCentre = world(root, 9, 1, 23);
            var probeBiome = c.chunkGenerator().getBiomeSource().getNoiseBiome(
                QuartPos.fromBlock(nearCentre.getX()), QuartPos.fromBlock(nearCentre.getY()),
                QuartPos.fromBlock(nearCentre.getZ()), c.randomState().sampler());
            if (!c.validBiome().test(probeBiome)) continue;
            if (mouth(c, root) && frontDry(c, root) && support(c, root))
                return Optional.of(new GenerationStub(stub.position(), Either.right(builder)));
        }
        return Optional.empty();
    }

    private static boolean mouth(GenerationContext c, PoolElementStructurePiece root) {
        // Rear opening is shared by both authored root variants. Side paths remain unchanged.
        boolean lane = false;
        for (int x = 8; x <= 10; x++) {
            var close = world(root,x,1,23);
            var inner = noise(c,close);
            var outer = noise(c,world(root,x,1,24));
            if (!fluidFree(inner, close.getY()) || !fluidFree(outer, close.getY())) return false;
            for(int a = -1; a <= 1; a++) for(int b = -1; b <= 1; b++) {
                int i=close.getY()+a, o=close.getY()+b;
                if (Math.abs(a-b)>1 || !footing(inner,i) || !footing(outer,o)) continue;
                // Head clearance across a normal one-block step (including the template threshold).
                if (a < 0 && !inner.getBlock(close.getY()+1).isAir()) continue;
                if (a != b && !(a < b ? inner : outer).getBlock(Math.max(i,o)+1).isAir()) continue;
                lane=true;
            }
        }
        return lane;
    }

    private static boolean frontDry(GenerationContext c, PoolElementStructurePiece root) {
        // Either front mouth can occur, so both possible three-wide outer strips must be fluid-free.
        for (int x : new int[]{8,9,10,13,14,15}) {
            var p = world(root,x,1,-1);
            if (!fluidFree(noise(c,p),p.getY())) return false;
        }
        return true;
    }

    private static boolean support(GenerationContext c, PoolElementStructurePiece root) {
        // No fictitious unsupported tracks over big holes or cuts through lava at sampled footing.
        for (int x : new int[]{3,9,15}) for (int z : new int[]{3,11,19}) {
            var floor = world(root,x,0,z);
            if (!naturalFloor(noise(c,floor),floor.getY()-1)) return false;
        }
        return true;
    }

    private static boolean fluidFree(NoiseColumn column,int feet) {
        for(int y=feet-1;y<=feet+2;y++) if(!column.getBlock(y).getFluidState().isEmpty()) return false;
        return true;
    }

    private static boolean footing(NoiseColumn column,int feet) {
        return naturalFloor(column,feet-1) && column.getBlock(feet).isAir() && column.getBlock(feet+1).isAir();
    }

    private static boolean naturalFloor(NoiseColumn column,int y) {
        var state=column.getBlock(y);
        return state.getFluidState().isEmpty() && (state.is(BlockTags.BASE_STONE_OVERWORLD)
            || state.is(Blocks.CALCITE) || state.is(Blocks.DRIPSTONE_BLOCK) || state.is(Blocks.CLAY));
    }

    private static NoiseColumn noise(GenerationContext c,BlockPos p) {
        return c.chunkGenerator().getBaseColumn(p.getX(),p.getZ(),c.heightAccessor(),c.randomState());
    }

    private static BlockPos world(PoolElementStructurePiece root,int x,int y,int z) {
        return root.getPosition().offset(StructureTemplate.transform(
            new BlockPos(x,y,z), Mirror.NONE, root.getRotation(), BlockPos.ZERO));
    }
}
