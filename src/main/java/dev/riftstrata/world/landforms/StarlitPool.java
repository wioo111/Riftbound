package dev.riftstrata.world.landforms;

import dev.riftstrata.Riftstrata;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** One shallow spring in natural starlit moss; never alters a bank or cuts through an island. */
final class StarlitPool extends Feature<NoneFeatureConfiguration> {
    private static final ResourceLocation REALM = new ResourceLocation(Riftstrata.ID, "far_rift");
    private static final ResourceLocation WOODS = new ResourceLocation(Riftstrata.ID, "far_rift_starlit_woods");
    private static final int ARRIVAL_CLEAR_RADIUS=24;
    private static final int[][] OFFSETS={{0,0},{-2,0},{2,0},{0,-2},{0,2},
            {-2,-2},{2,-2},{-2,2},{2,2}};

    StarlitPool() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(ctx.level() instanceof WorldGenRegion level)
                || !level.getLevel().dimension().location().equals(REALM)) return false;
        var chunkPos=level.getCenter();
        var origin=ctx.origin();
        if ((origin.getX()>>4)!=chunkPos.x || (origin.getZ()>>4)!=chunkPos.z) return false;
        var chunk=level.getChunk(chunkPos.x,chunkPos.z);
        if (chunk.isUpgrading() || chunk.isOldNoiseGeneration() || !chunk.getAllStarts().isEmpty()
                || !chunk.getAllReferences().isEmpty()) return false;

        // At most nine fixed local surfaces. No neighbor-chunk reads and at most one write.
        for (var offset:OFFSETS) {
            int x=origin.getX()+offset[0], z=origin.getZ()+offset[1];
            if ((x>>4)!=chunkPos.x || (z>>4)!=chunkPos.z
                    || (x&15)<2 || (x&15)>13 || (z&15)<2 || (z&15)>13) continue;
            if (x+2>=-ARRIVAL_CLEAR_RADIUS && x-2<=ARRIVAL_CLEAR_RADIUS
                    && z+2>=-ARRIVAL_CLEAR_RADIUS && z-2<=ARRIVAL_CLEAR_RADIUS) continue;
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
            if (y-2<level.getMinBuildHeight() || y+2>=level.getMaxBuildHeight()) continue;
            var water=new BlockPos(x,y,z);
            if (!ready(level,water) || !level.ensureCanWrite(water)) continue;
            // All five fluid faces are closed by native solids. Bank is one step higher.
            return level.setBlock(water,Blocks.WATER.defaultBlockState(),2);
        }
        return false;
    }

    private static boolean ready(WorldGenRegion level, BlockPos water) {
        for(int dx=-2;dx<=2;dx++) for(int dz=-2;dz<=2;dz++) {
            var floor=water.offset(dx,0,dz);
            var below=floor.below();
            if (!level.getBiome(floor).is(WOODS)) return false;
            var top=level.getBlockState(floor);
            var base=level.getBlockState(below);
            if (!top.is(Blocks.MOSS_BLOCK) || !base.is(Blocks.END_STONE)
                    || !base.getFluidState().isEmpty()
                    || !base.isFaceSturdy(level,below,Direction.UP)
                    || !top.isCollisionShapeFullBlock(level,floor)) return false;
            for(int dy=1;dy<=2;dy++) {
                var air=level.getBlockState(floor.above(dy));
                if(!air.isAir() || !air.getFluidState().isEmpty())return false;
            }
        }
        return true;
    }
}
