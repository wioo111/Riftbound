package dev.riftstrata.world.wildlife;
import dev.riftstrata.world.underground.CrimsonHunter;
import net.minecraft.core.BlockPos;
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
/** An additional rare native scavenger near an actual hunter in the existing crimson habitat. */
final class CorpseDogHabitat {
 static boolean canSpawn(EntityType<CorpseDog> type,ServerLevelAccessor world,MobSpawnType reason,BlockPos feet,RandomSource random){
  if(reason!=MobSpawnType.NATURAL&&reason!=MobSpawnType.CHUNK_GENERATION)return true;
  if(reason==MobSpawnType.CHUNK_GENERATION)return false;
  var level=world.getLevel();
  if(!Level.OVERWORLD.equals(level.dimension())||feet.getY()>35||!level.hasChunkAt(feet)
     ||level.canSeeSky(feet)||!level.getBiome(feet).is(new ResourceLocation("riftstrata","crimson"))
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
