package privateqa.trail271;
import java.util.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.stats.Stats;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
@Mod("trail271qa") public final class TrailProbe {
 static final BlockPos[] STANDS={new BlockPos(78,68,220),new BlockPos(78,64,220)};
 static final BlockPos[] TARGETS={new BlockPos(78,68,221),new BlockPos(78,64,219)};
 static final BlockPos[] REPEATS={new BlockPos(78,69,221),new BlockPos(78,65,219)};
 static final Block[] TYPES={Blocks.BIRCH_LOG,Blocks.STONE};
 static final UUID ID=UUID.fromString("27127100-0000-4000-8000-000000000271");
 ServerLevel w;ServerPlayer p;Connection conn;EmbeddedChannel wire;int site,phase,t,age,sequence,vetoSeen,cues,before,initialStat;boolean veto,fixed;BlockPos target;
 static void ck(boolean b,String m){if(!b)throw new IllegalStateException(m);}
 static void log(String s){System.out.println("NATIVE_TRAIL271 "+s);}
 public TrailProbe(){if(Boolean.getBoolean("trail271.native")){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 void start(ServerStartedEvent e){try{var s=e.getServer();w=s.overworld();fixed=Boolean.getBoolean("trail271.fixed");
  ck(w.getSeed()==12001&&s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Trail271Synthetic")&&w.getForcedChunks().isEmpty()&&!java.nio.file.Files.exists(s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat")),"sealed natural vanilla seed/new actor");
  p=new ServerPlayer(s,w,new GameProfile(ID,"Trail271QA"));conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(conn,p);s.getConnection().getConnections().add(conn);
  ck(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getInventory().isEmpty(),"ordinary new survivor");
  p.getInventory().setItem(0,new ItemStack(Items.IRON_AXE));p.getInventory().setItem(1,new ItemStack(Items.IRON_PICKAXE));
  MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,BlockEvent.BreakEvent.class,this::lateVeto);
  admit();log("START private real two natural block cases, ordinary tool kit, explicit local case admissions");
 }catch(Throwable x){hold(x);}}
 void admit(){var q=STANDS[site];p.teleportTo(w,q.getX()+.5,q.getY(),q.getZ()+.5,0,0);w.getChunkSource().move(p);p.getInventory().selected=site;target=TARGETS[site];next(1);log("CONTROLLED_CASE_ADMISSION "+site+" "+q);}
 void lateVeto(BlockEvent.BreakEvent e){if(veto&&e.getPlayer()==p&&e.getPos().equals(target)){e.setCanceled(true);veto=false;vetoSeen++;log("ACTUAL_LATE_CANCEL "+target);}}
 void drain(){wire.runPendingTasks();Object q;while((q=wire.readOutbound())!=null)try{if(q instanceof ClientboundPlayerPositionPacket pos)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));else if(q instanceof ClientboundKeepAlivePacket ping)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(ping.getId()));else if(q instanceof ClientboundSystemChatPacket msg&&msg.overlay()&&Component.Serializer.toJson(msg.content()).contains("riftstrata.long_night.trail.")){cues++;log("ACTUAL_FIRST_CUE "+Component.Serializer.toJson(msg.content()));}}finally{ReferenceCountUtil.release(q);}}
 boolean done(){var id=new ResourceLocation("riftstrata","long_night/trail/"+(site==0?"wood":"mine"));var a=w.getServer().getAdvancements().getAdvancement(id);ck(a!=null,"actual advancement exists");return p.getAdvancements().getOrStartProgress(a).isDone();}
 int stat(){return p.getStats().getValue(Stats.BLOCK_MINED.get(TYPES[site]));}
 void next(int ph){phase=ph;t=0;}
 BlockHitResult ray(BlockPos q){Vec3 eye=p.getEyePosition();for(double x:new double[]{.1,.5,.9})for(double y:new double[]{.12,.4,.8})for(double z:new double[]{.1,.5,.9}){Vec3 aim=Vec3.atLowerCornerOf(q).add(x,y,z),d=aim.subtract(eye);var hit=w.clip(new ClipContext(eye,aim.add(d.normalize().scale(.02)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));if(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(q)&&eye.distanceToSqr(hit.getLocation())<20.25)return hit;}throw new IllegalStateException("actual block ray absent "+q);}
 void beginBreak(){ck(w.getBlockState(target).is(TYPES[site]),"original actual target");var hit=ray(target);p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,target,hit.getDirection(),++sequence));}
 void stopBreak(){var hit=ray(target);p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,target,hit.getDirection(),++sequence));}
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase==0)return;try{p.doTick();drain();t++;ck(++age<900&&p.isAlive()&&p.getHealth()>=9&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&w.getForcedChunks().isEmpty(),"bounded live no forced player");if(age%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
 switch(phase){
 case 1:if(t<40||!w.isPositionEntityTicking(target))return;ck(!done()&&w.getBlockState(target).is(TYPES[site]),"clean first progress and natural target");before=cues;initialStat=stat();veto=true;beginBreak();next(2);break;
 case 2:if(t==20&&veto)stopBreak();if(t<35)return;ck(!veto&&vetoSeen==site+1&&w.getBlockState(target).is(TYPES[site])&&stat()==initialStat,"late veto leaves block and mined stat unchanged");ck(done()==!fixed&&cues-before==(fixed?0:1),"A reproduces premature first cue, B no progress/cue");log("VETO_CASE site="+site+" fixed="+fixed+" awarded="+done()+" cues="+(cues-before));before=cues;beginBreak();next(3);break;
 case 3:if(t==20&&w.getBlockState(target).is(TYPES[site]))stopBreak();if(t<35)return;ck(!w.getBlockState(target).is(TYPES[site])&&stat()==initialStat+1&&done()&&cues-before==(fixed?1:0),"real successful native block break increments mined stat and awards cue exactly once");log("SUCCESS_CASE site="+site+" mined="+stat()+" cues="+(cues-before));before=cues;target=REPEATS[site];beginBreak();next(4);break;
 case 4:if(t==20&&w.getBlockState(target).is(TYPES[site]))stopBreak();if(t<35)return;ck(!w.getBlockState(target).is(TYPES[site])&&stat()==initialStat+2&&done()&&cues==before,"no repeat cue on next actual legal harvest");log("REPEAT_QUIET site="+site);if(site++==0){admit();return;}log("WARM_PASS digest="+digest()+" fixed="+fixed+" two late vetoes and four real harvests, cue total="+cues);finish();break;
 }
 }catch(Throwable x){hold(x);}}
 String digest(){try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(p.getInventory().save(new net.minecraft.nbt.ListTag()).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
 void hold(Throwable x){log("HOLD phase="+phase+" site="+site+" t="+t+" "+x);finish();}
 void finish(){phase=0;if(p!=null){w.getServer().getConnection().getConnections().remove(conn);w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}log("STOP_NOW");}
}
