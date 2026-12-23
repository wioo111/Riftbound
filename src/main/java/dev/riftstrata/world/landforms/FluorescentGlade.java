package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.Heightmap;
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
        if ((p.getX() >> 4) != center.x || (p.getZ() >> 4) != center.z) return false;
        var chunk=level.getChunk(center.x,center.z);
        if(chunk.getClass()!=ProtoChunk.class || chunk.isOldNoiseGeneration()
                || chunk.getStatus().isOrAfter(ChunkStatus.FULL)) return false;
        if(!FluorescentGladePlan.fresh(chunk.isUpgrading(),!chunk.getAllStarts().isEmpty(),
                !chunk.getAllReferences().isEmpty())) return false;
        // The original heightmap/RNG position remains the first choice when admissible.
        // At most four rotations per site, up to five in-chunk sites, for each of two fixed profiles.
        // Preserve every full-height success, irrespective of which fallback centre it uses.
        var full=pick(level,p,center.x,center.z,false);
        final var chosen=full!=null?full:pick(level,p,center.x,center.z,true);
        if(chosen==null) return false;
        return FluorescentGladePlan.visits(chosen.low(),(x,y,z,k)->{
            var block=switch(k) {
                case LOG -> Blocks.OAK_LOG.defaultBlockState();
                case LIGHT -> Blocks.SHROOMLIGHT.defaultBlockState();
                case LEAVES -> Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            };
            return level.setBlock(at(chosen.origin(),x,y,z,chosen.turn()),block,2);
        });
    }
    private record Placement(BlockPos origin,int turn,boolean low) {}

    private static Placement pick(WorldGenRegion level,BlockPos p,int cx,int cz,boolean low) {
        return FluorescentGladePlan.firstSite(p.getX(),p.getZ(),cx,cz,(x,z)->{
            var trial=x==p.getX() && z==p.getZ() ? p
                : new BlockPos(x,level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z),z);
            if(trial.getY()-1 < level.getMinBuildHeight() || trial.getY()+(low?2:4) >= level.getMaxBuildHeight()) return null;
            for(int turn=0;turn<4;turn++)
                if(ready(level,trial,turn,low)) return new Placement(trial,turn,low);
            return null;
        });
    }

    private static BlockPos at(BlockPos p,int x,int y,int z,int turn){
        return p.offset(FluorescentGladePlan.rotX(x,z,turn),y,FluorescentGladePlan.rotZ(x,z,turn));
    }

    private static boolean ready(WorldGenRegion level,BlockPos p,int turn,boolean low){
        // Keep all six legacy habitat checks, the walk strip and every write in the same frame.
        if (!habitat(level,p) || !habitat(level,at(p,-4,0,0,turn)) || !habitat(level,at(p,4,0,1,turn))
                || !habitat(level,at(p,-3,0,-3,turn)) || !habitat(level,at(p,3,0,-2,turn))
                || !habitat(level,at(p,0,0,3,turn))) return false;
        if (!FluorescentGladePlan.ready((x,y,z)->soil(level,at(p,x,y,z,turn)),
                (x,y,z)->dry(level,at(p,x,y,z,turn)),low)) return false;
        // Reject all unwritable destinations before writing a single decorative block.
        return FluorescentGladePlan.visits(low,(x,y,z,k)->level.ensureCanWrite(at(p,x,y,z,turn)));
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
