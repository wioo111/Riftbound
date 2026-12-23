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
    if(Boolean.getBoolean("abyssbreach21qa")){
        var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::join);bus.addListener(this::tick);
    }
 }
 static void log(String record){System.out.println("ABYSS_BREACH21 "+record);}
 static void need(boolean a,String why){if(!a)throw new IllegalStateException(why);}
 void join(ServerStartedEvent e){
    var s=e.getServer();world=s.overworld();
    try{
      var root=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
      need(root.equals(root.toRealPath())&&root.getFileName().toString().equals("AbyssBreach21Synthetic")
           &&root.getParent().getFileName().toString().matches("abyss-seam-r[0-9]+")
           &&root.getParent().getParent().getFileName().toString().equals("qa-abyss21-breach"),"disposable copy required");
      var marker=root.getParent().resolve("private-breach21.sentinel");
      need(Files.isRegularFile(marker)&&!Files.isSymbolicLink(marker)&&Files.readAllLines(marker)
           .equals(List.of("RIFTSTRATA_PRIVATE_SEAM21_FROM_R3",root.toString(),ACTOR)),"private sentinel incorrect");
      var save=s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat");
      need(Files.isRegularFile(save)&&!Files.isSymbolicLink(save)
           &&HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(save))).equals(ACTOR),"not exact R2 player");
      need(world.getSeed()==12001&&world.players().isEmpty()&&world.getForcedChunks().isEmpty(),"wrong natural world or force tickets");
    }catch(java.io.IOException|java.security.NoSuchAlgorithmException t){throw new IllegalStateException(t);}
    player=new ServerPlayer(s,world,new GameProfile(ID,"Abyss33Route"));
    wire=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(wire);
    wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
    s.getPlayerList().placeNewPlayer(wire,player);s.getConnection().getConnections().add(wire);
    active=true;
    try{
      need(player.position().distanceTo(SURFACE)<.0001&&player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
           &&player.getHealth()==20&&player.getAirSupply()==300,"same natural surface rejoin invalid");
      var carried=player.getEffect(MobEffects.CONDUIT_POWER);
      need(carried!=null&&carried.getDuration()==143,"actual R3 Conduit not present");
      log("SEAM_COLD_REJOIN actor="+ID+" native_conduit_ticks="+carried.getDuration()+" position="+player.position()+" no_added_items_or_effects=true");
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
    if(!active)return;
    active=false;log(result);
    world.getServer().getConnection().getConnections().remove(wire);
    world.getServer().getPlayerList().remove(player);channel.finishAndReleaseAll();log("READY_FOR_CLEAN_STOP");
 }
 int seamIndex,seamWait; boolean northFull; double seamDistance;
 static final Vec3[] SEAM={new Vec3(349.5,61,-535.5),new Vec3(352.5,61,-535.5),new Vec3(352.5,63,-535.5),new Vec3(360.5,63,-535.5),new Vec3(360.5,63,-635.5),new Vec3(360.5,63,-666.5),new Vec3(360.5,60.5,-666.5),new Vec3(360.5,63,-666.5),new Vec3(360.5,63,-635.5),new Vec3(360.5,63,-535.5),new Vec3(352.5,63,-535.5),new Vec3(352.5,61,-535.5),new Vec3(349.5,61,-535.5),SURFACE};
 boolean oceanWater(BlockPos p){return world.getFluidState(p).is(FluidTags.WATER)&&world.getFluidState(p).isSource()&&world.getBlockState(p).is(Blocks.WATER);}
 void tick(TickEvent.LevelTickEvent e){
  if(!active||e.phase!=TickEvent.Phase.END||e.level!=world)return;
  try{
   drain();ticks++;player.setDeltaMovement(Vec3.ZERO);
   need(player.getHealth()==20&&player.getAirSupply()>100&&ticks<4200,"native route unsafe");
   need(world.getForcedChunks().isEmpty(),"unexpected force tickets");
   if(ticks%10==0){player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(),player.getY(),player.getZ(),player.onGround()));world.getChunkSource().move(player);}
   if(ticks<60||!world.isPositionEntityTicking(player.blockPosition()))return;
   if(seamIndex==SEAM.length){
    if(player.getAirSupply()<295&&seamWait++<100)return;
    need(northFull&&player.position().distanceTo(SURFACE)<.07&&player.getAirSupply()>=295&&!player.isUnderWater(),"dry surface recovery not proven");
    finish("PASS SEAM same_surface="+player.position()+" distance="+seamDistance+" no_force=true");return;
   }
   Vec3 goal=SEAM[seamIndex];Vec3 delta=goal.subtract(player.position());
   if(delta.length()<.049){
    if(seamIndex==4){
     if(world.getChunkSource().getChunkNow(22,-42)==null){need(seamWait++<180,"north CARVERS did not become player-visible FULL");return;}
     need(world.getChunkSource().getChunkNow(22,-40)!=null&&world.getChunkSource().getChunkNow(22,-41)!=null,"neighbor FULL missing");
     for(int z=-666;z<=-640;z++)need(oceanWater(new BlockPos(360,60,z))&&oceanWater(new BlockPos(360,62,z)),"ocean water seam broken at "+z);
     northFull=true;log("SEAM_PLAYER_VISIBLE_FULL north=22,-42 old_edge=22,-40 surface_water_60_62_contiguous=true");
    }
    if(seamIndex==6){need(player.isUnderWater()&&world.getChunkSource().getChunkNow(22,-42)!=null,"real north dive not wet/new FULL");log("SEAM_REAL_DIVE "+player.position()+" oxygen="+player.getAirSupply());}
    if(seamIndex==13)log("SEAM_RETURN "+player.position());
    seamIndex++;seamWait=0;return;
   }
   Vec3 move=delta.length()>.22?delta.normalize().scale(.22):delta;Vec3 old=player.position();player.move(MoverType.SELF,move);double d=old.distanceTo(player.position());seamDistance+=d;
   if(d<Math.min(.03,move.length()/2))need(++stuck<=14,"native collision at "+goal);else stuck=0;
  }catch(Throwable t){t.printStackTrace();finish("HOLD "+t);}
 }
}
