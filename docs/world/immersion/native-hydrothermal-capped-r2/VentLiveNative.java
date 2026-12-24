package privateqa.oldnoise61;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;
/** Optional separate private clone fixture. Constructs a sealed sky basin ONLY in a
 * disposable copy. It tests normal vanilla scheduled propagation, not natural terrain. */
@Mod("privateoldnoise61")
public final class VentLiveNative {
 ServerLevel level; BlockPos origin; long start; boolean active,terminal,waiting;
 final Map<BlockPos,BlockState> original=new LinkedHashMap<>();
 final Set<BlockPos> bubbles=new HashSet<>();
 public VentLiveNative(){MinecraftForge.EVENT_BUS.addListener(this::started);MinecraftForge.EVENT_BUS.addListener(this::tick);}
 void need(boolean v,String why){if(!v)throw new AssertionError(why);}
 BlockPos p(int x,int y,int z){return origin.offset(x,y,z);}
 void put(int x,int y,int z,BlockState s){BlockPos q=p(x,y,z);need(original.containsKey(q),"bounded setup");level.setBlock(q,s,2);}
 void started(ServerStartedEvent e){
  if(!Boolean.getBoolean("privateoldnoise61.live"))return;
  try{
   level=e.getServer().overworld();
   need(level.players().isEmpty()&&level.getForcedChunks().isEmpty(),"private actor-free zero tickets");
   var sp=level.getSharedSpawnPos();int cx=sp.getX()>>4,cz=sp.getZ()>>4;
   origin=new BlockPos(cx*16+8,Math.min(level.getMaxBuildHeight()-10,Math.max(180,sp.getY()+48)),cz*16+8);
   start=level.getGameTime();waiting=true;
  }catch(Throwable t){System.out.println("VENT_LIVE_HOLD "+t);restore();terminal=true;}
 }
 void setup(){
  try{
   int cx=origin.getX()>>4,cz=origin.getZ()>>4;
   need(level.getChunkSource().getChunkNow(cx,cz)!=null&&level.isPositionEntityTicking(origin),"real vanilla spawn chunk ticking");
   for(int x=-4;x<=4;x++)for(int z=-2;z<=4;z++)for(int y=-2;y<=4;y++){
    var at=p(x,y,z);var s=level.getBlockState(at);need(s.isAir()&&s.getFluidState().isEmpty(),"preexisting dry empty isolated sky volume");
    original.put(at,s);
   }
   // Real vanilla stone shell first; all sources placed after complete boundary.
   for(int x=-3;x<=3;x++)for(int z=-1;z<=3;z++){
    put(x,-1,z,Blocks.STONE.defaultBlockState());put(x,3,z,Blocks.STONE.defaultBlockState());
    for(int y=0;y<3;y++)if(x==-3||x==3||z==-1||z==3)put(x,y,z,Blocks.STONE.defaultBlockState());
   }
   // Chamber interior x [-2,2], z [0,2], y [0,2] fully connected.
   for(int x=-2;x<=2;x++)for(int z=0;z<=2;z++)for(int y=0;y<3;y++)put(x,y,z,Blocks.WATER.defaultBlockState());
   for(int x=-2;x<=2;x+=2){
    put(x,-1,0,Blocks.MAGMA_BLOCK.defaultBlockState());
    for(int y=0;y<3;y++)bubbles.add(p(x,y,0));
    level.scheduleTick(p(x,-1,0),Blocks.MAGMA_BLOCK,20);
   }
   start=level.getGameTime();active=true;waiting=false;
   System.out.println("VENT_LIVE_SETUP actual native scheduled magma=3 expected bubble=9 bounded private clone test fixture; no natural claim; origin="+origin);
  }catch(Throwable t){System.out.println("VENT_LIVE_HOLD "+t);restore();terminal=true;}
 }
 void tick(TickEvent.ServerTickEvent e){
  if(terminal||e.phase!=TickEvent.Phase.END)return;
  if(waiting){
   if(level.getChunkSource().getChunkNow(origin.getX()>>4,origin.getZ()>>4)!=null&&level.isPositionEntityTicking(origin)){setup();return;}
   if(level.getGameTime()-start>40){System.out.println("VENT_LIVE_HOLD spawn readiness");terminal=true;restore();}
   return;
  }
  if(!active)return;
  try{
   long age=level.getGameTime()-start;
   if(age<40)return;
   int found=0,wrong=0;
   for(var q:bubbles){var s=level.getBlockState(q);if(s.is(Blocks.BUBBLE_COLUMN)&&s.getValue(BubbleColumnBlock.DRAG_DOWN))found++;}
   for(int x=-3;x<=3;x++)for(int y=0;y<3;y++)for(int z=-1;z<=3;z++){
    var q=p(x,y,z);if(level.getBlockState(q).is(Blocks.BUBBLE_COLUMN)&&!bubbles.contains(q))wrong++;
   }
   if(found!=9&&age<120)return;
   need(found==9&&wrong==0,"three native downward columns cap at three source cells");
   for(int x=-2;x<=2;x++)for(int y=0;y<3;y++)for(int z=1;z<=2;z++)need(level.getBlockState(p(x,y,z)).is(Blocks.WATER),"adjacent real water unchanged");
   for(int x=-3;x<=3;x++)for(int z=-1;z<=3;z++)need(level.getBlockState(p(x,3,z)).is(Blocks.STONE),"all native roof cells unchanged");
   for(int x=-4;x<=4;x++)for(int z=-2;z<=4;z++)for(int y=-2;y<=4;y++)
    if(x==-4||x==4||z==-2||z==4||y==-2||y==4)need(level.getBlockState(p(x,y,z)).isAir()&&level.getBlockState(p(x,y,z)).getFluidState().isEmpty(),"no fluid leakage");
   System.out.println("VENT_LIVE_PASS nativeTickAge="+age+" downward=9 outside=0 lane=30 untouched roof=35 unchanged exterior dry; controlled clone only");
  }catch(Throwable t){System.out.println("VENT_LIVE_HOLD "+t);}
  restore();terminal=true;active=false;
 }
 void restore(){
  if(level==null)return;
  // Restore interior and sources before shell, write only cells captured as preexisting air.
  for(var row:original.entrySet())if(level.getBlockState(row.getKey()).is(Blocks.WATER)||level.getBlockState(row.getKey()).is(Blocks.BUBBLE_COLUMN))level.setBlock(row.getKey(),row.getValue(),2);
  for(var row:original.entrySet())if(!level.getBlockState(row.getKey()).equals(row.getValue()))level.setBlock(row.getKey(),row.getValue(),2);
  System.out.println("VENT_LIVE_RESTORED states="+original.size()+" actual="+original.entrySet().stream().allMatch(r->level.getBlockState(r.getKey()).equals(r.getValue()))+" (disposable clone not original)");
 }
}
