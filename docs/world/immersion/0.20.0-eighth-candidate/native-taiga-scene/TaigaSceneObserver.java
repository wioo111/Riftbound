package privateqa.wild275;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.world.stealth.SoundMemory;

@Mod("riftwild275qa")
public class TaigaSceneObserver {
 static final UUID PLAYER=UUID.fromString("ce9189da-bbba-4d68-a48d-ad2c19030301");
 static final UUID M1=UUID.fromString("d6134221-62af-4e66-a94f-ec82a226f609"),M2=UUID.fromString("7b217a86-7d78-490d-bee8-0aba7aed04d3"),W=UUID.fromString("1bb7f142-79ff-469c-9645-13db6fa2fa45");
 static final Set<UUID> ORIGINAL=Set.of(M1,M2,W);
 final Map<UUID,MobSpawnType> finalized=new HashMap<>();final Map<UUID,String> origin=new HashMap<>();
 final Map<String,String> last=new HashMap<>();final Map<String,Integer> evidence=new TreeMap<>();final Set<UUID> observed=new HashSet<>();
 boolean active,ready,firstLure,extraMove,walkBlocked;int ticks,elapsed,phase,phaseAt,actualSteps,playerTicks;
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;
 public TaigaSceneObserver(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(this::playerTick);b.addListener(EventPriority.LOWEST,this::join);b.addListener(this::finalizeSpawn);b.addListener(EventPriority.LOWEST,this::sound);b.addListener(EventPriority.LOWEST,this::hurt);}}
 static void out(String x){System.out.println("WILD275_NATIVE TAIGA292 "+x);}
 static String id(Entity e){var l=ForgeRegistries.ENTITY_TYPES.getKey(e.getType());return l==null?"unknown":l.toString();}
 static boolean mob(Entity m){return id(m).equals("riftstrata:mimic")||id(m).equals("riftstrata:wendigo");}
 static Object field(Object obj,String k)throws Exception{for(Class<?> c=obj.getClass();c!=null;c=c.getSuperclass()){try{var f=c.getDeclaredField(k);f.setAccessible(true);return f.get(obj);}catch(NoSuchFieldException ignored){}}throw new NoSuchFieldException(k);}
 @SuppressWarnings({"rawtypes","unchecked"})static Object synced(Mob m,String k)throws Exception{return m.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor)field(m,k));}
 void finalizeSpawn(MobSpawnEvent.FinalizeSpawn e){if(mob(e.getEntity()))finalized.put(e.getEntity().getUUID(),e.getSpawnType());}
 void join(EntityJoinLevelEvent e){if(!mob(e.getEntity())||!e.getLevel().dimension().equals(Level.OVERWORLD))return;var m=e.getEntity();String method=e.loadedFromDisk()?"DISK":String.valueOf(finalized.get(m.getUUID()));origin.put(m.getUUID(),method);out("ACTUAL_JOIN id="+id(m)+" uuid="+m.getUUID()+" loaded="+method+" originalProof="+ORIGINAL.contains(m.getUUID())+" pos="+m.position());}
 void start(ServerStartedEvent e){var s=e.getServer();w=s.overworld();if(w.getSeed()!=2029||!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic")||!w.getForcedChunks().isEmpty()||!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))throw new IllegalStateException("private real mother and ordinary spawn only");
  // The earlier positive had frozen time at natural night. Restore the normal daylight cycle in this *copy* only, preserve actual dayTime and gameTime.
  if(!w.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)){long day=w.getDayTime(),time=w.getGameTime();w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,s);out("CONTROLLED_COPY_DAYLIGHT_RESTORE old=false new=true preservedDayTime="+day+" preservedGameTime="+time);}
  p=new ServerPlayer(s,w,new GameProfile(PLAYER,"TaigaSceneNative"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
  // One initial ordinary player position near same original entity; no fake sound or creature insertion.
  p.teleportTo(w,-1441.5,71,742.5,Set.of(),-90,0);w.getChunkSource().move(p);active=true;
  out("START seed="+w.getSeed()+" ordinaryRules=true actualPlayer="+p.getUUID()+" placementOnlyOnce=true nearOriginalM1=true");
 }
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 void playerTick(TickEvent.PlayerTickEvent e){if(active&&e.phase==TickEvent.Phase.END&&e.player==p)playerTicks++;}
 void sound(PlayLevelSoundEvent e){if(!active||e.getLevel()!=w||e.isCanceled()||e.getSound()==null)return;var key=ForgeRegistries.SOUND_EVENTS.getKey(e.getSound().value());if(key==null)return;String sound=key.toString();boolean realAnimal=sound.startsWith("minecraft:entity.")&&(sound.contains(".sheep.")||sound.contains(".fox.")||sound.contains(".pig.")||sound.contains(".chicken.")||sound.contains(".cow.")||sound.contains("entity.sheep.")||sound.contains("entity.fox.")||sound.contains("entity.pig.")||sound.contains("entity.chicken.")||sound.contains("entity.cow."));
  boolean mod=sound.startsWith("riftstrata:night.mimic.")||sound.startsWith("riftstrata:night.wendigo.");if(!realAnimal&&!mod)return;
  Entity source=null;Vec3 loc=null;
  if(e instanceof PlayLevelSoundEvent.AtEntity a){var who=a.getEntity();loc=who.position();
   boolean exact=mod?(id(who).equals("riftstrata:mimic")&&sound.startsWith("riftstrata:night.mimic.")||id(who).equals("riftstrata:wendigo")&&sound.startsWith("riftstrata:night.wendigo.")):who instanceof Animal&&sound.startsWith("minecraft:entity."+ForgeRegistries.ENTITY_TYPES.getKey(who.getType()).getPath()+".");
   if(exact)source=who;}
  else if(e instanceof PlayLevelSoundEvent.AtPosition a){loc=a.getPosition();var nearby=w.getEntitiesOfClass(Mob.class,new AABB(loc,loc).inflate(.85),m->mod?(id(m).equals("riftstrata:mimic")&&sound.startsWith("riftstrata:night.mimic.")||id(m).equals("riftstrata:wendigo")&&sound.startsWith("riftstrata:night.wendigo.")):m instanceof Animal&&sound.startsWith("minecraft:entity."+ForgeRegistries.ENTITY_TYPES.getKey(m.getType()).getPath()+"."));if(nearby.size()==1)source=nearby.get(0);}
  if(loc==null||loc.distanceToSqr(p.position())>72*72)return;
  String marker=mod?"MOD_SERVER_SOUND":"REAL_ANIMAL_SOUND";evidence.merge(marker+":"+(source==null?"unresolved":e instanceof PlayLevelSoundEvent.AtEntity?"exactEntity":"positionCandidate")+":"+sound,1,Integer::sum);
  var near=new ArrayList<String>();for(UUID u:Set.of(M1,M2)){if(w.getEntity(u) instanceof Mob m)near.add(u+":"+String.format(Locale.ROOT,"%.2f",m.position().distanceTo(loc)));}
  out(marker+" key="+sound+" exactSource="+(source==null?"unresolved":id(source)+":"+source.getUUID())+" pos="+loc+" nearMimicDistances="+near+" g="+w.getGameTime()+" notClientAudio=true");
 }
 void hurt(LivingDamageEvent e){if(active&&e.getEntity()==p&&e.getSource().getEntity() instanceof Mob m&&mob(m)){out("ACTUAL_NATIVE_HURT id="+id(m)+" uuid="+m.getUUID()+" amount="+e.getAmount()+" previousHP="+p.getHealth()+" g="+w.getGameTime());evidence.merge("actualDamage:"+id(m),1,Integer::sum);}}
 void state(Mob m,String name,Object value){String k=m.getUUID()+":"+name;String v=String.valueOf(value);String old=last.put(k,v);if(!v.equals(old)){out("ACTUAL_STATE id="+id(m)+" uuid="+m.getUUID()+" "+name+" old="+old+" now="+v+" loc="+m.position()+" g="+w.getGameTime());evidence.merge(id(m)+":"+name,1,Integer::sum);}}
 void sample(Mob m)throws Exception{
  if(!w.isPositionEntityTicking(m.blockPosition())||!m.isAlive())return;
  if(observed.add(m.getUUID()))out("TICKING uuid="+m.getUUID()+" type="+id(m)+" origin="+origin.get(m.getUUID())+" original="+ORIGINAL.contains(m.getUUID())+" pos="+m.position()+" hp="+m.getHealth()+" nativeAge="+m.tickCount+" noAI="+m.isNoAi());
  state(m,"targetPlayer",m.getTarget()==p);
  if(id(m).equals("riftstrata:mimic")){int form=((Byte)synced(m,"FORM")).intValue();state(m,"form",form);state(m,"heardActual",field(m,"heard"));var foot=((SoundMemory)field(m,"footfalls")).current(w.getGameTime());if(foot!=null&&foot.category()==SoundMemory.Category.STEP&&p.getUUID().equals(foot.emitter()))state(m,"realPlayerStepAccepted",true);state(m,"opening",field(m,"opening"));state(m,"extraStep",field(m,"extraStep"));state(m,"sheepReply",field(m,"sheepReply"));if(form==1&&m.getUUID().equals(M1))firstLure=true;}
  else {state(m,"treeTrace",synced(m,"TREE"));state(m,"boneTrace",synced(m,"BONES"));}
 }
 boolean moveX(double target){double delta=target-p.getX();if(Math.abs(delta)<.06)return true;double dx=Math.max(-.20,Math.min(.20,delta));Vec3 old=p.position();p.move(MoverType.SELF,new Vec3(dx,-.08,0));w.getChunkSource().move(p);if(Math.abs(p.getX()-old.x)<.02){walkBlocked=true;out("ACTUAL_COLLISION old="+old+" wanted="+target);return true;}actualSteps++;return false;}
 void finish(String why){out("RESULT "+why+" observed="+observed+" actualPlayerTicks="+playerTicks+" steps="+actualSteps+" elapsed="+elapsed+" evidence="+evidence+" finalHP="+p.getHealth()+" nativeForceTickets="+w.getForcedChunks().size()+" originalSecondSeen="+observed.contains(M2)+" noEntityOrSoundInjection=true");active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();System.out.println("WILD275_NATIVE COMPLETE_FOR_STOP");}
 void tick(TickEvent.ServerTickEvent e){if(!active||e.phase!=TickEvent.Phase.END)return;try{
  ticks++;drain();if(!p.isAlive()){finish("actual-player-death");return;}if(ticks>1250){finish("bounded absolute");return;}if(!w.isPositionEntityTicking(p.blockPosition())||ticks<100)return;elapsed++;
  if(!ready){if(!w.noCollision(p,p.getBoundingBox())||!w.getBlockState(p.blockPosition().below()).isFaceSturdy(w,p.blockPosition().below(),net.minecraft.core.Direction.UP)){finish("HOLD actual unsafe starting ground");return;}ready=true;out("ACTUAL_NATURAL_START_SUPPORT pos="+p.position()+" block="+w.getBlockState(p.blockPosition().below())+" actualBiome="+w.getBiome(p.blockPosition()).unwrapKey());}
  if(elapsed%2==0){for(Mob m:w.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(55,22,55),TaigaSceneObserver::mob))sample(m);}
  if(phase==0&&elapsed>=25){phase=1;phaseAt=elapsed;p.setShiftKeyDown(false);}
  if(phase==1){if(moveX(-1437.5)){if(walkBlocked){finish("HOLD real approach obstructed");return;}phase=2;phaseAt=elapsed;return;}}
  if(phase==2&&firstLure&&!extraMove&&elapsed-phaseAt>=6){if(moveX(-1438.5)){if(walkBlocked){finish("HOLD real lure retreat obstructed");return;}extraMove=true;phaseAt=elapsed;}}
  if(phase==2&&elapsed-phaseAt>=125){phase=3;phaseAt=elapsed;p.startUsingItem(InteractionHand.OFF_HAND);}
  // A short ordinary east walk on the saved level grass lane. No target or sound calls.
  if(phase==3){if(moveX(-1421.5)){if(walkBlocked){finish("HOLD real hunter approach obstructed");return;}phase=4;phaseAt=elapsed;}}
  if(phase==4&&elapsed-phaseAt>=225){finish("bounded natural cooldown observation");return;}
  if(p.getHealth()<5){finish("safe survival withdraw hold");return;}
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
}
