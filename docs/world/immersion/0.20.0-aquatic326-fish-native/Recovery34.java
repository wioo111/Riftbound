package privateqa.wild275;
import com.mojang.authlib.GameProfile;import io.netty.channel.embedded.EmbeddedChannel;import io.netty.util.ReferenceCountUtil;import java.util.*;import java.lang.reflect.*;
import dev.riftstrata.world.abyss.AbyssStalker;import dev.riftstrata.world.abyss.LanternJelly;import dev.riftstrata.world.abyss.WreckHermit;
import net.minecraft.core.*;import net.minecraft.network.*;import net.minecraft.network.protocol.PacketFlow;import net.minecraft.network.protocol.game.*;import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.entity.*;import net.minecraft.world.entity.animal.AbstractFish;import net.minecraft.world.level.GameType;import net.minecraft.world.level.GameRules;import net.minecraft.world.level.storage.LevelResource;import net.minecraft.world.phys.*;import net.minecraft.tags.FluidTags;import net.minecraft.network.syncher.EntityDataAccessor;import net.minecraftforge.common.MinecraftForge;import net.minecraftforge.event.TickEvent;import net.minecraftforge.event.server.ServerStartedEvent;import net.minecraftforge.fml.common.Mod;
@Mod("riftwild275qa") public final class Recovery34 {
 static final UUID ACTOR=UUID.fromString("32600000-2026-4000-8000-000000000002"),HERMIT=UUID.fromString("6e3ab078-a5ee-41a2-8278-96f3c7d44aa2");
 static final BlockPos SITE=new BlockPos(-1018,40,-3211);
 static final UUID SHARK=UUID.fromString("19e3d539-cc1b-49d6-a6b5-b5849b3e096e");
 static final Set<UUID> OLD_FISH=Set.of(UUID.fromString("629c122f-437a-47cd-9f55-1625f8c2cc4d"),UUID.fromString("500b6d0e-c8ac-41c3-8c09-470f7bcad0ac"),UUID.fromString("288b2cf7-0459-4371-abc7-25123f2a7d5a"),UUID.fromString("ecb1cbc0-acd8-423b-a1fc-7e58f3f7304c"),UUID.fromString("9669df21-b2b1-49ba-82b7-a1f074caadbf"),UUID.fromString("2e463376-e806-4ecb-ad32-69fa3fc7d4b9"));
 static final Map<UUID,String> ORIGIN=Map.of(SHARK,"ORIGINAL_NATIVE_WATER_ROUTE_DISK");
 final Set<UUID> disk=new HashSet<>(),births=new HashSet<>(),joins=new HashSet<>();
 final Map<UUID,Set<UUID>> lastThreats=new HashMap<>();final Map<UUID,Integer> clearSince=new HashMap<>(),lastThreatTick=new HashMap<>();
 final Set<UUID> shrank=new HashSet<>(),recovered=new HashSet<>();
 final Map<UUID,String> fishOwners=new HashMap<>();final Map<UUID,Object> nativePaths=new HashMap<>();final Map<UUID,Vec3> fishStarts=new HashMap<>(),sharkStarts=new HashMap<>();final Set<UUID> fishMoved=new HashSet<>(),fishReleased=new HashSet<>();
 ServerLevel w;ServerPlayer p;Connection c;EmbeddedChannel wire;boolean active,pulseProof,ordinaryPair,hermitHide,hermitReturn;int ticks,hermitNoThreat;
 Field ecology,fled,hermitPhase;Method waterLine;
 public Recovery34(){if(Boolean.getBoolean("qa.aquatic326fish")){try{ecology=field(AbyssStalker.class,"ecology");fled=field(ecology.getType(),"fled");hermitPhase=field(WreckHermit.class,"PHASE");waterLine=ecology.getType().getDeclaredMethod("waterLine",ServerLevel.class,LivingEntity.class,LivingEntity.class);waterLine.setAccessible(true);}catch(Exception x){throw new IllegalStateException(x);}var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::join);bus.addListener(this::birth);bus.addListener(this::tick);}}
 static Field field(Class<?> k,String f)throws Exception{var a=k.getDeclaredField(f);a.setAccessible(true);return a;}
 static void log(String x){System.out.println("AQUATIC326FISH_"+x);}static void need(boolean yes,String x){if(!yes)throw new IllegalStateException(x);}
 boolean noForce(){for(var l:w.getServer().getAllLevels())if(!l.getForcedChunks().isEmpty())return false;return true;}
 boolean ticked(Entity x){return x!=null&&x.isAlive()&&!x.isRemoved()&&x.tickCount>0&&w.isPositionEntityTicking(x.blockPosition());}
 String origin(Entity x){return disk.contains(x.getUUID())?ORIGIN.getOrDefault(x.getUUID(),"ORIGINAL_DISK_REASON_NOT_CAPTURED"):joins.contains(x.getUUID())?"CURRENT_TRUE_NATURAL":"UNCLASSIFIED";}
 boolean audited(Entity x){return disk.contains(x.getUUID())||joins.contains(x.getUUID());}
 void start(ServerStartedEvent e){try{var s=e.getServer();w=s.overworld();need(s.getWorldPath(LevelResource.ROOT).toString().contains("Aquatic326FishSynthetic")&&w.getSeed()==2029&&w.getDifficulty()==Difficulty.NORMAL&&noForce(),"private authentic water scene");
 boolean prior=w.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);if(!prior)w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,s);
 p=new ServerPlayer(s,w,new GameProfile(ACTOR,"AquaticNativeQA"));c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);need(p.isAlive()&&p.getHealth()==20,"fresh observer");
 p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();Vec3 at=Vec3.atBottomCenterOf(SITE);p.teleportTo(w,at.x,at.y,at.z,Set.of(),0,0);w.getChunkSource().move(p);active=true;log("CONTROLLED_CREATIVE_ADMISSION original water only, natural mobs unchanged; daylight resumed from old "+prior+" actualSeed="+w.getSeed()+" at="+SITE);
 }catch(Throwable x){x.printStackTrace();finish("HOLD_SETUP "+x);}}
 void birth(net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn e){if(active&&e.getLevel().getLevel()==w&&e.getSpawnType()==MobSpawnType.NATURAL)births.add(e.getEntity().getUUID());}
 void join(net.minecraftforge.event.entity.EntityJoinLevelEvent e){if(e.getLevel()!=w||e.isCanceled())return;Entity x=e.getEntity();if(x instanceof AbyssStalker||x instanceof LanternJelly||x instanceof WreckHermit||x instanceof AbstractFish){if(e.loadedFromDisk()){disk.add(x.getUUID());log("DISK_JOIN "+x.getUUID()+" type="+x.getType()+" origin="+origin(x)+" pos="+x.position());}else if(births.contains(x.getUUID())){joins.add(x.getUUID());log("CURRENT_NATURAL_JOIN "+x.getUUID()+" type="+x.getType()+" pos="+x.position());}}}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 Set<UUID> threats(LivingEntity x,List<AbyssStalker> sharks,double range)throws Exception{Set<UUID> ids=new HashSet<>();for(var a:sharks)if(a.isEcologyThreat()&&a.distanceToSqr(x)<=range*range&&Boolean.TRUE.equals(waterLine.invoke(null,w,a,x)))ids.add(a.getUUID());return ids;}
 @SuppressWarnings("unchecked") int phase(WreckHermit q)throws Exception{return q.getEntityData().get((EntityDataAccessor<Integer>)hermitPhase.get(null));}
 Object access(Object record,String name)throws Exception{var m=record.getClass().getDeclaredMethod(name);m.setAccessible(true);return m.invoke(record);}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{ticks++;drain();need(p.isAlive()&&p.getHealth()==20&&noForce(),"actual controlled observer safe and no force");if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}if(!w.isPositionEntityTicking(p.blockPosition())||ticks<10)return;
 if(ticks==10)need(w.getFluidState(SITE).is(FluidTags.WATER)&&w.getFluidState(SITE.above()).is(FluidTags.WATER),"actual natural water admission");
 AABB sample=p.getBoundingBox().inflate(30,25,30); 
 var sharkEntity=w.getEntity(SHARK);if(!(sharkEntity instanceof AbyssStalker nativeShark)||!ticked(nativeShark)||!disk.contains(SHARK)){need(ticks<80,"original recorded native shark actually alive ticking");return;}
 var sharks=List.of(nativeShark);
 if(ticks%20==0)log("ORIGINAL_GROUP originalShark="+SHARK+" nativePos="+nativeShark.position()+" originalFishLive="+OLD_FISH.stream().filter(id->w.getEntity(id) instanceof AbstractFish fish&&ticked(fish)&&disk.contains(id)).toList());
 Set<UUID> currentlyOwned=new HashSet<>();
 for(var a:sharks){if(!audited(a))continue;Object owner=ecology.get(a);var leases=(List<?>)fled.get(owner);need(leases.size()<=3,"native shark budget<=3");
 for(Object lease:leases){if(!(access(lease,"fish") instanceof AbstractFish fish)||!ticked(fish)||!disk.contains(fish.getUUID())||!OLD_FISH.contains(fish.getUUID()))continue;UUID id=fish.getUUID();Object path=access(lease,"path");if(fish.getNavigation().getPath()!=path)continue;currentlyOwned.add(id);
 if(!fishOwners.containsKey(id)){fishOwners.put(id,a.getUUID()+"/"+origin(a));nativePaths.put(id,path);fishStarts.put(id,fish.position());sharkStarts.put(id,a.position());log("ACTUAL_SHARK_FISH_PATH shark="+a.getUUID()+" origin="+origin(a)+" fish="+id+" origin="+origin(fish)+" actualNativeOwnedPath=true until="+access(lease,"until")+" fishPos="+fish.position());}
 if(fish.position().distanceTo(fishStarts.get(id))>.3&&fish.position().distanceTo(sharkStarts.get(id))>fishStarts.get(id).distanceTo(sharkStarts.get(id))+.1&&fishMoved.add(id))log("ACTUAL_NATIVE_FISH_DISPLACED fish="+id+" distance="+fish.position().distanceTo(fishStarts.get(id)));
 }}
 for(UUID id:fishOwners.keySet())if(!currentlyOwned.contains(id)&&w.getEntity(id) instanceof AbstractFish fish&&ticked(fish)&&fish.getNavigation().getPath()!=nativePaths.get(id)&&fishReleased.add(id))log("ACTUAL_FISH_OWNED_PATH_RELEASED same="+id+" nativeAlive=true previousOwner="+fishOwners.get(id));
 if(fishMoved.stream().anyMatch(fishReleased::contains)){finish("PASS same original saved natural-route shark owns actual path of original live fish, real outward movement and release without adding or moving animals");return;}
 if(ticks>=400){finish("HOLD bounded original native fish escape sample");return;}
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
 void finish(String r){active=false;log("RESULT "+r+" ticks="+ticks+" actualDisk="+disk.size()+" trueNaturalNew="+joins.size()+" originalFishPathOwners="+fishOwners+" nativeFishMoved="+fishMoved+" nativeFishReleased="+fishReleased);if(p!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}log("COMPLETE_FOR_STOP");}
}
