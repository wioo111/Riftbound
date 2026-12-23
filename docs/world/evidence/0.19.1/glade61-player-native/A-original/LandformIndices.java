package privateqa.landform61;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
@Mod("riftlandform61qa") public final class LandformIndices {
 public LandformIndices(){if(Boolean.getBoolean("riftlandform61qa"))MinecraftForge.EVENT_BUS.addListener(LandformIndices::start);}
 private static void start(ServerStartedEvent event){
  try{
   var w=event.getServer().overworld();
   if(!event.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toString().contains("Glade61Synthetic"))throw new IllegalStateException("isolated seed only");
   var g=w.getChunkSource().getGenerator();var r=w.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
   var f=ObfuscationReflectionHelper.findField(ChunkGenerator.class,"f_223020_");
   var all=(List<?>)((Supplier<?>)f.get(g)).get();
   for(int stage=0;stage<all.size();stage++){
    var data=(FeatureSorter.StepFeatureData)all.get(stage);
    for(int i=0;i<data.features().size();i++){
     var feat=data.features().get(i);if(data.indexMapping().applyAsInt(feat)!=i||r.getKey(feat)==null)throw new IllegalStateException("runtime ordering unavailable");
     System.out.println("S61_INDEX "+stage+" "+i+" "+r.getKey(feat));
    }
   }
   System.out.println("S61_GO possible="+g.getBiomeSource().possibleBiomes().size());
  }catch(ReflectiveOperationException|RuntimeException error){System.out.println("S61_HOLD "+error);}
 }
}
