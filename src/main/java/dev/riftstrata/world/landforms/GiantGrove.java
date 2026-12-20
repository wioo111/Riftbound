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

/** A small group of rooted relics anchored on a dry forest clearing. */
final class GiantGrove extends Feature<NoneFeatureConfiguration> {
    GiantGrove() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(ctx.level() instanceof WorldGenRegion level)
                || !level.getLevel().dimension().equals(Level.OVERWORLD)) return false;
        var p = ctx.origin();
        var center = level.getCenter();
        int x = p.getX(), y = p.getY(), z = p.getZ();
        if (center.x != (x >> 4) || center.z != (z >> 4) || !GiantGrovePlan.fits(x & 15, z & 15)
                || y - 1 < level.getMinBuildHeight() || y + GiantGrovePlan.TOP >= level.getMaxBuildHeight()) return false;
        var chunk = level.getChunk(center.x, center.z);
        if (chunk.isUpgrading() || chunk.isOldNoiseGeneration() || !chunk.getAllStarts().isEmpty()
                || !chunk.getAllReferences().isEmpty() || !host(level, p)) return false;
        int turn = ctx.random().nextInt(4);
        if (!GiantGrovePlan.ready(turn, c -> {
            var s = level.getBlockState(at(p, c));
            return s.isAir() && s.getFluidState().isEmpty();
        }, c -> floor(level, at(p, c)), c -> host(level, at(p, c)),
            c -> level.ensureCanWrite(at(p, c)))) return false;

        for (var v : GiantGrovePlan.TRUNK) {
            var block = switch (v.material()) {
                case LOG -> Blocks.DARK_OAK_LOG;
                case ROOT -> Blocks.ROOTED_DIRT;
                case MOSS -> Blocks.MOSS_BLOCK;
            };
            if (!level.setBlock(at(p, GiantGrovePlan.rotate(v.cell(), turn)), block.defaultBlockState(), 2)) return false;
        }
        return true;
    }

    private static BlockPos at(BlockPos p, GiantGrovePlan.Cell c) { return p.offset(c.x(), c.y(), c.z()); }

    private static boolean host(WorldGenRegion level, BlockPos p) {
        var b = level.getBiome(p);
        return b.is(Biomes.OLD_GROWTH_SPRUCE_TAIGA) || b.is(Biomes.DARK_FOREST);
    }

    private static boolean floor(WorldGenRegion level, BlockPos p) {
        var s = level.getBlockState(p);
        return (s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD))
            && s.getFluidState().isEmpty() && s.isFaceSturdy(level, p, Direction.UP);
    }
}
