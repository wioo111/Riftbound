package dev.riftstrata.world.landforms;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
@Mod.EventBusSubscriber(modid="riftstrata",bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class SeepIndexObserver {
 @SubscribeEvent public static void started(ServerStartedEvent e) {
  try{
   var l=e.getServer().overworld();
   var g=l.getChunkSource().getGenerator();
   var r=l.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
   var f=ObfuscationReflectionHelper.findField(ChunkGenerator.class,"f_223020_");
   var all=(List<?>)((Supplier<?>)f.get(g)).get();
   var raw=(FeatureSorter.StepFeatureData)all.get(0);
   for(int i=0;i<raw.features().size();i++){
     var p=raw.features().get(i);
     if(raw.indexMapping().applyAsInt(p)!=i)throw new IllegalStateException("bad memo");
     System.out.println("QA_SEEP_NATIVE_RAW_INDEX "+i+" "+r.getKey(p));
   }
   System.out.println("QA_SEEP_NATIVE_RAW_DONE "+raw.features().size()+" biomeCount "+g.getBiomeSource().possibleBiomes().size());
  }catch(ReflectiveOperationException|RuntimeException ex){System.out.println("QA_SEEP_NATIVE_RAW_HOLD "+ex);}
 }
}
