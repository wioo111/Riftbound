package dev.riftstrata.world.landforms;

import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.*;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.tags.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** Read-only standard surface-noise screening, no server or chunk creation. Pre-decoration only. */
public final class SurfaceDetached61 {
 static <T> void tags(MultiPackResourceManager rm,Registry<T> reg,ResourceKey<? extends Registry<T>> key){
  var loader=new TagLoader<Holder<T>>(name->reg.getHolder(ResourceKey.create(key,name)),TagManager.getTagDir(key));
  Map<TagKey<T>,List<Holder<T>>> all=new HashMap<>();
  loader.loadAndBuild(rm).forEach((name,values)->all.put(TagKey.create(key,name),List.copyOf(values)));reg.bindTags(all);
 }
 static boolean floor(BlockState s,boolean rock){
  return (s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(BlockTags.DIRT)||(rock&&s.is(Blocks.GRAVEL)))&&s.getFluidState().isEmpty()&&s.isFaceSturdy(EmptyBlockGetter.INSTANCE,BlockPos.ZERO,Direction.UP);
 }
 static boolean host(NoiseBasedChunkGenerator g,RandomState n,int x,int y,int z,boolean rock){
   var h=g.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(y),QuartPos.fromBlock(z),n.sampler());
   return rock?(h.is(Biomes.WINDSWEPT_HILLS)||h.is(Biomes.WINDSWEPT_GRAVELLY_HILLS)||h.is(Biomes.WINDSWEPT_FOREST)):(h.is(Biomes.DARK_FOREST)||h.is(Biomes.OLD_GROWTH_SPRUCE_TAIGA));
 }
 public static void main(String[] a)throws Exception{
   if(a.length!=5)throw new IllegalArgumentException("seed centerChunkX centerChunkZ radius rock|grove");
   long seed=Long.parseLong(a[0]);int cx0=Integer.parseInt(a[1]),cz0=Integer.parseInt(a[2]),radius=Integer.parseInt(a[3]);boolean rock=a[4].equals("rock");
   if(radius<1||radius>16||(!rock&&!a[4].equals("grove")))throw new IllegalArgumentException("bounded");
   SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
   try(var rm=new MultiPackResourceManager(PackType.SERVER_DATA,List.of(ServerPacksSource.createVanillaPackSource()))){
     tags(rm,BuiltInRegistries.FLUID,Registries.FLUID);tags(rm,BuiltInRegistries.BLOCK,Registries.BLOCK);
     int count=0;for(var b:BuiltInRegistries.BLOCK)for(var state:b.getStateDefinition().getPossibleStates()){state.initCache();count++;}
     if(count!=24135)throw new AssertionError("vanilla block state cache "+count);
     var layers=RegistryLayer.createRegistryAccess();var data=RegistryDataLoader.load(rm,layers.getAccessForLoading(RegistryLayer.WORLDGEN),RegistryDataLoader.WORLDGEN_REGISTRIES);
     var access=layers.replaceFrom(RegistryLayer.WORLDGEN,data).compositeAccess();
     var br=access.registryOrThrow(Registries.BIOME);tags(rm,br,Registries.BIOME);
     var preset=WorldPresets.getNormalOverworld(access);var g=(NoiseBasedChunkGenerator)preset.generator();
     var n=RandomState.create(access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD).value(),access.lookupOrThrow(Registries.NOISE),seed);
     var h=LevelHeightAccessor.create(preset.type().value().minY(),preset.type().value().height());
     var random=new WorldgenRandom(new XoroshiroRandomSource(0));int rolls=0,hosts=0,ready=0,total=0;
     var hits=new ArrayList<String>();
     for(int cx=cx0-radius;cx<=cx0+radius;cx++)for(int cz=cz0-radius;cz<=cz0+radius;cz++){
       total++;long d=random.setDecorationSeed(seed,cx*16,cz*16);random.setFeatureSeed(d,rock?4:0,rock?4:5);
       if(random.nextFloat()>=(rock?1f/32:1f/20))continue;
       int lx=random.nextInt(16),lz=random.nextInt(16),x=cx*16+lx,z=cz*16+lz;
       if(rock?!FloatingRockPlan.fits(lx,lz):!GiantGrovePlan.fits(lx,lz))continue;rolls++;
       int y=g.getBaseHeight(x,z,Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,h,n);
       if(!host(g,n,x,y,z,rock))continue;hosts++;
       Map<Long,NoiseColumn> columns=new HashMap<>();
       java.util.function.BiFunction<Integer,Integer,NoiseColumn> col=(px,pz)->columns.computeIfAbsent(ChunkPos.asLong(px,pz),ignored->g.getBaseColumn(px,pz,h,n));
       int preferred=rock?0:random.nextInt(4);
       if(rock){
         if(y<=g.getSeaLevel()||!floor(col.apply(x,z).getBlock(y-1),true))continue;
         if(FloatingRockPlan.ready(c->col.apply(x+c.x(),z+c.z()).getBlock(y+c.y()).isAir(),c->host(g,n,x+c.x(),y+c.y(),z+c.z(),true),c->true)){
           ready++;hits.add(seed+" rock chunk="+cx+","+cz+" origin="+x+","+y+","+z+" PRE_DECORATION_ONLY");
         }
       }else{
         var found=GiantGrovePlan.firstCenter(lx,lz,off->{
           int a1=x+off.x(),b1=z+off.z(),q=g.getBaseHeight(a1,b1,Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,h,n);
           if(!host(g,n,a1,q,b1,false))return null;
           int t=GiantGrovePlan.firstReady(preferred,turn->GiantGrovePlan.ready(turn,c->col.apply(a1+c.x(),b1+c.z()).getBlock(q+c.y()).isAir(),c->floor(col.apply(a1+c.x(),b1+c.z()).getBlock(q+c.y()),false),c->host(g,n,a1+c.x(),q+c.y(),b1+c.z(),false),c->true));
           return t<0?null:new int[]{a1,q,b1,t};
         });
         if(found!=null){ready++;hits.add(seed+" grove chunk="+cx+","+cz+" origin="+found[0]+","+found[1]+","+found[2]+" rot="+found[3]+" PRE_DECORATION_ONLY");}
       }
     }
     System.out.println("SURFACE61_DETACHED seed="+seed+" kind="+a[4]+" slots="+total+" eligible="+rolls+" host="+hosts+" ready="+ready+" noStructureCarverOrVegetationProof=true");
     hits.stream().limit(3).forEach(System.out::println);
   }
 }
}
