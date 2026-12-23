package dev.riftstrata.world.landforms;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
@Mod.EventBusSubscriber(modid="riftstrata")
public final class FanNativeIndex {
 private static final boolean ON=Boolean.getBoolean("qa.fan.natural");
 private static final int[][] BOX={{7,23,13,29},{-10,23,-4,29}};
 @SubscribeEvent public static void started(ServerStartedEvent e) {
  if(!ON)return;
  try {
   var l=e.getServer().overworld();
   var g=l.getChunkSource().getGenerator();
   var r=l.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
   var feature=r.get(new ResourceLocation("riftstrata","crystal_cavern"));
   var f=ObfuscationReflectionHelper.findField(ChunkGenerator.class,"f_223020_");
   var list=(List<?>)((Supplier<?>)f.get(g)).get();
   int step=GenerationStep.Decoration.UNDERGROUND_DECORATION.ordinal();
   var data=(FeatureSorter.StepFeatureData)list.get(step);
   int idx=data.indexMapping().applyAsInt(feature);
   if(idx<0||idx>=data.features().size()||data.features().get(idx)!=feature)throw new IllegalStateException("actual memoized index");
   System.out.println("QA_FAN_NATIVE_INDEX seed="+l.getSeed()+" step="+step+" index="+idx);
  }catch(ReflectiveOperationException|RuntimeException ex){System.out.println("QA_FAN_NATIVE_INDEX_HOLD "+ex);}
 }
 @SubscribeEvent public static void loaded(ChunkEvent.Load e) {
  if(!ON||!(e.getChunk() instanceof LevelChunk c)||!(e.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
     ||!level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD))return;
  int x=c.getPos().x,z=c.getPos().z;
  for(var b:BOX)if(x>=b[0]&&z>=b[1]&&x<=b[2]&&z<=b[3]){
    System.out.println("QA_FAN_NATIVE_FULL "+x+","+z+" new="+e.isNewChunk());return;
  }
 }
}
