package privateqa.worldevents;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.UUID;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.matriarch.CrystalMatriarch;

@Mod("privateworldeventqa")
@Mod.EventBusSubscriber(modid="privateworldeventqa")
public final class MatPaneNative {
 static final UUID BOSS=UUID.fromString("6769967b-104e-4826-a1e8-821fa9c4d57e");
 static final UUID FRONT=UUID.fromString("64000000-0000-4000-8000-000000000011"),BACK=UUID.fromString("64000000-0000-4000-8000-000000000012");
 static final BlockPos INITIAL=new BlockPos(154,-32,132);
 static final Vec3 FRONT_POS=new Vec3(148.12,-32,132.5),BACK_POS=new Vec3(148.88,-32,132.5);
 static final BlockPos PANE=new BlockPos(148,-32,132);
 static ServerLevel world;static Local front,back;static CrystalMatriarch boss;
 static long begin;static int stage;static boolean running;
 static final class Local{ServerPlayer p;EmbeddedChannel ch;}
 static void need(boolean yes,String why){if(!yes)throw new IllegalStateException(why);}
 static Local join(UUID id,String name){
  var s=world.getServer();var p=new ServerPlayer(s,world,new GameProfile(id,name));
  p.moveTo(INITIAL.getX()+.5,INITIAL.getY(),INITIAL.getZ()+.5,0,0);
  var wire=new Connection(PacketFlow.SERVERBOUND);var c=new EmbeddedChannel(wire);wire.setProtocol(ConnectionProtocol.PLAY);c.runPendingTasks();
  s.getPlayerList().placeNewPlayer(wire,p);s.getConnection().getConnections().add(wire);
  p.setGameMode(GameType.SURVIVAL);p.connection.teleport(INITIAL.getX()+.5,INITIAL.getY(),INITIAL.getZ()+.5,0,0);
  Local l=new Local();l.p=p;l.ch=c;return l;
 }
 static void drain(Local l){
  l.ch.runPendingTasks();Object x;ClientboundPlayerPositionPacket tp=null;ClientboundKeepAlivePacket keep=null;
  while((x=l.ch.readOutbound())!=null)try{if(x instanceof ClientboundPlayerPositionPacket p)tp=p;else if(x instanceof ClientboundKeepAlivePacket p)keep=p;}finally{ReferenceCountUtil.release(x);}
  if(tp!=null)l.p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(tp.getId()));
  if(keep!=null)l.p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
 }
 static void leave(Local l){if(l==null)return;var s=world.getServer();s.getConnection().getConnections().remove(l.p.connection.connection);s.getPlayerList().remove(l.p);l.ch.finishAndReleaseAll();}
 static void finish(String s){running=false;System.out.println("MATPANE64_TERMINAL "+s);try{leave(front);}finally{leave(back);}}
 @SubscribeEvent public static void register(RegisterCommandsEvent e){
  if(!Boolean.getBoolean("riftstrata.qa.matpane64"))return;
  e.getDispatcher().register(net.minecraft.commands.Commands.literal("matpane64qa").requires(c->c.hasPermission(4)).executes(c->{
   world=c.getSource().getServer().overworld();need(world.getSeed()==2029,"exact natural donor");
   need(world.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("MatPane64Synthetic"),"disposable copy");
   need(world.players().isEmpty(),"fresh isolated roster");
   world.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,world.getServer());
   front=join(FRONT,"Pane64Front");back=join(BACK,"Pane64Back");begin=world.getGameTime();stage=0;running=true;return 1;
  }));
 }
 static void fixture(){
  // Explicit controlled physical collider lane in disposable clone only.
  // This regression is not an assertion of naturally placed glass or ordinary attack timing.
  for(int x=145;x<=151;x++)for(int z=130;z<=134;z++){
   BlockPos base=new BlockPos(x,-33,z);need(world.getChunkSource().getChunkNow(x>>4,z>>4)!=null,"existing FULL test lane");
   world.setBlockAndUpdate(base,Blocks.STONE.defaultBlockState());
   for(int y=-32;y<=-30;y++)world.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
  }
  // Solid neighbours create the native z-directed pane arm; the incident ray runs east.
  for(int dy=0;dy<2;dy++)for(int dz:new int[]{-1,1})
   world.setBlockAndUpdate(PANE.offset(0,dy,dz),Blocks.STONE.defaultBlockState());
  front.p.connection.teleport(FRONT_POS.x,FRONT_POS.y,FRONT_POS.z,0,0);
  back.p.connection.teleport(BACK_POS.x,BACK_POS.y,BACK_POS.z,0,0);
 }
 static boolean inside(ServerPlayer p,Vec3 a,Vec3 b)throws Exception{
  Method m=CrystalMatriarch.class.getDeclaredMethod("insideBeam",ServerLevel.class,Player.class,Vec3.class,Vec3.class);m.setAccessible(true);
  return (Boolean)m.invoke(boss,world,p,a,b);
 }
 static Vec3 clip(Vec3 a,Vec3 b)throws Exception{
  Method m=CrystalMatriarch.class.getDeclaredMethod("clip",ServerLevel.class,Vec3.class,Vec3.class);m.setAccessible(true);
  return (Vec3)m.invoke(boss,world,a,b);
 }
 static void check(String label,boolean pane)throws Exception{
  need(boss.isAlive()&&boss.getUUID().equals(BOSS),"same living natural ritual boss");
  need(front.p.isAlive()&&back.p.isAlive()&&!front.p.isCreative()&&!back.p.isCreative(),"real Survival target bodies");
  need(front.p.position().distanceToSqr(FRONT_POS)<1e-5&&back.p.position().distanceToSqr(BACK_POS)<1e-5,"actual two placements");
  need(world.noCollision(front.p,front.p.getBoundingBox())&&world.noCollision(back.p,back.p.getBoundingBox()),"native player AABBs not intersecting pane or floor");
  double y=front.p.getY()+front.p.getBbHeight()*.52;
  Vec3 a=new Vec3(146.5,y,132.5),intended=new Vec3(150.5,y,132.5),end=clip(a,intended);
  boolean f=inside(front.p,a,end),b=inside(back.p,a,end);
  if(pane){
   need(world.getBlockState(PANE).is(Blocks.GLASS_PANE),"actual pane block");
   need(Math.abs(end.x-(148+7.0/16.0))<1e-5,"native thin pane face exact clipping "+end);
   need(Math.abs(end.x-BACK_POS.x)<.66&&Math.abs(end.x-FRONT_POS.x)<.66,"both real body midpoints within tolerance");
  }else need(end.distanceToSqr(intended)<1e-7,"native unobstructed ray");
  System.out.println("MATPANE64_CASE "+label+" uuid="+boss.getUUID()+" end="+end+" front="+f+" back="+b+" frontPos="+front.p.position()+" backPos="+back.p.position()+" realPane="+pane+" nativeCollisionFree=true");
  need(f&&b!=pane,"production beam hit predicate must respect pane yet preserve incident hit");
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(!running||e.phase!=TickEvent.Phase.END)return;
  try{
   drain(front);drain(back);long now=world.getGameTime();
   if(now-begin>160){finish("HOLD exact boss not loaded or setup timeout");return;}
   if(stage==0&&world.getEntity(BOSS) instanceof CrystalMatriarch m && m.isAlive()){
    boss=m;fixture();begin=now;stage=1;return;
   }
   if(stage==1&&now-begin>=3){
    check("OPEN",false);
    for(int dy=0;dy<2;dy++)world.setBlockAndUpdate(PANE.above(dy),Blocks.GLASS_PANE.defaultBlockState().setValue(net.minecraft.world.level.block.IronBarsBlock.NORTH,true).setValue(net.minecraft.world.level.block.IronBarsBlock.SOUTH,true));
    check("GLASS_PANE",true);
    for(int dy=0;dy<2;dy++)world.setBlockAndUpdate(PANE.above(dy),Blocks.AIR.defaultBlockState());
    check("REMOVED",false);
    finish("PASS 3 actual native collider predicates; no attempted damage or phase replay");
   }
  }catch(Throwable t){t.printStackTrace();finish("HOLD "+t);}
 }
}
