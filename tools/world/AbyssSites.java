package dev.riftstrata.world.abyss;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** Noise-and-placement preflight only: no world chunks, no JAR loading, no /place. */
public final class AbyssSites {
    private static final int SEA = 63;

    private static BlockState[] column(int d){
        var a = new BlockState[128];
        Arrays.fill(a, Blocks.STONE.defaultBlockState());
        Arrays.fill(a, SEA-d, SEA, Blocks.WATER.defaultBlockState());
        Arrays.fill(a, SEA, a.length, Blocks.AIR.defaultBlockState());
        return a;
    }
    private static void verify(int expected, BlockState[] a) {
        int observed = AbyssTrench.continuousWaterDepth(new NoiseColumn(0,a),SEA);
        if(observed!=expected)throw new AssertionError("Expected "+expected+" got "+observed);
    }
    private static void negativeAndBoundaryTests() {
        verify(0,column(0));   // land; caller rejects insufficient depth
        verify(17,column(17)); // shallow; caller rejects
        verify(18,column(18));
        verify(27,column(27));
        verify(39,column(39));
        verify(-1,column(40));
        var gap=column(30);gap[45]=Blocks.AIR.defaultBlockState();verify(-1,gap);
        var lava=column(30);lava[44]=Blocks.LAVA.defaultBlockState();verify(-1,lava);
        var cap=column(30);cap[SEA]=Blocks.STONE.defaultBlockState();verify(-1,cap);
        var deep=column(55);verify(-1,deep);
        System.out.println("PASS ten pinned production water-column cases, including dry land, shallows, open cave, lava, roof, and 40+ water blocks");
    }

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        negativeAndBoundaryTests();
        var lookup = VanillaRegistries.createLookup();
        var preset = lookup.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value();
        var overworld = preset.overworld().orElseThrow();
        var g = overworld.generator();
        var biomeSource = g.getBiomeSource();
        var dimension = overworld.type().value();
        var height = LevelHeightAccessor.create(dimension.minY(),dimension.height());
        var p = new RandomSpreadStructurePlacement(40,15,RandomSpreadType.LINEAR,23841063);
        var sets = lookup.lookupOrThrow(Registries.STRUCTURE_SET);
        var monument = sets.getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("minecraft","ocean_monuments")));
        var biomes = Set.of("deep_ocean","deep_cold_ocean","deep_lukewarm_ocean");
        var regions = new ArrayList<ChunkPos>();
        for (int rz=-10;rz<=10;rz++) for(int rx=-10;rx<=10;rx++) regions.add(new ChunkPos(rx,rz));
        regions.sort(Comparator.comparingInt(r->r.x*r.x+r.z*r.z));
        for(String s : args) {
            long seed=Long.parseLong(s);
            var random=RandomState.create(lookup.asGetterLookup(),NoiseGeneratorSettings.OVERWORLD,seed);
            var structures=g.createState(sets,random,seed);
            int count=0;
            for(var r: regions) {
                var chunk=p.getPotentialStructureChunk(seed,r.x*40,r.z*40);
                int sea=g.getSeaLevel(), x=chunk.getMiddleBlockX(), z=chunk.getMiddleBlockZ();
                var h=biomeSource.getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(sea-12),QuartPos.fromBlock(z),random.sampler());
                var k=h.unwrapKey().orElseThrow().location();
                if(!k.getNamespace().equals("minecraft")||!biomes.contains(k.getPath()))continue;
                if(structures.hasStructureChunkInRange(monument,chunk.x,chunk.z,7))continue;
                int lo=Integer.MAX_VALUE,hi=Integer.MIN_VALUE;
                boolean fits=true;
                for(int dx:new int[]{-15,0,15})for(int dz:new int[]{-14,0,14}){
                    int depth=AbyssTrench.continuousWaterDepth(g.getBaseColumn(x+dx,z+dz,height,random),sea);
                    if(depth<18||depth>39)fits=false;
                    lo=Math.min(lo,depth);hi=Math.max(hi,depth);
                }
                if(!fits)continue;
                int heightmapOnly=sea-g.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,height,random);
                System.out.printf("seed=%d chunk=%d,%d center=%d,%d biome=%s validatedColumnDepth=%d..%d standaloneFloorHeightmapDepth=%d%n",
                    seed,chunk.x,chunk.z,x,z,k,lo,hi,heightmapOnly);
                if(++count>=3)break;
            }
            if(count==0)System.out.println("No tested candidate for "+seed);
        }
    }
}
