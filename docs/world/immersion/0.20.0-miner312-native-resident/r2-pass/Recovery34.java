package privateqa.wild275;
import com.mojang.authlib.GameProfile;import io.netty.channel.embedded.EmbeddedChannel;import io.netty.util.ReferenceCountUtil;import java.util.*;
import dev.riftstrata.world.wildlife.SilentMiner;
import net.minecraft.core.*;import net.minecraft.network.*;import net.minecraft.network.protocol.PacketFlow;import net.minecraft.network.protocol.game.*;import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.entity.*;import net.minecraft.world.item.*;import net.minecraft.world.level.GameType;import net.minecraft.world.level.storage.LevelResource;import net.minecraft.world.level.block.state.BlockState;import net.minecraft.world.phys.*;import net.minecraftforge.common.MinecraftForge;import net.minecraftforge.event.TickEvent;import net.minecraftforge.event.PlayLevelSoundEvent;import net.minecraftforge.eventbus.api.EventPriority;import net.minecraftforge.event.server.ServerStartedEvent;import net.minecraftforge.fml.common.Mod;import net.minecraftforge.registries.ForgeRegistries;
@Mod("riftwild275qa") public final class Recovery34 {
 static final UUID ID=UUID.fromString("1bd43cdb-ccf0-49fd-b1df-b2a8ff67ee71"),ACTOR=UUID.fromString("31200000-2026-4000-8000-000000000001");
 static final BlockPos SITE=new BlockPos(13065,-12,23549);
 ServerLevel w;ServerPlayer p;Connection c;EmbeddedChannel wire;SilentMiner miner;BlockPos wall;BlockState originalWall;boolean active,disk,ready;
 int ticks,stage,stageAt,quiet,prePick,postPick,pausedPick;long lastPre=-100;boolean cadence;
 public Recovery34(){if(Boolean.getBoolean("qa.miner312naturalr2")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::join);bus.addListener(this::tick);bus.addListener(EventPriority.LOWEST,this::sound);}}
 static void log(String x){System.out.println("MINER312NATURALR2_"+x);}static void need(boolean yes,String x){if(!yes)throw new IllegalStateException(x);}
 boolean noForce(){for(var l:w.getServer().getAllLevels())if(!l.getForcedChunks().isEmpty())return false;return true;}
 void start(ServerStartedEvent e){try{var s=e.getServer();w=s.overworld();need(s.getWorldPath(LevelResource.ROOT).toString().contains("Miner312NaturalR2Synthetic")&&w.getSeed()==948123&&w.getDifficulty()==Difficulty.NORMAL&&noForce(),"private natural old mine normal");p=new ServerPlayer(s,w,new GameProfile(ACTOR,"MinerNaturalQA"));c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);need(p.isAlive()&&p.getHealth()==20&&p.isCreative()&&p.position().distanceTo(Vec3.atBottomCenterOf(SITE))<.05,"same prior saved healthy creative observer at actual native site; no teleport");w.getChunkSource().move(p);active=true;log("COLD_SAME_ACTOR original="+ACTOR+" actualPos="+p.position()+" original miner="+ID+" no teleport or spawn");
 }catch(Throwable x){x.printStackTrace();finish("HOLD_SETUP "+x);}}
 void join(net.minecraftforge.event.entity.EntityJoinLevelEvent e){if(e.loadedFromDisk()&&!e.isCanceled()&&e.getLevel()==w&&e.getEntity().getUUID().equals(ID)&&e.getEntity() instanceof SilentMiner m){miner=m;disk=true;log("ORIGINAL_NATURAL_RESIDENT_DISK "+ID+" actualPos="+m.position());}}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 boolean visible(){return miner.distanceTo(p)>3.2&&miner.distanceTo(p)<5&&miner.hasLineOfSight(p);}
 void sound(PlayLevelSoundEvent e){if(!active||miner==null||wall==null||e.getLevel()!=w||e.isCanceled()||e.getSound()==null)return;var key=ForgeRegistries.SOUND_EVENTS.getKey(e.getSound().value());if(key==null||!key.toString().equals("riftstrata:wild.silent_miner.action")||!(e instanceof PlayLevelSoundEvent.AtPosition a)||a.getPosition().distanceToSqr(Vec3.atCenterOf(wall))>1.1)return;
 var others=w.getEntitiesOfClass(SilentMiner.class,new AABB(a.getPosition(),a.getPosition()).inflate(4),m->m.isAlive()&&m!=miner);
 if(!others.isEmpty())return;
 long now=w.getGameTime();log("ACTUAL_SPATIAL_PICK originalMiner="+ID+" wall="+wall+" point="+a.getPosition()+" work="+miner.workingWall()+" stage="+stage+" gameTime="+now);
 if(stage==0&&miner.workingWall().filter(wall::equals).isPresent()){if(lastPre>=0&&now-lastPre==28)cadence=true;lastPre=now;prePick++;}
 else if(stage==1)pausedPick++;
 else if(stage==2&&miner.workingWall().filter(wall::equals).isPresent())postPick++;
 }
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{ticks++;drain();need(p.isAlive()&&p.getHealth()>=12&&noForce(),"actual observer safety/no force");if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
 if(!ready){
 Entity exact=w.getEntity(ID);boolean full=w.getChunkSource().getChunkNow(SITE.getX()>>4,SITE.getZ()>>4)!=null;
 boolean ticking=w.isPositionEntityTicking(SITE),actorT=w.isPositionEntityTicking(p.blockPosition());
 if(ticks%40==0)log("ACTUAL_LOAD_DIAGNOSTIC ticks="+ticks+" chunkFull="+full+" siteEntityTicking="+ticking+" actorTicking="+actorT+" actorPos="+p.position()+" actualLookup="+(exact==null?"absent":exact.position())+" joinDiskEvent="+disk+" actualOriginalEntityTicks="+(exact==null?0:exact.tickCount));
 if(ticks<25||!full||!ticking||!actorT||!(exact instanceof SilentMiner real)||!real.isAlive()||!real.isPersistenceRequired()||!w.isPositionEntityTicking(real.blockPosition())||real.tickCount<=0){need(ticks<700,"bounded actual original lookup/full/entity ticking wait");return;}
 miner=real;need(miner.getUUID().equals(ID),"actual original persisted resident lookup, no introduced entities");
 need(w.getBlockState(SITE).isAir()&&w.getBlockState(SITE.above()).isAir()&&w.getBlockState(SITE.below()).isFaceSturdy(w,SITE.below(),Direction.UP),"real original floor");
 ready=true;stageAt=ticks;log("ACTUAL_ORIGINAL_NATIVE_TICKING uuid="+ID+" sourceColdDiskVerified=true observedJoinDisk="+disk+" actualPos="+miner.position()+" actualEntityTicks="+miner.tickCount+" nativeWorldLookup="+(w.getEntity(ID)==miner));
 }
 need(miner.isAlive()&&w.getEntity(ID)==miner&&w.isPositionEntityTicking(miner.blockPosition()),"same original miner native entity ticking");
 if(stage==0){if(wall==null){var q=miner.workingWall();if(q.isPresent()){wall=q.get();originalWall=w.getBlockState(wall);log("ACTUAL_NATURAL_WORKING_WALL original="+ID+" actualWall="+wall+" type="+originalWall+" nativePosition="+miner.position());}}
 if(wall!=null)need(w.getBlockState(wall).equals(originalWall),"natural working block remains byte-equivalent state");
 if(prePick>=2&&cadence&&visible()){for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))p.setItemSlot(slot,new ItemStack(switch(slot){case HEAD->Items.IRON_HELMET;case CHEST->Items.IRON_CHESTPLATE;case LEGS->Items.IRON_LEGGINGS;default->Items.IRON_BOOTS;}));p.setGameMode(GameType.SURVIVAL);stage=1;stageAt=ticks;log("ACTUAL_NEARBY_SURVIVAL_OBSERVER samePos="+p.position()+" actualLOS=true dist="+miner.distanceTo(p)+" no mob/terrain edit, gear disclosed");return;}
 need(ticks-stageAt<450,"no actual natural same-wall cadence and visible range");return;}
 if(stage==1){need(w.getBlockState(wall).equals(originalWall),"wall unchanged");if(miner.workingWall().isEmpty()&&visible())quiet++;else quiet=0;if(quiet>=32){need(pausedPick==0,"actual same-source spatial pick silence");log("ACTUAL_QUIET_NEARBY_VISITOR ticks="+quiet+" original="+ID+" health="+p.getHealth()+" no actual sound");
 p.setGameMode(GameType.CREATIVE);stage=2;stageAt=ticks;return;}need(ticks-stageAt<75,"bounded native observer stop or no target safety");return;}
 if(stage==2){need(w.getBlockState(wall).equals(originalWall),"same original wall unchanged");if(postPick>=1&&miner.workingWall().filter(wall::equals).isPresent()){log("ACTUAL_NATURAL_WORK_RESUMED sameOriginal="+ID+" sameWall="+wall+" postPick="+postPick+" originalWallUnchanged=true");finish("PASS same natural original mine resident real wall reach, 28-tick native pick cadence, near visitor stop/silence and same-wall resume");return;}need(ticks-stageAt<180,"bounded actual natural work recovery");}
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
 void finish(String r){active=false;log("RESULT "+r+" ticks="+ticks+" originalDisk="+disk+" actualWall="+wall+" prePick="+prePick+" cadence="+cadence+" pausedPick="+pausedPick+" quietTicks="+quiet+" postPick="+postPick);if(p!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}log("COMPLETE_FOR_STOP");}
}
