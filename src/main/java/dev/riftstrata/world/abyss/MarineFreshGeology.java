package dev.riftstrata.world.abyss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.GeodeConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.stateproviders.SimpleStateProvider;

/** Narrow proof of stock native geology in an exact fresh source cell.
 * This is deliberately not nativeTerrain/nativeBed and is never called by
 * ordinary terrain replacement, old chunks, extra routes or ordinary gravity correction. */
final class MarineFreshGeology {
    private static final ResourceLocation GEODE=new ResourceLocation("minecraft","amethyst_geode");
    private static final int SHELL_REACH=8;
    private MarineFreshGeology(){}
    static boolean inner(BlockState s){return s.equals(Blocks.AMETHYST_BLOCK.defaultBlockState())||s.equals(Blocks.BUDDING_AMETHYST.defaultBlockState());}
    private static boolean stockNoise(ServerLevel level,ChunkGenerator generator){
        return level.dimension().equals(Level.OVERWORLD)&&generator==level.getChunkSource().getGenerator()
            &&generator.getClass()==NoiseBasedChunkGenerator.class&&((NoiseBasedChunkGenerator)generator).generatorSettings().is(NoiseGeneratorSettings.OVERWORLD);
    }
    /** Native SimpleStateProvider.getState returns its immutable field and
     * never reads the RNG; exact class checked before that pinned method. */
    private static boolean state(BlockStateProvider provider,BlockState expected,BlockPos p){
        return provider.getClass()==SimpleStateProvider.class&&provider.getState(null,p).equals(expected);
    }
    private static boolean stockGeode(ServerLevel level,ChunkAccess chunk,BlockPos p){
        var placed=level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getHolder(ResourceKey.create(Registries.PLACED_FEATURE,GEODE));
        if(placed.isEmpty())return false;var feature=placed.get().value();var conf=feature.feature();
        if(!conf.is(ResourceKey.create(Registries.CONFIGURED_FEATURE,GEODE))||conf.value().feature()!=Feature.GEODE||!(conf.value().config() instanceof GeodeConfiguration geo))return false;
        var biome=chunk.getNoiseBiome(QuartPos.fromBlock(p.getX()),QuartPos.fromBlock(p.getY()),QuartPos.fromBlock(p.getZ()));
        var layers=geo.geodeBlockSettings;
        return biome.value().getGenerationSettings().hasFeature(feature)
            &&state(layers.innerLayerProvider,Blocks.AMETHYST_BLOCK.defaultBlockState(),p)
            &&state(layers.alternateInnerLayerProvider,Blocks.BUDDING_AMETHYST.defaultBlockState(),p)
            &&state(layers.middleLayerProvider,Blocks.CALCITE.defaultBlockState(),p)
            &&state(layers.outerLayerProvider,Blocks.SMOOTH_BASALT.defaultBlockState(),p);
    }
    /** Direct local radial proof of the native inner, middle and outer
     * geode strata. Same supplied chunk only; no neighbor request or scans. */
    private static boolean shell(ChunkAccess chunk,BlockPos p){
        var owner=chunk.getPos();
        for(Direction dir:Direction.values()){
            boolean calcite=false;
            for(int d=1;d<=SHELL_REACH;d++){
                var q=p.relative(dir,d);
                if(!new ChunkPos(q).equals(owner)||q.getY()<chunk.getMinBuildHeight()||q.getY()>=chunk.getMaxBuildHeight())break;
                var state=chunk.getBlockState(q);
                if(!calcite&&inner(state))continue;
                if(state.equals(Blocks.CALCITE.defaultBlockState())){calcite=true;continue;}
                if(calcite&&state.equals(Blocks.SMOOTH_BASALT.defaultBlockState()))return true;
                break;
            }
        }
        return false;
    }
    /** The caller already proved exact canonical source and actual foreign
     * bounds. Require exact pristine native CARVERS identity independently. */
    static boolean initial(WorldGenRegion region,ProtoChunk chunk,ChunkGenerator generator,BlockPos p,BlockState actual){
        boolean copper=actual.equals(Blocks.RAW_COPPER_BLOCK.defaultBlockState());if(!copper&&!inner(actual))return false;
        try{
            if(chunk.getClass()!=ProtoChunk.class||chunk.getStatus()!=ChunkStatus.CARVERS||chunk.isUpgrading()||chunk.isOldNoiseGeneration()
                    ||!region.getCenter().equals(chunk.getPos())||!new ChunkPos(p).equals(chunk.getPos())||!stockNoise(region.getLevel(),generator)
                    ||actual.hasBlockEntity()||MarineFreshSettlement.hasBE(chunk,p))return false;
            if(copper){var noise=(NoiseBasedChunkGenerator)generator;
                return noise.generatorSettings().value().oreVeinsEnabled()
                    &&generator.getBaseColumn(p.getX(),p.getZ(),chunk,region.getLevel().getChunkSource().randomState()).getBlock(p.getY()).equals(actual);
            }
            return stockGeode(region.getLevel(),chunk,p)&&shell(chunk,p);
        }catch(RuntimeException unavailable){return false;}
    }
    /** Called only after the existing fresh captured authored-mask and
     * exact native section/owner/no-player guards, never after reload. */
    // Read-only exact native geode proof for a non-writing fresh footing bridge.
    static boolean bearingGeode(ServerLevel level,ChunkAccess chunk,BlockPos p,BlockState actual){return late(level,chunk,p,actual);}
    static boolean late(ServerLevel level,ChunkAccess chunk,BlockPos p,BlockState actual){
        if(!inner(actual))return false;
        try{
            return new ChunkPos(p).equals(chunk.getPos())&&!chunk.isUpgrading()&&!chunk.isOldNoiseGeneration()
                &&stockNoise(level,level.getChunkSource().getGenerator())&&!actual.hasBlockEntity()&&!MarineFreshSettlement.hasBE(chunk,p)
                &&stockGeode(level,chunk,p)&&shell(chunk,p);
        }catch(RuntimeException unavailable){return false;}
    }
}
