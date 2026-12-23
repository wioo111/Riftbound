package privateqa.relog63;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("privatewhalerelog63")
public final class Relog {
 static final UUID ACTOR=UUID.fromString("f6331200-1000-4000-8000-000000000001");
 static final UUID WHALE=UUID.fromString("3096f679-9546-4241-9a64-23dec3228986");
 static final UUID SENTINEL=UUID.fromString("6536121e-4732-469c-b762-4fd43736a1e3");
 static final BlockPos WANCHOR=new BlockPos(371,73,-14),POST=new BlockPos(331,69,-7);
 static final BlockPos[] ROUTE=Arrays.stream("331,68,-11;330,68,-11;329,67,-11;329,68,-10;328,68,-10;328,69,-9;327,70,-9;326,71,-9;325,72,-9;324,73,-9;323,74,-9;322,74,-9;321,75,-9;320,76,-9;319,76,-9;318,77,-9".split(";")).map(Relog::pos).toArray(BlockPos[]::new);
 static final Set<String> PASSIVE=Set.of("riftstrata:floating_whale","riftstrata:star_deer","riftstrata:rock_shell","riftstrata:crystal_butterfly");
 static final Set<String> HOSTILE=Set.of("riftstrata:lost_sentinel","riftstrata:rift_hound","riftstrata:void_eel","riftstrata:court_guard");
 final Set<UUID> disk=new HashSet<>();
 final Map<UUID,Mob> beforePeace=new LinkedHashMap<>();
 ServerLevel w;ServerPlayer p;Connection conn;EmbeddedChannel wire;
 Mob whale,sentinel;Vec3 whaleFirst,firstChase,lastPosition;int ticks,stage,st,idx,nodeTicks,targetTicks,clearTicks,navChanges,edgeAirColumns,safePatrolPaths;double maxChaseTravel;
 boolean active,loggedActor,edgeHazard;BlockPos lastNav;
 static BlockPos pos(String s){var a=s.split(",");return new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));}
 static String id(Entity e){return String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(e.getType()));}
 static void out(String s){System.out.println("RELOG63_NATIVE "+s);}
 public Relog(){if(Boolean.getBoolean("privatewhalerelog63")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(EventPriority.LOWEST,this::join);}}
 void join(EntityJoinLevelEvent e){
  if(e.loadedFromDisk()&&e.getLevel().dimension().location().toString().equals("riftstrata:far_rift")&&(e.getEntity().getUUID().equals(WHALE)||e.getEntity().getUUID().equals(SENTINEL))){
   disk.add(e.getEntity().getUUID());out("DISK_EVENT uuid="+e.getEntity().getUUID()+" class="+id(e.getEntity())+" pos="+e.getEntity().position());
  }
 }
 void start(ServerStartedEvent e){
  var srv=e.getServer();Path path=srv.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
  if(!path.getFileName().toString().equals("WhaleRelog63Synthetic")||!path.getParent().getFileName().toString().equals("native-7f-relog1")||!Files.isRegularFile(path.getParent().resolve("private-relog63.sentinel")))throw new IllegalStateException("exact private replay only");
  w=srv.getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,new ResourceLocation("riftstrata","far_rift")));
  if(w==null||w.getSeed()!=12001L||w.getDifficulty()!=Difficulty.NORMAL||!w.getForcedChunks().isEmpty()||!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))throw new IllegalStateException("native original NORMAL world with zero tickets");
  p=new ServerPlayer(srv,w,new GameProfile(ACTOR,"Whale63QA"));
  conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();srv.getPlayerList().placeNewPlayer(conn,p);srv.getConnection().getConnections().add(conn);
  // Real login of existing UUID; all inventory, health and game mode are left as restored.
  loggedActor=p.getUUID().equals(ACTOR)&&p.level()==w&&!p.isCreative()&&!p.isSpectator()&&p.getHealth()==20F&&p.position().distanceToSqr(new Vec3(355.5,79,-35.5))<.16;
  out("SAME_ACTOR uuid="+p.getUUID()+" health="+p.getHealth()+" actualPos="+p.position()+" mode="+p.gameMode.getGameModeForPlayer()+" normal="+w.getDifficulty()+" exactColdLogin="+loggedActor+" originalItems="+p.getInventory().getArmor(0));
  active=true;
 }
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object q=wire.readOutbound();if(q==null)break;if(q instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(q instanceof ClientboundPlayerPositionPacket k)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(k.getId()));ReferenceCountUtil.release(q);}}
 void moveActorOnce(){
  Vec3 at=Vec3.atBottomCenterOf(ROUTE[0]);p.teleportTo(w,at.x,at.y,at.z,Set.of(),0,0);w.getChunkSource().move(p);out("CONTROLLED_INITIAL_STAND "+at+" nativeMovementOnlyAfterThis=true");
 }
 boolean walk(BlockPos b){
  Vec3 goal=Vec3.atBottomCenterOf(b),here=p.position(),d=goal.subtract(here);
  if(d.horizontalDistance()<.075&&Math.abs(d.y)<.09){p.move(MoverType.SELF,new Vec3(0,-.08,0));return p.position().distanceTo(goal)<.14&&p.onGround();}
  if(d.y>.2&&p.onGround()&&nodeTicks<50){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(here.x,here.y+.18,here.z,false));}
  else{double dy=Math.max(-.30,p.getDeltaMovement().y);if(d.y<-.15)dy=Math.min(dy,-.08);Vec3 h=new Vec3(d.x,0,d.z);if(h.length()>.13)h=h.normalize().scale(.13);p.move(MoverType.SELF,new Vec3(h.x,Math.abs(dy)>.001?dy:-.08,h.z));}
  return false;
 }
 CompoundTag snap(Mob m){return m.saveWithoutId(new CompoundTag());}
 boolean anchor(Mob m,String key,BlockPos expect){CompoundTag tag=snap(m);return tag.contains(key)&&BlockPos.of(tag.getLong(key)).equals(expect);}
 void samplePatrol(){
  var nav=sentinel.getNavigation();BlockPos dest=nav.getTargetPos();
  if(!Objects.equals(dest,lastNav)){
   lastNav=dest;
   if(dest!=null){navChanges++;boolean completeLoaded=w.getChunkSource().getChunkNow(dest.getX()>>4,dest.getZ()>>4)!=null;
    if(completeLoaded&&sentinel.getTarget()==null&&!nav.isDone())safePatrolPaths++;
    boolean risky=dest.getX()==331&&dest.getZ()==-2||dest.getX()==329&&dest.getZ()==-13;
    if(risky&&sentinel.getTarget()==null)edgeHazard=true;
    out("NAV_CHANGE dest="+dest+" loaded="+completeLoaded+" target="+(sentinel.getTarget()==null?"none":sentinel.getTarget().getUUID())+" riskyVoidColumn="+risky+" moving="+!nav.isDone());
   }
  }
  if(st%20==0)out("PATROL_NATIVE post="+BlockPos.of(snap(sentinel).getLong("PatrolPost"))+" phase="+snap(sentinel).getInt("PatrolPhase")+" actual="+sentinel.position()+" nav="+dest+" target="+(sentinel.getTarget()==null?"none":sentinel.getTarget().getUUID()));
  if(sentinel.getY()<60)edgeHazard=true;
 }
 int checkVoid(int x,int z){
  var c=w.getChunkSource().getChunkNow(x>>4,z>>4);if(c==null)return 0;
  for(int y=0;y<=72;y++)if(!c.getBlockState(new BlockPos(x,y,z)).isAir())return 0;
  return 1;
 }
 void armPeace(){
  edgeAirColumns=checkVoid(331,-2)+checkVoid(329,-13);
  boolean support=w.hasChunkAt(new BlockPos(331,67,-12))&&w.getBlockState(new BlockPos(331,67,-12)).is(net.minecraft.world.level.block.Blocks.END_STONE);
  out("NORMAL_TERMINAL edgeAirColumns="+edgeAirColumns+" northNativeFloor="+support+" riskPathObserved="+edgeHazard+" navChanges="+navChanges+" safePatrolPaths="+safePatrolPaths+" maxChaseTravel="+maxChaseTravel+" actorPostDistSqr="+p.blockPosition().distSqr(POST)+" sameWhale="+anchor(whale,"CruiseAnchor",WANCHOR)+" sameSentinel="+anchor(sentinel,"PatrolPost",POST)+" activeChaseTicks="+targetTicks+" clearTicks="+clearTicks+" actualWhaleDelta="+whale.position().distanceTo(whaleFirst));
  if(edgeAirColumns!=2||!support||edgeHazard||safePatrolPaths<1||maxChaseTravel<.30||targetTicks<1||clearTicks<20||whale.position().distanceTo(whaleFirst)<.25){finish(false,"normalEvidenceIncomplete");return;}
  AABB bounded=new AABB(POST).inflate(80);
  for(Mob m:w.getEntitiesOfClass(Mob.class,bounded,m->(PASSIVE.contains(id(m))||HOSTILE.contains(id(m)))&&m.isAlive()))beforePeace.put(m.getUUID(),m);
  if(!beforePeace.containsKey(WHALE)||!beforePeace.containsKey(SENTINEL)){finish(false,"peaceInitialIdentitiesAbsent");return;}
  out("PEACE_BEFORE actualEntities="+population()+" unchangedNoReset=true radius=80");
  // Use the legitimate vanilla difficulty setter only after successful Normal phase.
  w.getServer().setDifficulty(Difficulty.PEACEFUL,true);
  stage=4;st=0;
 }
 Map<String,Integer> population(){Map<String,Integer> m=new TreeMap<>();for(var e:beforePeace.values())m.merge(id(e),1,Integer::sum);return m;}
 void checkPeace(){
  int enemy=0,removed=0,passives=0,preserved=0;
  Map<String,Integer> detail=new TreeMap<>();
  for(var s:beforePeace.entrySet()){
   Mob old=s.getValue();boolean loaded=w.getChunkSource().getChunkNow(old.blockPosition().getX()>>4,old.blockPosition().getZ()>>4)!=null;
   boolean live=w.getEntity(s.getKey())==old&&old.isAlive();
   if(!loaded)continue; // unloaded is not peaceful removal
   if(HOSTILE.contains(id(old))){enemy++;if(!live&&old.isRemoved()){removed++;detail.merge(id(old)+"_removed",1,Integer::sum);}}
   else{passives++;if(live){preserved++;detail.merge(id(old)+"_preserved",1,Integer::sum);}}
  }
  boolean same=w.getEntity(WHALE)==whale&&whale.isAlive()&&anchor(whale,"CruiseAnchor",WANCHOR);
  boolean absent=w.getEntity(SENTINEL)==null&&sentinel.isRemoved();
  out("PEACE_AFTER nativeTicks="+st+" difficulty="+w.getDifficulty()+" eligibleHostiles="+enemy+" removed="+removed+" eligiblePassives="+passives+" preserved="+preserved+" sameWhale="+same+" sentinelRemoved="+absent+" detail="+detail);
  finish(same&&absent&&enemy>0&&enemy==removed&&passives>0&&passives==preserved&&w.getDifficulty()==Difficulty.PEACEFUL,"coldPending");
 }
 void finish(boolean ok,String reason){
  out("RESULT status="+(ok?"PASS":"HOLD")+" reason="+reason+" stage="+stage+" actor="+p.position()+" hp="+p.getHealth()+" force="+w.getForcedChunks().size());
  active=false;w.getServer().getPlayerList().remove(p);w.getServer().getConnection().getConnections().remove(conn);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");
 }
 void tick(TickEvent.LevelTickEvent e){
  if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
  try{
   ticks++;st++;drain();
   if(!loggedActor||!p.isAlive()||!w.getForcedChunks().isEmpty()||ticks>2300){finish(false,"actorOrTime");return;}
   if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
   if(stage==0){
    if(ticks<100)return;
    if(w.getEntity(WHALE) instanceof Mob m&&w.getEntity(SENTINEL) instanceof Mob n&&disk.containsAll(Set.of(WHALE,SENTINEL))){
     whale=m;sentinel=n;whaleFirst=m.position();
     if(!anchor(m,"CruiseAnchor",WANCHOR)||!anchor(n,"PatrolPost",POST)){finish(false,"wrongAnchors");return;}
     out("NORMAL_COLD_ENTITIES whale="+m.getUUID()+" initial="+m.position()+" anchor="+WANCHOR+" sentinel="+n.getUUID()+" initial="+n.position()+" post="+POST+" bothLoadedFromDisk="+disk);
     moveActorOnce();stage=1;st=0;
    }return;
   }
   if(stage<=3&&(w.getEntity(WHALE)!=whale||w.getEntity(SENTINEL)!=sentinel||!whale.isAlive()||!sentinel.isAlive())){finish(false,"normalEntityLost");return;}
   if(stage<=3&&firstChase!=null&&sentinel.getTarget()==p)maxChaseTravel=Math.max(maxChaseTravel,sentinel.position().distanceTo(firstChase));
   if(stage<=3&&st%20==0)out("CRUISE_NATIVE pos="+whale.position()+" noGravity="+whale.isNoGravity()+" grounded="+whale.onGround()+" target="+whale.getTarget()+" savedAnchor="+BlockPos.of(snap(whale).getLong("CruiseAnchor")));
   if(stage==1){
    if(sentinel.getTarget()==p){targetTicks++;if(firstChase==null)firstChase=sentinel.position();out("CHASE realTarget="+p.getUUID()+" sentinelPos="+sentinel.position()+" actualNavMoving="+!sentinel.getNavigation().isDone()+" hp="+p.getHealth());}
    if(targetTicks>=12){stage=2;st=0;}else if(st>110)finish(false,"noNaturalChaseAtStart");
   }else if(stage==2){
    if(sentinel.getTarget()==p)targetTicks++;samplePatrol();
    if(++nodeTicks>85){finish(false,"routeMovementNode"+idx);return;}
    if(walk(ROUTE[idx])){
     out("REAL_NODE i="+idx+" pos="+p.position()+" postDistanceSqr="+p.blockPosition().distSqr(POST)+" sentinelTarget="+(sentinel.getTarget()==p)+" hp="+p.getHealth());
     nodeTicks=0;if(++idx==ROUTE.length){out("EXTERIOR_RETREAT noFurtherTeleport=true realChaserMoved="+(firstChase!=null?sentinel.position().distanceTo(firstChase):0));stage=3;st=0;}
    }
   }else if(stage==3){
    samplePatrol();
    if(sentinel.getTarget()==null)clearTicks++;else clearTicks=0;
    if(p.blockPosition().distSqr(POST)<=196){finish(false,"actorNotBeyondPostRadius");return;}
    if(st>=200&&clearTicks>=20)armPeace();
    else if(st>320)finish(false,"noActualDisengage");
   }else if(stage==4&&st>=60)checkPeace();
  }catch(Throwable x){x.printStackTrace();if(active)finish(false,"exception");}
 }
}
