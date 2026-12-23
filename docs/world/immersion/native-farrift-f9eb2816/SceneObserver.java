package privateqa.wild275;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.world.riftlife.*;
import dev.riftstrata.world.ancient.RuinScavenger;
import dev.riftstrata.world.wildlife.*;
import dev.riftstrata.world.wildlife.CourtBellHabitat;

@Mod("riftwild275qa")
public class SceneObserver {
 static final UUID PLAYER=UUID.fromString("ce9189da-bbba-4d68-a48d-ad2c19039321");
 static final UUID WHALE=UUID.fromString("3096f679-9546-4241-9a64-23dec3228986");
 static final Set<String> ISLES=Set.of("floating_whale","star_deer","crystal_butterfly");
 static final Set<String> COURT=Set.of("bell_keeper","lampless_watchman","silent_miner","ruin_scavenger","court_guard","lost_sentinel");
 static final Set<String> DEER_WARM=Set.of("f757ddd5-f77b-4800-9a37-a650613ba8f9","d9636f1c-5f8d-4f83-8d11-566becb48c3c","9549a814-4ecd-45f2-a858-bd908913825b","d674a44f-5c19-44a1-8f88-2f0e25190f57","6bfdf850-6e19-4c17-add3-814862532670","a0180846-f371-4f3c-b120-af814121b4ad");
 static final Set<String> BUTTERFLY_WARM=Set.of("2e7307ad-cf26-4027-81ad-ee0fc43a57bf","476bf4e0-805d-43d6-91a4-a766e3b108f2","408e05b9-ee9c-46ae-b751-3a6fc8e01727","0d96a4cb-58dd-4745-9d68-cd92329107fb","7d357ce8-718b-431c-a001-91f781a0c0ee","167f9d03-e4f3-47b0-8ad0-752d143d97a9");
 boolean court=Boolean.getBoolean("immersion.court"),active,positioned;
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int ticks,realTicks,ready,steps;
 Vec3 start,prev; final Map<UUID,String> origin=new HashMap<>();final Map<UUID,Vec3> initial=new HashMap<>();final Map<UUID,Double> travel=new HashMap<>();final Map<UUID,Integer> samples=new HashMap<>();
 final Map<UUID,MobSpawnType> finalized=new HashMap<>(); final Set<UUID> uniqueJoin=new HashSet<>(); final Set<String> kinds=new TreeSet<>();final Map<String,String> lastState=new HashMap<>();final Map<String,Integer> facts=new TreeMap<>();
 public SceneObserver(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(this::playertick);b.addListener(EventPriority.LOWEST,this::join);b.addListener(this::finalizeSpawn);b.addListener(EventPriority.LOWEST,this::sound);}}
 static void out(String x){System.out.println("WILD275_NATIVE IMMERSION_SCENE "+x);}
 static String id(Entity e){ResourceLocation l=ForgeRegistries.ENTITY_TYPES.getKey(e.getType());return l!=null&&l.getNamespace().equals("riftstrata")?l.getPath():"other";}
 boolean relevant(Entity e){return (court?COURT:ISLES).contains(id(e))&&e.level().dimension().location().equals(new ResourceLocation("riftstrata","far_rift"));}
 static Object field(Object x,String name)throws Exception{var f=x.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(x);}
 void finalizeSpawn(MobSpawnEvent.FinalizeSpawn e){if(relevant(e.getEntity()))finalized.put(e.getEntity().getUUID(),e.getSpawnType());}
 void join(EntityJoinLevelEvent e){
  if(!relevant(e.getEntity()))return;Entity m=e.getEntity();UUID uuid=m.getUUID();String kind=id(m);
  if(!uniqueJoin.add(uuid))return;
  String source=e.loadedFromDisk()?"DISK":String.valueOf(finalized.get(uuid));origin.put(uuid,source);
  out("ACTUAL_JOIN source="+source+" id="+kind+" uuid="+uuid+" pos="+m.position()+" priorHistoricalNative="+(uuid.equals(WHALE)||DEER_WARM.contains(uuid.toString())||BUTTERFLY_WARM.contains(uuid.toString())));
 }
 void start(ServerStartedEvent e){
  var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private world");
  w=Objects.requireNonNull(s.getLevel(ResourceKey.create(Registries.DIMENSION,new ResourceLocation("riftstrata","far_rift"))));if(w.getSeed()!=12001)throw new IllegalStateException("wrong seed");
  if(!w.getForcedChunks().isEmpty())throw new IllegalStateException("historical force tickets not allowed");
  if(!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))throw new IllegalStateException("ordinary rule off");
  start=court?new Vec3(1152.5,74,1793.5):new Vec3(345.5,69,-54.5);
  // Single initial test position, no resident insertion, no terrain/time/health/gamerule writes.
  p=new ServerPlayer(s,w,new GameProfile(PLAYER,"ImmersionSceneNative"));
  Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
  p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));p.setShiftKeyDown(true);
  p.teleportTo(w,start.x,start.y,start.z,Set.of(),90,0);w.getChunkSource().move(p);
  active=true;out("START court="+court+" seed="+w.getSeed()+" pos="+start+" actualPlayer="+p.getUUID()+" naturalRules="+w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)+" forced="+w.getForcedChunks().size()+" difficulty="+w.getDifficulty()+" initialPositionOnly=true");
 }
 void playertick(TickEvent.PlayerTickEvent e){if(active&&e.phase==TickEvent.Phase.END&&e.player==p)realTicks++;}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 void state(String kind,Mob m,String name,Object value){
  String key=m.getUUID()+":"+name;String v=String.valueOf(value);String prior=lastState.put(key,v);
  if(!v.equals(prior)){facts.merge(kind+"."+name,1,Integer::sum);out("ACTUAL_STATE id="+kind+" uuid="+m.getUUID()+" field="+name+" old="+prior+" value="+value+" pos="+m.position()+" g="+w.getGameTime());}
 }
 @SuppressWarnings({"rawtypes","unchecked"})
 static Object synced(Mob m,String key)throws Exception{var f=m.getClass().getDeclaredField(key);f.setAccessible(true);return m.getEntityData().get((EntityDataAccessor)f.get(null));}
 void sound(PlayLevelSoundEvent event){
  if(!active||event.getLevel()!=w||event.getSound()==null||event.isCanceled())return;
  var key=ForgeRegistries.SOUND_EVENTS.getKey(event.getSound().value());if(key==null||!key.getNamespace().equals("riftstrata"))return;
  Vec3 location=null;Entity source=null;
  if(event instanceof PlayLevelSoundEvent.AtEntity ev){source=ev.getEntity();location=source.position();}
  else if(event instanceof PlayLevelSoundEvent.AtPosition ev){location=ev.getPosition();
   var box=new AABB(location,location).inflate(.85);var actual=w.getEntitiesOfClass(Mob.class,box,m->relevant(m)&&m.isAlive());if(actual.size()==1)source=actual.get(0);}
  if(source!=null&&relevant(source)){
   facts.merge(id(source)+".acceptedSound."+key,1,Integer::sum);out("ACTUAL_SERVER_SOUND id="+id(source)+" uuid="+source.getUUID()+" key="+key+" position="+location+" event="+event.getClass().getSimpleName()+" g="+w.getGameTime()+" notClientAudibility=true");
  }else if(location!=null&&p.position().distanceToSqr(location)<=72*72){out("ACTUAL_SERVER_POSITIONAL_SOUND sourceUnresolved key="+key+" position="+location+" g="+w.getGameTime());}
 }
 void sample(Mob m)throws Exception{
  UUID u=m.getUUID();String kind=id(m);kinds.add(kind);initial.putIfAbsent(u,m.position());samples.merge(u,1,Integer::sum);
  travel.merge(u,m.position().distanceTo(initial.get(u)),Math::max);
  if(samples.get(u)==1)out("ACTUAL_TICKING "+kind+" uuid="+u+" origin="+origin.getOrDefault(u,"PREEXISTING_OR_UNKNOWN")+" historicalNative="+(u.equals(WHALE)||DEER_WARM.contains(u.toString())||BUTTERFLY_WARM.contains(u.toString()))+" pos="+m.position()+" noAI="+m.isNoAi()+" entityTick="+w.isPositionEntityTicking(m.blockPosition())+" tickCount="+m.tickCount+" actualBiome="+w.getBiome(m.blockPosition()).unwrapKey());
  if(m instanceof FloatingWhale whale){state(kind,m,"verifiedFlightSignal",whale.flightSignal().isPresent());state(kind,m,"adultScale",whale.bodyScale());state(kind,m,"breathActive",synced(whale,"BREATHING"));}
  if(m instanceof StarDeer deer){state(kind,m,"validAntlerSignal",deer.butterflyPerchSignal().isPresent());state(kind,m,"flightDelayActive",(int)field(deer,"flightDelay")>0);state(kind,m,"grazing",synced(deer,"GRAZING"));state(kind,m,"drinking",(long)synced(deer,"DRINK_START")>=0);}
  if(m instanceof CrystalButterfly){Object relation=field(m,"relation");Object partner=field(m,"partner");state(kind,m,"actualRelation",partner instanceof Mob pm?relation+":"+pm.getUUID():relation.toString());state(kind,m,"perched",field(m,"resting"));}
  if(m instanceof BellKeeper){long warning=(long)field(m,"nextWarning");if(warning>w.getGameTime())state(kind,m,"warningDeadline",warning);}
  if(m instanceof CourtGuard){long bell=(long)field(m,"lastBell");if(bell!=Long.MIN_VALUE)state(kind,m,"receivedBell",bell);if((boolean)field(m,"awake"))state(kind,m,"awake",true);}
  if(m instanceof LostSentinel){long bell=(long)field(m,"lastBell");if(bell!=Long.MIN_VALUE)state(kind,m,"receivedBell",bell);}
  if(m instanceof LamplessWatchman wm){if(wm.routePose()!=0)state(kind,m,"routePose",wm.routePose());}
  if(m instanceof SilentMiner sm){if(sm.workingWall().isPresent())state(kind,m,"workingWall",sm.workingWall().get());}
  if(m instanceof RuinScavenger){if((int)field(m,"fleeRemaining")>0)state(kind,m,"flee",true);}
 }
 void finish(String reason){
  out("RESULT reason="+reason+" ticks="+ticks+" playerTicks="+realTicks+" ordinaryObservingTicks="+ready+" actualKinds="+kinds+" facts="+facts+" actualMovement="+travel+" actualSampleCounts="+samples+" steps="+steps+" HP="+p.getHealth()+" finalPos="+p.position()+" forced="+w.getForcedChunks().size());
  active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();System.out.println("WILD275_NATIVE COMPLETE_FOR_STOP");
 }
 void tick(TickEvent.ServerTickEvent e){if(!active||e.phase!=TickEvent.Phase.END)return;try{
  ++ticks;drain();if(ticks>2600){finish("absolute-bounded");return;}if(!p.isAlive()){finish("actual-player-death");return;}
  if(!w.isPositionEntityTicking(p.blockPosition()))return;
  if(ticks<100)return;
  if(!positioned){boolean valid=w.noCollision(p,p.getBoundingBox())&&w.getBlockState(p.blockPosition().below()).isFaceSturdy(w,p.blockPosition().below(),net.minecraft.core.Direction.UP);out("STAND actualSupport="+w.getBlockState(p.blockPosition().below())+" nativeCollisionFree="+valid+" feet="+p.position());if(!valid){finish("HOLD unsafe initial stand");return;}positioned=true;}
  ++ready;
  if(court&&ready%100==0)out("COURT_OBSERVE elapsed="+ready+" stage="+steps+" center="+p.position()+" actualKinds="+kinds+" newNatural="+origin.values().stream().filter("NATURAL"::equals).count());
  if(ready%8==0){var list=w.getEntitiesOfClass(Mob.class,new AABB(p.position(),p.position()).inflate(court?48:72,24,court?48:72),m->relevant(m)&&m.isAlive()&&w.isPositionEntityTicking(m.blockPosition()));for(Mob m:list)sample(m);}
  if(!court){if(ready>=800)finish("ordinary-window-complete");return;}
  if(ready>=1200&&steps<26){
    // Exact offline FULL checked straight east-west natural route. Real vanilla collision move;
    // no position assignment, future chunks, blocks or entity creation.
    if(ready%5==0){Vec3 old=p.position();p.setShiftKeyDown(false);p.move(MoverType.PLAYER,new Vec3(-.20,0,0));w.getChunkSource().move(p);Vec3 now=p.position();if(now.x<old.x-.12){steps=(int)Math.floor(start.x-now.x+.01);}else{finish("HOLD collision on actual court walkway");return;} }
  }
  if(court&&ready>=2150)finish("bounded-court-window-complete; absent roles remain unverified");
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
}
