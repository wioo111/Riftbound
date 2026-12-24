package privateqa.natural61;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("privatenatural61")
public final class NaturalSurvey {
 record Site(String id,int x,int z) {
  Vec3 goal(){return new Vec3(x*16+8.5,240,z*16+8.5);}
  Vec3 start(){return goal().add(-96,0,0);}
  boolean includes(int xx,int zz){return Math.abs(x-xx)<=1 && Math.abs(z-zz)<=1;}
 }
 final long seed=Long.getLong("privatenatural61.seed",Long.MIN_VALUE);
 final Site[] sites=seed==948123 ? new Site[]{new Site("tower",45,13)} :
  seed==12001 ? new Site[]{new Site("yard",-220,-150)} : new Site[0];
 ServerLevel world; ServerPlayer player; Connection wire; EmbeddedChannel channel;
 volatile int index=0; int ticks,stuck; volatile boolean active,done; double distance;
 final java.util.Set<Long> fresh=java.util.concurrent.ConcurrentHashMap.newKeySet();
 public NaturalSurvey(){
  if (!Boolean.getBoolean("privatenatural61")) return;
  var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::boot);bus.addListener(this::tick);bus.addListener(this::loaded);
 }
 static void log(String x){System.out.println("NATURAL61 "+x);}
 static void need(boolean x,String why){if(!x)throw new IllegalStateException(why);}
 int full(Site t){
  int n=0;
  for(int x=t.x-1;x<=t.x+1;x++)for(int z=t.z-1;z<=t.z+1;z++)
   if(world.getChunkSource().getChunkNow(x,z)!=null)n++;
  return n;
 }
 void boot(ServerStartedEvent e){
  world=e.getServer().overworld();
  try{
   var root=e.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
   var marker=root.getParent().resolve("private-natural61.sentinel");
   need(root.equals(root.toRealPath()) && root.getFileName().toString().equals("Natural61Private") &&
       root.getParent().getFileName().toString().matches("native-(12001|948123)-[a-z0-9]{1,16}") &&
       Files.isRegularFile(marker) && !Files.isSymbolicLink(marker) &&
       Files.readAllLines(marker).equals(List.of("NATURAL61_PRIVATE_PLAYER_GENERATION",root.toString(),Long.toString(seed))),
       "private disposable copy required");
   need(world.getSeed()==seed && sites.length>0 && world.players().isEmpty() && world.getForcedChunks().isEmpty(),"invalid initial world");
   for(Site t:sites)need(full(t)==0,"target already loaded "+t.id);
   log("ARM_READY seed="+seed+" sites="+sites.length+" initial_full=0 zero_force=true");
  }catch(Throwable t){done=true;log("HOLD "+t);log("READY_FOR_CLEAN_STOP");}
 }
 void loaded(net.minecraftforge.event.level.ChunkEvent.Load e){
  if(!active || e.getLevel()!=world || !(e.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk c))return;
  var t=sites[index];int x=c.getPos().x,z=c.getPos().z;
  if(!t.includes(x,z))return;
  if(e.isNewChunk())fresh.add(c.getPos().toLong());
  log("LOAD site="+t.id+" x="+x+" z="+z+" new="+e.isNewChunk());
 }
 void begin(){
  var server=world.getServer(); var t=sites[index];
  need(world.players().isEmpty() && full(t)==0 && world.getForcedChunks().isEmpty(),"site became warm "+t.id);
  player=new ServerPlayer(server,world,new GameProfile(new UUID(0x6100000000004000L,0x8000000000006110L+index),"Natural61QA"+index));
  wire=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(wire);
  wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
  server.getPlayerList().placeNewPlayer(wire,player);server.getConnection().getConnections().add(wire);
  active=true;ticks=stuck=0;distance=0;fresh.clear();
  need(player.gameMode.getGameModeForPlayer()==GameType.CREATIVE,"creative test actor required");
  var start=t.start();player.connection.teleport(start.x,start.y,start.z,0,0);
  player.getAbilities().flying=true;player.onUpdateAbilities();
  need(player.position().distanceTo(start)<.02 && full(t)==0,"single initial positioning loaded target");
  log("BEGIN site="+t.id+" center="+t.x+","+t.z+" initial="+player.position()+" far=true");
 }
 void remove(){
  if(!active)return;active=false;var server=world.getServer();
  server.getConnection().getConnections().remove(wire);server.getPlayerList().remove(player);channel.finishAndReleaseAll();
 }
 void drain(){
  channel.runPendingTasks();channel.runScheduledPendingTasks();
  for(int i=0;i<2048;i++){
   Object o=channel.readOutbound();if(o==null)break;
   if(o instanceof ClientboundPlayerPositionPacket p)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p.getId()));
   if(o instanceof ClientboundKeepAlivePacket p)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(p.getId()));
   ReferenceCountUtil.release(o);
  }
 }
 void tick(TickEvent.LevelTickEvent e){
  if(done || world==null || e.phase!=TickEvent.Phase.END || e.level!=world)return;
  try{
   if(!active){begin();return;}
   var t=sites[index];drain();ticks++;player.setDeltaMovement(Vec3.ZERO);
   need(world.getForcedChunks().isEmpty() && ticks<2400,"flight timeout or artificial tickets "+t.id);
   if(ticks%5==0){
    player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(),player.getY(),player.getZ(),player.onGround()));
    world.getChunkSource().move(player);
   }
   if(ticks<=60 || !world.isPositionEntityTicking(player.blockPosition()))return;
   Vec3 delta=t.goal().subtract(player.position());
   if(delta.length()<.05){
    if(full(t)!=9 || fresh.size()!=9)return;
    log("WINDOW site="+t.id+" ticks="+ticks+" full=9 new=9 distance="+distance+" force=0 creative=true");
    remove();index++;
    if(index==sites.length){done=true;log("PASS_PLAYER_WINDOWS seed="+seed+" sites="+index);log("READY_FOR_CLEAN_STOP");}
    return;
   }
   Vec3 d=delta.length()>.5?delta.normalize().scale(.5):delta;Vec3 old=player.position();player.move(MoverType.SELF,d);
   double moved=player.position().distanceTo(old);distance+=moved;
   if(moved<.02)need(++stuck<20,"unexpected fly obstruction");else stuck=0;
  }catch(Throwable t){done=true;t.printStackTrace();remove();log("HOLD "+t);log("READY_FOR_CLEAN_STOP");}
 }
}
