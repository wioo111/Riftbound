import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
public final class SeepPlantCollision{
 public static void main(String[] a){
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  int total=0;
  for(var b:BuiltInRegistries.BLOCK)for(var s:b.getStateDefinition().getPossibleStates()){s.initCache();total++;}
  int check=0;
  for(var b:new net.minecraft.world.level.block.Block[]{Blocks.SEAGRASS,Blocks.TALL_SEAGRASS,Blocks.KELP_PLANT,Blocks.KELP}){
   for(var s:b.getStateDefinition().getPossibleStates()){
    var f=s.getFluidState();
    if(!f.is(Fluids.WATER)||!f.isSource()||!s.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO,CollisionContext.empty()).isEmpty())throw new AssertionError(s+" "+f);
    check++;
   }
  }
  System.out.println("SEEP_WET_NONCOLLIDING_PASS vanillaStates="+total+" aquaticStates="+check);
 }
}
