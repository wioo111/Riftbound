package dev.riftbound.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Bounded, bed-flush local palette from #70: no former water cube becomes solid. */
final class HydrothermalVents extends Feature<NoneFeatureConfiguration> {
    HydrothermalVents() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(ctx.level() instanceof WorldGenRegion level)) return false;
        var o=ctx.origin();
        int x=o.getX(), y=o.getY(), z=o.getZ();
        var center=level.getCenter();
        if (center.x!=(x>>4) || center.z!=(z>>4) || !HydrothermalVentShape.fits(x&15,z&15)
                || y-2<level.getMinBuildHeight() || y+HydrothermalVentShape.MAX_CAP>=level.getMaxBuildHeight()
                || y>level.getSeaLevel()-10) return false;
        var chunk=level.getChunk(center.x,center.z);
        if (!chunk.getAllStarts().isEmpty() || !chunk.getAllReferences().isEmpty()) return false;
        if (!HydrothermalVentShape.ready(
            (dx,dy,dz)->bed(level,o.offset(dx,dy,dz)),
            (dx,dy,dz)->rock(level,o.offset(dx,dy,dz)),
            (dx,dy,dz)->water(level,o.offset(dx,dy,dz)),
            (dx,dy,dz)->air(level,o.offset(dx,dy,dz)),
            (dx,dy,dz)->ocean(level,o.offset(dx,dy,dz)))) return false;

        for (var b:HydrothermalVentShape.bed()) {
            var block=switch (b.material()) {
                case MAGMA -> Blocks.MAGMA_BLOCK;
                case BLACKSTONE -> Blocks.BLACKSTONE;
                case TUFF -> Blocks.TUFF;
            };
            if (!level.setBlock(o.offset(b.x(),b.y(),b.z()),block.defaultBlockState(),2)) return false;
        }
        return true;
    }

    private static boolean rock(WorldGenRegion l,BlockPos p) {
        var s=l.getBlockState(p);
        return (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.CALCITE)
                || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE))
            && s.getFluidState().isEmpty() && s.isCollisionShapeFullBlock(l,p);
    }

    private static boolean bed(WorldGenRegion l,BlockPos p) {
        var s=l.getBlockState(p);
        if (s.is(Blocks.GRAVEL) || s.is(Blocks.SAND) || s.is(Blocks.RED_SAND))
            return s.getFluidState().isEmpty() && s.isCollisionShapeFullBlock(l,p) && rock(l,p.below());
        return rock(l,p);
    }

    private static boolean water(WorldGenRegion l,BlockPos p) {
        var s=l.getBlockState(p);
        return s.is(Blocks.WATER) && s.getFluidState().isSource();
    }

    private static boolean air(WorldGenRegion l,BlockPos p) {
        var s=l.getBlockState(p);
        return s.isAir() && s.getFluidState().isEmpty();
    }

    private static boolean ocean(WorldGenRegion l,BlockPos p) {
        var b=l.getBiome(p);
        return b.is(Biomes.DEEP_OCEAN) || b.is(Biomes.DEEP_COLD_OCEAN) || b.is(Biomes.DEEP_LUKEWARM_OCEAN);
    }
}
