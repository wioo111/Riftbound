package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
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
        int preferred = ctx.random().nextInt(4);
        Site site = GiantGrovePlan.firstCenter(x & 15, z & 15, offset -> {
            int sx=x+offset.x(),sz=z+offset.z();
            if((sx>>4)!=center.x || (sz>>4)!=center.z) return null;
            var candidate=offset.x()==0 && offset.z()==0 ? p : new BlockPos(sx,
                level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,sx,sz),sz);
            int sy=candidate.getY();
            if(sy-1<level.getMinBuildHeight() || sy+GiantGrovePlan.TOP>=level.getMaxBuildHeight()
                    || !host(level,candidate)) return null;
            int turn=GiantGrovePlan.firstReady(preferred, trial -> GiantGrovePlan.ready(trial, c -> {
                var state=level.getBlockState(at(candidate,c));
                return state.isAir() && state.getFluidState().isEmpty();
            }, c -> floor(level,at(candidate,c)), c -> host(level,at(candidate,c)),
               c -> level.ensureCanWrite(at(candidate,c))));
            return turn<0 ? null : new Site(candidate,turn);
        });
        if(site==null) return false;

        for (var v : GiantGrovePlan.TRUNK) {
            var block = switch (v.material()) {
                case LOG -> Blocks.DARK_OAK_LOG;
                case ROOT -> Blocks.ROOTED_DIRT;
                case MOSS -> Blocks.MOSS_BLOCK;
            };
            if (!level.setBlock(at(site.origin(), GiantGrovePlan.rotate(v.cell(), site.turn())), block.defaultBlockState(), 2)) return false;
        }
        return true;
    }

    private record Site(BlockPos origin,int turn) {}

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
