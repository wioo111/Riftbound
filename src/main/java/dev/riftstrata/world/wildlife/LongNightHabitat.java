package dev.riftstrata.world.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Fixed loaded samples; no structure locate, radius scan or new chunk requests. */
final class LongNightHabitat {
    private static final TagKey<net.minecraft.world.level.levelgen.structure.Structure> SETTLEMENT =
        TagKey.create(Registries.STRUCTURE,new ResourceLocation("riftstrata","long_night_settlements"));
    private static final int[][] AROUND = {{4,0},{-4,0},{0,4},{0,-4},{3,3},{-3,3},{3,-3},{-3,-3}};
    private LongNightHabitat() {}
    static boolean matches(String id, ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        boolean sky = level.canSeeSky(pos);
        return switch (id) {
            case "wendigo" -> sky && treeEdge(level,pos);
            case "werewolf" -> sky && level.getMoonPhase() == 0;
            case "wraith" -> sky || pos.getY() >= 25;
            case "coffin_revenant", "mimic", "night_hag" -> village(level,pos);
            case "drowner" -> sky && shore(level,pos);
            case "shriek_wraith" -> !sky && pos.getY() < 42;
            default -> false;
        };
    }
    private static boolean treeEdge(ServerLevel level, BlockPos pos) {
        for (int[] offset : AROUND) {
            BlockPos column = pos.offset(offset[0],0,offset[1]);
            if (!level.hasChunkAt(column)) continue;
            var crown = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE,column).below();
            if (crown.getY() >= pos.getY()+2 && crown.getY() <= pos.getY()+22
                    && level.getBlockState(crown).is(BlockTags.LEAVES)) return true;
        }
        return false;
    }
    private static boolean village(ServerLevel level, BlockPos pos) {
        if (level.isVillage(pos) || level.structureManager().getStructureWithPieceAt(pos, SETTLEMENT).isValid()) return true;
        // Existing abodes can supply several naturally generated cues in neighboring street cells.
        int paths = 0, lumber = 0;
        for (int[] offset : AROUND) {
            var at = pos.offset(offset[0],0,offset[1]);
            if (!level.hasChunkAt(at)) continue;
            if (level.getBlockState(at.below()).is(Blocks.DIRT_PATH)) paths++;
            if (level.getBlockState(at).is(BlockTags.DOORS) || level.getBlockState(at.below()).is(BlockTags.PLANKS)) lumber++;
        }
        return paths >= 2 && lumber >= 1;
    }
    private static boolean shore(ServerLevel level, BlockPos pos) {
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var sample = pos.relative(dir).below();
            if (level.hasChunkAt(sample) && level.getFluidState(sample).is(FluidTags.WATER)
                    && !level.getFluidState(sample.below()).is(FluidTags.WATER)
                    && !level.getFluidState(sample.above()).is(FluidTags.WATER)) return true;
        }
        return false;
    }
}
