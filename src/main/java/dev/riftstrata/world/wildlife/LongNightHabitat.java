package dev.riftstrata.world.wildlife;

import dev.riftstrata.world.longnight.LongNightVillages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Fixed loaded samples; no structure locate, radius scan or new chunk requests. */
final class LongNightHabitat {
    private static final int[][] AROUND = {{4,0},{-4,0},{0,4},{0,-4},{3,3},{-3,3},{3,-3},{-3,-3}};
    private static final TagKey<Biome> WRAITH_SURFACE = TagKey.create(
            Registries.BIOME, new ResourceLocation("riftstrata","long_night_wraith_surface"));
    private LongNightHabitat() {}
    static boolean matches(String id, ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        boolean sky = level.canSeeSky(pos);
        return switch (id) {
            case "wendigo" -> sky && treeEdge(level,pos);
            case "werewolf" -> sky && level.getMoonPhase() == 0 && treeEdge(level,pos);
            // Additional ordinary biomes are exclusively surface encounters.
            // Retain the old higher-cave habitat in the original four biomes.
            case "wraith" -> sky || pos.getY() >= 25 && !level.getBiome(pos).is(WRAITH_SURFACE);
            case "coffin_revenant" -> village(level,pos);
            case "night_hag" -> village(level,pos) || NightHagImmersion.woodedRuin(level,pos);
            // The mimic retains its village habitat and can also naturally appear at loaded wooded clearings.
            case "mimic" -> village(level,pos) || sky && treeEdge(level,pos);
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
        if (level.isVillage(pos) || LongNightVillages.isLongNightVillage(level,pos)) return true;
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
        // A shoreline creature may appear up to two horizontal steps from its habitat,
        // but the extra step must be dry, supported and physically traversable.
        // Attacks continue to use nearbyShallowWater, with its original one-step limit.
        if (nearbyShallowWater(level,pos) != null) return true;
        for (var first : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos step = pos.relative(first);
            if (!isDrySupportedShoreStep(level,step)) continue;
            for (var second : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                if (second == first.getOpposite()) continue;
                BlockPos water = step.relative(second);
                if (isShallowWater(level,water) || isShallowWater(level,water.below())) return true;
            }
        }
        return false;
    }

    private static boolean isDrySupportedShoreStep(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos)
            && level.getFluidState(pos).isEmpty()
            && level.getFluidState(pos.above()).isEmpty()
            && level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()
            && level.getBlockState(pos.above()).getCollisionShape(level,pos.above()).isEmpty()
            && level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP);
    }

    /** At most nine same-column or adjoining loaded samples; never request a chunk. */
    static BlockPos nearbyShallowWater(ServerLevel level, BlockPos pos) {
        if (isShallowWater(level,pos)) return pos;
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos near = pos.relative(dir);
            if (isShallowWater(level,near)) return near;
            if (isShallowWater(level,near.below())) return near.below();
        }
        return null;
    }

    private static boolean isShallowWater(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos)
            && level.getFluidState(pos).is(FluidTags.WATER)
            && !level.getFluidState(pos.below()).is(FluidTags.WATER)
            && !level.getFluidState(pos.above()).is(FluidTags.WATER)
            && level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()
            && level.getBlockState(pos.above()).getCollisionShape(level,pos.above()).isEmpty()
            && level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP);
    }
}
