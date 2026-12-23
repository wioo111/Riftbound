package privateqa.wild275;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.world.underground.*;
import dev.riftstrata.world.riftlife.RockShell;
import dev.riftstrata.world.wildlife.SilentMiner;

@Mod("riftwild275qa")
public class Observer {
 static final UUID PLAYER=UUID.fromString("974e83a1-303c-4025-ad8c-caf5fb312318");
 static Vec3 START=new Vec3(-305.5,7,-517.5), TARGET=new Vec3(-305.5,7,-511.5);
 static Vec3 MINER=new Vec3(-304.5,7,-520.5), SHELL=new Vec3(-303.5,7,-519.5);
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire; CragBurrower bug;SilentMiner miner;RockShell shell;
 int ticks,phase,phaseTick,signals,minerSignals,shellSignals,shellGuard,actualMineTicks;
 boolean live,firstSurface,blocked,reverse,controlled;Vec3 stopPos,prior;String sourceUUID=System.getProperty("vibration.uuid","");
 public Observer(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(this::join);}}
 static void out(String x){System.out.println("WILD275_NATIVE VIBRATION "+x);}
 static Object field(Object x,String name) throws Exception {var f=x.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(x);}
 void start(ServerStartedEvent e){
  var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("isolated only");
  w=server.overworld();if(w.getSeed()!=-50119)throw new IllegalStateException("seed");server.setDifficulty(Difficulty.NORMAL,true);
  w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
  p=new ServerPlayer(server,w,new GameProfile(PLAYER,"VibrationNativeQA"));
  Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);server.getConnection().getConnections().add(c);
  p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
  if(!sourceUUID.isBlank()){START=START.add(0,18,0);TARGET=TARGET.add(0,18,0);}p.teleportTo(w,TARGET.x,TARGET.y,TARGET.z,Set.of(),0,0);w.getChunkSource().move(p);p.setShiftKeyDown(true);live=true;phase=sourceUUID.isBlank()?0:10;
  out("START seed="+w.getSeed()+" cold="+!sourceUUID.isBlank()+" actualPlayer="+p.getUUID()+" controlledIntroductions=true spawnRuleDisabledOnlyPrivate=true");
 }
 void join(EntityJoinLevelEvent e){if(!sourceUUID.isBlank()&&e.getEntity() instanceof CragBurrower b&&b.getUUID().toString().equals(sourceUUID)){
   bug=b;stopPos=b.position();prior=stopPos;
   out("COLD_ACTUAL_LOAD uuid="+b.getUUID()+" loadedFromDisk="+e.loadedFromDisk()+" position="+stopPos+" gravity="+b.isNoGravity()+" signal="+b.diggingSurfaceSignal());
 }}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 Mob spawn(String id,Vec3 v){var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",id));Mob m=(Mob)Objects.requireNonNull(type).create(w);m.moveTo(v.x,v.y,v.z,0,0);if(!w.noCollision(m,m.getBoundingBox()))throw new IllegalStateException("not native open "+id+" "+v);m.setPersistenceRequired();if(!w.addFreshEntity(m))throw new IllegalStateException("join");out("CONTROLLED_JOIN "+id+" "+m.getUUID()+" pos="+m.position()+" biome="+w.getBiome(m.blockPosition()).unwrapKey()+" floor="+w.getBlockState(m.blockPosition().below()));return m;}
 Mob listener(String id,Vec3 preferred,boolean worker){
 var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",id));
 var offered=new ArrayList<Vec3>();offered.add(preferred);
 for(int dz=-6;dz<=0;dz++)for(int dx=-4;dx<=4;dx++){
  Vec3 v=START.add(dx,0,dz);
  if(v.distanceToSqr(START)<2||v.distanceToSqr(START)>34||v.distanceToSqr(TARGET)<26)continue;
  offered.add(v);
 }
 for(Vec3 v:offered){
  BlockPos q=BlockPos.containing(v);
  if(!w.hasChunkAt(q)||!w.getBlockState(q).isAir()||!w.getBlockState(q.above()).isAir()||!GroundVibration.connected(w,START,v,7))continue;
  if(worker){boolean wall=false;for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){var pos=q.relative(dir).above();if(w.getBlockState(pos).isFaceSturdy(w,pos,dir.getOpposite()))wall=true;}if(!wall)continue;}
  Mob m=(Mob)Objects.requireNonNull(type).create(w);m.moveTo(v.x,v.y,v.z,0,0);
  boolean block=w.getBlockCollisions(m,m.getBoundingBox()).iterator().hasNext();
  boolean valid=w.noCollision(m,m.getBoundingBox());
  out("NATIVE_LISTENER_PREFLIGHT "+id+" "+v+" feet="+w.getBlockState(q)+" head="+w.getBlockState(q.above())+" floor="+w.getBlockState(q.below())+" blockCollision="+block+" noCollision="+valid);
  if(!valid)continue;m.setPersistenceRequired();if(!w.addFreshEntity(m))throw new IllegalStateException("listener join");
  out("CONTROLLED_LISTENER "+id+" "+m.getUUID()+" pos="+m.position());return m;
 }
 throw new IllegalStateException("no natural listener area "+id);
 }
 void prepareControl(){
         // Explicit controlled test arena on the isolated copy. Not normal terrain or spawning evidence.
         controlled=true;BlockPos o=BlockPos.containing(START).offset(0,18,0);START=new Vec3(o.getX()+.5,o.getY(),o.getZ()+.5);TARGET=START.add(0,0,6);MINER=START.add(-3,0,-2);SHELL=START.add(3,0,-1);
         for(int dx=-5;dx<=5;dx++)for(int dz=-4;dz<=9;dz++){BlockPos floor=BlockPos.containing(START).offset(dx,-1,dz);
          w.setBlockAndUpdate(floor,(dx==0&&dz>=-1&&dz<=3?Blocks.DIRT:Blocks.STONE).defaultBlockState());
          for(int y=1;y<=3;y++)w.setBlockAndUpdate(floor.above(y),Blocks.AIR.defaultBlockState());}
         BlockPos wall=BlockPos.containing(MINER).west();w.setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());w.setBlockAndUpdate(wall.above(),Blocks.STONE.defaultBlockState());
         p.teleportTo(w,TARGET.x,TARGET.y,TARGET.z,Set.of(),0,0);w.getChunkSource().move(p);
         out("CONTROLLED_ARENA explicitBlockEdits=true noNaturalClaim START="+START+" TARGET="+TARGET+" MINER="+MINER+" SHELL="+SHELL);
         out("CONTROL_CONNECT same="+GroundVibration.connected(w,START,MINER,8)+" different="+GroundVibration.connected(w,START,MINER.add(0,1,0),8)+" far="+GroundVibration.connected(w,START,START.add(0,0,9),7));
         BlockPos hole=BlockPos.containing(START).east().below();w.setBlockAndUpdate(hole,Blocks.AIR.defaultBlockState());out("CONTROL_DISCONNECTED_HOLE result="+GroundVibration.connected(w,START,START.add(3,0,0),7));w.setBlockAndUpdate(hole,Blocks.STONE.defaultBlockState());
         miner=(SilentMiner)spawn("silent_miner",MINER);shell=(RockShell)spawn("rock_shell",SHELL);signals=0;phase=1;phaseTick=ticks;

}
 void finish(String x){out("RESULT "+x+" signals="+signals+" minerSignals="+minerSignals+" shellSignals="+shellSignals+" shellCombatGuard="+shellGuard+" mineTicks="+actualMineTicks+" playerHP="+p.getHealth());live=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();System.out.println("WILD275_NATIVE COMPLETE_FOR_STOP");}
 void tick(TickEvent.ServerTickEvent e){if(!live||e.phase!=TickEvent.Phase.END)return;try{
   ++ticks;drain();if(ticks>650){finish("HOLD bounded timeout phase="+phase);return;}if(ticks<100&&phase!=10)return;
   if(!w.isPositionEntityTicking(BlockPos.containing(START))||!w.isPositionEntityTicking(p.blockPosition()))return;
   if(!p.isAlive()){finish("HOLD actual player death");return;}
   if(phase==0){
    // Verify natural geometry before any controlled construction.
    for(int i=0;i<3;i++){var q=BlockPos.containing(START).south(i);if(!CragBurrower.diggable(w.getBlockState(q.below()))||!w.getBlockState(q).isAir())throw new IllegalStateException("unexpected natural source "+q);}
    out("NATURAL_TERRAIN START="+START+" END="+TARGET+" support="+w.getBlockState(BlockPos.containing(START).below())+" noChangedBlocks=true nativeTick=true");
    out("NATIVE_CONNECT same="+GroundVibration.connected(w,START,START.add(0,0,2),7)+" differentLayer="+GroundVibration.connected(w,START,START.add(0,1,2),7)+" overrange="+GroundVibration.connected(w,START,START.add(0,0,9),7)+" pit="+GroundVibration.connected(w,START,START.add(0,0,4),7));
    try{bug=(CragBurrower)spawn("crag_burrower",START);}catch(IllegalStateException x){out("NATURAL_SOURCE_PREFLIGHT_HOLD "+x);prepareControl();return;}phase=4;phaseTick=ticks;return;
   }
   if(phase==4){
     var sig=bug.diggingSurfaceSignal();
     if(sig.isPresent()){signals++;if(signals==1||signals%4==0)out("NATURAL_TERRAIN_REAL_DIG uuid="+bug.getUUID()+" pos="+bug.position()+" source="+sig.get()+" gravity="+bug.isNoGravity()+" currentSignal="+bug.hasCurrentDiggingSignal());}
     if(signals>0&&!bug.isNoGravity()){out("NATURAL_TERRAIN_REAL_SURFACE uuid="+bug.getUUID()+" pos="+bug.position()+" sourceGone="+sig.isEmpty()+" noCollision="+w.noCollision(bug,bug.getBoundingBox()));firstSurface=true;bug.discard();bug=null;
         prepareControl();return;
     }
     if(ticks-phaseTick>140){out("NATURAL_SOURCE_DIAGNOSTIC pos="+bug.position()+" target="+bug.getTarget()+" onGround="+bug.onGround()+" LOS="+bug.hasLineOfSight(p)+" player="+p.position()+" distance="+bug.distanceTo(p)+" initialGround="+w.getBlockState(BlockPos.containing(START).below()));out("NATURAL_SOURCE_HOLD no actual dig; proceed separately to explicit control");bug.discard();bug=null;prepareControl();return;}
   }
   if(phase==1){
    if(miner.workingWall().isPresent())actualMineTicks++;
    if(ticks-phaseTick<60)return;
    bug=(CragBurrower)spawn("crag_burrower",START);phase=2;phaseTick=ticks;return;
   }
   if(phase==2){
    var sig=bug.diggingSurfaceSignal();
    if(sig.isPresent()){signals++;if(signals==1||signals%4==0)out("ACTUAL_SIGNAL uuid="+bug.getUUID()+" point="+sig.get()+" current="+bug.position()+" onGround="+bug.onGround()+" miner="+miner.position()+" shell="+shell.position()+" minerConnected="+GroundVibration.connected(w,miner.position(),sig.get(),8)+" shellConnected="+GroundVibration.connected(w,shell.position(),sig.get(),7));}
    if(miner.workingWall().isPresent())actualMineTicks++;
    long until=(long)field(miner,"disturbedUntil");int hold=(int)field(shell,"vibrationUntil");shellGuard=Math.max(shellGuard,(int)field(shell,"guardTicks"));
    if(until>w.getGameTime()){minerSignals++;if(minerSignals==1)out("MINER_REAL_DISTURBANCE until="+until+" workingWall="+miner.workingWall()+" vibration="+field(miner,"vibration"));}
    if(hold>shell.tickCount){shellSignals++;if(shellSignals==1)out("SHELL_REAL_DISTURBANCE until="+hold+" guard="+field(shell,"guardTicks"));}
    if(signals>0&&!bug.isNoGravity()){out("FIRST_SURFACE pos="+bug.position()+" signal="+sig+" noCollision="+w.noCollision(bug,bug.getBoundingBox()));firstSurface=true;bug.discard();bug=(CragBurrower)spawn("crag_burrower",START);phase=3;phaseTick=ticks;return;}
    if(ticks-phaseTick>140){finish("HOLD no first actual surfaced");return;}
   }
   if(phase==3){
    if(bug.diggingSurfaceSignal().isPresent()&&bug.getBoundingBox().maxY<START.y-.01&&bug.position().z>START.z+.61){
      var q=new BlockPos((int)Math.floor(bug.getX()),(int)START.y,(int)Math.floor(bug.getZ()));
      if(!w.getBlockState(q).isAir()){finish("HOLD controlled obstruction not air");return;}
      Vec3 old=bug.position();w.setBlockAndUpdate(q,Blocks.STONE.defaultBlockState());
      out("CONTROLLED_COLD_OBSTRUCTION uuid="+bug.getUUID()+" pos="+old+" stone="+q+" intersectsBody="+(bug.getBoundingBox().maxY>=START.y)+" actualSignalBefore="+signals+" postSignal="+bug.diggingSurfaceSignal()+" originalTrail="+field(bug,"visited"));
      finish("WARM_SAVE native firstSurface="+firstSurface+" UUID="+bug.getUUID()+" blockedAt="+q);return;
    }
    if(ticks-phaseTick>140){finish("HOLD no second actual buried position");return;}
   }
   if(phase==10){
    if(bug==null){var entity=w.getEntity(UUID.fromString(sourceUUID));if(!(entity instanceof CragBurrower b))return;bug=b;stopPos=bug.position();prior=stopPos;out("COLD_LIVE_UUID "+bug.getUUID()+" initial="+stopPos+" signal="+bug.diggingSurfaceSignal()+" gravity="+bug.isNoGravity()+" trail="+field(bug,"visited"));}
    if(bug.diggingSurfaceSignal().isPresent()){finish("HOLD false cold digging signal");return;}
    if(bug.position().z<prior.z-.01){reverse=true;out("COLD_REVERSE_STEP from="+prior+" to="+bug.position());}
    prior=bug.position();
    if(!bug.isNoGravity()&&w.noCollision(bug,bug.getBoundingBox())){finish("COLD_EXIT reverse="+reverse+" initial="+stopPos+" uuid="+bug.getUUID()+" pos="+bug.position()+" sameLayerExit="+(Math.abs(bug.getY()-START.y)<.1)+" signalAbsent=true");return;}
   }
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
}
