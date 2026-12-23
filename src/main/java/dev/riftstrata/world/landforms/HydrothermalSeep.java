package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/** An inert submarine mineral habitat; no vent physics, growth job or fluid source is created. */
final class HydrothermalSeep extends Feature<NoneFeatureConfiguration> {
    HydrothermalSeep(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c){
        if(!(c.level() instanceof WorldGenRegion level)
            ||!level.getLevel().dimension().equals(Level.OVERWORLD)
            ||!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator generator)
            ||!generator.stable(NoiseGeneratorSettings.OVERWORLD))return false;
        var pos=c.origin();var center=level.getCenter();
        if(pos.getY()<18||pos.getY()>46||!MineralSeepPlan.contained(pos.getX(),pos.getZ(),center.x,center.z))
            return false;
        var chunk=level.getChunk(center.x,center.z);
        if(chunk.getClass()!=ProtoChunk.class||chunk.isUpgrading()||chunk.isOldNoiseGeneration()
            ||!chunk.getAllStarts().isEmpty()||!chunk.getAllReferences().isEmpty())return false;
        int turn=c.random().nextInt(4);
        if(!MineralSeepPlan.approachesContained(pos.getX(),pos.getZ(),center.x,center.z,turn))return false;
        if(!MineralSeepPlan.ready(turn, cell->{
            var s=chunk.getBlockState(at(pos,cell));
            return s.is(Blocks.WATER)&&s.getFluidState().is(Fluids.WATER)&&s.getFluidState().isSource();
        },cell->{
            var point=at(pos,cell);var s=chunk.getBlockState(point);
            if(!(s.is(Blocks.STONE)||s.is(Blocks.DEEPSLATE)||s.is(Blocks.ANDESITE)||s.is(Blocks.CLAY)
                ||s.is(Blocks.GRAVEL)||s.is(Blocks.SAND)))return false;
            if(!s.getFluidState().isEmpty()||!s.isFaceSturdy(chunk,point,Direction.UP))return false;
            if(s.is(Blocks.GRAVEL)||s.is(Blocks.SAND)){
                var lower=chunk.getBlockState(point.below());
                return lower.getFluidState().isEmpty()&&lower.isFaceSturdy(chunk,point.below(),Direction.UP);
            }
            return true;
        },cell->{
            var point=at(pos,cell);
            var h=chunk.getNoiseBiome(QuartPos.fromBlock(point.getX()),QuartPos.fromBlock(point.getY()),QuartPos.fromBlock(point.getZ()));
            return h.is(Biomes.DEEP_OCEAN)||h.is(Biomes.DEEP_COLD_OCEAN)||h.is(Biomes.DEEP_LUKEWARM_OCEAN);
        },cell->level.ensureCanWrite(at(pos,cell))))return false;
        // Writes retain original order: waterlogged pickle over the already
        // placed sturdy solid; an existing water source is never manufactured.
        for(var entry:MineralSeepPlan.SHAPE){
            var state=switch(entry.block()){
              case BASALT -> Blocks.SMOOTH_BASALT.defaultBlockState();
              case CALCITE -> Blocks.CALCITE.defaultBlockState();
              case TUFF -> Blocks.TUFF.defaultBlockState();
              case PICKLE_1 -> pickle(1);
              case PICKLE_2 -> pickle(2);
              case PICKLE_3 -> pickle(3);
            };
            level.setBlock(at(pos,MineralSeepPlan.rot(entry.at(),turn)),state,2);
        }
        return true;
    }
    private static net.minecraft.world.level.block.state.BlockState pickle(int n){
        return Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.WATERLOGGED,true).setValue(SeaPickleBlock.PICKLES,n);
    }
    private static BlockPos at(BlockPos p,MineralSeepPlan.Cell c){return p.offset(c.x(),c.y(),c.z());}
}
