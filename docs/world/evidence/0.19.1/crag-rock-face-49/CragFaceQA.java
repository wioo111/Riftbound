package privateqa.ecology;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.world.underground.CragBurrower;
@Mod("cragface49qa") public final class CragFaceQA{
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;CragBurrower m;BlockPos center;boolean wall;long start,firstWarn=-1,last;int eligible;boolean prevGround;
 static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static void log(String s){System.out.println("CRAGFACE49_"+s);}
 public CragFaceQA(){if(Boolean.getBoolean("riftstrata.qa.cragface")){MinecraftForge.EVENT_BUS.addListener(this::commands);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 void commands(RegisterCommandsEvent e){
  for(String a:List.of("open","rock"))e.getDispatcher().register(Commands.literal("cragface"+a).requires(c->c.getEntity()==null&&c.hasPermission(4)).executes(c->{
   try{w=c.getSource().getServer().overworld();need(w.getSeed()==12001L&&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("CragFace49Synthetic")&&w.getForcedChunks().isEmpty(),"fresh authorized arena only");setup(a.equals("rock"));}
   catch(Throwable x){stop("HOLD "+x);}return 1;
  }));
 }
 void setup(boolean useWall){
  need(m==null&&p==null&&w.players().isEmpty()&&w.getDifficulty()==net.minecraft.world.Difficulty.NORMAL,"Normal and fresh solo trial");
  wall=useWall;center=new BlockPos(wall?98:62,181,208);
  for(var q:BlockPos.betweenClosed(center.offset(-5,-1,-6),center.offset(5,2,6)))need(w.hasChunkAt(q)&&w.getBlockState(q).isAir(),"test sky arena only, no overwriting terrain "+q);
  for(var q:BlockPos.betweenClosed(center.offset(-5,-1,-6),center.offset(5,-1,6)))w.setBlock(q,Blocks.OAK_PLANKS.defaultBlockState(),3);
  if(wall)for(var q:BlockPos.betweenClosed(center.offset(1,0,-5),center.offset(1,1,5)))w.setBlock(q,Blocks.STONE.defaultBlockState(),3);
  var game=new GameProfile(UUID.fromString(wall?"49505100-0000-4000-8000-000000000049":"49505100-0000-4000-8000-000000000048"),wall?"CragFaceRock":"CragFaceOpen");
  need(!java.nio.file.Files.exists(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(game.getId()+".dat")),"new actor");
  p=new ServerPlayer(w.getServer(),w,game);p.moveTo(center.getX()+.5,center.getY(),center.getZ()+3.5,180,0);
  var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();w.getServer().getPlayerList().placeNewPlayer(c,p);w.getServer().getConnection().getConnections().add(c);
  need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"actual Survival");
  var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","crag_burrower"));
  m=(CragBurrower)type.create(w);need(m!=null,"registered original creature");m.moveTo(center.getX()+.5,center.getY(),center.getZ()+.5,0,0);
  need(w.noCollision(m)&&w.addFreshEntity(m),"exact one controlled behavior mob (not NATURAL)");
  start=w.getGameTime();last=start;firstWarn=-1;eligible=0;prevGround=false;
  log("SETUP mode="+(wall?"rock":"open")+" UUID="+m.getUUID()+" artificial plank floor; only rock arm has side wall; no target/AI mutation");
 }
 boolean nearRock(){
  for(Direction d:Direction.Plane.HORIZONTAL){var q=m.blockPosition().relative(d);if(!w.hasChunkAt(q))continue;var s=w.getBlockState(q);
   if((s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(Blocks.BLACKSTONE))&&s.isFaceSturdy(w,q,d.getOpposite()))return true;
  }return false;
 }
 @SuppressWarnings("unchecked") int phase()throws ReflectiveOperationException{
  var f=CragBurrower.class.getDeclaredField("PHASE");f.setAccessible(true);return m.getEntityData().get((EntityDataAccessor<Integer>)f.get(null));
 }
 void tick(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||m==null)return;
  try{long now=w.getGameTime();need(now>=last,"world time must not reverse");if(now==last)return;last=now;
   wire.runPendingTasks();Object o;ClientboundPlayerPositionPacket t=null;
   while((o=wire.readOutbound())!=null)try{if(o instanceof ClientboundPlayerPositionPacket x)t=x;if(o instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));}finally{ReferenceCountUtil.release(o);}
   if(t!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
   need(p.isAlive()&&m.isAlive()&&m.level()==w&&p.level()==w,"same live actor and controlled original creature");
   need(w.isPositionEntityTicking(m.blockPosition()),"actual entity ticking");
   boolean rock=nearRock(); int ph=phase();boolean grounded=m.onGround();
   if(m.getTarget()==p&&grounded&&!m.isInWater()&&m.distanceToSqr(p)<=25&&Math.abs(m.getY()-p.getY())<1.3&&m.hasLineOfSight(p)&&rock==wall)eligible++;
   if(ph==1&&firstWarn<0){firstWarn=now;need(rock==wall&&(grounded||prevGround),"actual wind-up site mismatch");log("WINDUP wall="+wall+" rock="+rock+" actorHp="+p.getHealth()+" game="+now+" mob="+m.getUUID()+" eligible="+eligible);}
   if(ph==2){
    need(firstWarn>=0&&now-firstWarn>=10,"actual lead time before dash");
    need(!Boolean.getBoolean("riftstrata.qa.cragface.patched")||wall,"patched animal rushed without any rock face at start");
    stop("PASS actual windup/dash wall="+wall+" delay="+(now-firstWarn)+" HP="+p.getHealth());return;
   }
   if(!wall&&Boolean.getBoolean("riftstrata.qa.cragface.patched")&&eligible>=65){
    need(firstWarn<0&&p.getHealth()==20,"no open-ground onset/dash/damage despite true opportunities");stop("PASS patched open-ground no attack windows="+eligible);return;
   }
   if(now-start>300)throw new IllegalStateException("bounded trial lacked qualifying window evidence; wall="+wall+" eligible="+eligible+" phase="+ph);
   prevGround=grounded;
  }catch(Throwable x){stop("HOLD "+x);}
 }
 void stop(String s){
  log(s);if(m!=null){m.discard();m=null;}
  if(p!=null&&wire!=null){w.getServer().getConnection().getConnections().remove(p.connection.connection);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;wire=null;}
 }
}
