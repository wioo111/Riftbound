package privateqa.respite67;
import java.util.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import dev.riftstrata.Eater;
import dev.riftstrata.Riftstrata;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("riftrespite67qa")
public final class RespiteNative {
 static final BlockPos FIRST=new BlockPos(0,20,0), SECOND=new BlockPos(25,20,0), THIRD=new BlockPos(49,20,0), INSIDE=new BlockPos(12,20,0), OUT=new BlockPos(-25,20,0), STAND=new BlockPos(12,20,3);
 static final UUID ACTOR=UUID.fromString("a472cf9d-dc31-48b3-ac1b-cc67944a0981");
 static ServerLevel world; static ServerPlayer player; static Eater focus; static EmbeddedChannel ch; static Connection connection;
 static int stage; static boolean joined; static long joinedAt; static long entered,expiry,now,deathAt; static boolean canceled,warm,expectedNew;
 static UUID firstId,secondId,thirdId; static int messages,credited,checks,nativeDeaths;
 final static java.lang.reflect.Method READ=reader();
 public RespiteNative(){if(Boolean.getBoolean("riftrespite67qa"))MinecraftForge.EVENT_BUS.register(RespiteNative.class);}
 static java.lang.reflect.Method reader(){try{var c=Class.forName("dev.riftstrata.world.echoes.LocalRespite$Data");var m=c.getDeclaredMethod("get",ServerLevel.class);m.setAccessible(true);return m;}catch(Exception e){throw new IllegalStateException(e);}}
 static void need(boolean x,String text){if(!x)throw new AssertionError(text);}
 static void out(String s){System.out.println("RESPITE67_NATIVE "+s);}
 @SubscribeEvent public static void register(RegisterCommandsEvent e){
  e.getDispatcher().register(net.minecraft.commands.Commands.literal("respite67qa").requires(s->s.hasPermission(4)).executes(c->{
   if(stage!=0)return 0;
   world=c.getSource().getServer().overworld();need(world.getServer().getWorldPath(LevelResource.ROOT).toString().contains("Respite67Synthetic"),"private save only");
   warm=Boolean.getBoolean("riftrespite67qa.warm");expectedNew=Boolean.getBoolean("riftrespite67qa.rejectOverlap");entered=world.getGameTime();stage=1;return 1;
  }));
 }
 static ListTag zones() throws Exception{
  var d=(net.minecraft.world.level.saveddata.SavedData)READ.invoke(null,world);
  return d.save(new CompoundTag()).getList("Zones",Tag.TAG_COMPOUND);
 }
 static CompoundTag zone(UUID id) throws Exception{
  for(var tag:zones()){var q=(CompoundTag)tag;if(q.getUUID("Source").equals(id))return q;}
  return null;
 }
 static void join(){
  var server=world.getServer();
  player=new ServerPlayer(server,world,new GameProfile(ACTOR,"Respite67QA"));
  player.moveTo(STAND.getX()+.5,STAND.getY(),STAND.getZ()+.5,0,0);
  connection=new Connection(PacketFlow.SERVERBOUND);ch=new EmbeddedChannel(connection);connection.setProtocol(ConnectionProtocol.PLAY);ch.runPendingTasks();
  server.getPlayerList().placeNewPlayer(connection,player);
  server.getConnection().getConnections().add(connection);
  player.setGameMode(GameType.SURVIVAL);if(warm){player.removeAllEffects();player.getInventory().clearContent();}
  player.teleportTo(world,STAND.getX()+.5,STAND.getY(),STAND.getZ()+.5,Set.of(),0f,0f);
  world.getChunkSource().move(player);
 }
 static void drain(){
  ch.runPendingTasks();ch.runScheduledPendingTasks();
  for(int i=0;i<4096;i++){
   Object x=ch.readOutbound();if(x==null)break;
   if(x instanceof ClientboundKeepAlivePacket k)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
   else if(x instanceof ClientboundPlayerPositionPacket pp)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));
   else if(x instanceof ClientboundSystemChatPacket a&&a.overlay()&&a.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tr&&tr.getKey().equals("riftstrata.world_echo.underground_respite"))messages++;
   else if(x instanceof ClientboundSetActionBarTextPacket a && a.getText().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tr
       && tr.getKey().equals("riftstrata.world_echo.underground_respite"))messages++;
   ReferenceCountUtil.release(x);
  }
 }
 static void finish(boolean pass,String why){
  out((pass?"PASS ":"HOLD ")+why+" time="+world.getGameTime()+" messages="+messages+" credited="+credited+" checks="+checks+" dead="+nativeDeaths);
  if(player!=null){world.getServer().getPlayerList().remove(player);world.getServer().getConnection().getConnections().remove(connection);ch.finishAndReleaseAll();}
  stage=-1;out("COMPLETE_FOR_STOP");
 }
 static boolean fullLab(){
   if(!world.getForcedChunks().isEmpty())throw new AssertionError("no forced tickets in isolated lab");
   for(int x=-2;x<=3;x++)for(int z=-1;z<=0;z++)if(world.getChunkSource().getChunkNow(x,z)==null)return false;
   return true;
 }
 static void buildLab(){
   need(warm&&fullLab(),"controlled fresh flat lab only");
   world.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,world.getServer());
   out("CONTROLLED_GAMERULE doMobSpawning=false only to isolate root/PositionCheck; no ordinary natural spawn claim");
   for(int x=-32;x<=51;x++)for(int z=-13;z<=13;z++)for(int y=19;y<=24;y++)need(world.getBlockState(new BlockPos(x,y,z)).isAir(),"fresh empty lab slot");
   for(int x=-32;x<=51;x++)for(int z=-13;z<=13;z++)for(int y:new int[]{19,24})
    need(world.setBlock(new BlockPos(x,y,z),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),net.minecraft.world.level.block.Block.UPDATE_CLIENTS),"controlled test-only floor/roof");
   out("LAB fresh flat only; bounded 4536 normal loaded-block placement, no force; direct position-check events and controlled player-source damage are not ordinary natural fights");
 }
 static void begin(BlockPos pos){
  need(world.isPositionEntityTicking(pos)&&!world.canSeeSky(pos),"native lab geometry at="+pos);
  focus=Riftstrata.EATER.get().create(world);need(focus!=null,"Eater type");
  focus.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);need(world.addFreshEntity(focus),"native QA Eater introduction");
 }
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void death(LivingDeathEvent ev){
  if(ev.getEntity()!=focus)return;
  if(ev.getSource().getEntity()!=player)throw new AssertionError("uncredited boss kill");
  credited++;
  if(stage==2&&!canceled){ev.setCanceled(true);focus.setHealth(5);canceled=true;out("CANCELED first actual root UUID="+focus.getUUID());}
  else {nativeDeaths++;deathAt=world.getGameTime();out("ROOT_DEATH accepted UUID="+focus.getUUID()+" pos="+focus.blockPosition());}
 }
 static void attacks(BlockPos exact){
  if(!focus.isAlive()||focus.getPose()==Pose.DYING)return;
  var parts=world.getEntitiesOfClass(Eater.class,new AABB(exact).inflate(37),q->q.isAlive()&&q!=focus&&q.craftsContributionRoot()==focus);
  if(!parts.isEmpty()){
   // Controlled root anchor for reproducible radius, then real player-source damage to mortal parts only.
   focus.setPos(exact.getX()+.5,exact.getY(),exact.getZ()+.5);
   for(var part:parts)part.hurt(world.damageSources().playerAttack(player),1000f);
  }
 }
 static Event.Result candidate(BlockPos p,MobSpawnType type,long bits){
  ZombieMobGuard.req(world.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null);
  var z=EntityType.ZOMBIE.create(world);need(z!=null,"real vanilla zombie candidate");
  z.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);z.setUUID(new UUID(0,bits));
  var event=new MobSpawnEvent.PositionCheck(z,world,type,null);
  MinecraftForge.EVENT_BUS.post(event);checks++;return event.getResult();
 }
 static final class ZombieMobGuard { static void req(boolean x){need(x,"spawn probe chunk must be normally loaded");} }
 static void sampledControls(){
   int denied=0,objects=96;
   for(int i=0;i<objects;i++){
    var z=EntityType.ZOMBIE.create(world);need(z!=null,"native vanilla candidate");
    z.moveTo(INSIDE.getX()+.5,INSIDE.getY(),INSIDE.getZ()+.5,0,0);
    long raw=z.getUUID().getLeastSignificantBits() & 0x3fff_ffff_ffff_ffffL;
    var event=new MobSpawnEvent.PositionCheck(z,world,MobSpawnType.NATURAL,null);
    MinecraftForge.EVENT_BUS.post(event); boolean deny=event.getResult()==Event.Result.DENY;need(deny==(raw%3==0),"actual native event agrees candidate own UUID");if(deny)denied++;
   }
   out("NATIVE_EVENT_SAMPLE 96 actual fresh candidate UUIDs denied="+denied+"; direct PositionCheck dispatch, not natural spawn frequency");
 }
 static void activeControls(){
  need(candidate(INSIDE,MobSpawnType.NATURAL,0)==Event.Result.DENY,"inside deterministic third should be denied");
  need(candidate(INSIDE,MobSpawnType.NATURAL,1)==Event.Result.DEFAULT,"inside unsuppressed vanilla opportunity");
  need(candidate(OUT,MobSpawnType.NATURAL,0)==Event.Result.DEFAULT,"outside first circular area");
  need(candidate(INSIDE,MobSpawnType.SPAWNER,0)==Event.Result.DEFAULT,"spawner exempt");
 }
 @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event){
  if(stage<=0||event.phase!=TickEvent.Phase.END||event.level!=world)return;
  try{
   now=world.getGameTime();need(now-entered<3300,"bounded capture stage "+stage);
   if(joined)need(player!=null&&player.isAlive()&&player.level()==world,"same live Survival actor required");
   if(stage==1){
    if(!joined){if(!fullLab())return;if(warm)buildLab();join();joined=true;joinedAt=now;return;}
    drain();
    boolean entityReady=world.isPositionEntityTicking(STAND)&&world.isPositionEntityTicking(FIRST)&&world.isPositionEntityTicking(SECOND)&&world.isPositionEntityTicking(THIRD);
    boolean skyReady=!world.canSeeSky(FIRST)&&!world.canSeeSky(SECOND)&&!world.canSeeSky(INSIDE)&&!world.canSeeSky(OUT)&&!world.canSeeSky(THIRD);
    if(!entityReady||!skyReady){
     if((now-joinedAt)%10==0)out("WAIT_ROOF elapsed="+(now-joinedAt)+" entityTicking="+entityReady+" firstSky="+world.canSeeSky(FIRST)+" secondSky="+world.canSeeSky(SECOND)+" insideSky="+world.canSeeSky(INSIDE)+" outSky="+world.canSeeSky(OUT)+" thirdSky="+world.canSeeSky(THIRD)+" firstRoof="+world.getBlockState(FIRST.above(4))+" thirdRoof="+world.getBlockState(THIRD.above(4)));
     need(now-joinedAt<=80,"native roof/entity readiness timeout");return;
    }
    out("NATIVE_READY roof and all entity ticks after "+(now-joinedAt)+" actual ticks");
    need(!world.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING),"controlled disabled natural spawning retained");
    if(warm){need(zones().isEmpty(),"absent data baseline");begin(FIRST);firstId=focus.getUUID();stage=2;}
    else{
     firstId=UUID.fromString(System.getProperty("riftrespite67qa.first"));
     secondId=UUID.fromString(System.getProperty("riftrespite67qa.second"));thirdId=UUID.fromString(System.getProperty("riftrespite67qa.third"));
     var a=zone(firstId);need(a!=null,"first saved window really loaded");expiry=a.getLong("Expiry");
     need(now+3<expiry,"relauch before original expiry");need((zone(secondId)==null)==expectedNew,"native compare restored records");need((zone(thirdId)!=null)==expectedNew,"independent 49-block actual restored record");
     activeControls();stage=7;out("COLD_ACTIVE_READ "+zones());
    }return;
   }
   drain();
   if(stage==2){
    attacks(FIRST);
    if(canceled && focus.getPose()!=Pose.DYING)need(zones().isEmpty(),"canceled death opened respite");
    if(focus.getPose()==Pose.DYING)stage=3;
   }
   if(stage==3){
    var a=zone(firstId);if(a==null)return;
    need(canceled&&nativeDeaths==1&&a.getInt("X")==FIRST.getX()&&a.getInt("Y")==FIRST.getY()&&a.getInt("Z")==FIRST.getZ(),"first true kill anchor");
    expiry=a.getLong("Expiry");need(expiry>now,"first true deadline");activeControls();sampledControls();stage=4;
    out("WARM_FIRST "+a);
   }
   else if(stage==4&&now>=expiry-180){begin(SECOND);secondId=focus.getUUID();stage=5;}
   else if(stage==5){attacks(SECOND);if(focus.getPose()==Pose.DYING)stage=6;}
   else if(stage==6){
    var a=zone(firstId);var b=zone(secondId);
    if(nativeDeaths!=2||now<expiry-178||now<deathAt+3)return;
    long dw=now-(expiry-180);
    if(dw<12)return;
    need(a!=null&&a.getLong("Expiry")==expiry,"second kill never changes first stored deadline");
    need((b==null)==expectedNew,"real second overlap outcome");
    if(b!=null)need(b.getInt("X")==SECOND.getX()&&b.getInt("Y")==SECOND.getY(),"second intentional anchor");
    activeControls();drain();
    need(messages==(expectedNew?1:2),"exact physical translated action bar messages after overlap");
    out("OVERLAPPING_ACTUAL_SECOND uuid="+secondId+" opened="+(b!=null));
    begin(THIRD);thirdId=focus.getUUID();stage=8;return;
   }
   else if(stage==8){attacks(THIRD);if(focus.getPose()==Pose.DYING)stage=9;}
   else if(stage==9&&nativeDeaths==3&&now>=deathAt+4){
    var a=zone(firstId);var c=zone(thirdId);
    need(a!=null&&a.getLong("Expiry")==expiry,"third independent death cannot alter first deadline");
    need((c!=null)==expectedNew,"actual adjacent 49-block center; candidate accepts independent zone");
    if(c!=null)need(c.getInt("X")==49,"third exact independent anchor");
    activeControls();drain();need(messages==2,"exact two accepted native reports in both arms");
    out("WARM_IDS "+firstId+" "+secondId+" "+thirdId+" firstExpiry="+expiry+" zones="+zones());
    finish(true,"warm actual root deaths overlap and independent neighbor pre-restart");return;
   }
   else if(stage==7&&now>=expiry){
    var result=candidate(INSIDE,MobSpawnType.NATURAL,0);
    need(result==(expectedNew?Event.Result.DEFAULT:Event.Result.DENY),"post-natural deadline behavior "+result);
    need(messages==0,"no repeated death message at ordinary reload");need(candidate(THIRD,MobSpawnType.NATURAL,0)==Event.Result.DENY,"independent area stays active at first expiry");
    out("COLD_EXPIRED_EFFECT "+result+" zones="+zones());
    finish(true,"cold actual persisted deadline and native Forge PositionCheck");return;
   }
  }catch(Throwable t){t.printStackTrace();finish(false,t.toString());}
 }
}

