package privateqa.wild275;
import com.mojang.authlib.GameProfile;import io.netty.channel.embedded.EmbeddedChannel;import io.netty.util.ReferenceCountUtil;import java.util.*;import java.lang.reflect.*;
import dev.riftstrata.world.abyss.AbyssStalker;import dev.riftstrata.world.abyss.LanternJelly;import dev.riftstrata.world.abyss.WreckHermit;
import net.minecraft.core.*;import net.minecraft.network.*;import net.minecraft.network.protocol.PacketFlow;import net.minecraft.network.protocol.game.*;import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.entity.*;import net.minecraft.world.entity.animal.AbstractFish;import net.minecraft.world.level.GameType;import net.minecraft.world.level.GameRules;import net.minecraft.world.level.storage.LevelResource;import net.minecraft.world.phys.*;import net.minecraft.tags.FluidTags;import net.minecraft.network.syncher.EntityDataAccessor;import net.minecraftforge.common.MinecraftForge;import net.minecraftforge.event.TickEvent;import net.minecraftforge.event.server.ServerStartedEvent;import net.minecraftforge.fml.common.Mod;
@Mod("riftwild275qa") public final class Recovery34 {
 static final UUID ACTOR=UUID.fromString("32532632-2026-4000-8000-000000000327"),HERMIT=UUID.fromString("6e3ab078-a5ee-41a2-8278-96f3c7d44aa2");
 static final BlockPos SITE=new BlockPos(907,46,-1833);
 static final Map<UUID,String> ORIGIN=Map.ofEntries(
 Map.entry(UUID.fromString("921fbd0e-d98e-4cb2-80a5-a226c3849591"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("b8758c49-332f-4a0b-ae60-f73aaef62d77"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("20f2443c-f769-433b-85a5-ea080a4274dc"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("a49694dc-1110-4c33-a24b-f7d3edb1f117"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("076e3be0-f086-419f-b26a-29dab6e799e4"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("f37d7b11-7fb8-432f-92fd-832197ae3805"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("9e6a7039-c947-4af9-8869-26075558113e"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("cf5b5e1b-dadd-45df-bc5d-7f7d3d579bc2"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("2abf7bbe-e2c6-4d19-b792-b525eff3f5ca"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("2ec1adcd-0450-4a5d-a32f-b85200bf7440"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("38b63f00-ab6e-4f34-9aae-db727a566a19"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("738ea194-889d-468b-8c69-3b5dccdb7dc4"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("6bb6a1a9-dbae-4d04-b2dc-481c8c442096"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("618bb7b1-a0b1-4fb2-951d-789c89d35f37"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("88a561c9-5355-43ca-a162-2b86acc1af99"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("70278917-84bd-4876-b348-f5282f1f5087"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("24ee964b-c1b1-4912-9374-38d8f1dea6c1"),"ORDINARY_NATURAL"),
Map.entry(UUID.fromString("1a5e3ea7-a2f3-4696-b430-b3959f5f7aff"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("72bb2dc9-1f86-42b6-af1a-a1e9330b25ed"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("ca0811c5-5e41-4411-acea-0cc9eecebbbe"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("0df39544-0894-4c04-aebc-584a41d93e66"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("d7685cb0-d3fa-4fb6-80eb-a59efa732f61"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("7201e8d0-8054-4bff-87af-78dbeb0b48b0"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("f863b5d3-d405-47e3-9b6c-560fbafb1081"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("f26e5c9c-b813-44f9-b781-ef9cbaf5b52d"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("97a63170-f781-4590-a270-2af49cd03d53"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("ac15835e-0989-44f0-8ab9-4014c5f9caf5"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("43064968-1f85-4725-8639-db58e13a848f"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("0c446456-b29d-4440-b4a2-c3c1e854ba99"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("8091cb01-288b-4856-bebc-ce4c753373d2"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("e1ba4d0c-86c1-43d8-a5d0-feffd97f3b96"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("e2afa5f3-d56b-4a6d-9d7f-1f90fb608dea"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("f44fca72-68ba-4694-8437-54af5ba1668c"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("f208dbec-c151-4644-9773-a131f0dbe4ed"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("d6abb79b-eb04-416c-a14f-ecaed39adfa0"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("2276a0db-357b-4c2c-a459-95e7a9e04309"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("ca3b90eb-6b52-4478-bd62-11fcb9928cf6"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("6e40e21d-e342-44d7-a91d-4c3f91d8e117"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("03e5a116-6cb9-49f2-a365-ddd435494825"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("eac75a71-fe18-4910-aab5-a936b7570253"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("b329355e-6fe0-4036-8158-5569d0c18f36"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("5b5df8af-bfdf-4ac4-98d2-a87766ac8eee"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("78e4dc5a-4270-4b4b-819a-a076544d4943"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("389d207d-c703-4879-abf8-ddd43398ee1a"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("fdda8cf5-be2d-4ef4-adf3-be9f77edf684"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("75bfca00-eba2-41e5-bc5c-24eb6f86065d"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("049a4e09-1a8c-4edf-8563-cd612fdb2f8c"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("4320e1a4-4d84-428a-a78b-653ff5dd7141"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("f1d90afb-ab90-4266-a02b-cc536fd45404"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("ba544f36-f2f7-4dae-8ff6-c009c844bd8a"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("4090ec75-6901-4f04-87b4-f681fc296966"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("a7d8b81c-d26a-4798-8cb3-00963b4d38b3"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("538bb8ec-1bec-4d04-b5ee-a8b798b4d739"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("19dddfaf-7c76-4ede-9ab0-cb4c3304fc7b"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("11080feb-aec7-4e1a-8512-fdcefd993f97"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("232880e2-ebcf-4363-9a0c-314391f0647d"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("e8fa4075-2e2e-4830-bf67-d028f42fcf0e"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("90a6275d-67e8-4d5f-9d0d-cba3b9183da5"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("f2b7be34-d1e8-473d-a10d-4090cda657fd"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("b1300282-7641-4811-8922-73e8755a3c2f"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("eb1e2290-27ce-47ad-ad48-918d80d9f70e"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("20599f8d-a4e3-4fdd-93ac-5798c79552d9"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("d6a47174-de5a-49f7-ab54-52801c586f2d"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("88149169-5ce3-47ea-8341-69f8ce7b3226"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("2c60c2a9-c256-40c8-a9f6-ccf0b5759b00"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("3fa2c981-e650-41ac-8bb7-55168962b947"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("24512b7d-6f29-42b1-8d1e-5000f409a35f"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("6ecd4d2c-0806-4c3c-8d19-d3faac63ac1a"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("7ed28a85-a692-4e89-8f87-9e06cec86227"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("c1302754-b009-4b33-91f0-237609922757"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("eb40130f-aeec-4005-91b4-a4285e83b25e"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("21a8ff25-f5e2-4ae3-991d-1ad18cb12c8e"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("80cde176-34e9-4b7c-884f-cc1bb046add9"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("0a289f38-c66f-4fa0-bd61-8d3e57b1cc44"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("231e8dd5-2d47-4184-b749-36888bccf161"),"NATIVE_ACCELERATED"),
Map.entry(UUID.fromString("6e3ab078-a5ee-41a2-8278-96f3c7d44aa2"),"NATURAL_STRUCTURE_RESIDENT"));
 final Set<UUID> disk=new HashSet<>(),births=new HashSet<>(),joins=new HashSet<>();
 final Map<UUID,Set<UUID>> lastThreats=new HashMap<>();final Map<UUID,Integer> clearSince=new HashMap<>(),lastThreatTick=new HashMap<>();
 final Set<UUID> shrank=new HashSet<>(),recovered=new HashSet<>();
 final Map<UUID,String> fishOwners=new HashMap<>();final Map<UUID,Object> nativePaths=new HashMap<>();final Map<UUID,Vec3> fishStarts=new HashMap<>();final Set<UUID> fishMoved=new HashSet<>(),fishReleased=new HashSet<>();
 ServerLevel w;ServerPlayer p;Connection c;EmbeddedChannel wire;boolean active,pulseProof,ordinaryPair,hermitHide,hermitReturn;int ticks,hermitNoThreat;
 Field ecology,fled,hermitPhase;Method waterLine;
 public Recovery34(){if(Boolean.getBoolean("qa.aquatic325327")){try{ecology=field(AbyssStalker.class,"ecology");fled=field(ecology.getType(),"fled");hermitPhase=field(WreckHermit.class,"PHASE");waterLine=ecology.getType().getDeclaredMethod("waterLine",ServerLevel.class,LivingEntity.class,LivingEntity.class);waterLine.setAccessible(true);}catch(Exception x){throw new IllegalStateException(x);}var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::join);bus.addListener(this::birth);bus.addListener(this::tick);}}
 static Field field(Class<?> k,String f)throws Exception{var a=k.getDeclaredField(f);a.setAccessible(true);return a;}
 static void log(String x){System.out.println("AQUATIC325327_"+x);}static void need(boolean yes,String x){if(!yes)throw new IllegalStateException(x);}
 boolean noForce(){for(var l:w.getServer().getAllLevels())if(!l.getForcedChunks().isEmpty())return false;return true;}
 boolean ticked(Entity x){return x!=null&&x.isAlive()&&!x.isRemoved()&&x.tickCount>0&&w.isPositionEntityTicking(x.blockPosition());}
 String origin(Entity x){return disk.contains(x.getUUID())?ORIGIN.getOrDefault(x.getUUID(),"ORIGINAL_DISK_REASON_NOT_CAPTURED"):joins.contains(x.getUUID())?"CURRENT_TRUE_NATURAL":"UNCLASSIFIED";}
 boolean audited(Entity x){return disk.contains(x.getUUID())||joins.contains(x.getUUID());}
 void start(ServerStartedEvent e){try{var s=e.getServer();w=s.overworld();need(s.getWorldPath(LevelResource.ROOT).toString().contains("Aquatic325327Synthetic")&&w.getSeed()==-50119&&w.getDifficulty()==Difficulty.NORMAL&&noForce(),"private authentic water scene");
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
 AABB sample=p.getBoundingBox().inflate(48,28,48);
 var sharks=w.getEntitiesOfClass(AbyssStalker.class,sample,a->ticked(a));var jellies=w.getEntitiesOfClass(LanternJelly.class,sample,j->ticked(j));
 Map<UUID,Set<UUID>> current=new HashMap<>();
 for(var j:jellies){if(!audited(j)||j.distanceTo(p)>36)continue;UUID id=j.getUUID();Set<UUID> live=threats(j,sharks,5);current.put(id,live);
 if(!live.isEmpty()){lastThreats.put(id,Set.copyOf(live));lastThreatTick.put(id,ticks);clearSince.remove(id);}
 else clearSince.putIfAbsent(id,ticks);
 if(j.condensed()&&ticks-lastThreatTick.getOrDefault(id,-100)>-1&&ticks-lastThreatTick.getOrDefault(id,-100)<=12&&!lastThreats.getOrDefault(id,Set.of()).isEmpty()&&shrank.add(id)){Set<UUID> recent=lastThreats.get(id);log("ACTUAL_JELLY_CONDENSE uuid="+id+" origin="+origin(j)+" currentTrueWaterThreats="+live+" observedSources="+recent+" pos="+j.position()+" pulse="+j.pulseContraction(0));}
 if(j.condensed()&&!live.isEmpty()&&"ORDINARY_NATURAL".equals(origin(j))&&live.stream().anyMatch(q->disk.contains(q)&&"ORDINARY_NATURAL".equals(ORIGIN.get(q)))&&!ordinaryPair){ordinaryPair=true;log("ORDINARY_ORIGINAL_PAIR actual jelly="+id+" sources="+live+" same true water threat and native condensed");}
 if(shrank.contains(id)&&!j.condensed()&&clearSince.containsKey(id)&&ticks-clearSince.get(id)>=24&&recovered.add(id))log("ACTUAL_JELLY_RECOVERY same="+id+" noActualThreatTicks="+(ticks-clearSince.get(id))+" phaseContraction="+j.pulseContraction(0));
 }
 // A native visual-state pulse sample, not rendered footage. Capture real observed group offsets/spacing.
 if(!pulseProof){var group=jellies.stream().filter(j->disk.contains(j.getUUID())&&j.isInWater()).toList();if(group.size()>=10&&group.stream().map(LanternJelly::pulseOffset).distinct().count()>=6){pulseProof=true;log("ACTUAL_GROUP_OFFSETS count="+group.size()+" offsets="+group.stream().map(j->j.getUUID()+":"+j.pulseOffset()+":"+j.pulseContraction(0)).toList()+" no added entities");}}
 Entity crab=w.getEntity(HERMIT);if(crab instanceof WreckHermit h&&disk.contains(HERMIT)&&ticked(h)){Set<UUID> src=threats(h,sharks,7);if(!src.isEmpty())hermitNoThreat=0;else hermitNoThreat++;int phase=phase(h);if(phase==9&&!src.isEmpty()&&!hermitHide){hermitHide=true;log("ACTUAL_ORIGINAL_HERMIT_SHARK_HIDE uuid="+HERMIT+" trueWaterThreats="+src+" pos="+h.position()+" nativePhase="+phase);}if(hermitHide&&phase!=9&&hermitNoThreat>=12&&!hermitReturn){hermitReturn=true;log("ACTUAL_ORIGINAL_HERMIT_RECOVERY same="+HERMIT+" noThreatTicks="+hermitNoThreat+" nativePhase="+phase);}}
 Set<UUID> currentlyOwned=new HashSet<>();
 for(var a:sharks){if(!audited(a))continue;Object owner=ecology.get(a);var leases=(List<?>)fled.get(owner);need(leases.size()<=3,"native shark budget<=3");
 for(Object lease:leases){if(!(access(lease,"fish") instanceof AbstractFish fish)||!ticked(fish)||!audited(fish))continue;UUID id=fish.getUUID();Object path=access(lease,"path");if(fish.getNavigation().getPath()!=path)continue;currentlyOwned.add(id);
 if(!fishOwners.containsKey(id)){fishOwners.put(id,a.getUUID()+"/"+origin(a));nativePaths.put(id,path);fishStarts.put(id,fish.position());log("ACTUAL_SHARK_FISH_PATH shark="+a.getUUID()+" origin="+origin(a)+" fish="+id+" origin="+origin(fish)+" actualNativeOwnedPath=true until="+access(lease,"until")+" fishPos="+fish.position());}
 if(fish.position().distanceTo(fishStarts.get(id))>.3&&fishMoved.add(id))log("ACTUAL_NATIVE_FISH_DISPLACED fish="+id+" distance="+fish.position().distanceTo(fishStarts.get(id)));
 }}
 for(UUID id:fishOwners.keySet())if(!currentlyOwned.contains(id)&&w.getEntity(id) instanceof AbstractFish fish&&ticked(fish)&&fish.getNavigation().getPath()!=nativePaths.get(id)&&fishReleased.add(id))log("ACTUAL_FISH_OWNED_PATH_RELEASED same="+id+" nativeAlive=true previousOwner="+fishOwners.get(id));
 if(ticks%100==0)log("STATE tick="+ticks+" sharks="+sharks.size()+" jelly="+jellies.size()+" condense="+shrank.size()+" recovered="+recovered.size()+" ordinaryPair="+ordinaryPair+" hermitHide="+hermitHide+" hermitRecovery="+hermitReturn+" nativeFish="+fishOwners.size()+"/"+fishMoved.size()+"/"+fishReleased.size());
 if(pulseProof&&ordinaryPair&&!recovered.isEmpty()&&hermitHide&&hermitReturn&&fishMoved.stream().anyMatch(fishReleased::contains)){finish("PASS original natural water ecological interactions, no spawn or mob movement intervention");return;}
 if(ticks>=600){finish("BOUNDED_NATIVE_RESULT each true subcase separate; missing sample not PASS");return;}
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
 void finish(String r){active=false;log("RESULT "+r+" ticks="+ticks+" actualDisk="+disk.size()+" trueNaturalNew="+joins.size()+" pulseProof="+pulseProof+" originalOrdinaryPair="+ordinaryPair+" jellyCondensed="+shrank+" jellyRecovered="+recovered+" hermitHide="+hermitHide+" hermitRecovery="+hermitReturn+" nativeFishMoved="+fishMoved+" nativeFishReleased="+fishReleased);if(p!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}log("COMPLETE_FOR_STOP");}
}
