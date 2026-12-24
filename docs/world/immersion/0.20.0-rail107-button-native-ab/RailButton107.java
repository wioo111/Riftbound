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
 static final UUID ID=UUID.fromString("c1bb63c9-42eb-45cc-8a3e-41670aaea107");
 static final BlockPos GAP=new BlockPos(11,90,3063),TORCH=GAP.north(),WEST=new BlockPos(2,90,3064),EAST=new BlockPos(22,90,3064), OTHER=new BlockPos(4,90,3065);
 static MinecraftServer server;static ServerLevel w;static ServerPlayer p;static Connection conn;static EmbeddedChannel wire;
 static boolean running,fixed;static boolean readyLogged;static int age,stage,buttonSounds,sparks,repairSounds,repairSparks,expectedSound,expectedSpark;
 static long pressAt,mineAt,placedAt;static BlockPos checking;static boolean repeated;static String label;static int vetoMode,vetoSeen,vetoSound,vetoSpark;static long vetoAt;
 static int beforeSound,beforeSpark,oldRepair;
 static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static boolean powered(BlockPos pos){var q=w.getBlockState(pos);return q.hasProperty(BlockStateProperties.POWERED)&&q.getValue(BlockStateProperties.POWERED);}
 static void pump(){wire.runPendingTasks();Object x;ClientboundPlayerPositionPacket tp=null;
  while((x=wire.readOutbound())!=null)try{
   if(x instanceof ClientboundPlayerPositionPacket a)tp=a;
   if(x instanceof ClientboundKeepAlivePacket a)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(a.getId()));
   if(x instanceof ClientboundSoundPacket a&&a.getSound().value().getLocation().equals(SoundEvents.AMETHYST_BLOCK_CHIME.getLocation())&&a.getSource()==SoundSource.BLOCKS){
    Vec3 at=new Vec3(a.getX(),a.getY(),a.getZ());
    if(Math.abs(a.getVolume()-.8f)<.001&&Math.abs(a.getPitch()-.78f)<.001&&(at.distanceTo(Vec3.atCenterOf(WEST))<1||at.distanceTo(Vec3.atCenterOf(EAST))<1)){buttonSounds++;System.out.println("RAIL107_BUTTON_SOUND game="+w.getGameTime()+" pos="+at);}
    if(Math.abs(a.getVolume()-.65f)<.001&&Math.abs(a.getPitch()-.9f)<.001&&at.distanceTo(Vec3.atCenterOf(GAP))<1){repairSounds++;System.out.println("RAIL107_PLACEMENT_SOUND game="+w.getGameTime());}
   }
   if(x instanceof ClientboundLevelParticlesPacket a&&a.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK&&new Vec3(a.getX(),a.getY(),a.getZ()).distanceTo(Vec3.atCenterOf(GAP))<1){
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
 static void place(BlockPos at,int slot,net.minecraft.world.item.Item item){
  p.getInventory().selected=slot;var stack=p.getMainHandItem();need(stack.is(item)&&stack.getCount()==1&&w.getBlockState(at).isAir(),"native kit item/empty target");
  var h=ray(at.below(),.999);need(h.getDirection()==Direction.UP,"actual floor face");
  var use=p.gameMode.useItemOn(p,w,stack,InteractionHand.MAIN_HAND,h);need(use.consumesAction()&&p.getMainHandItem().isEmpty(),"actual ordinary placement and debit "+at+" "+use);
  System.out.println("RAIL107_PLACE "+at+" block="+w.getBlockState(at)+" tick="+w.getGameTime());
 }
 static void press(BlockPos pos,String name,boolean legal){
  p.getInventory().selected=8;need(p.getMainHandItem().isEmpty()&&!powered(pos)&&w.getBlockState(pos).is(Blocks.STONE_BUTTON),"unpressed original button");
  checking=pos;label=name;beforeSound=buttonSounds;beforeSpark=sparks;pressAt=w.getGameTime();repeated=false;expectedSound=expectedSpark=legal&&fixed?1:0;
  var use=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,ray(pos,.06));
  need(use.consumesAction()&&powered(pos),"actual vanilla button pressed");
  if(pos.equals(WEST)||pos.equals(EAST))need(powered(new BlockPos(pos.getX(),90,3063)),"actual departure rail energized");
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
  p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(q.x+mx,90,q.z+mz,true));need(p.position().distanceTo(new Vec3(q.x+mx,90,q.z+mz))<.06,"native accepted walk");
  return false;
 }
 // Register this explicit private late LOWEST listener only after all production subscribers were installed.
 static void lateVeto(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e){
  if(!running||vetoMode==0||e.getEntity()!=p||!e.getPos().equals(WEST))return;
  int mode=vetoMode;vetoMode=0;vetoSeen++;
  if(mode==1)e.setCanceled(true);else e.setUseBlock(net.minecraftforge.eventbus.api.Event.Result.DENY);
  System.out.println("RAIL107_LATE_VETO mode="+mode+" game="+w.getGameTime());
 }
 static void vetoPress(int mode){
  p.getInventory().selected=8;need(!powered(WEST)&&p.getMainHandItem().isEmpty(),"unpressed actual button");
  vetoMode=mode;vetoSound=buttonSounds;vetoSpark=sparks;vetoAt=w.getGameTime();int before=vetoSeen;
  p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,ray(WEST,.06));
  need(vetoMode==0&&vetoSeen==before+1&&!powered(WEST),"actual late listener vetoed native press without powering");pump();need(buttonSounds==vetoSound&&sparks==vetoSpark,"actual veto no immediate cue");
 }
 static boolean vetoQuiet(){if(w.getGameTime()-vetoAt<3)return false;need(!powered(WEST)&&buttonSounds==vetoSound&&sparks==vetoSpark,"veto remains silent after deferred tick");return true;}
 @SubscribeEvent public static void reg(RegisterCommandsEvent e){
  if(!Boolean.getBoolean("riftstrata.qa.rail107"))return;
  e.getDispatcher().register(Commands.literal("rail107qa").requires(c->c.hasPermission(4)&&c.getEntity()==null).executes(c->{try{
   server=c.getSource().getServer();w=server.overworld();fixed=Boolean.getBoolean("riftstrata.qa.rail107.fixed");
   need(w.getSeed()==12001&&server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().endsWith("RailButton107Synthetic")&&w.players().isEmpty()&&w.getForcedChunks().isEmpty(),"exact isolated natural living donor");
   p=new ServerPlayer(server,w,new GameProfile(ID,"RailButton107Actor"));conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(conn,p);server.getConnection().getConnections().add(conn);
   p.teleportTo(w,2.5,90,3065.5,0,0);w.getChunkSource().move(p);
   need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getInventory().isEmpty()&&p.position().distanceTo(new Vec3(2.5,90,3065.5))<.01,"ordinary Survival setup at one disclosed admission");
   System.out.println("RAIL107_ADMISSION pos="+p.position()+" hp="+p.getHealth()+" nativePlayerTicket=true");
   // Single disclosed ordinary gear kit; no block writes or synthetic power changes.
   p.getInventory().setItem(0,new ItemStack(Items.IRON_PICKAXE));p.getInventory().setItem(1,new ItemStack(Items.POWERED_RAIL));p.getInventory().setItem(2,new ItemStack(Items.REDSTONE_TORCH));p.getInventory().setItem(3,new ItemStack(Items.RAIL));p.getInventory().setItem(4,new ItemStack(Items.STONE_BUTTON));
   net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,true,net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class,RailButton107::lateVeto);
   running=true;
  }catch(Throwable t){System.out.println("RAIL107_HOLD "+t);t.printStackTrace();finish();}return 1;}));
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(!running||e.phase!=TickEvent.Phase.END)return;
  try{
   p.doTick();pump();age++;
   need(p.isAlive()&&p.getHealth()>=9&&w.getForcedChunks().isEmpty(),"survival/no tickets age="+age+" hp="+p.getHealth()+" force="+w.getForcedChunks().size()+" pos="+p.position());
   need(age<1800,"bound age="+age+" stage="+stage+" pos="+p.position()+" westTick="+w.isPositionEntityTicking(WEST)+" eastTick="+w.isPositionEntityTicking(EAST));
   if(age%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}

   long now=w.getGameTime();
   switch(stage){
    case 0 -> {
       boolean wt=w.isPositionEntityTicking(WEST),et=w.isPositionEntityTicking(EAST);
       if(age%20==0)System.out.println("RAIL107_WAIT_READY age="+age+" pos="+p.position()+" westFULL="+(w.getChunkSource().getChunkNow(0,191)!=null)+" eastFULL="+(w.getChunkSource().getChunkNow(1,191)!=null)+" westTick="+wt+" eastTick="+et);
       need(age<240,"admission readiness timeout age="+age+" westTick="+wt+" eastTick="+et+" pos="+p.position());
       if(age<40||!wt||!et)return;
       var nativeChunk=w.getChunkSource().getChunkNow(0,191);var reg=w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);var st=nativeChunk.getStartForStructure(reg.get(new net.minecraft.resources.ResourceLocation("riftstrata","ancient_waystation")));
       need(st!=null&&st.isValid()&&!st.getPieces().isEmpty()&&st.getPieces().get(0) instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece piece&&piece.getPosition().equals(new BlockPos(0,88,3056))&&piece.getElement().toString().contains("waystation_living_railway"),"same actual natural FULL station root");
       readyLogged=true;System.out.println("RAIL107_READY both actual entity ticking and natural living root");
       need(w.getBlockState(GAP).isAir()&&w.getBlockState(TORCH).isAir()&&w.getBlockState(WEST).is(Blocks.STONE_BUTTON)&&w.getBlockState(EAST).is(Blocks.STONE_BUTTON),"actual pristine native railway");
       p.move(MoverType.PLAYER,new Vec3(0,-.03125,0));need(p.onGround()&&p.getY()==90,"actual floor settle");
       press(WEST,"west_original_gap",false);stage=1;}
    case 1 -> {if(checked())stage=2;}
    case 2 -> {if(move(11.5,3065.5)){place(GAP,1,Items.POWERED_RAIL);need(!powered(GAP),"actual unpowered middle");stage=3;}}
    case 3 -> {if(move(2.5,3065.5)){press(WEST,"west_middle_powered_rail_off",false);stage=4;}}
    case 4 -> {if(checked())stage=5;}
    case 5 -> {if(move(12.5,3065.5))stage=6;}
    case 6 -> {if(move(12.5,3061.5)){oldRepair=repairSounds;place(TORCH,2,Items.REDSTONE_TORCH);placedAt=now;stage=7;}}
    case 7 -> {if(now-placedAt<8)return;need(powered(GAP)&&w.getBlockState(TORCH.above()).getValue(BlockStateProperties.LIT)&&repairSounds==oldRepair+1&&repairSparks==1,"original placement echo still works independently");System.out.println("RAIL107_EXISTING_REPAIR_PASS");stage=8;}
    case 8 -> {if(move(12.5,3065.5))stage=9;}
    case 9 -> {if(move(2.5,3065.5)){press(WEST,"west_powered_gap",true);stage=10;}}
    case 10 -> {if(checked())stage=11;}
    case 11 -> {if(move(22.5,3065.5)){press(EAST,"east_powered_gap",true);stage=12;}}
    case 12 -> {if(checked())stage=13;}
    case 13 -> {if(move(11.5,3065.5)){
       p.getInventory().selected=0;var h=ray(GAP,.08);need(p.getMainHandItem().is(Items.IRON_PICKAXE),"ordinary pick");
       p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,GAP,h.getDirection(),1));
       mineAt=now;stage=14;}}
    case 14 -> {if(now-mineAt<12)return;
       if(!w.getBlockState(GAP).isAir())p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,GAP,Direction.UP,2));
       if(!w.getBlockState(GAP).isAir()){need(now-mineAt<50,"native ordinary pick did not remove rail");return;}
       need(p.getMainHandItem().getDamageValue()>0,"actual pick durability debit");place(GAP,3,Items.RAIL);need(w.getBlockState(GAP).is(Blocks.RAIL)&&w.getBlockState(GAP).getValue(net.minecraft.world.level.block.RailBlock.SHAPE)==RailShape.EAST_WEST,"native regular middle shape");stage=15;}
    case 15 -> {if(move(2.5,3065.5)){press(WEST,"west_regular_gap",true);stage=16;}}
    case 16 -> {if(checked())stage=17;}
    case 17 -> {vetoPress(1);stage=18;}
    case 18 -> {if(vetoQuiet()){vetoPress(2);stage=19;}}
    case 19 -> {if(vetoQuiet()){vetoPress(1);vetoPress(2);press(WEST,"west_two_vetoes_then_true_same_tick",true);stage=20;}}
    case 20 -> {if(checked()){need(vetoSeen==4,"late canceled DENY and same-tick replacement actually executed");System.out.println("RAIL107_VETO_PASS isolatedCancelAndDenyAndSameTickReplacement=true");stage=21;}}
    case 21 -> {if(move(3.5,3065.5)){place(OTHER,4,Items.STONE_BUTTON);press(OTHER,"unmarked_fixture_button",false);stage=22;}}
    case 22 -> {if(checked()){need(readyLogged&&repairSounds==1&&repairSparks==1&&buttonSounds==(fixed?4:0)&&sparks==(fixed?4:0),"actual final totals");System.out.println("RAIL107_PASS fixed="+fixed+" buttonSounds="+buttonSounds+" sparks="+sparks+" placement="+repairSounds+" 7cases originalNativeRail=true");finish();}}
   }
  }catch(Throwable t){System.out.println("RAIL107_HOLD "+t);t.printStackTrace();finish();}
 }
}
