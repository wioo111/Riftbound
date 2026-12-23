package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A guarded, newly generated natural cave pool. The retired CaveLandform lake is never called. */
final class UndergroundLake extends Feature<NoneFeatureConfiguration> {
    static final int MIN_Y=-40, MAX_Y=12;
    private static final int MAX_FULL_TRIALS=3;

    UndergroundLake() { super(NoneFeatureConfiguration.CODEC); }

    private static BlockPos at(BlockPos base,int facing,UndergroundLakeMask.Cell cell) {
        var p=UndergroundLakeMask.turn(cell,facing);
        return base.offset(p.x(),p.y(),p.z());
    }

    private static boolean host(WorldGenRegion level, BlockPos p) {
        var b=level.getBiome(p);
        return b.is(BiomeTags.IS_OVERWORLD) && !b.is(Biomes.DEEP_DARK);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if(!(ctx.level() instanceof WorldGenRegion region)) return false;
        var origin=ctx.origin();
        int lo=Math.max(MIN_Y,region.getMinBuildHeight()+1), hi=Math.min(MAX_Y,region.getMaxBuildHeight()-5);
        if(origin.getY()<lo || origin.getY()>hi) return false;
        var center=region.getCenter();
        if(center.x!=(origin.getX()>>4) || center.z!=(origin.getZ()>>4)) return false;
        var chunk=region.getChunk(center.x,center.z);
        if(!(chunk instanceof ProtoChunk) || chunk instanceof ImposterProtoChunk || chunk.isUpgrading() || chunk.isOldNoiseGeneration()
            || !chunk.getAllStarts().isEmpty() || !chunk.getAllReferences().isEmpty()) return false;
        int first=ctx.random().nextInt(4), band=hi-lo+1, tried=0;
        for(int dy=0;dy<band;dy++) {
            var base=new BlockPos(center.x<<4,lo+(origin.getY()-lo+dy)%band,center.z<<4);
            for(int j=0;j<4;j++) {
                final int facing=(first+j)&3;
                var terrain=new UndergroundLakeMask.Terrain() {
                    @Override public boolean dryAir(UndergroundLakeMask.Cell c) {
                        var s=region.getBlockState(at(base,facing,c));
                        return s.isAir() && s.getFluidState().isEmpty();
                    }
                    @Override public boolean rock(UndergroundLakeMask.Cell c) {
                        var s=region.getBlockState(at(base,facing,c));
                        return s.is(BlockTags.BASE_STONE_OVERWORLD) && s.getFluidState().isEmpty() && !s.hasBlockEntity();
                    }
                    @Override public boolean canWrite(UndergroundLakeMask.Cell c) {
                        return region.ensureCanWrite(at(base,facing,c));
                    }
                };
                if(!UndergroundLakeMask.mouth(terrain)
                    || !host(region,at(base,facing,new UndergroundLakeMask.Cell(7,1,12)))
                    || !host(region,at(base,facing,new UndergroundLakeMask.Cell(8,1,6)))
                    || !host(region,at(base,facing,new UndergroundLakeMask.Cell(4,1,4)))) continue;
                if(++tried>MAX_FULL_TRIALS) return false;
                if(!UndergroundLakeMask.fits(terrain)) continue;
                for(var write:UndergroundLakeMask.WRITES) {
                    var state=switch(write.kind()) {
                        case AIR -> Blocks.CAVE_AIR.defaultBlockState();
                        case WATER -> Blocks.WATER.defaultBlockState();
                        case LAMP -> Blocks.SHROOMLIGHT.defaultBlockState();
                        case SILL -> Blocks.CALCITE.defaultBlockState();
                    };
                    region.setBlock(at(base,facing,write.cell()),state,2);
                }
                return true;
            }
        }
        return false;
    }
}
