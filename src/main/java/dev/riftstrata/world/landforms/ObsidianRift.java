package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Dry badlands ribs; no carved terrain, water, lava or new gameplay state. */
final class ObsidianRift extends Feature<NoneFeatureConfiguration> {
    ObsidianRift() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(ctx.level() instanceof WorldGenRegion level)) return false;
        BlockPos origin = ctx.origin();
        int x=origin.getX(), y=origin.getY(), z=origin.getZ();
        var center=level.getCenter();
        if (center.x != (x >> 4) || center.z != (z >> 4)
                || !ObsidianRiftShape.fits(x & 15, z & 15)
                || y-2 < level.getMinBuildHeight() || y+3 >= level.getMaxBuildHeight()) return false;
        var chunk=level.getChunk(center.x, center.z);
        if(chunk.getClass()!=ProtoChunk.class || chunk.isOldNoiseGeneration()
                || chunk.getStatus().isOrAfter(ChunkStatus.FULL)) return false;
        // While the retrogen mark is present, this center is governed by
        // a different generation height range. Skip it before any decoration.
        if (!ObsidianRiftShape.eligibleCenter(chunk.isUpgrading(),
                !chunk.getAllStarts().isEmpty(), !chunk.getAllReferences().isEmpty())) return false;
        if (!badlands(level, origin) || !badlands(level, origin.offset(-4,0,0))
                || !badlands(level, origin.offset(4,0,0))
                || !badlands(level, origin.offset(0,0,-3)) || !badlands(level, origin.offset(0,0,3))) return false;

        if (!ObsidianRiftShape.ready(
                (dx,dy,dz)->supported(level,origin.offset(dx,dy,dz)),
                (dx,dy,dz)->dryAir(level,origin.offset(dx,dy,dz)))) return false;

        // Refuse every unwritable destination before touching any part of the ribs.
        for (int dx=-3; dx<=3; dx++) for (int dz=-3; dz<=3; dz++) for (int dy=0; dy<=3; dy++) {
            if (ObsidianRiftShape.material(dx,dy,dz)!=null
                    && !level.ensureCanWrite(origin.offset(dx,dy,dz))) return false;
        }
        for (int dx=-3; dx<=3; dx++) for (int dz=-3; dz<=3; dz++) for (int dy=0; dy<=3; dy++) {
            var material=ObsidianRiftShape.material(dx,dy,dz);
            if (material == null) continue;
            var block = switch (material) {
                case BLACKSTONE -> Blocks.BLACKSTONE;
                case BASALT -> Blocks.BASALT;
                case OBSIDIAN -> Blocks.OBSIDIAN;
            };
            level.setBlock(origin.offset(dx,dy,dz),block.defaultBlockState(),2);
        }
        return true;
    }

    private static boolean badlands(WorldGenRegion level,BlockPos p) {
        var b=level.getBiome(p);
        return b.is(Biomes.BADLANDS) || b.is(Biomes.ERODED_BADLANDS) || b.is(Biomes.WOODED_BADLANDS);
    }

    private static boolean dryAir(WorldGenRegion level,BlockPos p) {
        var state=level.getBlockState(p);
        return state.isAir() && state.getFluidState().isEmpty();
    }

    private static boolean supported(WorldGenRegion level,BlockPos p) {
        var state=level.getBlockState(p);
        if (state.is(Blocks.RED_SAND) || state.is(Blocks.SAND))
            return stable(level,p.below()); // Never place on hanging gravity blocks.
        return stable(level,p);
    }

    private static boolean stable(WorldGenRegion level,BlockPos p) {
        var state=level.getBlockState(p);
        return (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.TERRACOTTA)
                || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE))
            && state.getFluidState().isEmpty() && state.isFaceSturdy(level,p,Direction.UP);
    }
}
