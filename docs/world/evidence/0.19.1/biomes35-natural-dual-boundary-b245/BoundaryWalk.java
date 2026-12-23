package privateqa.boundary35;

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

@Mod("privateboundary35")
public final class BoundaryWalk {
 record Leg(String name,BlockPos first,BlockPos last,String from,String across) {
  int length(){return Math.abs(first.getX()-last.getX())+Math.abs(first.getY()-last.getY());}
  BlockPos location(int n){return first.offset(Integer.signum(last.getX()-first.getX())*n,Integer.signum(last.getY()-first.getY())*n,0);}
 }
 static final Leg[] ROUTES={
  new Leg("corruption",new BlockPos(-399,-18,-459),new BlockPos(-387,-18,-459),"riftstrata:corruption","minecraft:forest"),
  new Leg("crimson",new BlockPos(-202,20,-476),new BlockPos(-202,5,-476),"minecraft:sparse_jungle","riftstrata:crimson")
 };
 ServerLevel world;ServerPlayer player;Connection wire;EmbeddedChannel channel;
 int site=0,ticks=0,next=0,stuck=0;boolean active,done,enter;
 double distance;
 public BoundaryWalk(){
  if(!Boolean.getBoolean("privateboundary35"))return;
  var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::boot);bus.addListener(this::tick);
 }
 static void log(String x){System.out.println("BOUNDARY35 "+x);}
 static void require(boolean x,String why){if(!x)throw new IllegalStateException(why);}
 void boot(ServerStartedEvent e){
  world=e.getServer().overworld();
  try{
   var root=e.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
   var mark=root.getParent().resolve("private-boundary35.sentinel");
   require(root.equals(root.toRealPath()) && root.getFileName().toString().equals("Boundary35Private")
        && root.getParent().getFileName().toString().matches("native-boundary35-[a-z0-9]{1,16}")
        && Files.isRegularFile(mark) && !Files.isSymbolicLink(mark)
        && Files.readAllLines(mark).equals(List.of("BOUNDARY35_NATURAL_COPY",root.toString(),"-50119")),"private sentinel");
   require(world.getSeed()==-50119L && world.players().isEmpty() && world.getForcedChunks().isEmpty(),"seed or other player/ticket");
   log("READY seed=-50119 no_force=true");
  }catch(Throwable t){done=true;log("HOLD "+t);log("STOP_READY");}
 }
 void begin(){
  var server=world.getServer();var l=ROUTES[site];
  player=new ServerPlayer(server,world,new GameProfile(
      new UUID(0x3500000000004000L,0x8000000000003541L+site),"Boundary35QA"+site));
  wire=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(wire);
  wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
  server.getPlayerList().placeNewPlayer(wire,player);server.getConnection().getConnections().add(wire);
  active=true;enter=true;ticks=next=stuck=0;distance=0;
  require(player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"normal survival actor");
  var q=Vec3.atBottomCenterOf(l.first);
  player.connection.teleport(q.x,q.y,q.z,0,0);
  log("BEGIN site="+l.name+" initial="+q+" one_diagnostic_position=true");
 }
 String biome(BlockPos q) {return world.getBiome(q).unwrapKey().orElseThrow().location().toString();}
 boolean match(String actual,String expected){return expected.startsWith("minecraft:")?actual.startsWith("minecraft:"):actual.equals(expected);}
 void remove(){
  if(!active)return;active=false;
  world.getServer().getConnection().getConnections().remove(wire);
  world.getServer().getPlayerList().remove(player);channel.finishAndReleaseAll();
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
  if(done||world==null||e.phase!=TickEvent.Phase.END||e.level!=world)return;
  try{
   if(!active){begin();return;}
   drain();++ticks;player.setDeltaMovement(Vec3.ZERO);
   var route=ROUTES[site];
   require(ticks<640 && player.isAlive() && world.getForcedChunks().isEmpty(),"timeout/death/ticket "+route.name);
   if(ticks%5==0)world.getChunkSource().move(player);
   if(ticks<=45||!world.isPositionEntityTicking(player.blockPosition()))return;
   var q=route.location(next);var delta=Vec3.atBottomCenterOf(q).subtract(player.position());
   if(delta.length()<.08){
    require(world.getFluidState(q).isEmpty() && world.getFluidState(q.above()).isEmpty(),"water on route");
    if(route.name.equals("crimson"))require(world.getBlockState(q).is(Blocks.LADDER),"not authentic native ladder "+q);
    String observed=biome(q);
    if(next==0||next==route.length())require(match(observed,next==0?route.from:route.across),"biome stable endpoint "+q+" actual="+observed);
    log("NODE site="+route.name+" entry="+enter+" n="+next+" biome="+observed+" block="+q+" actual="+player.position()+" hp="+player.getHealth());
    if(enter&&next==route.length()){enter=false;next--;return;}
    if(!enter&&next==0){
     require(distance>=2*route.length()-.4,"movement accounting");
     log("PASS site="+route.name+" hp="+player.getHealth()+" distance="+distance+" no_force=true same_return=true");
     remove();site++;
     if(site==ROUTES.length){done=true;log("STOP_READY");}
     return;
    }
    next+=enter?1:-1;return;
   }
   var before=player.position();
   player.move(MoverType.PLAYER,delta.length()>.13?delta.normalize().scale(.13):delta);
   double moved=player.position().distanceTo(before);distance+=moved;
   if(moved<.012)require(++stuck<16,"native collision blocks scoped path "+q);else stuck=0;
  }catch(Throwable t){done=true;t.printStackTrace();remove();log("HOLD "+t);log("STOP_READY");}
 }
}
