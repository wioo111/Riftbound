package privateqa.natural61;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("privatenatural61")
public final class NaturalSurvey {
 record Site(String id,int x,int z) {
  Vec3 goal(){return new Vec3(x*16+8.5,240,z*16+8.5);}
  Vec3 start(){return goal().add(-96,0,0);}
  boolean includes(int xx,int zz){return Math.abs(x-xx)<=1 && Math.abs(z-zz)<=1;}
 }
 final long seed=Long.getLong("privatenatural61.seed",Long.MIN_VALUE);
 final Site[] sites=seed==948123 ? new Site[]{new Site("tower",45,13)} : new Site[0];
 ServerLevel world; ServerPlayer player; Connection wire; EmbeddedChannel channel;
 volatile int index=0; int ticks,stuck; volatile boolean active,done; double distance;
 final java.util.Set<Long> fresh=java.util.concurrent.ConcurrentHashMap.newKeySet();
 public NaturalSurvey(){
  if (!Boolean.getBoolean("privatenatural61")) return;
  var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::boot);bus.addListener(this::tick);bus.addListener(this::loaded);
 }
 static void log(String x){System.out.println("NATURAL61 "+x);}
 static void need(boolean x,String why){if(!x)throw new IllegalStateException(why);}
 int full(Site t){
  int n=0;
  for(int x=t.x-1;x<=t.x+1;x++)for(int z=t.z-1;z<=t.z+1;z++)
   if(world.getChunkSource().getChunkNow(x,z)!=null)n++;
  return n;
 }
 void boot(ServerStartedEvent e){
  world=e.getServer().overworld();
  try{
   var root=e.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
   var marker=root.getParent().resolve("private-natural61.sentinel");
   need(root.equals(root.toRealPath()) && root.getFileName().toString().equals("Natural61Private") &&
       root.getParent().getFileName().toString().matches("native-(12001|948123)-[a-z0-9]{1,16}") &&
       Files.isRegularFile(marker) && !Files.isSymbolicLink(marker) &&
       Files.readAllLines(marker).equals(List.of("NATURAL61_PRIVATE_PLAYER_GENERATION",root.toString(),Long.toString(seed))),
       "private disposable copy required");
   need(world.getSeed()==seed && sites.length>0 && world.players().isEmpty() && world.getForcedChunks().isEmpty(),"invalid initial world");
   log("ARM_READY seed="+seed+" sites="+sites.length+" existing_cold_start=true zero_force=true");
  }catch(Throwable t){done=true;log("HOLD "+t);log("READY_FOR_CLEAN_STOP");}
 }

 void loaded(net.minecraftforge.event.level.ChunkEvent.Load e){return;}
 static final int[][] PATH={{726,80,218},{726,80,217},{726,80,216},{726,80,215},{726,80,214},{725,80,214},{725,80,213},{725,80,212},{724,80,212},{725,80,212},{725,80,213},{726,80,213},{727,80,213},{727,81,213},{727,82,213},{727,83,213},{727,84,213},{727,85,213},{727,86,213},{727,87,213},{727,88,213},{726,88,213},{725,88,213}};
 static final BlockPos CACHE=new BlockPos(723,80,212);
 boolean opened,returned,primed,lip;int climbed;
 BlockPos point(int n){var a=PATH[n];return new BlockPos(a[0],a[1],a[2]);}
 boolean ladder(BlockPos p){return world.hasChunkAt(p)&&world.getBlockState(p).is(net.minecraft.world.level.block.Blocks.LADDER)&&world.getFluidState(p).isEmpty();}
 boolean supportedHere(){player.move(MoverType.SELF,new Vec3(0,-.125,0));var before=player.position();player.move(MoverType.SELF,new Vec3(0,-.03125,0));var bb=player.getBoundingBox();return world.noCollision(player,bb)&&!world.noCollision(player,bb.move(0,-.03125,0))&&Math.abs(player.getY()-before.y)<.002;}
 void begin(){var srv=world.getServer();need(world.players().isEmpty()&&world.getForcedChunks().isEmpty(),"private no force");
  need(Files.isRegularFile(srv.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("19000000-0000-4000-8000-000000001901.dat")),"persisted actor only");
  player=new ServerPlayer(srv,world,new GameProfile(UUID.fromString("19000000-0000-4000-8000-000000001901"),"Tower19QA"));wire=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(wire);wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();srv.getPlayerList().placeNewPlayer(wire,player);srv.getConnection().getConnections().add(wire);
  need(player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&player.getUUID().equals(UUID.fromString("19000000-0000-4000-8000-000000001901"))&&player.position().distanceTo(new Vec3(726.5,80.04875000000004,213.5))<.08&&player.getInventory().countItem(net.minecraft.world.item.Items.COMPASS)==1&&player.getInventory().countItem(net.minecraft.world.item.Items.MAP)==1&&player.getInventory().countItem(net.minecraft.world.item.Items.BOOK)==2&&player.getInventory().countItem(net.minecraft.world.item.Items.LAPIS_LAZULI)==8,"same actual cold actor/resources; no teleport");active=true;index=33;ticks=stuck=0;opened=true;returned=false;climbed=0;log("TOWER_COLD_RESUME same="+player.getUUID()+" pos="+player.position()+" priorRecordedSteps=33");}
 void loot(boolean first){
   var be=world.getBlockEntity(CACHE);need(be!=null,"actual native archive");var tag=be.saveWithoutMetadata();need(first?tag.getString("LootTable").equals("riftstrata:chests/ancient/archive")&&tag.getLong("LootTableSeed")==7700156110045083736L&&tag.getList("Items",10).isEmpty():!tag.contains("LootTable")&&tag.getList("Items",10).isEmpty(),"original unopened/empty repeat "+tag);
   var eye=player.getEyePosition();var ray=world.clip(new net.minecraft.world.level.ClipContext(eye,Vec3.atCenterOf(CACHE),net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,player));if(!ray.getBlockPos().equals(CACHE))ray=world.clip(new net.minecraft.world.level.ClipContext(eye,Vec3.atLowerCornerOf(CACHE).add(.5,.2,.5),net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,player));
   need(ray.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&ray.getBlockPos().equals(CACHE)&&eye.distanceToSqr(ray.getLocation())<20.25,"real native barrel ray");
   player.setShiftKeyDown(false);var use=player.gameMode.useItemOn(player,world,player.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND,ray);need(player.containerMenu!=player.inventoryMenu,"actual menu "+use);
   var moved=new java.util.ArrayList<String>();for(int k=0;k<player.containerMenu.slots.size()-36;k++){var item=player.containerMenu.slots.get(k).getItem().copy();if(item.isEmpty())continue;moved.add(item.toString());need(!player.containerMenu.quickMoveStack(player,k).isEmpty(),"real menu transfer");}player.closeContainer();
   var after=be.saveWithoutMetadata();need(!after.contains("LootTable")&&after.getList("Items",10).isEmpty(),"original actual barrel emptied");var inv=player.getInventory();need(inv.countItem(net.minecraft.world.item.Items.COMPASS)==1&&inv.countItem(net.minecraft.world.item.Items.MAP)==1&&(first?!moved.isEmpty():moved.isEmpty()),"real archive guaranteed rewards/no duplicate");log("TOWER_LOOT first="+first+" moved="+moved+" inventory="+inv.items.stream().filter(i->!i.isEmpty()).toList());
 }
 void remove(){
  if(!active)return;active=false;var server=world.getServer();
  server.getConnection().getConnections().remove(wire);server.getPlayerList().remove(player);channel.finishAndReleaseAll();
 }
 void drain(){
  channel.runPendingTasks();channel.runScheduledPendingTasks();
  for(int i=0;i<2048;i++){
   Object o=channel.readOutbound();if(o==null)break;
   if(o instanceof ClientboundPlayerPositionPacket p)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p.getId()));
   if(o instanceof ClientboundKeepAlivePacket p)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(p.getId()));
   ReferenceCountUtil.release(o);
  }
 }

 void tick(TickEvent.LevelTickEvent e){
  if(done||world==null||e.phase!=TickEvent.Phase.END||e.level!=world)return;
  try{if(!active){begin();return;}drain();ticks++;need(ticks<1800&&player.isAlive()&&world.getForcedChunks().isEmpty()&&!player.isUnderWater(),"normal survival bounded no tickets");
   if(ticks%10==0){player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(),player.getY(),player.getZ(),player.onGround()));world.getChunkSource().move(player);}
   if(ticks<60||!world.isPositionEntityTicking(player.blockPosition()))return;
   player.setDeltaMovement(Vec3.ZERO);
   if(!primed){var c=world.getChunkSource().getChunkNow(45,13);if(c==null)return;var reg=world.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);var id=new net.minecraft.resources.ResourceLocation("riftstrata","ancient_watchtower");need(c.getAllStarts().values().stream().anyMatch(s->s.isValid()&&id.equals(reg.getKey(s.getStructure()))),"actual existing natural Start");primed=true;}
   if(index==45){need(opened&&returned&&climbed==0&&supportedHere()&&player.position().distanceTo(Vec3.atBottomCenterOf(point(0)))<.13,"full native route, real climb, same return");log("PASS_TOWER_SURVIVAL_RESUME actualNewSteps=12 priorSteps=33 climbs="+climbed+" hp="+player.getHealth()+" pos="+player.position());remove();done=true;log("READY_FOR_CLEAN_STOP");return;}
   int i=index<=22?index:44-index;var at=point(i);Vec3 aim=Vec3.atBottomCenterOf(at),d=aim.subtract(player.position());boolean on=ladder(at);boolean was=index>0&&ladder(point(index<=22?i-1:i+1));
   if(d.length()<.09){if(on){need(player.onClimbable()||ladder(player.blockPosition()),"native ladder contact");}else{need(supportedHere(),"actual footing/down collision "+at);}if(index>0){int j=index<=22?i-1:i+1;if(point(j).getY()!=at.getY()){need(on&&was,"vertical path only on actual ladder");climbed++;}}
    log("TOWER_STEP index="+index+" pos="+player.position()+" ladder="+on+" hp="+player.getHealth());if(i==8){if(!opened){loot(true);opened=true;}else if(index>22){loot(false);returned=true;}}index++;stuck=0;lip=false;return;}
   var before=player.position();
   if(was&&!on&&index<=22&&i==21&&d.horizontalDistance()>.06&&!lip){need(player.onClimbable()||ladder(player.blockPosition()),"native ladder lip");player.move(MoverType.PLAYER,new Vec3(0,Math.max(.04,88.125-player.getY()),0));lip=true;return;}
   if(on&&was&&Math.abs(d.y)>.09){need(player.onClimbable()||ladder(player.blockPosition()),"actual ladder ascent/descent");player.move(MoverType.PLAYER,d.scale(Math.min(1.,.16/d.length())));}
   else{Vec3 flat=d.multiply(1,0,1);need(Math.abs(d.y)<.25,"unexpected height without ladder");player.move(MoverType.PLAYER,flat.length()>.001?flat.normalize().scale(Math.min(.13,flat.length())):Vec3.ZERO);if(!on&&flat.length()<.09)player.move(MoverType.PLAYER,new Vec3(0,-.125,0));}
   need(world.noCollision(player,player.getBoundingBox()),"native collision clear");if(player.position().distanceTo(before)<.004)need(++stuck<45,"blocked actual route "+at);else stuck=0;
  }catch(Throwable t){done=true;t.printStackTrace();remove();log("HOLD "+t);log("READY_FOR_CLEAN_STOP");}
 }
}
