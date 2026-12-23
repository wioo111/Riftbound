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
 final Site[] sites=seed==2029 ? new Site[]{new Site("crystal",-5,26)} :
  seed==-50119 ? new Site[]{new Site("cascade",-10,-9)} : new Site[0];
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
       root.getParent().getFileName().toString().matches("native-(-50119)-[a-z0-9]{1,16}") &&
       Files.isRegularFile(marker) && !Files.isSymbolicLink(marker) &&
       Files.readAllLines(marker).equals(List.of("NATURAL61_PRIVATE_PLAYER_GENERATION",root.toString(),Long.toString(seed))),
       "private disposable copy required");
   need(world.getSeed()==seed && sites.length>0 && world.players().isEmpty() && world.getForcedChunks().isEmpty(),"invalid initial world");
   
   log("ARM_READY seed="+seed+" sites="+sites.length+" cold_existing_world zero_force=true");
  }catch(Throwable t){done=true;log("HOLD "+t);log("READY_FOR_CLEAN_STOP");}
 }
 void loaded(net.minecraftforge.event.level.ChunkEvent.Load e){return;}
 void begin(){
  var server=world.getServer();need(world.players().isEmpty()&&world.getForcedChunks().isEmpty(),"private no force");
  player=new ServerPlayer(server,world,new GameProfile(UUID.fromString("61000000-0000-4000-8000-000000006200"),"Cascade61QA"));
  wire=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(wire);wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
  server.getPlayerList().placeNewPlayer(wire,player);server.getConnection().getConnections().add(wire);
  active=true;ticks=stuck=0;distance=0;index=0;
  need(player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&player.getInventory().isEmpty(),"ordinary original empty survivor");
  player.connection.teleport(-152.5,24,-136.5,0,0);log("START_SURVIVAL uuid="+player.getUUID()+" initial="+player.position());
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
 boolean supportedHere(){ var before=player.position(); player.move(MoverType.SELF,new Vec3(0,-.03125,0)); var bb=player.getBoundingBox(); boolean clear=world.noCollision(player,bb), downwardBlocked=!world.noCollision(player,bb.move(0,-.03125,0)); return clear&&downwardBlocked&&Math.abs(player.getY()-before.y)<.002; }
 void tick(TickEvent.LevelTickEvent e){
  if(done||world==null||e.phase!=TickEvent.Phase.END||e.level!=world)return;
  try {
   if(!active){begin();return;}
   drain();ticks++;
   need(world.getForcedChunks().isEmpty()&&ticks<1200&&player.isAlive()&&player.getInventory().isEmpty()&&!player.isUnderWater(),"survival contract");
   if(ticks%10==0){player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(),player.getY(),player.getZ(),player.onGround()));world.getChunkSource().move(player);}
   if(ticks<60||!world.isPositionEntityTicking(player.blockPosition())||world.getChunkSource().getChunkNow(-10,-9)==null)return;
   if(index==0){for(int z=-137;z<=-133;z++){
     var b=new BlockPos(-153,24,z);var foot=world.getBlockState(b);var head=world.getBlockState(b.above());var base=world.getBlockState(b.below());
     need(foot.getCollisionShape(world,b).isEmpty()&&head.getCollisionShape(world,b.above()).isEmpty()&&foot.getFluidState().isEmpty()&&head.getFluidState().isEmpty()&&base.getFluidState().isEmpty()&&base.isFaceSturdy(world,b.below(),Direction.UP),"unsafe real lane "+b);
   }}
   if(index==9){need(supportedHere()&&player.position().distanceTo(new Vec3(-152.5,24,-136.5))<.11,"actual final dry return");log("PASS_SURVIVAL_CASCADE steps=9 forward=5 backward=4 distance="+distance+" hp="+player.getHealth()+" pos="+player.position());remove();done=true;log("READY_FOR_CLEAN_STOP");return;}
   int i=index<=4?index:8-index;Vec3 goal=new Vec3(-152.5,24,-136.5+i),delta=goal.subtract(player.position());
   need(Math.abs(delta.y)<.14,"unexpected vertical route");
   if(delta.length()<.09){need(supportedHere(),"actual collision and support at "+goal);log("SURVIVAL_STEP index="+index+" pos="+player.position()+" ground="+player.onGround()+" supportedCollision=true");index++;stuck=0;return;}
   Vec3 before=player.position(),flat=delta.multiply(1,0,1);player.move(MoverType.SELF,flat.normalize().scale(Math.min(.13,flat.length())).add(0,-.03125,0));double dist=player.position().distanceTo(before);distance+=dist;if(dist<.004)need(++stuck<35,"actual collision");else stuck=0;
  }catch(Throwable t){done=true;t.printStackTrace();remove();log("HOLD "+t);log("READY_FOR_CLEAN_STOP");}
 }
}
