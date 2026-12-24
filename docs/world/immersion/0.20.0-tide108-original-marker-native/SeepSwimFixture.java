package privateqa.tide108;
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
@Mod("privatetide108") @Mod.EventBusSubscriber(modid="privatetide108")
public final class SeepSwimFixture {
 static final UUID ID=UUID.fromString("67000000-0000-4000-8000-000000000067");
 static final Vec3 START=new Vec3(369.5,28,-542.5);
 static final Vec3[] GOALS={new Vec3(369.5,28,-544.5),new Vec3(370.5,28,-544.5),new Vec3(370.5,27,-544.5)};
 static final BlockPos CORE=new BlockPos(370,28,-544), GAP=new BlockPos(370,28,-542), FRAME=new BlockPos(370,28,-546);
 static final long EXPIRY=2680;
 static ServerLevel w;static ServerPlayer p;static Connection c;static EmbeddedChannel wire;
 static int phase,leg,steps,actualTicks,pulses,pulseBefore,input=1,stopAfter;static long pulseAt=-1,digStart=-1;
 static boolean terminal; static float progress;static Direction face;
 static void out(String x){System.out.println("TIDE108_NATIVE "+x);}
 static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static boolean active(){var ch=w.getChunkSource().getChunkNow(23,-34);return ch!=null&&ch.getBlockEntities().get(CORE) instanceof net.minecraft.world.level.block.entity.ConduitBlockEntity co&&co.isActive();}
 static CompoundTag row() throws Exception {var m=Class.forName("dev.riftstrata.world.echoes.TidalEcho$Data").getDeclaredMethod("get",ServerLevel.class);m.setAccessible(true);var d=(net.minecraft.world.level.saveddata.SavedData)m.invoke(null,w);for(var t:d.save(new CompoundTag()).getList("Cores",10)){var q=(CompoundTag)t;if(q.getLong("Pos")==CORE.asLong()&&q.getLong("Gap")==GAP.asLong())return q;}return new CompoundTag();}
 static boolean canonical() throws Exception {var m=Class.forName("dev.riftstrata.world.echoes.TidalEcho").getDeclaredMethod("naturalCoreForGap",ServerLevel.class,BlockPos.class);m.setAccessible(true);Object site=m.invoke(null,w,GAP);var a=site.getClass().getDeclaredMethod("core");a.setAccessible(true);return CORE.equals(a.invoke(site));}
 static long plan(long now,int ticks){for(long t=EXPIRY-500;t<EXPIRY;t+=100)if(t%40==20&&t-1-ticks>=now+2)return t;return -1;}
 @SubscribeEvent public static void start(ServerStartedEvent e){
  if(!Boolean.getBoolean("qa.tide.current"))return;
  try{var server=e.getServer();w=server.overworld();var root=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();need(w.getSeed()==12001&&root.getFileName().toString().equals("TidalFish67Synthetic")&&root.toString().contains("rift108-marker-current")&&w.getForcedChunks().isEmpty()&&w.players().isEmpty()&&java.nio.file.Files.isRegularFile(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat")),"private genuine saved actor only");
  p=new ServerPlayer(server,w,new GameProfile(ID,"TidalFish67"));c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);server.getConnection().getConnections().add(c);
  need(p.position().distanceTo(START)<.01&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getInventory().getItem(0).is(Items.GLASS_BOTTLE)&&p.getInventory().getItem(0).getCount()==1,"original cold actor exact");
  out("ACTUAL_COLD_LOGIN "+p.position()+" uuid="+ID+" existingEffects="+p.getActiveEffects()+" originalHand="+p.getMainHandItem());
  }catch(Throwable x){x.printStackTrace();finish("HOLD setup "+x);}
 }
 @SubscribeEvent public static void player(TickEvent.PlayerTickEvent e){if(p!=null&&!terminal&&e.player==p&&e.phase==TickEvent.Phase.END)actualTicks++;}
 static void drain(){wire.runPendingTasks();Object q;while((q=wire.readOutbound())!=null){try{if(q instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));if(q instanceof ClientboundPlayerPositionPacket x)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(x.getId()));if(q instanceof ClientboundLevelParticlesPacket b&&b.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.BUBBLE&&b.getCount()==8&&b.getX()==370.5&&b.getY()==28.6&&b.getZ()==-543.5)pulses++;}finally{ReferenceCountUtil.release(q);}}}
 static void finish(String r){if(terminal)return;terminal=true;out("RESULT "+r+" steps="+steps+" nativeTicks="+actualTicks+" pulse="+pulseAt+" health="+(p==null?null:p.getHealth())+" pos="+(p==null?null:p.position()));if(p!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}out("COMPLETE_FOR_STOP");}
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||p==null||terminal)return;try{drain();long now=w.getGameTime();need(now<EXPIRY&&p.isAlive()&&p.getHealth()==20&&w.getForcedChunks().isEmpty()&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"original timeline/actor/force");
  if(!w.isPositionEntityTicking(CORE)||!w.isPositionEntityTicking(FRAME)||actualTicks<5)return;
  need(w.getBlockState(GAP).is(Blocks.PRISMARINE)&&w.getBlockState(CORE).is(Blocks.CONDUIT),"original repair and core preserved");
  if(phase==0){need(row().getBoolean("Active")&&row().getLong("Expiry")==EXPIRY&&canonical()&&w.getBlockState(FRAME).is(Blocks.PRISMARINE),"same original ledger/marker");if(!active()){need(now<2300,"native conduit not yet ticked");return;}phase=1;out("COLD_READY t="+now+" expiry="+EXPIRY+" active="+active());}
  if(phase==1){Vec3 before=p.position(),d=GOALS[leg].subtract(before);need(p.isInWater(),"actual wet route");
   if(d.length()>.055){p.setSprinting(true);p.setSwimming(true);Vec3 mv=d.normalize().scale(Math.min(.18,d.length()));p.move(MoverType.SELF,mv);need(p.position().distanceTo(before)>=mv.length()*.6,"actual route collision "+before);steps++;return;}
   out("NATIVE_WAYPOINT "+leg+" "+p.position());if(++leg<GOALS.length)return;phase=2;p.setSprinting(false);p.setSwimming(false);return;}
  if(phase>=2&&phase<=4){p.setSprinting(false);p.setSwimming(false);p.move(MoverType.SELF,new Vec3(0,-.03125,0));need(p.position().distanceTo(GOALS[2])<.17,"native mine stand");}
  if(phase==2){if(!p.onGround())return;
   var hit=w.clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(FRAME),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
   need(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(FRAME)&&p.getEyePosition().distanceToSqr(hit.getLocation())<16&&w.mayInteract(p,FRAME)&&w.getWorldBorder().isWithinBounds(FRAME),"native exact fingerprint interaction");
   face=hit.getDirection();int empty=-1;for(int i=0;i<9;i++)if(p.getInventory().getItem(i).isEmpty()){empty=i;break;}
   need(empty>=0,"original empty hand slot");p.getInventory().selected=empty;
   progress=w.getBlockState(FRAME).getDestroyProgress(p,w,FRAME);need(progress>0&&Float.isFinite(progress),"native hand speed");stopAfter=(int)Math.ceil(1.0/progress)+2;out("HAND_PROGRESS native="+progress+" held="+stopAfter);
   if(stopAfter>300||plan(now,stopAfter)<0){need(Boolean.getBoolean("qa.tide.marker.iron"),"hand cannot finish before original deadline");p.getInventory().setItem(empty,new ItemStack(Items.IRON_PICKAXE));progress=w.getBlockState(FRAME).getDestroyProgress(p,w,FRAME);stopAfter=(int)Math.ceil(1.0/progress)+2;out("CONTROLLED_ONE_IRON_PICKAXE no acquisition claim progress="+progress);}
   need(stopAfter>0&&stopAfter<=300&&Float.isFinite(progress),"native dig budget");pulseAt=plan(now,stopAfter);need(pulseAt>0,"no valid upcoming pulse");phase=3;out("SCHEDULE hold="+stopAfter+" pulse="+pulseAt);}
  if(phase==3){need(canonical()&&active()&&row().getLong("Expiry")==EXPIRY,"original marker still admitted");if(now<pulseAt-1-stopAfter)return;need(now==pulseAt-1-stopAfter,"missed exact start");p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,FRAME,face,input++));digStart=now;phase=4;out("NATIVE_BREAK_START marker="+FRAME+" t="+now);}
  if(phase==4){if(w.getBlockState(FRAME).is(Blocks.PRISMARINE)&&now==pulseAt-1){need(canonical()&&active()&&row().getLong("Expiry")==EXPIRY,"actual before STOP");pulseBefore=pulses;p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,FRAME,face,input++));out("NATIVE_BREAK_STOP held="+(now-digStart));}
   if(!w.getBlockState(FRAME).is(Blocks.PRISMARINE)){need(!canonical()&&active()&&row().getLong("Expiry")==EXPIRY,"native destroyed marker canonical mismatch while engine active");out("MARKER_REMOVED t="+now+" active="+active()+" canonical=false gap="+w.getBlockState(GAP));phase=5;need(now==pulseAt-1,"actual destruction did not align with original pulse");return;}
   need(now<pulseAt,"real marker destruction failed in window");}
  if(phase==5&&now>=pulseAt){boolean still=active();out("MARKER_POST t="+now+" active="+still+" canonical="+canonical()+" row="+row()+" priorPulses="+pulseBefore+" currentPulses="+pulses);need(now==pulseAt&&still&&!canonical()&&!row().contains("Expiry",4)&&pulses==pulseBefore&&w.getBlockState(GAP).is(Blocks.PRISMARINE)&&w.getBlockState(CORE).is(Blocks.CONDUIT),"marker-specific DROP before vanilla refresh");finish("PASS original fingerprint removed while actual Conduit active, original repair preserved");}
  }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}
 }
}
