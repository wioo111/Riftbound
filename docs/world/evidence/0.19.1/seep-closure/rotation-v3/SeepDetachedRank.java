package dev.riftstrata.world.landforms;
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


public final class SeepDetachedRank {
public static void main(String[] a) throws Exception {
 long seed=Long.parseLong(a[0]);int cx0=Integer.parseInt(a[1]),cz0=Integer.parseInt(a[2]),radius=Integer.parseInt(a[3]),index=Integer.parseInt(a[4]);
 if(radius<1||radius>55||index<0||index>12)throw new IllegalArgumentException();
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
            var biomes=new BiomeManager((x,y,z)->g.getBiomeSource().getNoiseBiome(x,y,z,noise.sampler()),BiomeManager.obfuscateSeed(seed));
            var rnd=new WorldgenRandom(new XoroshiroRandomSource(0));

 int eligible=0, heights=0, biome=0, complete=0;
 for(int cx=cx0-radius;cx<=cx0+radius;cx++)for(int cz=cz0-radius;cz<=cz0+radius;cz++){
  int bx=cx*16,bz=cz*16;
  long decoration=rnd.setDecorationSeed(seed,bx,bz);
  rnd.setFeatureSeed(decoration,index,GenerationStep.Decoration.RAW_GENERATION.ordinal());
  float roll=rnd.nextFloat();if(roll>=1f/12)continue;
  int x=bx+rnd.nextInt(16),z=bz+rnd.nextInt(16);
  if(!MineralSeepPlan.contained(x,z,cx,cz))continue;
  eligible++;
  int y=g.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,terrain,noise);
  if(y<18||y>46)continue;heights++;
  if(!deep(g.getBiomeSource().getNoiseBiome(x>>2,y>>2,z>>2,noise.sampler())))continue;biome++;
  int turn=rnd.nextInt(4);
  if(!MineralSeepPlan.approachesContained(x,z,cx,cz,turn))continue;
  var cols=new HashMap<Long,NoiseColumn>();
  java.util.function.Function<MineralSeepPlan.Cell,BlockState> state=p->cols.computeIfAbsent(ChunkPos.asLong(x+p.x(),z+p.z()),key->g.getBaseColumn(x+p.x(),z+p.z(),terrain,noise)).getBlock(y+p.y());
  MineralSeepPlan.Test host=p->deep(g.getBiomeSource().getNoiseBiome((x+p.x())>>2,(y+p.y())>>2,(z+p.z())>>2,noise.sampler()));
  if(!MineralSeepPlan.ready(turn,p->{var st=state.apply(p);return st.is(Blocks.WATER)&&st.getFluidState().is(net.minecraft.world.level.material.Fluids.WATER)&&st.getFluidState().isSource();},p->{
   var st=state.apply(p);var q=new BlockPos(x+p.x(),y+p.y(),z+p.z());
   if(!(st.is(Blocks.STONE)||st.is(Blocks.DEEPSLATE)||st.is(Blocks.ANDESITE)||st.is(Blocks.CLAY)||st.is(Blocks.SAND)||st.is(Blocks.GRAVEL)))return false;
   if(!st.getFluidState().isEmpty()||!st.isFaceSturdy(EmptyBlockGetter.INSTANCE,q,Direction.UP))return false;
   if(st.is(Blocks.SAND)||st.is(Blocks.GRAVEL)){var lo=state.apply(new MineralSeepPlan.Cell(p.x(),p.y()-1,p.z()));return lo.getFluidState().isEmpty()&&lo.isFaceSturdy(EmptyBlockGetter.INSTANCE,q.below(),Direction.UP);}
   return true;
  },host,p->true))continue;
  complete++;
  if(complete<=12)System.out.printf("SEEP_NOISE_LEAD seed=%d chunk=%d,%d origin=%d,%d,%d rot=%d roll=%.10f PRE_CARVER_NOT_GENERATED%n",seed,cx,cz,x,y,z,turn,roll);
 }
 System.out.printf("SEEP_NOISE_END seed=%d index=%d centers=%d eligible=%d height=%d biome=%d ready=%d%n",seed,index,(2*radius+1)*(2*radius+1),eligible,heights,biome,complete);
}}
static boolean deep(Holder<Biome> h){return h.is(Biomes.DEEP_OCEAN)||h.is(Biomes.DEEP_COLD_OCEAN)||h.is(Biomes.DEEP_LUKEWARM_OCEAN);}
}

