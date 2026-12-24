package privateqa.tide108fish;
import java.util.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.GameType;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.item.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.animal.AbstractSchoolingFish;
import net.minecraft.world.phys.AABB;
import dev.riftstrata.world.abyss.SchoolingCurrent;
@Mod("privatetide108fish") @Mod.EventBusSubscriber(modid="privatetide108fish")
public final class SeepSwimFixture {
 static final UUID ID=UUID.fromString("67000000-0000-4000-8000-000000000067"),WET=UUID.fromString("10800000-0000-4000-8000-000000000001"),DRY=UUID.fromString("10800000-0000-4000-8000-000000000002");
 static final Vec3 START=new Vec3(369.5,28,-542.5);
 static final BlockPos CORE=new BlockPos(370,28,-544),UPPER=new BlockPos(370,57,-544),SURFACE=new BlockPos(370,60,-544);
 static ServerLevel w;static ServerPlayer p;static Connection c;static EmbeddedChannel wire;static Cod wet,dry;static int actualTicks;static long created=-1;static boolean terminal;
 static void out(String x){System.out.println("TIDE108_NATIVE "+x);}
 static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static boolean loadedPlainWater(int x,int y,int z){var ch=w.getChunkSource().getChunkNow(x>>4,z>>4);return ch!=null&&ch.getBlockState(new BlockPos(x,y,z)).is(Blocks.WATER);}
 static void actualSurface(){for(int x=366;x<=374;x++)for(int z=-548;z<=-540;z++){var ch=w.getChunkSource().getChunkNow(x>>4,z>>4);need(ch!=null,"actual surface all loaded");for(int y=60;y<=62;y++)need(ch.getBlockState(new BlockPos(x,y,z)).is(Blocks.WATER),"original natural surface water");for(int y=63;y<=64;y++)need(ch.getBlockState(new BlockPos(x,y,z)).isAir(),"original natural surface dry");}for(int x=369;x<=371;x++)for(int y=57;y<=58;y++)for(int z=-545;z<=-543;z++)need(loadedPlainWater(x,y,z),"actual upper aperture");}
 static Cod cod(UUID id,double x,double y,double z){need(w.getEntity(id)==null,"test UUID not already present");Cod f=EntityType.COD.create(w);need(f!=null,"native cod");f.setUUID(id);f.moveTo(x,y,z,0,0);f.setNoAi(true);need(w.noCollision(f,f.getBoundingBox()),"controlled origin true native water collision");need(w.addFreshEntity(f),"normal living entity join");return f;}
 @SubscribeEvent public static void start(ServerStartedEvent e){if(!Boolean.getBoolean("qa.tide.fish.current"))return;
  try{var server=e.getServer();w=server.overworld();var root=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();need(w.getSeed()==12001&&root.getFileName().toString().equals("TidalFish67Synthetic")&&root.toString().contains("rift108-fish-boundary-current")&&w.getForcedChunks().isEmpty()&&w.players().isEmpty()&&java.nio.file.Files.isRegularFile(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat")),"private genuine saved actor only");
  p=new ServerPlayer(server,w,new GameProfile(ID,"TidalFish67"));c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);server.getConnection().getConnections().add(c);need(p.position().distanceTo(START)<.01&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"cold original same actor");out("ACTUAL_COLD_LOGIN pos="+p.position()+" existingEffects="+p.getActiveEffects());}
  catch(Throwable x){x.printStackTrace();finish("HOLD setup "+x);}}
 @SubscribeEvent public static void player(TickEvent.PlayerTickEvent e){if(p!=null&&!terminal&&e.player==p&&e.phase==TickEvent.Phase.END)actualTicks++;}
 static void drain(){wire.runPendingTasks();Object q;while((q=wire.readOutbound())!=null)try{if(q instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));if(q instanceof ClientboundPlayerPositionPacket x)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(x.getId()));}finally{ReferenceCountUtil.release(q);}}
 static boolean free(Cod f){return f.isAlive()&&f.isInWater()&&!f.fromBucket()&&!f.isPersistenceRequired()&&!f.hasCustomName();}
 static void finish(String s){if(terminal)return;terminal=true;out("RESULT "+s+" actualTicks="+actualTicks+" sameActor="+ID+" health="+(p==null?null:p.getHealth()));if(wet!=null)wet.discard();if(dry!=null)dry.discard();if(p!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}out("COMPLETE_FOR_STOP");}
 static void velocityTest(BlockPos origin,boolean restored){var query=new AABB(origin).inflate(5);need(query.intersects(wet.getBoundingBox())&&query.intersects(dry.getBoundingBox()),"same real query contains both");
  int population=w.getEntitiesOfClass(AbstractSchoolingFish.class,query,f->f.isAlive()&&f.isInWater()&&!f.fromBucket()&&!f.isPersistenceRequired()&&!f.hasCustomName()).size();need(population<=16,"bounded candidate population not truncated");
  need(free(wet)&&free(dry),"both actual stale native wet flags admitted");wet.setDeltaMovement(Vec3.ZERO);dry.setDeltaMovement(Vec3.ZERO); // explicitly controlled initial velocity only
  Vec3 d=Vec3.atCenterOf(origin).subtract(wet.position()).multiply(1,restored?0:.2,1);need(d.lengthSqr()>2&&d.lengthSqr()<=25,"wet positive eligible");
  Vec3 neg=Vec3.atCenterOf(origin).subtract(dry.position()).multiply(1,restored?0:.2,1);need(neg.lengthSqr()>2&&neg.lengthSqr()<=25,"dry would otherwise be eligible");
  Vec3 expected=d.normalize().scale(.09*.95);Vec3 dryExpected=neg.normalize().scale(.09*.95);
  need(dryExpected.lengthSqr()>1e-8&&dry.getBoundingBox().maxY>63,"dry body actually intersects original air");
  out("BEFORE "+(restored?"actual restored upper":"shared pulse at controlled surface")+" dryPos="+dry.position()+" dryBox="+dry.getBoundingBox()+" staleWet="+dry.isInWater()+" wouldChange="+dryExpected+" wetExpected="+expected+" candidates="+population);
  if(restored)SchoolingCurrent.nudgeRestored(w,CORE,UPPER);else SchoolingCurrent.nudge(w,origin,5,2,.09,.95);
  need(wet.getDeltaMovement().distanceToSqr(expected)<1e-12,"real wet positive not nudged; cannot infer dry guard");
  need(dry.getDeltaMovement().lengthSqr()<1e-14,"real dry-crossing fish was nudged");
  out("ACTUAL_BOUNDARY_PASS restored="+restored+" staleWet="+dry.isInWater()+" dryVelocity="+dry.getDeltaMovement()+" wetVelocity="+wet.getDeltaMovement());
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||p==null||terminal)return;try{drain();need(actualTicks<220&&p.getHealth()==20&&p.isAlive()&&w.getForcedChunks().isEmpty(),"same actor safety bounded, no force");if(!w.isPositionEntityTicking(UPPER)||!w.isPositionEntityTicking(SURFACE)||actualTicks<5)return;
  if(created<0){actualSurface();wet=cod(WET,372.5,60.5,-544.5);dry=cod(DRY,367.5,61.8,-544.5);created=w.getGameTime();out("CONTROLLED two native cod initially wet noAI, no natural spawn claim, unchanged native water/air geometry");return;}
  if(w.getGameTime()-created<2||!free(wet)||!free(dry)){need(w.getGameTime()-created<20,"native wet flags did not initialize");return;}
  double dy=62.85-dry.getY();need(dy>0&&dy<2,"controlled short native rise");dry.move(MoverType.SELF,new Vec3(0,dy,0));need(dry.getBoundingBox().minY<63&&dry.getBoundingBox().maxY>63&&Math.abs(dry.getY()-62.85)<.03&&dry.isInWater(),"native partial surface crossing while previous wet flag remains");velocityTest(UPPER,true);
  double rise=63.05-dry.getY();dry.move(MoverType.SELF,new Vec3(0,rise,0));need(dry.getBoundingBox().minY>63&&dry.isInWater(),"native whole dry same-tick previous wet flag");velocityTest(SURFACE,false);finish("PASS true partial and whole dry native same-tick fish rejected while wet positive nudged; controlled test only");
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
}
