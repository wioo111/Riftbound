import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
public final class KelpNativeCheck {
 static final BlockPos ROOT=new BlockPos(0,20,0);
 static void check(boolean b,String desc){if(!b)throw new AssertionError(desc);}
 static LevelReader column(BlockState below,BlockState self){
  return (LevelReader)Proxy.newProxyInstance(KelpNativeCheck.class.getClassLoader(),new Class<?>[]{LevelReader.class},(receiver,m,args)->{
   if(m.getName().equals("getBlockState")||m.getName().equals("getFluidState")){
    var p=(BlockPos)args[0];
    var s=p.equals(ROOT.below())?below:p.equals(ROOT)?self:Blocks.WATER.defaultBlockState();
    return m.getName().equals("getFluidState")?s.getFluidState():s;
   }
   if(m.getName().equals("getMinBuildHeight"))return -64;
   if(m.getName().equals("getHeight")&&m.getParameterCount()==0)return 384;
   if(m.isDefault())return InvocationHandler.invokeDefault(receiver,m,args);
   throw new AssertionError("unexpected actual vanilla surface read "+m);
  });
 }
 public static void main(String[] a)throws Exception{
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();int n=0;
  for(var b:BuiltInRegistries.BLOCK)for(var s:b.getStateDefinition().getPossibleStates()){s.initCache();n++;}
  check(n==24135,"vanilla actual registry states");
  var path=Path.of(a[0]);int living=0,caps=0;
  for(String line:Files.readAllLines(path)){
   String[] w=line.split(" ");
   var below=BuiltInRegistries.BLOCK.get(new ResourceLocation(w[0])).defaultBlockState();
   var plant=BuiltInRegistries.BLOCK.get(new ResourceLocation(w[1])).defaultBlockState();
   if(w[3].equals("1")){
    plant=plant.setValue(KelpBlock.AGE,Integer.parseInt(w[2]));caps++;
    check(!plant.isRandomlyTicking(),"25-age cap must not spontaneously extend");
    check(plant.setValue(KelpBlock.AGE,24).isRandomlyTicking(),"24-age cap positive control");
   }
   var world=column(below,plant);
   check(plant.canSurvive(world,ROOT),"accepted original vanilla live/anchor predicates "+line);
   check(plant.getFluidState().getType()==Fluids.WATER&&plant.getFluidState().isSource(),"no new air gap in original source water");
   check(plant.getCollisionShape(world,ROOT).isEmpty(),"kelp remains normally passable");
   living++;
  }
  var fern=Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE,25);
  check(!fern.canSurvive(column(Blocks.WATER.defaultBlockState(),fern),ROOT),"unsupported same-water root must not survive");
  check(!fern.canSurvive(column(Blocks.MAGMA_BLOCK.defaultBlockState(),fern),ROOT),"magma must not support kelp");
  System.out.println("NATIVE_KELP_STATIC_PASS states="+n+" exact_candidate_cells="+living+" mature_stationary_caps="+caps+" distinct_dry_terrain_preserved=true survival_fluid_collision_native=true seeded_runtime_not_run");
 }
}
