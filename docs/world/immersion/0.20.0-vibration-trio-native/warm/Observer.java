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
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraft.network.syncher.EntityDataAccessor;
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
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;Connection actorConnection; CragBurrower bug;SilentMiner miner;RockShell shell;
 int ticks,phase,phaseTick,signals,minerSignals,shellSignals,shellGuard,actualMineTicks;
 boolean live,firstSurface,blocked,reverse,controlled;Vec3 stopPos,prior;String sourceUUID=System.getProperty("vibration.uuid","");
 String coldMiner=System.getProperty("vibration.miner",""),coldShell=System.getProperty("vibration.shell","");
 BlockPos oldWall;long witnessedUntil;int prePick,postPick,heldPick,realQuietTicks,postMineTicks,previousPosture=-1;
 boolean sawTuck,sawFold,sawRise,sawActive,hadSignal,seenMinePause,surface;
 final Set<UUID> disk=new HashSet<>();
 final Map<BlockPos,net.minecraft.world.level.block.state.BlockState> geometry=new HashMap<>();
 public Observer(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(this::join);b.addListener(EventPriority.LOWEST,this::sound);}}
 static void out(String x){System.out.println("WILD275_NATIVE VIBRATION "+x);}
 static Object field(Object x,String name) throws Exception {var f=x.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(x);}
 void start(ServerStartedEvent e){
  var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("isolated only");
  w=server.overworld();if(w.getSeed()!=-50119)throw new IllegalStateException("seed");server.setDifficulty(Difficulty.NORMAL,true);
  w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
  p=new ServerPlayer(server,w,new GameProfile(PLAYER,"VibrationNativeQA"));
  Connection c=new Connection(PacketFlow.SERVERBOUND);actorConnection=c;wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);server.getConnection().getConnections().add(c);
  if(sourceUUID.isBlank()){p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));}
  if(!sourceUUID.isBlank()){START=START.add(0,18,0);TARGET=TARGET.add(0,18,0);MINER=START.add(-3,0,-2);SHELL=START.add(3,0,-1);}if(sourceUUID.isBlank()){p.teleportTo(w,TARGET.x,TARGET.y,TARGET.z,Set.of(),0,0);w.getChunkSource().move(p);p.setShiftKeyDown(true);}else if(!p.isCreative()||p.position().distanceToSqr(TARGET)>1)throw new IllegalStateException("cold actor not actual saved controlled position "+p.position());live=true;phase=sourceUUID.isBlank()?0:10;
  out("START seed="+w.getSeed()+" cold="+!sourceUUID.isBlank()+" actualPlayer="+p.getUUID()+" controlledIntroductions=true spawnRuleDisabledOnlyPrivate=true");
 }
 void join(EntityJoinLevelEvent e){
  if(sourceUUID.isBlank()||!e.loadedFromDisk())return;
  Entity entity=e.getEntity();String id=entity.getUUID().toString();
  if(id.equals(sourceUUID)&&entity instanceof CragBurrower b){bug=b;disk.add(entity.getUUID());}
  if(id.equals(coldMiner)&&entity instanceof SilentMiner m){miner=m;disk.add(entity.getUUID());}
  if(id.equals(coldShell)&&entity instanceof RockShell r){shell=r;disk.add(entity.getUUID());}
  if(id.equals(sourceUUID)||id.equals(coldMiner)||id.equals(coldShell))
    out("COLD_ACTUAL_LOAD uuid="+id+" pos="+entity.position()+" disk="+e.loadedFromDisk());
 }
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
         miner=(SilentMiner)spawn("silent_miner",MINER);
         oldWall=BlockPos.containing(MINER).west().above();
         for(int dx=-5;dx<=5;dx++)for(int dz=-4;dz<=9;dz++)for(int y=-1;y<=2;y++){
          BlockPos q=BlockPos.containing(START).offset(dx,y,dz);geometry.put(q.immutable(),w.getBlockState(q));}
         signals=0;phase=1;phaseTick=ticks;

}
 @SuppressWarnings({"unchecked","rawtypes"})
 static int posture(RockShell m)throws Exception{var f=RockShell.class.getDeclaredField("POSTURE");f.setAccessible(true);return ((Byte)m.getEntityData().get((EntityDataAccessor)f.get(null))).intValue();}
 void sound(PlayLevelSoundEvent event){
  if(!live||miner==null||event.getLevel()!=w||event.isCanceled()||event.getSound()==null)return;
  var key=ForgeRegistries.SOUND_EVENTS.getKey(event.getSound().value());
  if(key==null||!key.toString().equals("riftstrata:wild.silent_miner.action"))return;
  if(!(event instanceof PlayLevelSoundEvent.AtPosition a)||oldWall==null
      ||a.getPosition().distanceToSqr(Vec3.atCenterOf(oldWall))>1.1)return;
  try {
   long now=w.getGameTime(),until=(long)field(miner,"disturbedUntil");
   if(until>now){heldPick++;out("FAIL_HELD_PICK g="+now+" until="+until);}
   else if(phase==1)prePick++;
   else if(phase==3&&now>=witnessedUntil&&miner.workingWall().filter(oldWall::equals).isPresent())postPick++;
   out("NATIVE_PICK g="+now+" pos="+a.getPosition()+" phase="+phase+" until="+until+" wall="+miner.workingWall());
  }catch(Exception e){throw new IllegalStateException(e);}
 }
 boolean sameGeometry(){return geometry.entrySet().stream().allMatch(x->w.getBlockState(x.getKey()).equals(x.getValue()));}
 void finish(String x){out("RESULT "+x+" signals="+signals+" minerSignals="+minerSignals+" shellSignals="+shellSignals+" guardMax="+shellGuard+" prePick="+prePick+" heldPick="+heldPick+" postPick="+postPick+" quietTicks="+realQuietTicks+" postMineTicks="+postMineTicks+" tuck="+sawTuck+" folded="+sawFold+" rise="+sawRise+" active="+sawActive+" playerHP="+p.getHealth());live=false;w.getServer().getConnection().getConnections().remove(actorConnection);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();System.out.println("WILD275_NATIVE COMPLETE_FOR_STOP");}
 void tick(TickEvent.ServerTickEvent e){if(!live||e.phase!=TickEvent.Phase.END)return;try{
  ++ticks;drain();if(ticks>800){finish("HOLD bounded deadline phase="+phase);return;}
  if(ticks<100&&phase==0)return;
  if(!w.isPositionEntityTicking(BlockPos.containing(START))||!w.isPositionEntityTicking(p.blockPosition()))return;
  if(!w.getForcedChunks().isEmpty()||!p.isAlive()){finish("HOLD force or actual player death");return;}
  if(phase==0){prepareControl();return;}
  if(phase==1){
    if(miner.workingWall().filter(oldWall::equals).isPresent())actualMineTicks++;
    if(actualMineTicks>=25&&prePick>=1){out("ORIGINAL_WORK uuid="+miner.getUUID()+" wall="+oldWall+" ticks="+actualMineTicks+" pick="+prePick);shell=(RockShell)spawn("rock_shell",SHELL);out("SHELL_INITIAL_POSTURE "+posture(shell));bug=(CragBurrower)spawn("crag_burrower",START);phase=2;phaseTick=ticks;return;}
    if(ticks-phaseTick>150){finish("HOLD no genuine original mining");return;}
  }
  if(phase==2||phase==3){
    var sig=bug.diggingSurfaceSignal();
    if(sig.isPresent()){signals++;hadSignal=true;if(signals==1||signals%4==0)out("REAL_DIG uuid="+bug.getUUID()+" pos="+bug.position()+" signal="+sig.get());}
    long until=(long)field(miner,"disturbedUntil");int shUntil=(int)field(shell,"vibrationUntil");
    boolean mHeld=until>w.getGameTime(),sHeld=shUntil>shell.tickCount;
    if(mHeld){minerSignals++;witnessedUntil=Math.max(witnessedUntil,until);if(miner.workingWall().isEmpty()){realQuietTicks++;seenMinePause=true;}}
    if(sHeld)shellSignals++;
    shellGuard=Math.max(shellGuard,(int)field(shell,"guardTicks"));
    int posture=posture(shell);
    if(posture!=previousPosture){out("REAL_POSTURE "+previousPosture+" -> "+posture+" shellUUID="+shell.getUUID()+" activeSignal="+sig.isPresent()+" shellHeld="+sHeld+" g="+w.getGameTime());previousPosture=posture;}
    if(sHeld&&posture==1)sawTuck=true;
    if(sHeld&&posture==2)sawFold=true;
    if(sawFold&&!sHeld&&posture==3)sawRise=true;
    if(sawRise&&!sHeld&&posture==0)sawActive=true;
    if(phase==2&&hadSignal&&!bug.isNoGravity()&&sig.isEmpty()){
      surface=w.noCollision(bug,bug.getBoundingBox());out("REAL_SURFACE pos="+bug.position()+" collisionFree="+surface);
      // Explicit legal player-mode target removal only after the genuine completed burrow; no entity AI writes.
      p.setGameMode(GameType.CREATIVE);out("CONTROLLED_PLAYER_TARGET_INVALIDATED after genuine surface");
      phase=3;phaseTick=ticks;return;
    }
    if(phase==2&&ticks-phaseTick>150){finish("HOLD no complete burrow");return;}
    if(phase==3&&!mHeld&&w.getGameTime()>=witnessedUntil&&miner.workingWall().filter(oldWall::equals).isPresent())postMineTicks++;
    if(phase==3&&postMineTicks>=25&&postPick>=1&&sawActive){
      boolean ok=surface&&hadSignal&&minerSignals>0&&shellSignals>0&&seenMinePause&&realQuietTicks>0&&heldPick==0&&shellGuard==0&&sawTuck&&sawFold&&sawRise&&sig.isEmpty()&&sameGeometry();
      out("WARM_IDS bug="+bug.getUUID()+" miner="+miner.getUUID()+" shell="+shell.getUUID()+" oldWall="+oldWall+" geometryUnchanged="+sameGeometry()+" playerMode="+p.gameMode.getGameModeForPlayer());
      finish(ok?"WARM_PASS":"HOLD incomplete linked behavior");return;
    }
    if(phase==3&&ticks-phaseTick>160){finish("HOLD no complete original wall/posture recovery");return;}
  }
  if(phase==10){
    if(bug==null){var v=w.getEntity(UUID.fromString(sourceUUID));if(v instanceof CragBurrower b)bug=b;}
    if(miner==null){var v=w.getEntity(UUID.fromString(coldMiner));if(v instanceof SilentMiner m)miner=m;}
    if(shell==null){var v=w.getEntity(UUID.fromString(coldShell));if(v instanceof RockShell s)shell=s;}
    if(bug==null||miner==null||shell==null)return;
    oldWall=BlockPos.containing(MINER).west().above();
    boolean ok=disk.size()==3&&!bug.isNoGravity()&&bug.diggingSurfaceSignal().isEmpty()&&(long)field(miner,"disturbedUntil")<=w.getGameTime()
     &&(int)field(shell,"vibrationUntil")<=shell.tickCount&&(int)field(shell,"guardTicks")==0&&w.noCollision(bug,bug.getBoundingBox());
    out("COLD_STATE disk="+disk+" minerWall="+miner.workingWall()+" shellPosture="+posture(shell)+" signalEmpty="+bug.diggingSurfaceSignal().isEmpty()+" noGravity="+bug.isNoGravity()+" minerUntil="+field(miner,"disturbedUntil")+" shellUntil="+field(shell,"vibrationUntil"));
    finish(ok?"COLD_PASS":"HOLD stale cold state");return;
  }
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
}
