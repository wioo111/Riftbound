package privateqa.farrift;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("farrift62coldqa") @Mod.EventBusSubscriber(modid="farrift62coldqa")
public final class RailButton107 {
 static final UUID ID=UUID.fromString("c1bb63c9-42eb-45cc-8a3e-41670aaea109");
 static final BlockPos GAP=new BlockPos(11,100,3063),TORCH=GAP.north(),WEST=new BlockPos(2,100,3064),EAST=new BlockPos(22,100,3064), OTHER=new BlockPos(4,99,3065);
 static MinecraftServer server;static ServerLevel w;static ServerPlayer p;static Connection conn;static EmbeddedChannel wire;
 static boolean running,fixed=false;static boolean old=Boolean.getBoolean("riftstrata.qa.rail107.old");static String inventoryAtJoin;static long quietAt;static boolean readyLogged;static int age,stage,buttonSounds,sparks,repairSounds,repairSparks,expectedSound,expectedSpark;
 static long pressAt,mineAt,placedAt;static BlockPos checking;static boolean repeated;static String label;
 static int beforeSound,beforeSpark,oldRepair;
 static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static boolean powered(BlockPos pos){var q=w.getBlockState(pos);return q.hasProperty(BlockStateProperties.POWERED)&&q.getValue(BlockStateProperties.POWERED);}
 static void pump(){wire.runPendingTasks();Object x;ClientboundPlayerPositionPacket tp=null;
  while((x=wire.readOutbound())!=null)try{
   if(x instanceof ClientboundPlayerPositionPacket a)tp=a;
   if(x instanceof ClientboundKeepAlivePacket a)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(a.getId()));
   if(x instanceof ClientboundSoundPacket a&&a.getSound().value().getLocation().equals(SoundEvents.AMETHYST_BLOCK_CHIME.getLocation())&&a.getSource()==SoundSource.BLOCKS){
    Vec3 at=new Vec3(a.getX(),a.getY(),a.getZ());
    if(Math.abs(a.getVolume()-.8f)<.001&&Math.abs(a.getPitch()-.78f)<.001){buttonSounds++;System.out.println("RAIL107_BUTTON_SOUND game="+w.getGameTime()+" pos="+at);}
    if(Math.abs(a.getVolume()-.65f)<.001&&Math.abs(a.getPitch()-.9f)<.001&&at.distanceTo(Vec3.atCenterOf(GAP))<1){repairSounds++;System.out.println("RAIL107_PLACEMENT_SOUND game="+w.getGameTime());}
   }
   if(x instanceof ClientboundLevelParticlesPacket a&&a.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK){
     if(a.getCount()==8){sparks++;System.out.println("RAIL107_BUTTON_SPARK game="+w.getGameTime());}
     if(a.getCount()==7)repairSparks++;
   }
  }finally{ReferenceCountUtil.release(x);}
  if(tp!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(tp.getId()));
 }
 static void finish(){running=false;if(p!=null){server.getConnection().getConnections().remove(conn);server.getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;}}
 static BlockHitResult ray(BlockPos pos,double height){
  Vec3 a=p.getEyePosition(),b=new Vec3(pos.getX()+.5,pos.getY()+height,pos.getZ()+.5);
  var h=w.clip(new ClipContext(a,b,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
  need(h.getType()==HitResult.Type.BLOCK&&h.getBlockPos().equals(pos)&&a.distanceToSqr(h.getLocation())<=20,"true reach "+pos+" "+h);
  return h;
 }
 static void press(BlockPos pos,String name,boolean legal){
  p.getInventory().selected=8;need(p.getMainHandItem().isEmpty()&&!powered(pos)&&w.getBlockState(pos).is(Blocks.STONE_BUTTON),"unpressed original button");
  checking=pos;label=name;beforeSound=buttonSounds;beforeSpark=sparks;pressAt=w.getGameTime();repeated=false;expectedSound=expectedSpark=legal&&fixed?1:0;
  var use=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,ray(pos,.06));
  need(use.consumesAction()&&powered(pos),"actual vanilla button pressed");
  
  pump();need(buttonSounds==beforeSound&&sparks==beforeSpark,"no same-tick echo");
  System.out.println("RAIL107_PRESS case="+name+" game="+pressAt+" gap="+w.getBlockState(GAP)+" button="+w.getBlockState(pos));
 }
 static boolean checked(){
  long dt=w.getGameTime()-pressAt;
  if(dt==1){need(buttonSounds-beforeSound==expectedSound&&sparks-beforeSpark==expectedSpark,"actual exact next-tick button cue "+label+" sounds="+(buttonSounds-beforeSound)+" sparks="+(sparks-beforeSpark));System.out.println("RAIL107_NEXT case="+label+" game="+w.getGameTime()+" count="+(buttonSounds-beforeSound)+" sparks="+(sparks-beforeSpark));}
  if(dt>=2&&!repeated&&powered(checking)){
    var use=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,ray(checking,.06));need(use.consumesAction(),"actual repeated pressed button input");repeated=true;
  }
  if(dt<32)return false;
  need(repeated&&!powered(checking)&&buttonSounds-beforeSound==expectedSound&&sparks-beforeSpark==expectedSpark,"pressed repeat no duplicate, native release and exact cue "+label);
  System.out.println("RAIL107_CASE_PASS "+label+" count="+expectedSound+" oppositeStopRailMayBeOff=true repeatNoDuplicate=true");
  return true;
 }
 static boolean move(double x,double z){
  Vec3 q=p.position();double dx=x-q.x,dz=z-q.z;double mx=Math.copySign(Math.min(.24,Math.abs(dx)),dx),mz=Math.abs(dx)>.02?0:Math.copySign(Math.min(.24,Math.abs(dz)),dz);
  if(Math.abs(dx)<.02&&Math.abs(dz)<.02)return true;
  var box=p.getBoundingBox().move(mx,0,mz);need(w.noCollision(p,box)&&!w.noCollision(p,box.move(0,-.035,0)),"real dry corridor movement/support "+q);
  p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(q.x+mx,99,q.z+mz,true));need(p.position().distanceTo(new Vec3(q.x+mx,99,q.z+mz))<.06,"native accepted walk");
  return false;
 }
 static void place(BlockPos pos,int slot,Item item){
  p.getInventory().selected=slot;var stack=p.getMainHandItem();need(stack.is(item)&&stack.getCount()==1&&w.getBlockState(pos).isAir(),"one original ordinary fixture item/empty cell");
  var hit=ray(pos.below(),.999);need(hit.getDirection()==Direction.UP,"actual support top");
  need(p.gameMode.useItemOn(p,w,stack,InteractionHand.MAIN_HAND,hit).consumesAction()&&p.getMainHandItem().isEmpty(),"actual native ordinary material debit");
  System.out.println("RAIL107_OLD_PLACE "+pos+" state="+w.getBlockState(pos));
 }
 @SubscribeEvent public static void reg(RegisterCommandsEvent e){
  if(!Boolean.getBoolean("riftstrata.qa.rail107"))return;
  e.getDispatcher().register(Commands.literal("rail107qa").requires(c->c.hasPermission(4)&&c.getEntity()==null).executes(c->{try{
   server=c.getSource().getServer();w=server.overworld();
   need(w.getSeed()==12001&&server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().endsWith("RailOld107Synthetic")&&w.players().isEmpty()&&w.getForcedChunks().isEmpty(),"isolated old natural target");
   p=new ServerPlayer(server,w,new GameProfile(ID,"RailOld107FreshActor"));if(old)p.moveTo(3.5,99.125,3065.5,0,0);conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(conn,p);server.getConnection().getConnections().add(conn);
   if(old){
    need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&Math.abs(p.getX()-3.5)<.02&&Math.abs(p.getZ()-3065.5)<.02&&p.getY()>=99.0&&p.getY()<=99.2&&p.getInventory().isEmpty(),"new distinct ordinary Survival test actor at disclosed initial valid stand before login; no teleport after login");
    System.out.println("RAIL107_ADMISSION oldFreshActorPreLoginAdmission pos="+p.position()+" hp="+p.getHealth()+" onGround="+p.onGround());
   }else{need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.position().distanceTo(new Vec3(3.5,99,3065.5))<.06&&p.getInventory().isEmpty(),"same saved old survival actor no teleport or kit");
    System.out.println("RAIL107_ADMISSION convertedOldSameActor pos="+p.position()+" hp="+p.getHealth());}
   running=true;
  }catch(Throwable t){System.out.println("RAIL107_HOLD "+t);t.printStackTrace();finish();}return 1;}));
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(!running||e.phase!=TickEvent.Phase.END)return;
  try{
   p.doTick();pump();age++;
   need(p.isAlive()&&p.getHealth()>=9&&w.getForcedChunks().isEmpty(),"ordinary safety/no force");
   need(age<1600,"bounded ordinary world loading and action");
   if(age%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
   long now=w.getGameTime();
   switch(stage){
    case 0 -> {
     boolean wt=w.isPositionEntityTicking(WEST);
     if(age%100==0)System.out.println("RAIL107_WAIT_READY age="+age+" westTick="+wt+" rootFULL="+(w.getChunkSource().getChunkNow(0,191)!=null));
     if(age<60||!wt||w.getChunkSource().getChunkNow(0,191)==null)return;
     var ch=w.getChunkSource().getChunkNow(0,191);var reg=w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
     String ns=old?"riftbound":"riftstrata";var typ=reg.get(new net.minecraft.resources.ResourceLocation(ns,"ancient_waystation"));need(typ!=null,"native old structure registered");
     var st=ch.getStartForStructure(typ);
     need(st!=null&&st.isValid()&&!st.getPieces().isEmpty()&&st.getPieces().get(0) instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece piece&&piece.getPosition().equals(new BlockPos(0,98,3056))&&piece.getRotation()==net.minecraft.world.level.block.Rotation.NONE&&piece.getElement().toString().contains(ns+":ancient/waystation")&&!piece.getElement().toString().contains("waystation_"),"same actual old natural root not living/railway");
     need(st.getPieces().get(0).getBoundingBox().maxY()==122&&w.getBlockState(WEST.below(2)).is(Blocks.DEEPSLATE_TILES)&&w.getBlockState(new BlockPos(3,98,3065)).is(Blocks.DEEPSLATE_TILES),"actual preserved old geometry and safe ordinary stand");
     System.out.println("RAIL107_READY native old start="+st.getPieces().get(0).getBoundingBox()+" namespace="+ns+" realEntityTick=true");
     if(old){
      need(w.getBlockState(WEST).isAir()&&w.getBlockState(WEST.below()).isAir(),"old original marker has no native button/support");
      need(!p.noPhysics&&!p.isSpectator()&&!p.isCreative(),"actual ordinary collision enabled after cold rejoin");
      need(Math.abs(p.getX()-3.5)<.02&&Math.abs(p.getZ()-3065.5)<.02&&p.getY()>=99.0&&p.getY()<=99.2&&w.noCollision(p,p.getBoundingBox()),"actual legal air volume over original floor");
      System.out.println("RAIL107_OLD_CLEARANCE actual="+p.position()+" noPhysics="+p.noPhysics);
      stage=10;
     }else{
      need(w.getBlockState(WEST.below()).is(Blocks.STONE)&&w.getBlockState(WEST).is(Blocks.STONE_BUTTON)&&!powered(WEST),"old native support/button survived actual migration");
      need(buttonSounds==0&&sparks==0&&repairSounds==0&&repairSparks==0,"no cue after converted old join");quietAt=now;stage=1;
     }
    }
    case 10 -> {
      need(!p.noPhysics&&!p.isSpectator()&&!p.isCreative(),"ordinary collision remains enabled");
      Vec3 before=p.position();p.move(MoverType.PLAYER,new Vec3(0,-.25,0));
      need(p.getY()>=98.999&&p.getY()<=100.05,"bounded native downward settle");if(p.getY()>99.001)return;
      need(p.onGround()&&Math.abs(p.getY()-99)<.001&&w.noCollision(p,p.getBoundingBox())&&!w.noCollision(p,p.getBoundingBox().move(0,-.03125,0)),"actual native grounded support");
      System.out.println("RAIL107_OLD_SETTLE actualFrom="+before+" to="+p.position()+" grounded="+p.onGround());
      // Single disclosed materials for exact old marker; no structure or rail edits.
      p.getInventory().setItem(0,new ItemStack(Items.STONE));p.getInventory().setItem(1,new ItemStack(Items.STONE_BUTTON));
      place(WEST.below(),0,Items.STONE);place(WEST,1,Items.STONE_BUTTON);
      need(w.getBlockState(WEST).is(Blocks.STONE_BUTTON)&&!powered(WEST)&&p.getInventory().isEmpty(),"old fixture real vanilla button/support/empty kit");
      System.out.println("RAIL107_OLD_GENERATED_PASS priorTrueNaturalFreshActor root=0,98,3056 button="+WEST+" actualGrounded=true");finish();
    }
    case 1 -> {need(buttonSounds==0&&sparks==0&&repairSounds==0&&repairSparks==0,"old natural quiet");if(now-quietAt<120)return;
      press(WEST,"old_exact_marker_ordinary_button",false);stage=2;}
    case 2 -> {if(checked()){need(buttonSounds==0&&sparks==0&&repairSounds==0&&repairSparks==0&&p.getInventory().isEmpty(),"real old ordinary powered button silent and no debit");
      System.out.println("RAIL107_OLD_CURRENT_PASS sameActor="+p.getUUID()+" oldRoot=0,98,3056 actualButtonPressedReleased=true zeroCue=true nativeNoForce=true");finish();}}
   }
  }catch(Throwable t){System.out.println("RAIL107_HOLD "+t);t.printStackTrace();finish();}
 }
}
