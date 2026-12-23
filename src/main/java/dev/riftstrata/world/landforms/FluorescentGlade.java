package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Chunk-local, static forest light only; no new fluid, block type, loot or tick. */
final class FluorescentGlade extends Feature<NoneFeatureConfiguration> {
    FluorescentGlade() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(ctx.level() instanceof WorldGenRegion level)) return false;
        var p=ctx.origin();
        var center=level.getCenter();
        if (!FluorescentGladePlan.inCenter(p.getX(),p.getZ(),center.x,center.z)
                || p.getY()-1 < level.getMinBuildHeight() || p.getY()+4 >= level.getMaxBuildHeight()) return false;
        var chunk=level.getChunk(center.x,center.z);
        if(chunk.getClass()!=ProtoChunk.class || chunk.isOldNoiseGeneration()
                || chunk.getStatus().isOrAfter(ChunkStatus.FULL)) return false;
        if(!FluorescentGladePlan.fresh(chunk.isUpgrading(),!chunk.getAllStarts().isEmpty(),
                !chunk.getAllReferences().isEmpty())) return false;
        // Guard both visible ends and each cluster against biome boundary bleed.
        if (!habitat(level,p) || !habitat(level,p.offset(-4,0,0)) || !habitat(level,p.offset(4,0,1))
                || !habitat(level,p.offset(-3,0,-3)) || !habitat(level,p.offset(3,0,-2))
                || !habitat(level,p.offset(0,0,3))) return false;
        if (!FluorescentGladePlan.ready((x,y,z)->soil(level,p.offset(x,y,z)),
                (x,y,z)->dry(level,p.offset(x,y,z)))) return false;
        // Reject all unwritable destinations before writing a single decorative block.
        if(!FluorescentGladePlan.visits((x,y,z,k)->level.ensureCanWrite(p.offset(x,y,z)))) return false;
        return FluorescentGladePlan.visits((x,y,z,k)->{
            var block=switch(k) {
                case LOG -> Blocks.OAK_LOG.defaultBlockState();
                case LIGHT -> Blocks.SHROOMLIGHT.defaultBlockState();
                case LEAVES -> Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            };
            return level.setBlock(p.offset(x,y,z),block,2);
        });
    }
    private static boolean habitat(WorldGenRegion level,BlockPos p) {
        var b=level.getBiome(p);
        return b.is(Biomes.DARK_FOREST) || b.is(Biomes.OLD_GROWTH_PINE_TAIGA);
    }
    private static boolean dry(WorldGenRegion level,BlockPos p) {
        var s=level.getBlockState(p);
        return s.isAir() && s.getFluidState().isEmpty();
    }
    private static boolean soil(WorldGenRegion level,BlockPos p) {
        var s=level.getBlockState(p);
        return (s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.DIRT)||s.is(Blocks.COARSE_DIRT)||s.is(Blocks.PODZOL)||s.is(Blocks.MOSS_BLOCK))
                && s.getFluidState().isEmpty() && s.isFaceSturdy(level,p,Direction.UP);
    }
}
