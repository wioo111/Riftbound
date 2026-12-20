package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Two compact rock fragments high above natural windswept ground. */
final class FloatingRocks extends Feature<NoneFeatureConfiguration> {
    FloatingRocks() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(ctx.level() instanceof WorldGenRegion level)
                || !level.getLevel().dimension().equals(Level.OVERWORLD)) return false;
        var origin = ctx.origin();
        var center = level.getCenter();
        int x = origin.getX(), y = origin.getY(), z = origin.getZ();
        if ((x >> 4) != center.x || (z >> 4) != center.z || !FloatingRockPlan.fits(x & 15, z & 15)
                || y <= level.getSeaLevel() || y - 1 < level.getMinBuildHeight()
                || y + FloatingRockPlan.TOP >= level.getMaxBuildHeight()) return false;
        var chunk = level.getChunk(center.x, center.z);
        if (chunk.isUpgrading() || chunk.isOldNoiseGeneration() || !chunk.getAllStarts().isEmpty()
                || !chunk.getAllReferences().isEmpty() || !host(level, origin)) return false;
        var support = origin.below();
        var state = level.getBlockState(support);
        if (!(state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.DIRT)
                || state.is(Blocks.GRAVEL)) || !state.getFluidState().isEmpty()
                || !state.isFaceSturdy(level, support, Direction.UP)) return false;
        if (!FloatingRockPlan.ready(c -> {
            var candidate = level.getBlockState(at(origin, c));
            return candidate.isAir() && candidate.getFluidState().isEmpty();
        }, c -> host(level, at(origin, c)), c -> level.ensureCanWrite(at(origin, c)))) return false;

        for (var voxel : FloatingRockPlan.VOXELS) {
            var block = switch (voxel.material()) {
                case STONE -> Blocks.STONE;
                case TUFF -> Blocks.TUFF;
                case MOSS -> Blocks.MOSS_BLOCK;
            };
            if (!level.setBlock(at(origin, voxel.cell()), block.defaultBlockState(), 2)) return false;
        }
        return true;
    }

    private static BlockPos at(BlockPos p, FloatingRockPlan.Cell c) {
        return p.offset(c.x(), c.y(), c.z());
    }

    private static boolean host(WorldGenRegion level, BlockPos p) {
        var biome = level.getBiome(p);
        return biome.is(Biomes.WINDSWEPT_HILLS) || biome.is(Biomes.WINDSWEPT_GRAVELLY_HILLS)
            || biome.is(Biomes.WINDSWEPT_FOREST);
    }
}
