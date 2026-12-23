package privateqa.crimson;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.*;
import net.minecraft.server.*;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.*;
import net.minecraft.server.packs.resources.*;
import net.minecraft.tags.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluid;


public final class CrimsonPlannerProbe {
public static void main(String[] a) throws Exception {
 long seed=Long.parseLong(a[0]);
 if(seed!=12001&&seed!=-50119)throw new IllegalArgumentException();
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
        try(var rm=new MultiPackResourceManager(PackType.SERVER_DATA,List.of(ServerPacksSource.createVanillaPackSource()))) {
            var flu=BuiltInRegistries.FLUID;
            var tl=new TagLoader<Holder<Fluid>>(id->flu.getHolder(ResourceKey.create(Registries.FLUID,id)),TagManager.getTagDir(Registries.FLUID));
            Map<TagKey<Fluid>,List<Holder<Fluid>>> ft=new HashMap<>();
            tl.loadAndBuild(rm).forEach((k,l)->ft.put(TagKey.create(Registries.FLUID,k),List.copyOf(l)));
            flu.bindTags(ft);
            int stock=0;
            for(var block:BuiltInRegistries.BLOCK)for(var state:block.getStateDefinition().getPossibleStates()) {
                state.initCache();stock++;
            }
            if(stock!=24135||ft.getOrDefault(FluidTags.WATER,List.of()).size()!=2
                    ||ft.getOrDefault(FluidTags.LAVA,List.of()).size()!=2
                    ||!net.minecraft.world.level.material.Fluids.WATER.defaultFluidState().is(FluidTags.WATER)
                    ||!net.minecraft.world.level.material.Fluids.FLOWING_WATER.defaultFluidState().is(FluidTags.WATER)
                    ||!Blocks.LAVA.defaultBlockState().getFluidState().is(FluidTags.LAVA))
                throw new IllegalStateException("invalid actual static registry tags/cache: "+stock);
            System.out.printf("GLACIER_NATIVE_STATE_CACHE count=%d source=%s lava=%s stone=%s%n",stock,
                    Blocks.WATER.defaultBlockState().getFluidState(),
                    Blocks.LAVA.defaultBlockState().getFluidState(),
                    Blocks.STONE.defaultBlockState().getFluidState());
            if(!Blocks.WATER.defaultBlockState().getFluidState().is(FluidTags.WATER)
              ||Blocks.LAVA.defaultBlockState().getFluidState().is(FluidTags.WATER)
              ||!Blocks.STONE.defaultBlockState().getFluidState().isEmpty())throw new IllegalStateException("invalid native fluid cache");
            var layer=RegistryLayer.createRegistryAccess();
            var w=RegistryDataLoader.load(rm,layer.getAccessForLoading(RegistryLayer.WORLDGEN),RegistryDataLoader.WORLDGEN_REGISTRIES);
            var access=layer.replaceFrom(RegistryLayer.WORLDGEN,w).compositeAccess();
            var preset=WorldPresets.getNormalOverworld(access);
            var g=(NoiseBasedChunkGenerator)preset.generator();
            var noise=RandomState.create(access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD).value(),
                access.lookupOrThrow(Registries.NOISE),seed);
            var terrain=LevelHeightAccessor.create(preset.type().value().minY(),preset.type().value().height());

            if(seed==12001){
              inspect(g,terrain,noise,-526,75,44,-1);
              inspect(g,terrain,noise,-532,75,23, 1);
            }else{
              inspect(g,terrain,noise,-210,73,-492, 1);
              inspect(g,terrain,noise,-204,73,-471,-1);
            }
        }
    }
    private static BlockState at(NoiseBasedChunkGenerator g,LevelHeightAccessor t,RandomState n,int x,int y,int z){
        return g.getBaseColumn(x,z,t,n).getBlock(y);
    }
    private static boolean dryGround(BlockState s){
        return s.getFluidState().isEmpty()&&(s.is(Blocks.STONE)||s.is(Blocks.DEEPSLATE)||
            s.is(Blocks.ANDESITE)||s.is(Blocks.DIORITE)||s.is(Blocks.GRANITE)||s.is(Blocks.TUFF)||
            s.is(Blocks.DIRT)||s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.COARSE_DIRT)||
            s.is(Blocks.TERRACOTTA)||s.is(Blocks.RED_TERRACOTTA)||s.is(Blocks.ORANGE_TERRACOTTA)||
            s.is(Blocks.YELLOW_TERRACOTTA)||s.is(Blocks.WHITE_TERRACOTTA)||s.is(Blocks.BROWN_TERRACOTTA)||
            s.is(Blocks.LIGHT_GRAY_TERRACOTTA));
    }
    private static void inspect(NoiseBasedChunkGenerator g,LevelHeightAccessor t,RandomState n,int x,int join,int z,int front){
        var bad=new java.util.ArrayList<String>();
        int grade=g.getBaseHeight(x,z+2*front,Heightmap.Types.WORLD_SURFACE_WG,t,n)-1;
        int rise=grade-join+1;
        if(rise<1||rise>8)bad.add("rise="+rise);
        boolean buried=false;
        for(int y=join;y<=grade;y++)buried|=dryGround(at(g,t,n,x,y,z));
        if(!buried)bad.add("no pre-decoration solid cap");
        for(int i=2;i<=3;i++){
            int zz=z+front*i;
            int step=g.getBaseHeight(x,zz,Heightmap.Types.WORLD_SURFACE_WG,t,n)-1;
            if(Math.abs(step-grade)>1)bad.add("apron step="+step+" z="+zz);
            if(!dryGround(at(g,t,n,x,step,zz)))bad.add("apron floor "+x+","+step+","+zz);
            for(int y=step+1;y<=Math.max(step,grade)+3;y++)if(!at(g,t,n,x,y,zz).isAir())bad.add("apron head "+x+","+y+","+zz);
        }
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            var col=g.getBaseColumn(x+dx,z+dz,t,n);
            for(int y=join;y<=grade+2;y++)if(!col.getBlock(y).isAir()&&!dryGround(col.getBlock(y)))
                bad.add("uncuttable "+(x+dx)+","+y+","+(z+dz)+" "+col.getBlock(y));
            for(int y=grade+2;y<=grade+3;y++)if(!col.getBlock(y).isAir())
                bad.add("top ring "+(x+dx)+","+y+","+(z+dz)+" "+col.getBlock(y));
        }
        System.out.println("CRIMSON_PLAN_NO_DECOR x="+x+" z="+z+" join="+join+" grade="+grade+" rejects="+bad);
    }
}
