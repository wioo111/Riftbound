import net.minecraft.SharedConstants;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
public class WyrmMonumentTagged {
 static net.minecraft.world.level.chunk.ChunkGenerator gen;static LevelHeightAccessor span;
 static net.minecraft.core.HolderLookup.Provider look;static int sea;
 static String biome(RandomState r,int x,int y,int z){return gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(y),QuartPos.fromBlock(z),r.sampler()).unwrapKey().orElseThrow().location().toString();}
 static boolean water(RandomState r,int x,int y,int z){
  var col=gen.getBaseColumn(x,z,span,r);
  for(int i=y-2;i<=y+4;i++)if(!col.getBlock(i).is(Blocks.WATER))return false;
  return true;
 }
 static boolean pocket(RandomState r,int x,int y,int z){
  for(int dx=-4;dx<=4;dx+=2)for(int dz=-4;dz<=4;dz+=2)if(!water(r,x+dx,y,z+dz))return false;
  return true;
 }
 public static void main(String[] args){
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  look=VanillaRegistries.createLookup();var over=look.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value().overworld().orElseThrow();
  gen=over.generator();var type=over.type().value();span=LevelHeightAccessor.create(type.minY(),type.height());sea=gen.getSeaLevel();
  var ocean=java.util.Set.of("minecraft:cold_ocean","minecraft:deep_cold_ocean","minecraft:deep_frozen_ocean","minecraft:deep_lukewarm_ocean","minecraft:deep_ocean","minecraft:frozen_ocean","minecraft:frozen_river","minecraft:lukewarm_ocean","minecraft:ocean","minecraft:river","minecraft:warm_ocean");
  var host=java.util.Set.of("minecraft:deep_cold_ocean","minecraft:deep_frozen_ocean","minecraft:deep_lukewarm_ocean","minecraft:deep_ocean");
  var required=net.minecraft.tags.BiomeTags.REQUIRED_OCEAN_MONUMENT_SURROUNDING;
  var allowed=net.minecraft.tags.TagKey.create(Registries.BIOME,new ResourceLocation("minecraft","has_structure/ocean_monument"));
  look.lookupOrThrow(Registries.BIOME).listElements().forEach(b->{
    var id=b.key().location().toString();
    var tags=new java.util.ArrayList<>(b.tags().toList());
    if(ocean.contains(id)) tags.add(required);
    if(host.contains(id)) tags.add(allowed);
    b.bindTags(tags);
  });
  var sets=look.lookupOrThrow(Registries.STRUCTURE_SET);
  var monument=sets.getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("minecraft","ocean_monuments")));
  var placement=(RandomSpreadStructurePlacement)monument.value().placement();
  var structure=monument.value().structures().get(0).structure().value();
  for(String arg:args){
   long seed=Long.parseLong(arg);var r=RandomState.create(look.asGetterLookup(),NoiseGeneratorSettings.OVERWORLD,seed);
   var state=gen.createState(sets,r,seed);
   boolean f=false,m=false;
   int attempts=0,valid=0;
   for(int d=0;d<=32&&!m&&attempts<180;d++)for(int a=-d;a<=d&&!m;a++)for(int b=-d;b<=d&&!m;b++){
       if(Math.max(Math.abs(a),Math.abs(b))!=d)continue;
       var where=placement.getPotentialStructureChunk(seed,a*placement.spacing(),b*placement.spacing());
       if(!placement.isStructureChunk(state,where.x,where.z))continue;
       int x=where.getMiddleBlockX(),z=where.getMiddleBlockZ();
       String candidateBiome=biome(r,x,48,z);
       if(!candidateBiome.contains("ocean"))continue;
       attempts++;
       var start=structure.generate(RegistryAccess.EMPTY,gen,gen.getBiomeSource(),r,null,seed,where,0,span,structure.biomes()::contains);
       if(!start.isValid())continue;
       valid++;
       var box=start.getBoundingBox();
       for(var mark:java.util.List.of(new BlockPos(box.minX()-10,48,(box.minZ()+box.maxZ())/2),new BlockPos(box.maxX()+10,48,(box.minZ()+box.maxZ())/2),new BlockPos((box.minX()+box.maxX())/2,48,box.minZ()-10),new BlockPos((box.minX()+box.maxX())/2,48,box.maxZ()+10))){
          if(!pocket(r,mark.getX(),48,mark.getZ()))continue;
          System.out.printf("MONUMENT seed=%d origin_chunk=%s detached_bb=%s testWater=%s biome=%s%n",seed,where,box,mark,biome(r,mark.getX(),48,mark.getZ()));m=true;break;
       }
   }
   
   if(!m)System.out.printf("MONUMENT bounded seed=%d attempted=%d detachedNativeValid=%d pocketNone%n",seed,attempts,valid);
  }
 }
}
