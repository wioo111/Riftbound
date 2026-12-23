import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
public class ColdMaskReflection {
 private static <T extends Comparable<T>> BlockState attr(BlockState s,Property<T> p,String raw){
  return s.setValue(p,p.getValue(raw).orElseThrow());
 }
 public static void main(String[] a)throws Exception{
  SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
  List<Holder<Block>> tags=new ArrayList<>();
  for(var block:List.of(Blocks.STONE,Blocks.GRANITE,Blocks.DIORITE,Blocks.ANDESITE,Blocks.TUFF,Blocks.DEEPSLATE))
   tags.add(block.builtInRegistryHolder());
  BuiltInRegistries.BLOCK.bindTags(Map.of(BlockTags.BASE_STONE_OVERWORLD,tags));
  Map<BlockPos,BlockState> sample=new HashMap<>();
  for(String line:Files.readAllLines(Path.of(a[0]))){
   var col=line.split("\t",-1);
   var id=new ResourceLocation(col[3]);
   if(!BuiltInRegistries.BLOCK.containsKey(id))throw new AssertionError(id);
   var b=BuiltInRegistries.BLOCK.get(id);
   var s=b.defaultBlockState();
   if(!col[4].isEmpty())for(var x:col[4].split(";")){
    var fields=x.split("=",2);
    s=attr(s,b.getStateDefinition().getProperty(fields[0]),fields[1]);
   }
   sample.put(new BlockPos(Integer.parseInt(col[0]),Integer.parseInt(col[1]),Integer.parseInt(col[2])),s);
  }
  if(sample.size()!=1274)throw new AssertionError(sample.size());
  var w=(WorldGenLevel)Proxy.newProxyInstance(ColdMaskReflection.class.getClassLoader(),new Class<?>[]{WorldGenLevel.class},
    (p,m,v)->{
     if(m.getName().equals("getBlockState"))return Objects.requireNonNull(sample.get((BlockPos)v[0]),"out of mask "+v[0]);
     throw new UnsupportedOperationException(m.getName());
    });
  var type=Class.forName("dev.riftstrata.world.landforms.CaveLandform");
  var ctor=type.getDeclaredConstructor(boolean.class);ctor.setAccessible(true);
  boolean current=a[1].equals("old");
  var method=type.getDeclaredMethod(current?"maskFits":"maskFit",WorldGenLevel.class,BlockPos.class,int.class);
  method.setAccessible(true);
  var base=new BlockPos(-80,-28,416);
  var gap=new BlockPos(-76,-24,423);
  var gap2=new BlockPos(-71,-24,423);
  var initial=method.invoke(ctor.newInstance(false),w,base,3);
  if(current){
   if(!initial.equals(Boolean.FALSE))throw new AssertionError("historical accepted "+initial);
   System.out.println("EXACT_OLD_ROCK_GUARD_COLD_REJECT "+initial);return;
  }
  if(!initial.equals(2))throw new AssertionError("new fallback rejected "+initial);
  if(!method.invoke(ctor.newInstance(true),w,base,3).equals(0))throw new AssertionError("lake light must still require rock");
  var preserved1=sample.put(gap,Blocks.WATER.defaultBlockState());
  if(!method.invoke(ctor.newInstance(false),w,base,3).equals(0))throw new AssertionError("water");
  sample.put(gap,Blocks.OBSIDIAN.defaultBlockState());
  if(!method.invoke(ctor.newInstance(false),w,base,3).equals(0))throw new AssertionError("non-rock");
  sample.put(gap,Blocks.DEEPSLATE.defaultBlockState());
  sample.put(gap2,Blocks.DEEPSLATE.defaultBlockState());
  if(!method.invoke(ctor.newInstance(false),w,base,3).equals(1))throw new AssertionError("legacy precedence");
  sample.put(gap,preserved1);
  System.out.println("EXACT_NEW_MASK_COLD_FALLBACK_ONLY "+initial+" lake/water/non-rock rejected; legacy-rock gives original priority");
 }
}
