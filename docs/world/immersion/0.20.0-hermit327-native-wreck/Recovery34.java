package privateqa.wild275;
import com.mojang.authlib.GameProfile;import io.netty.channel.embedded.EmbeddedChannel;import io.netty.util.ReferenceCountUtil;import java.util.*;import java.lang.reflect.*;
import dev.riftstrata.world.abyss.AbyssStalker;import dev.riftstrata.world.abyss.WreckHermit;
import net.minecraft.core.*;import net.minecraft.network.*;import net.minecraft.network.protocol.PacketFlow;import net.minecraft.network.protocol.game.*;import net.minecraft.resources.ResourceLocation;import net.minecraft.server.level.*;import net.minecraft.tags.FluidTags;import net.minecraft.world.*;import net.minecraft.world.entity.*;import net.minecraft.world.level.GameType;import net.minecraft.world.level.GameRules;import net.minecraft.world.level.storage.LevelResource;import net.minecraft.world.phys.*;import net.minecraft.network.syncher.EntityDataAccessor;import net.minecraftforge.common.MinecraftForge;import net.minecraftforge.event.TickEvent;import net.minecraftforge.event.server.ServerStartedEvent;import net.minecraftforge.fml.common.Mod;import net.minecraftforge.registries.ForgeRegistries;
@Mod("riftwild275qa") public final class Recovery34 {
 static final UUID ACTOR=UUID.fromString("32700000-2026-4000-8000-000000000002"),ORIGINAL=UUID.fromString("4f696b67-22ed-4658-9973-6a5cf2d55b22");
 static final BlockPos SITE=new BlockPos(-1228,43,-1553);
 static final List<BlockPos> CANDIDATES=List.of(new BlockPos(-1226,41,-1551),new BlockPos(-1225,41,-1552),new BlockPos(-1226,41,-1552),new BlockPos(-1224,41,-1552),new BlockPos(-1225,42,-1551),new BlockPos(-1226,42,-1551),new BlockPos(-1225,42,-1550),new BlockPos(-1225,42,-1552),new BlockPos(-1226,42,-1550),new BlockPos(-1226,42,-1552),new BlockPos(-1225,42,-1549),new BlockPos(-1226,42,-1549),new BlockPos(-1226,43,-1552));
 static final int SHARK_HIDE=9,EMERGE=3;
 ServerLevel w;ServerPlayer p;Connection c;EmbeddedChannel wire;WreckHermit hermit;AbyssStalker introduced;Field phase;Method waterLine;
 boolean active,diskOriginal,admitted,hide,removedExplicitly;int ticks,phaseAt,absentSince=-1,variant;float scale;UUID provenSource;
 public Recovery34(){if(Boolean.getBoolean("qa.hermit327native")){try{phase=WreckHermit.class.getDeclaredField("PHASE");phase.setAccessible(true);Class<?> eco=Class.forName("dev.riftstrata.world.abyss.AbyssSharkEcology");waterLine=eco.getDeclaredMethod("waterLine",ServerLevel.class,LivingEntity.class,LivingEntity.class);waterLine.setAccessible(true);}catch(Exception x){throw new IllegalStateException(x);}var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::join);bus.addListener(this::tick);}}
 static void log(String x){System.out.println("HERMIT327NATIVE_"+x);}static void need(boolean yes,String x){if(!yes)throw new IllegalStateException(x);}
 boolean noForce(){for(var l:w.getServer().getAllLevels())if(!l.getForcedChunks().isEmpty())return false;return true;}
 boolean ticked(Entity x){return x!=null&&x.isAlive()&&!x.isRemoved()&&x.tickCount>0&&w.isPositionEntityTicking(x.blockPosition());}
 @SuppressWarnings("unchecked") int phase()throws Exception{return hermit.getEntityData().get((EntityDataAccessor<Integer>)phase.get(null));}
 boolean wateryLine(AbyssStalker shark)throws Exception{return Boolean.TRUE.equals(waterLine.invoke(null,w,shark,hermit));}
 Set<UUID> actualThreats()throws Exception{Set<UUID> out=new HashSet<>();for(var a:w.getEntitiesOfClass(AbyssStalker.class,hermit.getBoundingBox().inflate(7),AbyssStalker::isEcologyThreat)){if(ticked(a)&&a.distanceToSqr(hermit)<=49&&wateryLine(a))out.add(a.getUUID());}return out;}
 void start(ServerStartedEvent e){try{var s=e.getServer();w=s.overworld();need(s.getWorldPath(LevelResource.ROOT).toString().contains("Hermit327NativeSynthetic")&&w.getSeed()==12001&&w.getDifficulty()==Difficulty.NORMAL&&noForce(),"private true natural wreck and ordinary difficulty");boolean prior=w.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);if(!prior)w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,s);
 p=new ServerPlayer(s,w,new GameProfile(ACTOR,"HermitNativeQA"));c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);need(p.isAlive()&&p.getHealth()==20,"fresh controlled observer");p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();Vec3 at=Vec3.atBottomCenterOf(SITE);p.teleportTo(w,at.x,at.y,at.z,Set.of(),0,0);w.getChunkSource().move(p);active=true;log("CONTROLLED_CREATIVE_ADMISSION actual old natural wreck, daylight prior="+prior+" original hermit="+ORIGINAL+" at="+SITE);
 }catch(Throwable x){x.printStackTrace();finish("HOLD_SETUP "+x);}}
 void join(net.minecraftforge.event.entity.EntityJoinLevelEvent e){if(e.getLevel()==w&&e.loadedFromDisk()&&!e.isCanceled()&&e.getEntity().getUUID().equals(ORIGINAL)){diskOriginal=true;log("ORIGINAL_WRECK_HERMIT_DISK "+ORIGINAL+" actual="+e.getEntity().position());}}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 boolean waterHull(AABB box){for(BlockPos q:BlockPos.betweenClosed(BlockPos.containing(box.minX+1e-5,box.minY+1e-5,box.minZ+1e-5),BlockPos.containing(box.maxX-1e-5,box.maxY-1e-5,box.maxZ-1e-5)))if(!w.hasChunkAt(q)||!w.getFluidState(q).is(FluidTags.WATER))return false;return true;}
 AbyssStalker admit()throws Exception{var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","abyss_stalker"));AbyssStalker q=(AbyssStalker)Objects.requireNonNull(type.create(w));
 for(BlockPos pos:CANDIDATES){if(!w.isPositionEntityTicking(pos)||!w.hasChunkAt(pos)||w.getSeaLevel()-pos.getY()<14)continue;Vec3 v=Vec3.atBottomCenterOf(pos);if(v.distanceTo(hermit.position())<2||v.distanceTo(hermit.position())>6.5)continue;
 q.moveTo(v.x,v.y,v.z,0,0);if(!waterHull(q.getBoundingBox())||!w.noCollision(q,q.getBoundingBox())||!wateryLine(q))continue;
 boolean spawn=AbyssStalker.canSpawn((EntityType<AbyssStalker>)q.getType(),w,MobSpawnType.NATURAL,pos,q.getRandom());
 q.finalizeSpawn(w,w.getCurrentDifficultyAt(pos),MobSpawnType.COMMAND,null,null);
 need(w.addFreshEntity(q),"one controlled ordinary native partner actual admission");
 log("CONTROLLED_ONE_SHARK uuid="+q.getUUID()+" actualWaterHull=true actualWaterLine=true naturalSpawnEligibility="+spawn+" COMMAND positive mechanics only, no AI/pose/velocity writes or reposition after admission; at="+q.position()+" actualHermit="+hermit.position());return q;}
 throw new IllegalStateException("no true collision-free direct native water position; no spawn admitted");}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{ticks++;drain();need(p.isAlive()&&p.getHealth()==20&&noForce(),"actual controlled observer safety and zero force");if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
 if(ticks<12||!w.isPositionEntityTicking(p.blockPosition()))return;
 if(!admitted){Entity x=w.getEntity(ORIGINAL);if(!(x instanceof WreckHermit h)||!ticked(h)||!diskOriginal){need(ticks<100,"same original actual disk resident");return;}hermit=h;
 if(ticks<25)return;need(hermit.isInWater()&&w.getFluidState(SITE).is(FluidTags.WATER)&&w.getFluidState(SITE.above()).is(FluidTags.WATER),"actual original habitat");
 variant=hermit.shellVariant();scale=hermit.bodyScale();Set<UUID> prior=actualThreats();need(prior.isEmpty()&&phase()!=SHARK_HIDE,"actual no-shark initial negative");
 log("ACTUAL_CALM_HERMIT uuid="+ORIGINAL+" shellVariant="+variant+" scale="+scale+" pos="+hermit.position()+" phase="+phase());
 introduced=admit();admitted=true;phaseAt=ticks;return;}
 need(ticked(hermit)&&hermit.getUUID().equals(ORIGINAL)&&hermit.shellVariant()==variant&&Math.abs(hermit.bodyScale()-scale)<.0001,"same living original hermit/one stable shell and collision variant");
 Set<UUID> sources=actualThreats();int k=phase();
 if(!hide){
 if(k==SHARK_HIDE&&sources.equals(Set.of(introduced.getUUID()))){need(ticked(introduced)&&introduced.isEcologyThreat(),"one genuine ordinary native shark threat");hide=true;phaseAt=ticks;provenSource=introduced.getUUID();log("ACTUAL_HERMIT_HIDE sameOriginal="+ORIGINAL+" oneControlledTrueSource="+provenSource+" nativePhase="+k+" sourceDistance="+introduced.distanceTo(hermit)+" waterLOS=true hermitPosition="+hermit.position()+" sharkPosition="+introduced.position());}
 else need(ticks-phaseAt<160,"bounded actual hide with genuine source not observed");return;}
 if(sources.isEmpty()){if(absentSince<0){absentSince=ticks;log("ACTUAL_NO_WATER_THREAT afterHide="+(ticks-phaseAt)+" controlledRemoved="+removedExplicitly+" sharkAlive="+introduced.isAlive()+" nativePhase="+k);}}
 else absentSince=-1;
 // Prefer real autonomous departure. If still the sole visible input at 40 ticks,
 // deliberately remove only our own controlled specimen for the negative-control arm.
 if(!removedExplicitly&&ticks-phaseAt>=40&&sources.equals(Set.of(provenSource))&&introduced.isAlive()){
 log("CONTROLLED_NEGATIVE_SOURCE_REMOVAL uuid="+introduced.getUUID()+" actual prior native threat, no death/loot or fake natural departure");introduced.discard();removedExplicitly=true;return;}
 if(absentSince>=0&&ticks-absentSince>=12&&k!=SHARK_HIDE){log("ACTUAL_HERMIT_RECOVERY sameOriginal="+ORIGINAL+" shellVariant="+hermit.shellVariant()+" scale="+hermit.bodyScale()+" phase="+k+" noThreatTicks="+(ticks-absentSince)+" controlledNegative="+removedExplicitly+" sameNativeAlive="+hermit.isAlive());finish("PASS actual original natural wreck hermit native hide/recovery with one controlled real shark source; no natural co-existence claim");return;}
 need(ticks-phaseAt<120,"bounded actual native recovery"); 
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
 void finish(String r){active=false;log("RESULT "+r+" ticks="+ticks+" originalDisk="+diskOriginal+" realHide="+hide+" controlledNegative="+removedExplicitly+" actorHP="+(p==null?"none":p.getHealth()));if(p!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}log("COMPLETE_FOR_STOP");}
}
