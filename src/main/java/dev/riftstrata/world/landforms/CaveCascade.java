package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/** Closed cave window, not a free-flowing water source or a carved canal. */
final class CaveCascade extends Feature<NoneFeatureConfiguration> {
    CaveCascade() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(ctx.level() instanceof WorldGenRegion level) || !level.getLevel().dimension().equals(Level.OVERWORLD)) return false;
        var o=ctx.origin();
        int x=o.getX(), y=o.getY(), z=o.getZ();
        var center=level.getCenter();
        if (center.x!=(x>>4) || center.z!=(z>>4) || !CaveCascadeShape.fits(x&15,z&15)
            || y<-42 || y>34 || y-1<level.getMinBuildHeight() || y+3>=level.getMaxBuildHeight()) return false;
        var chunk=level.getChunk(center.x,center.z);
        if (chunk.isUpgrading() || chunk.isOldNoiseGeneration() || !chunk.getAllStarts().isEmpty() || !chunk.getAllReferences().isEmpty()) return false;
        if (!CaveCascadeShape.ready(
                (dx,dy,dz)->dry(level,o.offset(dx,dy,dz)),
                (dx,dy,dz)->support(level,o.offset(dx,dy,dz)),
                (dx,dy,dz)->host(level,o.offset(dx,dy,dz)))) return false;
        if (!CaveCascadeShape.allWritable((dx,dy,dz)->level.ensureCanWrite(o.offset(dx,dy,dz)))) return false;

        for (var c:CaveCascadeShape.containment())
            if (!level.setBlock(o.offset(c.x(),c.y(),c.z()),state(c.material()),2)) return false;
        if (!CaveCascadeShape.sealReady((dx,dy,dz)->sealed(level,o.offset(dx,dy,dz)))) return false;

        // No water is introduced before the complete solid seal exists. Lower falling cell first.
        for (var c:CaveCascadeShape.liquid()) {
            var at=o.offset(c.x(),c.y(),c.z());
            if (!level.setBlock(at,state(c.material()),2)) return false;
        }
        for (var c:CaveCascadeShape.liquid()) {
            var at=o.offset(c.x(),c.y(),c.z());
            var fluid=level.getFluidState(at).getType();
            level.scheduleTick(at,fluid,fluid.getTickDelay(level));
        }
        return true;
    }

    private static BlockState state(CaveCascadeShape.Material m) {
        return switch (m) {
            case TUFF -> Blocks.TUFF.defaultBlockState();
            case CALCITE -> Blocks.CALCITE.defaultBlockState();
            case GLASS -> Blocks.GLASS.defaultBlockState();
            case SOURCE -> Fluids.WATER.getSource(false).createLegacyBlock();
            case FALLING -> Fluids.FLOWING_WATER.getFlowing(8,true).createLegacyBlock();
        };
    }

    private static boolean dry(WorldGenRegion l,BlockPos p) {
        var s=l.getBlockState(p);
        return s.getFluidState().isEmpty() && s.isAir();
    }

    private static boolean support(WorldGenRegion l,BlockPos p) {
        var s=l.getBlockState(p);
        return (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.CALCITE)
                || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.MOSS_BLOCK))
            && s.getFluidState().isEmpty() && s.isFaceSturdy(l,p,Direction.UP);
    }

    private static boolean sealed(WorldGenRegion l,BlockPos p) {
        var s=l.getBlockState(p);
        return (s.is(Blocks.GLASS) || s.is(Blocks.TUFF) || s.is(Blocks.CALCITE))
            && s.getFluidState().isEmpty() && s.isCollisionShapeFullBlock(l,p);
    }

    private static boolean host(WorldGenRegion l,BlockPos p) {
        var b=l.getBiome(p);
        return b.is(Biomes.LUSH_CAVES) || b.is(Biomes.DRIPSTONE_CAVES);
    }
}
