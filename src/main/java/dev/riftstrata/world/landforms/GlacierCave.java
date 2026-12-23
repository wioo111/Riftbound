package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** #70 ice ribs in a pre-existing cold dry gallery; no cutting or liquid placement. */
final class GlacierCave extends Feature<NoneFeatureConfiguration> {
    GlacierCave() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(ctx.level() instanceof WorldGenRegion level)) return false;
        BlockPos origin = ctx.origin();
        int x = origin.getX(), y = origin.getY(), z = origin.getZ();
        var center = level.getCenter();
        if (center.x != (x >> 4) || center.z != (z >> 4) || !GlacierShape.fits(x & 15, z & 15)
                || y < -42 || y > 34 || y - 1 < level.getMinBuildHeight()
                || y + 4 >= level.getMaxBuildHeight()) return false;
        var chunk = level.getChunk(center.x, center.z);
        if (chunk.isUpgrading() || chunk.isOldNoiseGeneration() || !chunk.getAllStarts().isEmpty() || !chunk.getAllReferences().isEmpty()) return false;
        if (!cold(level, origin) || !cold(level, origin.offset(-5, 0, 0))
                || !cold(level, origin.offset(5, 0, 0))) return false;

        for (int dx = -5; dx <= 5; dx++) for (int dz = -2; dz <= 2; dz++) {
            int height = GlacierShape.ribHeight(dx, dz);
            if (GlacierShape.route(dx, dz)) height = 2;
            if (height == 0) continue;
            BlockPos p = origin.offset(dx, 0, dz);
            if (!supported(level, p.below())) return false;
            for (int dy = 0; dy < height; dy++) {
                var state = level.getBlockState(p.above(dy));
                if (!state.isAir() || !state.getFluidState().isEmpty()) return false;
            }
        }
        for (int dx = -3; dx <= 3; dx++) for (int dz = -2; dz <= 2; dz += 4) {
            int height = GlacierShape.ribHeight(dx, dz);
            var ice = dz > 0 ? Blocks.PACKED_ICE : Blocks.BLUE_ICE;
            for (int dy = 0; dy < height; dy++)
                level.setBlock(origin.offset(dx, dy, dz), ice.defaultBlockState(), 2);
        }
        return true;
    }

    private static boolean cold(WorldGenRegion level, BlockPos p) {
        var biome = level.getBiome(p);
        return biome.is(Biomes.FROZEN_PEAKS) || biome.is(Biomes.SNOWY_SLOPES);
    }

    private static boolean supported(WorldGenRegion level, BlockPos p) {
        var state = level.getBlockState(p);
        return state.getFluidState().isEmpty() && state.isFaceSturdy(level, p, Direction.UP)
            && (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE));
    }
}
