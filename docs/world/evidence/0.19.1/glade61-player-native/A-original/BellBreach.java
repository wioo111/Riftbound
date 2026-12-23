package privateqa.abyssbreach;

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

@Mod("abyssbreach21qa")
public final class BellBreach {
 static final UUID ID=UUID.fromString("33000000-0000-4000-8000-000000000001");
 static final String ACTOR="443287e13d809f4ef37efc6339d5188c361d0a199a83ca3c6bfa224051df96a6";
 static final Vec3 BREACH_ENTRY=new Vec3(371.5,28,-534.5);
 static final Vec3 SURFACE=new Vec3(349.5,63,-535.5);
 static final BlockPos PANE=new BlockPos(367,29,-535), SOURCE=PANE.west(), DOWN=PANE.below(), SOLID=PANE.south();
 static final BlockPos CROSS=PANE.east(), CONTROL=SOLID.east(), GOOD_FEET=new BlockPos(365,35,-535);
 static final int[] LEGS={0,1,2,3,6,7,8,9};
 ServerLevel world;ServerPlayer player;Connection wire;EmbeddedChannel channel;
 int ticks,leg,step,input=1,started=-1,opened=-1,crossed=-1,wait,stuck,wet,minAir=300,nearEffectTicks,segments;
 int settle,stopAfter,stopIssued=-1;
 double distance;boolean active,dryFallback,waitEffectLogged;
 public BellBreach(){
    if(Boolean.getBoolean("glade61qa")){
        var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::join);bus.addListener(this::tick);
    }
 }
 static void log(String record){System.out.println("GLAD61 "+record);}
 static void need(boolean a,String why){if(!a)throw new IllegalStateException(why);}
 static final UUID SCOUT=UUID.fromString("61000000-0000-4000-8000-000000000061");
 static final Vec3 START=new Vec3(423.5,160,-2008.5),TARGET=new Vec3(505.5,160,-2008.5);
 int full(){int n=0;for(int x=30;x<=32;x++)for(int z=-127;z<=-125;z++)if(world.getChunkSource().getChunkNow(x,z)!=null)n++;return n;}
 void join(ServerStartedEvent e){
  var s=e.getServer(); world=s.overworld();
  try{
   var root=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
   need(root.equals(root.toRealPath())&&root.getFileName().toString().equals("Glade61Synthetic")&&root.getParent().getFileName().toString().matches("glade61-[AB]-r[0-9]+"),"private fresh world required");
   var marker=root.getParent().resolve("private-glade61.sentinel");
   need(Files.isRegularFile(marker)&&!Files.isSymbolicLink(marker)&&Files.readAllLines(marker).equals(List.of("GLADE61_FRESH_PLAYER_GENERATION",root.toString())),"private sentinel mismatch");
  }catch(java.io.IOException t){throw new IllegalStateException(t);}
  need(world.getSeed()==12001&&world.players().isEmpty()&&world.getForcedChunks().isEmpty()&&full()==0,"preflight target already active");
  log("FRESH9_UNLOADED public_seed=12001 center=31,-126");
  player=new ServerPlayer(s,world,new GameProfile(SCOUT,"GladeScout"));
  wire=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(wire);wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
  s.getPlayerList().placeNewPlayer(wire,player);s.getConnection().getConnections().add(wire);active=true;
  try{
   need(player.gameMode.getGameModeForPlayer()==GameType.CREATIVE,"initial creative gamemode");
   // Exactly one diagnostic initial position, five chunks west of the target; never near target.
   player.connection.teleport(START.x,START.y,START.z,0,0);
   player.getAbilities().flying=true;player.onUpdateAbilities();
   need(player.position().distanceTo(START)<.02&&full()==0,"initial diagnostics already loaded target");
   log("CREATIVE_JOIN pos="+player.position()+" fly_only=true near_target_teleports=0");
  }catch(Throwable t){finish("HOLD "+t);}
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
 void finish(String result){
  if(!active)return;active=false;log(result);
  world.getServer().getConnection().getConnections().remove(wire);
  world.getServer().getPlayerList().remove(player);channel.finishAndReleaseAll();log("READY_FOR_CLEAN_STOP");
 }
 void tick(TickEvent.LevelTickEvent e){
  if(!active||e.phase!=TickEvent.Phase.END||e.level!=world)return;
  try{
   drain();ticks++;player.setDeltaMovement(Vec3.ZERO);
   need(world.getForcedChunks().isEmpty()&&ticks<1450,"flight timeout or artificial loads");
   if(ticks%5==0){player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(),player.getY(),player.getZ(),player.onGround()));world.getChunkSource().move(player);}
   if(ticks<=80||!world.isPositionEntityTicking(player.blockPosition()))return;
   Vec3 delta=TARGET.subtract(player.position());
   if(delta.length()<.05){if(full()!=9)return;finish("PASS PLAYER_NATURAL9 chunk=31,-126 pos="+player.position()+" window="+full()+" commands=false");return;}
   Vec3 d=delta.length()>.5?delta.normalize().scale(.5):delta;Vec3 old=player.position();player.move(MoverType.SELF,d);
   if(player.position().distanceTo(old)<.02)need(++stuck<20,"flying player collided unexpectedly");else stuck=0;
  }catch(Throwable t){t.printStackTrace();finish("HOLD "+t);}
 }
}
