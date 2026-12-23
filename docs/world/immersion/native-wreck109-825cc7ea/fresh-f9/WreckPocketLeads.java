import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.*;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.resources.*;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.tags.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.material.Fluid;

/** Finite detached read-only vanilla noise preflight. No world/chunk creation, no structure placement. */
public class WreckPocketLeads {
 static final long[][] ROWS={
  {2029,-18,-17},{735,6,-25},{2029,9,-34},{-50119,19,-73},{-50119,98,-79},
  {12001,47,22},{2029,9,-67},{2029,-68,-26},{12001,90,-77},{12001,-61,22},
  {948123,-233,-80},{-50119,131,-199},{12001,-77,-97},{948123,-227,60},{2029,93,80}};
 static int depth(NoiseColumn col,int sea){
  if(!col.getBlock(sea).isAir())return -1;
  for(int d=0;d<=39;d++){var s=col.getBlock(sea-1-d);
   if(!s.is(Blocks.WATER))return !s.isAir()&&!(s.getBlock() instanceof LiquidBlock)&&s.getFluidState().isEmpty()?d:-1;}
  return -1;
 }
 static boolean band(NoiseColumn col,int low,int hi){for(int y=low;y<=hi;y++)if(!col.getBlock(y).is(Blocks.WATER))return false;return true;}
 public static void main(String[] args)throws Exception{
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  try(var rm=new MultiPackResourceManager(PackType.SERVER_DATA,List.of(ServerPacksSource.createVanillaPackSource()))){
   var flu=BuiltInRegistries.FLUID;
   var loader=new TagLoader<Holder<Fluid>>(id->flu.getHolder(ResourceKey.create(Registries.FLUID,id)),TagManager.getTagDir(Registries.FLUID));
   Map<TagKey<Fluid>,List<Holder<Fluid>>> ft=new HashMap<>();loader.loadAndBuild(rm).forEach((k,l)->ft.put(TagKey.create(Registries.FLUID,k),List.copyOf(l)));flu.bindTags(ft);
   for(var block:BuiltInRegistries.BLOCK)for(var state:block.getStateDefinition().getPossibleStates())state.initCache();
   if(!Blocks.WATER.defaultBlockState().getFluidState().is(FluidTags.WATER)||!Blocks.STONE.defaultBlockState().getFluidState().isEmpty())throw new IllegalStateException("fluid cache");
   var layer=RegistryLayer.createRegistryAccess();var registry=RegistryDataLoader.load(rm,layer.getAccessForLoading(RegistryLayer.WORLDGEN),RegistryDataLoader.WORLDGEN_REGISTRIES);
   var access=layer.replaceFrom(RegistryLayer.WORLDGEN,registry).compositeAccess();
   var preset=WorldPresets.getNormalOverworld(access);var g=(NoiseBasedChunkGenerator)preset.generator();
   var span=LevelHeightAccessor.create(preset.type().value().minY(),preset.type().value().height());int sea=g.getSeaLevel();
   var sets=access.lookupOrThrow(Registries.STRUCTURE_SET);
   var mon=sets.getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("minecraft","ocean_monuments")));
   var spread=new RandomSpreadStructurePlacement(40,15,RandomSpreadType.LINEAR,23841063);
   int passing=0;
   for(long[] a:ROWS){
    long seed=a[0];int cx=(int)a[1],cz=(int)a[2];ChunkPos pos=new ChunkPos(cx,cz);
    if(!spread.getPotentialStructureChunk(seed,cx,cz).equals(pos))throw new IllegalStateException("not true native placement "+pos);
    var pool=new WorldgenRandom(new LegacyRandomSource(0L));pool.setLargeFeatureSeed(seed,cx,cz);int poolRoll=pool.nextInt(3);
    int pocket=RandomSource.create(seed^pos.toLong()^0x575245434bL).nextInt(4);
    if(pocket!=0||poolRoll>=2){System.out.printf("WRECK_LEAD_REJECT nativeRNG seed=%d chunk=%d,%d pocket=%d pool=%d%n",seed,cx,cz,pocket,poolRoll);continue;}
    var noise=RandomState.create(access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD).value(),access.lookupOrThrow(Registries.NOISE),seed);
    int x=pos.getMiddleBlockX(),z=pos.getMiddleBlockZ(),ax=x-15,az=z-14;
    var b=g.getBiomeSource().getNoiseBiome(x>>2,(sea-12)>>2,z>>2,noise.sampler()).unwrapKey().orElseThrow().location().toString();
    if(!Set.of("minecraft:deep_ocean","minecraft:deep_cold_ocean","minecraft:deep_lukewarm_ocean").contains(b)){System.out.printf("WRECK_LEAD_REJECT seed=%d chunk=%d,%d biome=%s%n",seed,cx,cz,b);continue;}
    var state=g.createState(sets,noise,seed);boolean exclusion=state.hasStructureChunkInRange(mon,cx,cz,7);
    if(exclusion){System.out.printf("WRECK_LEAD_REJECT seed=%d chunk=%d,%d ocean_monument_placement_exclusion=true%n",seed,cx,cz);continue;}
    boolean valid=true;var depths=new ArrayList<Integer>();
    for(int dx:new int[]{-15,0,15})for(int dz:new int[]{-14,0,14}){int d=depth(g.getBaseColumn(x+dx,z+dz,span,noise),sea);depths.add(d);if(d<18||d>39)valid=false;}
    if(!valid){System.out.printf("WRECK_LEAD_REJECT seed=%d chunk=%d,%d depths=%s%n",seed,cx,cz,depths);continue;}
    int legal=0;
    for(int dx=9;dx<=17;dx++)for(int dz=0;dz<=3;dz++)if(band(g.getBaseColumn(ax+dx,az+dz,span,noise),sea-48+24,sea-48+29))legal++;
    for(int dx:new int[]{12,15})for(int dz=4;dz<=6;dz++)if(band(g.getBaseColumn(ax+dx,az+dz,span,noise),sea-48+27,sea-48+28))legal++;
    System.out.printf("WRECK_LEAD_%s seed=%d chunk=%d,%d anchor=%d,%d,%d biome=%s depth=%s stockPoolRoll=%d pocketRoll=%d waterColumns=%d/42 NO_GENERATION%n",legal==42?"PASS":"REJECT",seed,cx,cz,ax,sea-48,az,b,depths,poolRoll,pocket,legal);
    if(legal==42)passing++;
   }
   System.out.println("WRECK_LEAD_END finite="+ROWS.length+" passes="+passing+" noChunks=true noWorldWrites=true");
  }
 }
}
