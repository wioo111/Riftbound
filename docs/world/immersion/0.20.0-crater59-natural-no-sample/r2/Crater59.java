package privateqa.farrift;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("farrift62coldqa") @Mod.EventBusSubscriber(modid="farrift62coldqa")
public final class Crater59 {
 static final UUID ID=UUID.fromString("f9b9d491-4e60-423c-9611-0000000059c7");
 static final BlockPos STAND=new BlockPos(24,85,190);
 static MinecraftServer server;static ServerLevel w;static ServerPlayer p;static Connection conn;static EmbeddedChannel wire;static boolean running;
 static int age,readyAt=-1;static final Set<Long> observed=new HashSet<>();static final ArrayList<BlockPos> scars=new ArrayList<>();
 static void need(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
 static void drain(){wire.runPendingTasks();Object m;while((m=wire.readOutbound())!=null)try{
   if(m instanceof ClientboundPlayerPositionPacket x)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(x.getId()));
   else if(m instanceof ClientboundKeepAlivePacket x)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(x.getId()));
 }finally{ReferenceCountUtil.release(m);}}
 static void finish(){running=false;if(p!=null){server.getConnection().getConnections().remove(conn);server.getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;}}
 @SubscribeEvent public static void command(RegisterCommandsEvent e){
  if(!Boolean.getBoolean("riftstrata.qa.crater59"))return;
  e.getDispatcher().register(Commands.literal("crater59qa").requires(c->c.hasPermission(4)&&c.getEntity()==null).executes(c->{try{
   server=c.getSource().getServer();w=server.overworld();
   need(w.getSeed()==2029&&server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().endsWith("Crater59Synthetic")&&w.players().isEmpty()&&w.getForcedChunks().isEmpty()&&w.getDifficulty()==net.minecraft.world.Difficulty.NORMAL,"exact isolated old fresh seed donor");
   p=new ServerPlayer(server,w,new GameProfile(ID,"Crater59Actor"));conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(conn,p);server.getConnection().getConnections().add(conn);
   need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getHealth()==20&&p.position().distanceTo(new Vec3(24.5,85,190.5))<.06&&p.getInventory().isEmpty(),"same actual saved R1 ordinary survival frontier actor; no teleport or kit");
   w.getChunkSource().move(p);
   running=true;
   System.out.println("CRATER59_SETUP seed=2029 oldKnownFrontier="+STAND+" newBound=x[-3,5] z[13,15] noForce=true noFeatureInvocation=true sameActorColdRejoin actual="+p.position());
  }catch(Throwable t){System.out.println("CRATER59_HOLD "+t);t.printStackTrace();finish();}return 1;}));
 }
 static boolean natural(BlockState b){return b.getFluidState().isEmpty()&&!b.hasBlockEntity()&&(b.is(Blocks.DIRT)||b.is(Blocks.GRASS_BLOCK)||b.is(Blocks.STONE)||b.is(Blocks.ANDESITE));}
 static boolean match(LevelChunk ch,BlockPos origin){
  var biome=w.getBiome(origin);
  if(!(biome.is(Biomes.PLAINS)||biome.is(Biomes.SUNFLOWER_PLAINS)||biome.is(Biomes.WINDSWEPT_HILLS)))return false;
  if(origin.getY()<=w.getSeaLevel()+1)return false;
  for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
    BlockPos q=origin.offset(dx,-1,dz);var top=ch.getBlockState(q);var sub=ch.getBlockState(q.below());
    boolean scar=dx*dx+dz*dz<=4,hollow=Math.abs(dx)+Math.abs(dz)<=1;
    if(!ch.getBlockState(q.above()).isAir()||!ch.getBlockState(q.above(2)).isAir())return false;
    if(hollow){if(!top.isAir()||!sub.is(Blocks.COBBLED_DEEPSLATE))return false;}
    else if(scar){if(!top.is(Blocks.COARSE_DIRT)||!natural(sub))return false;}
    else if(!natural(top)||!natural(sub))return false;
  }
  return true;
 }
 static void scan(LevelChunk ch){
  int cx=ch.getPos().x,cz=ch.getPos().z;long pos=ch.getPos().toLong();
  if(!observed.add(pos))return;
  boolean structureFree=ch.getAllStarts().isEmpty()&&ch.getAllReferences().isEmpty();
  int legalBiome=0;
  if(structureFree)for(int dx=3;dx<=12;dx++)for(int dz=3;dz<=12;dz++){
    int x=cx*16+dx,z=cz*16+dz;
    int surface=ch.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
    for(int h=surface-1;h<=surface+2;h++){
     BlockPos origin=new BlockPos(x,h+2,z);
     if(!ch.getBlockState(origin.below(2)).is(Blocks.COBBLED_DEEPSLATE))continue;
     if(match(ch,origin)){if(!scars.contains(origin)){scars.add(origin);System.out.println("CRATER59_REAL_TYPED origin="+origin+" home="+ch.getPos()+" noStructure=true 5hollow8rim49guard=true");}}
    }
    var b=w.getBiome(new BlockPos(x,surface,z));if(b.is(Biomes.PLAINS)||b.is(Biomes.SUNFLOWER_PLAINS)||b.is(Biomes.WINDSWEPT_HILLS))legalBiome++;
  }
  System.out.println("CRATER59_NEW_FULL chunk="+cx+","+cz+" structureFree="+structureFree+" eligibleBiomeSurfacePoints="+legalBiome);
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(!running||e.phase!=TickEvent.Phase.END)return;
  try{p.doTick();drain();++age;need(p.isAlive()&&p.getHealth()>=9&&w.getForcedChunks().isEmpty(),"native safety/no tickets");
   if(age%20!=0)return;
   p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);
   boolean tick=w.isPositionEntityTicking(STAND);
   int nativeFull=0;for(int x=-3;x<=5;x++)for(int z=13;z<=15;z++)if(w.getChunkSource().getChunkNow(x,z)!=null)nativeFull++;
   if(age%60==0)System.out.println("CRATER59_WAIT_READY age="+age+" actual="+p.position()+" frontierFULL="+(w.getChunkSource().getChunkNow(1,11)!=null)+" entityTick="+tick+" nativeNewFULL="+nativeFull);
   if(!tick){need(age<360,"frontier readiness timeout, actual newFULL="+nativeFull);return;}
   need(p.blockPosition().equals(STAND)&&w.getBlockState(STAND.below()).is(Blocks.GRASS_BLOCK)&&w.noCollision(p,p.getBoundingBox())&&!p.noPhysics,"real original frontier standing geometry");
   if(readyAt<0){p.move(net.minecraft.world.entity.MoverType.PLAYER,new Vec3(0,-.25,0));need(p.onGround()&&Math.abs(p.getY()-85)<.001&&w.noCollision(p,p.getBoundingBox()),"actual native standing");
    readyAt=age;System.out.println("CRATER59_READY true player entityTick and natural frontier actual="+p.position());}
   for(int x=-3;x<=5;x++)for(int z=13;z<=15;z++){var ch=w.getChunkSource().getChunkNow(x,z);if(ch!=null)scan(ch);}
   if(!scars.isEmpty()){System.out.println("CRATER59_PASS newFull="+observed.size()+" exactScars="+scars);finish();}
   else if(age-readyAt>=1200){System.out.println("CRATER59_NO_SAMPLE genuine finite vanilla residency newFull="+observed.size()+" /27, no exact natural crater");finish();}

  }catch(Throwable t){System.out.println("CRATER59_HOLD "+t);t.printStackTrace();finish();}
 }
}
