import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

public final class NetherShoreProbe {
 static net.minecraft.world.level.chunk.ChunkGenerator g;
 static LevelHeightAccessor span;
 static RandomState rng;
 static final Map<Long,byte[]> columns=new HashMap<>();
 static final Map<BlockPos,Boolean> envelope=new HashMap<>();
 static final Direction[] HOR={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
 static byte classify(net.minecraft.world.level.block.state.BlockState s) {
  if(s.isAir())return 0;
  if(s.is(Blocks.LAVA))return 1;
  if(s.is(Blocks.NETHERRACK)||s.is(Blocks.BASALT)||s.is(Blocks.BLACKSTONE))return 2;
  return 3;
 }
 static byte at(int x,int y,int z){
  long key=((long)x<<32)^(z&0xffffffffL);
  byte[] a=columns.computeIfAbsent(key,i->{
    var c=g.getBaseColumn(x,z,span,rng);var out=new byte[27];
    for(int j=0;j<out.length;j++)out[j]=classify(c.getBlock(24+j));
    return out;
  });
  return y>=24&&y<=50?a[y-24]:3;
 }
 static boolean dry(BlockPos p){return at(p.getX(),p.getY()-1,p.getZ())==2&&at(p.getX(),p.getY(),p.getZ())==0&&at(p.getX(),p.getY()+1,p.getZ())==0;}
 static boolean whole(BlockPos p){
  return envelope.computeIfAbsent(p,q->{
    for(int x=q.getX()-2;x<=q.getX()+2;x++)for(int z=q.getZ()-2;z<=q.getZ()+2;z++)
      for(int y=q.getY();y<q.getY()+7;y++)if(at(x,y,z)>1)return false;
    return true;
  });
 }
 record Candidate(int straight,int dry,BlockPos lip,BlockPos start,Direction heading){}
 static Candidate find(BlockPos lip){
   if(at(lip.getX(),lip.getY(),lip.getZ())!=2||!dry(lip.above()))return null;
   Direction fluid=null;for(Direction d:HOR){var p=lip.relative(d);if(at(p.getX(),p.getY(),p.getZ())==1){fluid=d;break;}}
   if(fluid==null)return null;
   Direction h=fluid.getOpposite();var edge=lip.relative(fluid,12).above();
   BlockPos start=null;
   for(int dy:new int[]{0,1,-1,2}){
    var p=edge.above(dy);boolean ok=true;
    for(int step=0;step<=8;step+=2)if(!whole(p.relative(h,step))){ok=false;break;}
    if(ok){start=p;break;}
   }
   if(start==null)return null;
   int run=0,dry=0;
   while(run<65&&whole(start.relative(h,run)))run++;
   while(dry<28&&dry(lip.relative(h,dry).above()))dry++;
   return new Candidate(run,dry,lip,start,h);
 }
 public static void main(String[] args){
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  var look=VanillaRegistries.createLookup();
  var nether=look.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value()
     .createWorldDimensions().get(LevelStem.NETHER).orElseThrow();
  g=nether.generator();span=LevelHeightAccessor.create(nether.type().value().minY(),nether.type().value().height());
  for(String arg:args){
   String[] aa=arg.split(":"); long seed=Long.parseLong(aa[0]);
   int cx=aa.length>1?Integer.parseInt(aa[1]):0,cz=aa.length>2?Integer.parseInt(aa[2]):0;
   int radiusLimit=aa.length>3?Integer.parseInt(aa[3]):71, step=aa.length>4?Integer.parseInt(aa[4]):2;
   if(radiusLimit<1||radiusLimit>95||step<1||step>6)throw new IllegalArgumentException("bounded");
   rng=RandomState.create(look.asGetterLookup(),NoiseGeneratorSettings.NETHER,seed);
   columns.clear();envelope.clear();
   if(seed==12001)System.out.println("CONTROL vanilla density only original="+find(new BlockPos(-220,31,23)));
   var list=new ArrayList<Candidate>();
   var count=0;
   for(int radius=0;radius<=radiusLimit;radius++)for(int ix=-radius;ix<=radius;ix++)for(int iz=-radius;iz<=radius;iz++){
    if(Math.max(Math.abs(ix),Math.abs(iz))!=radius)continue;
    int x=cx+ix*step+1,z=cz+iz*step+1;
    for(int y:new int[]{31,30,32,33}){
     var v=find(new BlockPos(x,y,z));
     if(v!=null){count++; list.add(v);}
    }
   }
   list.sort(Comparator.comparingInt(Candidate::straight).thenComparingInt(Candidate::dry).reversed());
   ArrayList<Candidate> picked=new ArrayList<>();
   for(var v:list){if(picked.stream().allMatch(a->a.lip.distSqr(v.lip)>256)){picked.add(v);if(picked.size()>=9)break;}}
   System.out.printf("SEED %d center %d,%d radius=%d step=%d planCount=%d columns=%d longestDistinct=%s%n",seed,cx,cz,radiusLimit,step,count,columns.size(),picked);
  }
 }
}
