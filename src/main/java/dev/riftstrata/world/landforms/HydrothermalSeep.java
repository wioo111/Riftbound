package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.util.RandomSource;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import java.util.LinkedHashMap;

/** Local mineral habitat with an optional naturally capped vanilla thermal vent. No new fluids or jobs. */
final class HydrothermalSeep extends Feature<NoneFeatureConfiguration> {
    HydrothermalSeep(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c){
        if(!(c.level() instanceof WorldGenRegion level)
            ||!level.getLevel().dimension().equals(Level.OVERWORLD)
            ||!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator generator)
            ||!generator.stable(NoiseGeneratorSettings.OVERWORLD))return false;
        var pos=c.origin();var center=level.getCenter();
        boolean highCap=pos.getY()>46;
        if(pos.getY()<18||pos.getY()>46+CappedThermalVentPlan.MAX_DESCENT||!MineralSeepPlan.contained(pos.getX(),pos.getZ(),center.x,center.z))
            return false;
        var chunk=level.getChunk(center.x,center.z);
        if(chunk.getClass()!=ProtoChunk.class||chunk.isUpgrading()||chunk.isOldNoiseGeneration()
            ||!chunk.getAllStarts().isEmpty()||!chunk.getAllReferences().isEmpty())return false;
        // The original mineral draw is unchanged. A formerly rejected high roof
        // must not advance the feature's supplied random stream at all.
        int turn=highCap ? RandomSource.create(level.getLevel().getSeed() ^ pos.asLong() ^ 0x56454e543631L).nextInt(4)
                : c.random().nextInt(4);
        // Recover the original #112/#120 bed-only vent only where its genuine
        // short natural caps and old side approaches are both proven. Otherwise
        // preserve the current inert habitat and its exact random draw/order.
        if(CappedThermalVentPlan.contained(pos.getX(),pos.getZ(),center.x,center.z,turn)
                && tryCappedBelow(level,(ProtoChunk)chunk,pos,turn)) return true;
        // The high admission is for a real cap over an old-band water layer only.
        if(highCap)return false;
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
    private static BlockPos thermalAt(BlockPos p,CappedThermalVentPlan.Cell c){return p.offset(c.x(),c.y(),c.z());}
    private static boolean thermalRock(ProtoChunk chunk,BlockPos p){
        var s=chunk.getBlockState(p);
        return (s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(Blocks.CALCITE)||s.is(Blocks.SANDSTONE)
                ||s.is(Blocks.RED_SANDSTONE))&&s.getFluidState().isEmpty()&&s.isCollisionShapeFullBlock(chunk,p);
    }
    private static boolean thermalFloor(ProtoChunk chunk,BlockPos p){
        var s=chunk.getBlockState(p);
        if(s.is(Blocks.SAND)||s.is(Blocks.RED_SAND)||s.is(Blocks.GRAVEL))
            return s.getFluidState().isEmpty()&&s.isCollisionShapeFullBlock(chunk,p)&&thermalRock(chunk,p.below());
        return thermalRock(chunk,p);
    }
    private static boolean deep(ProtoChunk chunk,BlockPos p){
        var h=chunk.getNoiseBiome(QuartPos.fromBlock(p.getX()),QuartPos.fromBlock(p.getY()),QuartPos.fromBlock(p.getZ()));
        return h.is(Biomes.DEEP_OCEAN)||h.is(Biomes.DEEP_COLD_OCEAN)||h.is(Biomes.DEEP_LUKEWARM_OCEAN);
    }
    private static boolean tryCappedBelow(WorldGenRegion level,ProtoChunk chunk,BlockPos sampled,int turn){
        // A solid natural roof can raise OCEAN_FLOOR_WG above the water cavity.
        // Walk only this one vertical column (maximum nine cheap local reads);
        // never scan another chunk or consume an extra random number.
        return CappedThermalVentPlan.tryBelow(sampled.getY(),y->{
            var p=sampled.atY(y);var s=chunk.getBlockState(p);
            return s.is(Blocks.WATER)&&s.getFluidState().is(Fluids.WATER)&&s.getFluidState().isSource()
                    &&thermalFloor(chunk,p.below());
        },y->placeCapped(level,chunk,sampled.atY(y),turn));
    }
    private static boolean placeCapped(WorldGenRegion level,ProtoChunk chunk,BlockPos origin,int turn){
        if(origin.getY()-2<level.getMinBuildHeight()||origin.getY()+CappedThermalVentPlan.MAX_CAP>=level.getMaxBuildHeight()
                ||origin.getY()>level.getSeaLevel()-10)return false;
        if(!CappedThermalVentPlan.ready(turn,c->thermalFloor(chunk,thermalAt(origin,c)),
                c->thermalRock(chunk,thermalAt(origin,c)),c->{
                    var s=chunk.getBlockState(thermalAt(origin,c));
                    return s.is(Blocks.WATER)&&s.getFluidState().is(Fluids.WATER)&&s.getFluidState().isSource();
                },c->{var s=chunk.getBlockState(thermalAt(origin,c));return s.isAir()&&s.getFluidState().isEmpty();},
                c->deep(chunk,thermalAt(origin,c)),c->level.ensureCanWrite(thermalAt(origin,c))))return false;
        var before=new LinkedHashMap<BlockPos,BlockState>();
        for(var row:CappedThermalVentPlan.bed()){
            var p=thermalAt(origin,CappedThermalVentPlan.rot(row.cell(),turn));before.put(p,chunk.getBlockState(p));
        }
        for(var row:CappedThermalVentPlan.bed()){
            var p=thermalAt(origin,CappedThermalVentPlan.rot(row.cell(),turn));
            var b=switch(row.material()){case MAGMA->Blocks.MAGMA_BLOCK;case BLACKSTONE->Blocks.BLACKSTONE;case TUFF->Blocks.TUFF;};
            if(!level.setBlock(p,b.defaultBlockState(),2)){
                for(var old:before.entrySet())if(!chunk.getBlockState(old.getKey()).equals(old.getValue())
                        &&!level.setBlock(old.getKey(),old.getValue(),2))
                    throw new IllegalStateException("Thermal vent unable to restore prevalidated bed");
                return false;
            }
        }
        // Normal vanilla magma block updates create only downward bubbles in
        // existing contiguous source water. No bubble blocks or fluid ticks
        // are manufactured; the original rock caps stop the ordinary update.
        for(var row:CappedThermalVentPlan.bed())if(row.material()==CappedThermalVentPlan.Material.MAGMA)
            level.scheduleTick(thermalAt(origin,CappedThermalVentPlan.rot(row.cell(),turn)),Blocks.MAGMA_BLOCK,20);
        return true;
    }
    private static net.minecraft.world.level.block.state.BlockState pickle(int n){
        return Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.WATERLOGGED,true).setValue(SeaPickleBlock.PICKLES,n);
    }
    private static BlockPos at(BlockPos p,MineralSeepPlan.Cell c){return p.offset(c.x(),c.y(),c.z());}
}
