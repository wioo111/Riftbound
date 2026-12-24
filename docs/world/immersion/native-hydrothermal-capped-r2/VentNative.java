package privateqa.oldnoise61;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
/** Real registered Feature in a genuine vanilla WorldGenRegion on private in-memory ProtoChunk.
 *  This is a controlled production-path regression, not a naturally generated positive. */
@Mod("privateoldnoise61")
public final class VentNative {
 public VentNative(){MinecraftForge.EVENT_BUS.addListener(this::started);}
 static void need(boolean v,String why){if(!v)throw new AssertionError(why);}
 static int ox=8,oz=8,oy=30;static int turn;
 static BlockPos p(int x,int y,int z){return switch(turn){
 case 1->new BlockPos(ox-z,oy+y,oz+x);case 2->new BlockPos(ox-x,oy+y,oz-z);
 case 3->new BlockPos(ox+z,oy+y,oz-x);default->new BlockPos(ox+x,oy+y,oz+z);};}
 static void set(ProtoChunk c,int x,int y,int z,BlockState s){c.setBlockState(p(x,y,z),s,false);}
 void started(ServerStartedEvent e){
  String arm=System.getProperty("privateoldnoise61.arm","");
  if(!List.of("A","B").contains(arm))return;
  try{
   ServerLevel level=e.getServer().overworld();var biomes=level.registryAccess().registryOrThrow(Registries.BIOME);
   var ocean=biomes.getHolderOrThrow(Biomes.DEEP_OCEAN);
   var gen=level.getChunkSource().getGenerator();
   @SuppressWarnings("unchecked") Feature<NoneFeatureConfiguration> feature=(Feature<NoneFeatureConfiguration>)ForgeRegistries.FEATURES.getValue(new ResourceLocation("riftstrata","hydrothermal_vents"));
   need(feature!=null&&feature.getClass().getSimpleName().equals("HydrothermalSeep"),"actual registered feature");
   // Java legacy random independent, wide fixed seeds for each first-draw turn.
   long[] seeds={4096L,12288L,0L,8192L};
   // Assert all four actual Forge random draws before any controlled terrain.
   for(int desired=0;desired<4;desired++){
    int got=RandomSource.create(seeds[desired]).nextInt(4);
    System.out.printf("VENT61_SEED expected=%d seed=%d actual=%d%n",desired,seeds[desired],got);
    need(got==desired,"actual native rotation preflight "+desired);
   }
   int n=0;
   for(int desired=0;desired<4;desired++){
    long seed=seeds[desired];turn=desired;n++;
    for(String variant:List.of("capped","uncapped","broken_lane","open_mineral")){
     var ch=new ProtoChunk(new ChunkPos(0,0),UpgradeData.EMPTY,level,biomes,null);
     ch.fillBiomesFromNoise((x,y,z,sampler)->ocean,level.getChunkSource().randomState().sampler());
     ch.setStatus(ChunkStatus.FEATURES);
     if(variant.equals("open_mineral")){
      for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
       set(ch,x,-1,z,Blocks.STONE.defaultBlockState());
       for(int y=0;y<=5;y++)set(ch,x,y,z,Blocks.WATER.defaultBlockState());
      }
     }else{
      for(int x=-5;x<=5;x++)for(int z=1;z<=2;z++){
       set(ch,x,-1,z,Blocks.STONE.defaultBlockState());
       for(int y=0;y<2;y++)set(ch,x,y,z,Blocks.WATER.defaultBlockState());
      }
      for(int x=-2;x<=2;x+=2){
       set(ch,x,-1,0,Blocks.STONE.defaultBlockState());
       for(int y=0;y<3;y++)set(ch,x,y,0,Blocks.WATER.defaultBlockState());
       set(ch,x,3,0,Blocks.STONE.defaultBlockState());
      }
      if(variant.equals("uncapped"))set(ch,0,3,0,Blocks.AIR.defaultBlockState());
      if(variant.equals("broken_lane"))set(ch,4,1,2,Blocks.STONE.defaultBlockState());
     }
     Map<BlockPos,BlockState> before=new HashMap<>();
     for(int x=0;x<16;x++)for(int z=0;z<16;z++)for(int y=25;y<=39;y++){
      var at=new BlockPos(x,y,z);before.put(at,ch.getBlockState(at));
     }
     var region=new WorldGenRegion(level,List.<ChunkAccess>of(ch),ChunkStatus.FEATURES,0);
     int y=variant.equals("open_mineral")?30:34;
     boolean placed=feature.place(new FeaturePlaceContext<>(Optional.empty(),region,gen,RandomSource.create(seed),new BlockPos(ox,y,oz),NoneFeatureConfiguration.INSTANCE));
     long changed=before.entrySet().stream().filter(a->!ch.getBlockState(a.getKey()).equals(a.getValue())).count();
     int magma=0,scheduled=0;
     for(int x=-2;x<=2;x+=2){var at=p(x,-1,0);if(ch.getBlockState(at).is(Blocks.MAGMA_BLOCK))magma++;
      if(ch.getBlockTicks().hasScheduledTick(at,Blocks.MAGMA_BLOCK))scheduled++;}
     boolean expectedCap=arm.equals("B")&&variant.equals("capped"),expectedMineral=variant.equals("open_mineral");
     System.out.printf("VENT61 arm=%s rot=%d variant=%s placed=%s changed=%d magma=%d scheduled=%d%n",arm,turn,variant,placed,changed,magma,scheduled);
     need(placed==(expectedCap||expectedMineral),"placement gate");
     need(changed==(expectedCap?9:expectedMineral?14:0),"exact write count");
     need(magma==(expectedCap?3:0)&&scheduled==magma,"native magma ticks only");
     if(expectedCap){
      for(int x=-2;x<=2;x+=2){need(ch.getBlockState(p(x,-1,1)).is(Blocks.BLACKSTONE),"blackstone bed");
       need(ch.getBlockState(p(x,-1,2)).is(Blocks.TUFF),"tuff bed");
       need(ch.getBlockState(p(x,3,0)).is(Blocks.STONE),"original roof");
       for(int yy=0;yy<3;yy++)need(ch.getBlockState(p(x,yy,0)).is(Blocks.WATER),"original source preserved before native scheduled tick");}
      for(int x=-5;x<=5;x++)for(int z=1;z<=2;z++)for(int yy=0;yy<2;yy++)need(ch.getBlockState(p(x,yy,z)).is(Blocks.WATER),"native lane unchanged");
     }
    }
   }
   need(n==4,"all rotations");System.out.println("VENT61 PASS arm="+arm+" actualRegistry=true controlledProtoChunk=true cases=16 noSavedWorldMutation=true");
  }catch(Throwable t){System.out.println("VENT61 FAIL "+t);t.printStackTrace(System.out);}
 }
}
