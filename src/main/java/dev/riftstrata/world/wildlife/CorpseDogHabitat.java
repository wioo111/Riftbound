package dev.riftstrata.world.wildlife;
import dev.riftstrata.world.underground.CrimsonHunter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.entity.EntityTypeTest;
import java.util.ArrayList;
/** Ordinary dry-land nocturnal scavengers, plus the existing rare Crimson hunter association. */
final class CorpseDogHabitat {
 private static final TagKey<Biome> DRY_SURFACE=TagKey.create(Registries.BIOME,
        new ResourceLocation("riftstrata","corpse_dog_dry_surface"));
 private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> DRY_TERRACOTTA=
        TagKey.create(Registries.BLOCK,new ResourceLocation("minecraft","terracotta"));
 private static boolean drySurface(net.minecraft.server.level.ServerLevel level,BlockPos feet){
  if(!level.isNight()||!level.canSeeSky(feet)||!level.getBiome(feet).is(DRY_SURFACE))return false;
  var floor=level.getBlockState(feet.below());
  return level.getFluidState(feet).isEmpty()&&(floor.is(Blocks.RED_SAND)||floor.is(Blocks.SAND)
      ||floor.is(DRY_TERRACOTTA)||floor.is(Blocks.TERRACOTTA)||floor.is(Blocks.GRASS_BLOCK)
      ||floor.is(Blocks.COARSE_DIRT)||floor.is(Blocks.DIRT));
 }
 static boolean canSpawn(EntityType<CorpseDog> type,ServerLevelAccessor world,MobSpawnType reason,BlockPos feet,RandomSource random){
  if(reason!=MobSpawnType.NATURAL&&reason!=MobSpawnType.CHUNK_GENERATION)return true;
  if(reason==MobSpawnType.CHUNK_GENERATION)return false;
  var level=world.getLevel();
  if(!Level.OVERWORLD.equals(level.dimension())||!level.hasChunkAt(feet))return false;
  if(drySurface(level,feet))return Monster.checkMonsterSpawnRules(type,world,reason,feet,random);
  // Keep the old Crimson underground path and its exact one-hunter/one-dog bounds.
  if(feet.getY()>35||level.canSeeSky(feet)||!level.getBiome(feet).is(new ResourceLocation("riftstrata","crimson"))
     ||!Monster.checkMonsterSpawnRules(type,world,reason,feet,random))return false;
  var hunters=new ArrayList<CrimsonHunter>(1);
  level.getEntities(EntityTypeTest.forClass(CrimsonHunter.class),new AABB(feet).inflate(10,3,10),
        hunter->hunter.isAlive()&&hunter.distanceToSqr(feet.getX()+.5,feet.getY(),feet.getZ()+.5)<=100,hunters,1);
  if(hunters.isEmpty())return false;
  var dogs=new ArrayList<CorpseDog>(1);
  level.getEntities(EntityTypeTest.forClass(CorpseDog.class),new AABB(feet).inflate(15),CorpseDog::isAlive,dogs,1);
  return dogs.isEmpty();
 }
}
