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
public class WyrmSites {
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
  var sets=look.lookupOrThrow(Registries.STRUCTURE_SET);
  var monument=sets.getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("minecraft","ocean_monuments")));
  var placement=(RandomSpreadStructurePlacement)monument.value().placement();
  var structure=monument.value().structures().get(0).structure().value();
  for(String arg:args){
   long seed=Long.parseLong(arg);var r=RandomState.create(look.asGetterLookup(),NoiseGeneratorSettings.OVERWORLD,seed);
   var state=gen.createState(sets,r,seed);
   boolean f=false,m=false;
   for(int d=0;d<=120&&!f;d++)for(int a=-d;a<=d&&!f;a++)for(int b=-d;b<=d&&!f;b++){
       if(Math.max(Math.abs(a),Math.abs(b))!=d)continue;int x=a*64+8,z=b*64+8;
       if(!biome(r,x,48,z).equals("minecraft:deep_frozen_ocean"))continue;
       if(!pocket(r,x,48,z))continue;
       if(!biome(r,x+4,48,z+4).equals("minecraft:deep_frozen_ocean")||!biome(r,x-4,48,z-4).equals("minecraft:deep_frozen_ocean"))continue;
       System.out.printf("ICE seed=%d x=%d y=48 z=%d chunk=%s biome=%s pocket=25x7-noise-only%n",seed,x,z,new ChunkPos(new BlockPos(x,48,z)),biome(r,x,48,z));f=true;
   }
   for(int d=0;d<=9&&!m;d++)for(int a=-d;a<=d&&!m;a++)for(int b=-d;b<=d&&!m;b++){
       if(Math.max(Math.abs(a),Math.abs(b))!=d)continue;
       var where=placement.getPotentialStructureChunk(seed,a*placement.spacing(),b*placement.spacing());
       if(!placement.isStructureChunk(state,where.x,where.z))continue;
       int x=where.getMiddleBlockX(),z=where.getMiddleBlockZ();
       if(!biome(r,x,48,z).contains("deep_"))continue;
       var start=structure.generate(RegistryAccess.EMPTY,gen,gen.getBiomeSource(),r,null,seed,where,0,span,structure.biomes()::contains);
       if(!start.isValid())continue;
       var box=start.getBoundingBox();
       for(var mark:java.util.List.of(new BlockPos(box.minX()-10,48,(box.minZ()+box.maxZ())/2),new BlockPos(box.maxX()+10,48,(box.minZ()+box.maxZ())/2),new BlockPos((box.minX()+box.maxX())/2,48,box.minZ()-10),new BlockPos((box.minX()+box.maxX())/2,48,box.maxZ()+10))){
          if(!pocket(r,mark.getX(),48,mark.getZ()))continue;
          System.out.printf("MONUMENT seed=%d origin_chunk=%s detached_bb=%s testWater=%s biome=%s%n",seed,where,box,mark,biome(r,mark.getX(),48,mark.getZ()));m=true;break;
       }
   }
   if(!f)System.out.printf("ICE no bounded candidate seed=%d%n",seed);
   if(!m)System.out.printf("MONUMENT no bounded candidate seed=%d%n",seed);
  }
 }
}
