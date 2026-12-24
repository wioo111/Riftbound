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
 static boolean running,fixed=true;static String inventoryAtJoin;static long quietAt;static boolean readyLogged;static int age,stage,buttonSounds,sparks,repairSounds,repairSparks,expectedSound,expectedSpark;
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
 @SubscribeEvent public static void reg(RegisterCommandsEvent e){
  if(!Boolean.getBoolean("riftstrata.qa.rail107"))return;
  e.getDispatcher().register(Commands.literal("rail107qa").requires(c->c.hasPermission(4)&&c.getEntity()==null).executes(c->{try{
   server=c.getSource().getServer();w=server.overworld();fixed=true;
   need(w.getSeed()==12001&&server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().endsWith("RailButton107Synthetic")&&w.players().isEmpty()&&w.getForcedChunks().isEmpty(),"exact isolated natural living donor");
   p=new ServerPlayer(server,w,new GameProfile(ID,"RailButton107Actor"));conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(conn,p);server.getConnection().getConnections().add(conn);
   need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.position().distanceTo(new Vec3(3.5,90,3065.5))<.06,"same actual B saved player without teleport");
   need(p.getInventory().getItem(0).is(Items.IRON_PICKAXE)&&p.getInventory().getItem(0).getDamageValue()>0,"same native tool durability");
   inventoryAtJoin=p.getInventory().save(new net.minecraft.nbt.ListTag()).toString();
   System.out.println("RAIL107_ADMISSION actualColdSameActor pos="+p.position()+" hp="+p.getHealth()+" inv="+inventoryAtJoin);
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
       need(w.getBlockState(GAP).is(Blocks.RAIL)&&w.getBlockState(GAP).getValue(net.minecraft.world.level.block.RailBlock.SHAPE)==RailShape.EAST_WEST
          &&w.getBlockState(TORCH).is(Blocks.REDSTONE_TORCH)&&w.getBlockState(TORCH).getValue(BlockStateProperties.LIT)
          &&w.getBlockState(TORCH.above()).is(Blocks.REDSTONE_LAMP)&&w.getBlockState(TORCH.above()).getValue(BlockStateProperties.LIT)
          &&w.getBlockState(WEST).is(Blocks.STONE_BUTTON)&&w.getBlockState(EAST).is(Blocks.STONE_BUTTON)&&w.getBlockState(OTHER).is(Blocks.STONE_BUTTON)
          &&!powered(WEST)&&!powered(EAST)&&!powered(OTHER),"actual B persisted rail/torch/lamp and released buttons");
       need(buttonSounds==0&&sparks==0&&repairSounds==0&&repairSparks==0,"no replay from process or join");
       p.move(MoverType.PLAYER,new Vec3(0,-.03125,0));need(p.onGround()&&p.getY()==90,"actual floor settle");
       quietAt=now;stage=1;}
    case 1 -> {need(buttonSounds==0&&sparks==0&&repairSounds==0&&repairSparks==0,"no cold replay");
       if(now-quietAt<120)return;
       System.out.println("RAIL107_COLD_QUIET realTicks="+(now-quietAt)+" zeroCue=true");stage=2;}
    case 2 -> {if(move(2.5,3065.5)){press(WEST,"cold_original_west",true);stage=3;}}
    case 3 -> {if(checked())stage=4;}
    case 4 -> {if(move(22.5,3065.5)){press(EAST,"cold_original_east",true);stage=5;}}
    case 5 -> {if(checked())stage=6;}
    case 6 -> {if(move(3.5,3065.5)){press(OTHER,"cold_existing_unmarked",false);stage=7;}}
    case 7 -> {if(checked()){
       need(buttonSounds==2&&sparks==2&&repairSounds==0&&repairSparks==0&&inventoryAtJoin.equals(p.getInventory().save(new net.minecraft.nbt.ListTag()).toString()),"no replay, exact two genuine cues and untouched items");
       System.out.println("RAIL107_PASS cold=true twoOriginalButtons=true unmarkedSilent=true inventoryUnchanged=true buttonSounds="+buttonSounds+" sparks="+sparks+" placement="+repairSounds+" sameActor="+p.getUUID());finish();}}

   }
  }catch(Throwable t){System.out.println("RAIL107_HOLD "+t);t.printStackTrace();finish();}
 }
}
