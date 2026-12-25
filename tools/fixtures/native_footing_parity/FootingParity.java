package privateqa.footing;

import dev.riftstrata.world.badlands.BadlandsProductionPiece;
import dev.riftstrata.world.badlands.NativeFootingSampler;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

/** Private no-ticket detector. All coordinates chosen in source, independent of comparisons. */
@Mod("privateqa_footing")
public final class FootingParity{
 static final long[] SEEDS={7105814753089342048L,5976480557733175271L,5189741696187694218L};
 static final int[][] ANCHORS={{-9040,6864},{-9041,6867},{-9037,6871},{-8817,7087},{-2,8190},{8190,-2},{-8194,-8194},{12345,6789}};
 static final int[] Y={-65,-64,-63,-62,-56,-55,-54,-53,-48,-33,-32,-31,-17,-16,-15,-9,-8,-7,-1,0,1,7,8,9,15,16,17,30,31,32,33,35,36,44,47,48,54,58,60,62,63,64,65,70,71,80,95,96,112,128,191,255,318,319,320};
 static final int[] FEET={-64,-56,-49,-32,0,34,36,60,65,73,98,319,320,321};
 private record XZ(int x,int z){}
 static List<XZ> positions(){var out=new LinkedHashSet<XZ>();for(var a:ANCHORS)for(int z=0;z<4;z++)for(int x=0;x<4;x++)out.add(new XZ(a[0]+x,a[1]+z));for(int i=0;i<24;i++)out.add(new XZ(-8000+137*i,6191-97*i));return List.copyOf(out);}
 static void need(boolean ok,String info){if(!ok)throw new IllegalStateException(info);}
 static void note(String line){System.out.println("FOOTING_PARITY "+line);}
 static int original(NoiseColumn col,BlockPos p,int min){for(int y=p.getY()-1;y>=min;y--)if(BadlandsProductionPiece.stable(col.getBlock(y),p.atY(y)))return y+1;return min;}
 static int id(BlockState s){return Block.getId(s);}
 public FootingParity(){MinecraftForge.EVENT_BUS.addListener(this::start);}
 void start(ServerStartedEvent event){
  var srv=event.getServer();try{
   ServerLevel w=srv.overworld();var ctx=w.registryAccess();var generator=w.getChunkSource().getGenerator();need(generator.getClass()==NoiseBasedChunkGenerator.class,"actual stock noise generator");
   var path=srv.getWorldPath(LevelResource.ROOT).toRealPath();need(path.getFileName().toString().equals("FootingParityQA")&&Files.readString(path.resolveSibling("private-footing-sentinel")).strip().equals("private exact native footing parity")&&w.players().isEmpty()&&w.getSeed()==SEEDS[0],"private fixed seed");
   var gen=(NoiseBasedChunkGenerator)generator;var coords=positions();checkUnloaded(w,coords);need(w.getMinBuildHeight()==-64&&w.getMaxBuildHeight()==320,"actual overworld height");
   try(var obs=Files.newBufferedWriter(path.resolveSibling("native-pairs.tsv"),StandardOpenOption.CREATE_NEW);var times=Files.newBufferedWriter(path.resolveSibling("native-bench.tsv"),StandardOpenOption.CREATE_NEW)){
    obs.write("seed\tx\ty\tz\tkind\texpected\tactual\tfluid\n");times.write("seed\tround\torder\tqueries\toriginalNs\tcandidateNs\toriginalHash\tcandidateHash\n");
    long faults=0,samples=0,feet=0;
    for(int idx=0;idx<SEEDS.length;idx++){long seed=SEEDS[idx];var rs=idx==0?w.getChunkSource().randomState():RandomState.create(gen.generatorSettings().value(),ctx.lookupOrThrow(Registries.NOISE),seed);
     var c=new Structure.GenerationContext(ctx,gen,gen.getBiomeSource(),rs,srv.getStructureManager(),seed,new ChunkPos(-558,436),w,holder->true);
     try(var trial=NativeFootingSampler.open(c).orElseThrow(()->new IllegalStateException("diagnostic not available"))){
      for(int i=0;i<coords.size();i++){var v=coords.get(i);var col=gen.getBaseColumn(v.x,v.z,w,rs);
       var ys=new LinkedHashSet<Integer>();for(int y:Y)ys.add(y);
       if(i%16==0)for(int y=-64;y<320;y++)ys.add(y); // subset pinned before any read, no positive selection
       for(int y:ys){BlockState old=col.getBlock(y),fresh=trial.sample(v.x,y,v.z);if(old!=fresh)faults++;samples++;
        obs.write(seed+"\t"+v.x+"\t"+y+"\t"+v.z+"\tstate\t"+id(old)+"\t"+id(fresh)+"\t"+(old.getFluidState().isEmpty()?"dry":old.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)?"lava":old.getFluidState().is(net.minecraft.tags.FluidTags.WATER)?"water":"other")+"\n");}
       for(int y:FEET){var p=new BlockPos(v.x,y,v.z);int old=original(col,p,-64),fresh=trial.bearingBottom(p);if(old!=fresh)faults++;feet++;obs.write(seed+"\t"+v.x+"\t"+y+"\t"+v.z+"\tbearing\t"+old+"\t"+fresh+"\t-\n");}
      }
      // Reuse the identical interpolation cell with alternating corners and unrelated Y, then repeat original.
      // Coordinates include positive/negative crossings; compare every occurrence (including repeats) to a stock column.
      for(int[] anchor:ANCHORS){int sx=Math.floorDiv(anchor[0],4)*4,sz=Math.floorDiv(anchor[1],4)*4;
       int[][] seq={{0,-63,0},{3,319,3},{0,-63,0},{1,61,2},{0,-63,0},{3,-51,0},{0,111,3},{3,319,3},{0,-63,0}};
       Map<XZ,NoiseColumn> stock=new HashMap<>();for(int j=0;j<seq.length;j++){int[] t=seq[j];int x=sx+t[0],y=t[1],z=sz+t[2];var key=new XZ(x,z);
        int old=id(stock.computeIfAbsent(key,v->gen.getBaseColumn(v.x,v.z,w,rs)).getBlock(y)),fresh=id(trial.sample(x,y,z));samples++;if(old!=fresh)faults++;
        obs.write(seed+"\t"+x+"\t"+y+"\t"+z+"\tzigzag"+j+"\t"+old+"\t"+fresh+"\t-\n");}
      }
      // Revisit first and last cell after evicting >4 entries; reversed y and nonmonotone y.
      for(int i=coords.size()-1;i>=0;i-=7){var v=coords.get(i);var col=gen.getBaseColumn(v.x,v.z,w,rs);
       for(int y:new int[]{319,-22,62,-62,48,64,-50}){int old=id(col.getBlock(y)),fresh=id(trial.sample(v.x,y,v.z));samples++;if(old!=fresh)faults++;obs.write(seed+"\t"+v.x+"\t"+y+"\t"+v.z+"\trevisit\t"+old+"\t"+fresh+"\t-\n");}}
     }
     obs.flush();checkUnloaded(w,coords);note("CHECK seed="+seed+" uniqueXZ="+coords.size()+" cumulativeSamples="+samples+" cumulativeBearings="+feet+" cumulativeMismatch="+faults);
     int[][] qY={{36,64,98},{98,36,64}};for(int round=0;round<2;round++){
      long[] old=null,fresh=null;for(int pass=0;pass<2;pass++){boolean useNew=(pass^round)==1;long sum=0;int n=0;
       long begin=System.nanoTime();try(var trial=useNew?NativeFootingSampler.open(c).orElseThrow():null){
        for(var v:coords)for(int y:qY[round]){var p=new BlockPos(v.x,y,v.z);int h=useNew?trial.bearingBottom(p):original(gen.getBaseColumn(v.x,v.z,w,rs),p,-64);sum=31*sum+h;n++;}
       }long[] result={System.nanoTime()-begin,sum,n};if(useNew)fresh=result;else old=result;}
      need(old[2]==fresh[2],"paired observations");if(old[1]!=fresh[1])faults++;times.write(seed+"\t"+round+"\t"+(round==0?"old-new":"new-old")+"\t"+old[2]+"\t"+old[0]+"\t"+fresh[0]+"\t"+old[1]+"\t"+fresh[1]+"\n");times.flush();
      note("BENCH seed="+seed+" round="+round+" queries="+old[2]+" originalNs="+old[0]+" candidateNs="+fresh[0]);}
     checkUnloaded(w,coords);
    }need(faults==0,"native state or bearing mismatch "+faults);note("DONE contexts=3 samples="+samples+" bearings="+feet+" errors=0 loadedTargetChunks=0");
   }
  }catch(Throwable bad){bad.printStackTrace();note("HOLD "+bad);}finally{srv.halt(false);}
 }
 static void checkUnloaded(ServerLevel w,List<XZ> coords){for(var v:coords)need(w.getChunkSource().getChunkNow(Math.floorDiv(v.x,16),Math.floorDiv(v.z,16))==null,"source query loaded a distant target");need(w.getForcedChunks().isEmpty(),"unrequested forced chunks");}
}
