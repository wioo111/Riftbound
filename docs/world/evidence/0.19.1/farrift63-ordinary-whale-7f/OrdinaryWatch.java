package privateqa.whale63;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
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
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("privatewhale63")
public final class OrdinaryWatch {
 static final BlockPos SITE=new BlockPos(355,79,-36);
 static final int WINDOW=4800;
 static final Set<String> TARGETS=Set.of("riftstrata:floating_whale","riftstrata:star_deer","riftstrata:crystal_butterfly","riftstrata:rock_shell","riftstrata:rift_hound","riftstrata:void_eel","riftstrata:lost_sentinel","riftstrata:court_guard");
 ServerLevel w;ServerPlayer player;Connection conn;EmbeddedChannel wire;boolean active;long serverTicks,start=-1;
 int sched,capacity,blocked;
 Map<String,Integer> checks=new TreeMap<>(),finalizeCounts=new TreeMap<>(),joins=new TreeMap<>();
 record Birth(String id,MobSpawnType type,BlockPos pos,long time){}
 final Map<UUID,Birth> finalized=new HashMap<>();
 final Map<UUID,Mob> pending=new LinkedHashMap<>();
 static void out(String s){System.out.println("WHALE63_ORDINARY "+s);}
 static String id(Entity p){return String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(p.getType()));}
 String biome(BlockPos p){return w.getBiome(p).unwrapKey().map(k->k.location().toString()).orElse("unknown");}
 public OrdinaryWatch(){if(Boolean.getBoolean("privatewhale63")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);bus.addListener(EventPriority.LOWEST,this::placement);bus.addListener(EventPriority.LOWEST,this::finalizeSpawn);bus.addListener(EventPriority.LOWEST,this::join);}}
 void start(ServerStartedEvent e){
  var srv=e.getServer();Path path=srv.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
  String pin=System.getProperty("privatewhale63.pin","");
  if(!Set.of("b8a8af","7f941a").contains(pin))throw new IllegalStateException("known exact QA candidate only");
  if(!path.getFileName().toString().equals("Whale63Synthetic")||!path.getParent().getFileName().toString().equals("ordinary-"+pin+"-seed12001")||!Files.isRegularFile(path.getParent().resolve("private-whale63.sentinel")))throw new IllegalStateException("private original clone only");
  w=srv.getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,new ResourceLocation("riftstrata","far_rift")));
  if(w==null||w.getSeed()!=12001L||!w.getForcedChunks().isEmpty()||!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))throw new IllegalStateException("original Far Rift settings required");
  player=new ServerPlayer(srv,w,new GameProfile(UUID.fromString("f6331200-1000-4000-8000-000000000001"),"Whale63QA"));
  conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();srv.getPlayerList().placeNewPlayer(conn,player);srv.getConnection().getConnections().add(conn);
  player.setGameMode(GameType.SURVIVAL);
  player.setItemSlot(EquipmentSlot.HEAD,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
  player.setItemSlot(EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
  player.setItemSlot(EquipmentSlot.LEGS,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_LEGGINGS));
  player.setItemSlot(EquipmentSlot.FEET,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_BOOTS));
  Vec3 q=Vec3.atBottomCenterOf(SITE);player.teleportTo(w,q.x,q.y,q.z,Set.of(),0,0);w.getChunkSource().move(player);
  active=true;out("START oneControlledInitialPosition="+q+" dimension="+w.dimension().location()+" seed="+w.getSeed()+" gameTime="+w.getGameTime()+" difficulty="+w.getDifficulty());
 }
 boolean watching(ServerLevel level){return active&&start>=0&&level==w;}
 void placement(MobSpawnEvent.SpawnPlacementCheck e){
  if(!watching(e.getLevel().getLevel())||e.getSpawnType()!=MobSpawnType.NATURAL)return;
  String k=String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(e.getEntityType()));if(!TARGETS.contains(k))return;
  checks.merge(k,1,Integer::sum);
  if(k.equals("riftstrata:floating_whale"))out("WHALE_PLACEMENT_CHECK gameTime="+w.getGameTime()+" pos="+e.getPos()+" default="+e.getDefaultResult()+" result="+e.getResult());
 }
 void finalizeSpawn(MobSpawnEvent.FinalizeSpawn e){
  if(!watching(e.getLevel().getLevel()))return;
  Mob m=e.getEntity();String k=id(m);if(!TARGETS.contains(k))return;
  var type=e.getSpawnType();if(type!=MobSpawnType.NATURAL&&type!=MobSpawnType.CHUNK_GENERATION)return;
  finalized.put(m.getUUID(),new Birth(k,type,m.blockPosition().immutable(),w.getGameTime()));finalizeCounts.merge(k+"/"+type,1,Integer::sum);
 }
 void join(EntityJoinLevelEvent e){
  if(!active||e.getLevel()!=w||!(e.getEntity() instanceof Mob m)||!TARGETS.contains(id(m)))return;
  Birth b=finalized.get(m.getUUID());
  if(e.loadedFromDisk()){out("LOADED_NOT_BIRTH id="+id(m)+" uuid="+m.getUUID()+" pos="+m.blockPosition());return;}
  if(b!=null)pending.put(m.getUUID(),m);
 }
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object q=wire.readOutbound();if(q==null)break;if(q instanceof ClientboundKeepAlivePacket k)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(q instanceof ClientboundPlayerPositionPacket k)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(k.getId()));ReferenceCountUtil.release(q);}}
 void finish(String reason){
  out("SUMMARY reason="+reason+" observedTicks="+(start<0?0:w.getGameTime()-start)+" creatureCadences="+sched+" globalCapAvailable="+capacity+" globalCapSaturated="+blocked+" checks="+checks+" finalized="+finalizeCounts+" genuineNewJoins="+joins+" forced="+w.getForcedChunks().size());
  active=false;w.getServer().getPlayerList().remove(player);w.getServer().getConnection().getConnections().remove(conn);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");
 }
 void tick(TickEvent.LevelTickEvent e){
  if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
  try{
   serverTicks++;drain();long gt=w.getGameTime();var state=w.getChunkSource().getLastSpawnState();
   if(!player.isAlive()||player.isCreative()||player.isSpectator()||player.distanceToSqr(Vec3.atBottomCenterOf(SITE))>1||!w.getForcedChunks().isEmpty()){finish("hold-actor-or-world");return;}
   if(start<0){
    if(serverTicks>1300){finish("hold-unready");return;}
    if(serverTicks<100||state==null||state.getSpawnableChunkCount()<1||!w.isPositionEntityTicking(SITE)||!w.players().contains(player))return;
    if(!biome(SITE).equals("riftstrata:far_rift_sky_isles")){finish("hold-wrong-biome");return;}
    start=gt;var list=w.getBiome(SITE).value().getMobSettings().getMobs(MobCategory.CREATURE);
    out("READY actualBiome="+biome(SITE)+" worldTime="+gt+" spawnable="+state.getSpawnableChunkCount()+" actualForgeCreatureList="+list.unwrap()+" sharedPassiveCounts="+state.getMobCategoryCounts());
   }
   for(var iter=pending.entrySet().iterator();iter.hasNext();){var p=iter.next();var m=p.getValue();if(w.getEntity(m.getUUID())!=m)continue;
    var b=finalized.remove(m.getUUID());iter.remove();if(b==null)continue;
    joins.merge(b.id()+"/"+b.type(),1,Integer::sum);
    out("MATCHED_NATIVE_JOIN id="+b.id()+" reason="+b.type()+" uuid="+m.getUUID()+" initial="+b.pos()+" current="+m.position()+" biome="+biome(b.pos())+" eventGameTime="+b.time()+" liveGameTime="+gt+" previousGenNotNatural="+(b.type()!=MobSpawnType.NATURAL));
   }
   if(gt>start&&gt%400L==0&&state!=null){
    int placed=state.getSpawnableChunkCount();int cap=MobCategory.CREATURE.getMaxInstancesPerChunk()*placed/289;int count=state.getMobCategoryCounts().getInt(MobCategory.CREATURE);
    sched++;if(count<cap)capacity++;else blocked++;
    var nearby=w.getEntitiesOfClass(Mob.class,new AABB(SITE).inflate(96),m->m.getType().getCategory()==MobCategory.CREATURE);
    var populations=new TreeMap<String,Integer>();for(Mob m:nearby)populations.merge(id(m)+"/persistent="+m.isPersistenceRequired(),1,Integer::sum);
    out("CADENCE gameTime="+gt+" spawnable="+placed+" globalCategoryCount="+count+" cap="+cap+" globalBelowCap="+(count<cap)+" localApprovalNotInferred=true nearbyLoaded="+populations+" occupied="+state.getMobCategoryCounts());
    for(Mob m:nearby)if(id(m).equals("riftstrata:floating_whale"))out("CRUISE uuid="+m.getUUID()+" pos="+m.position()+" velocity="+m.getDeltaMovement()+" grounded="+m.onGround()+" hasTarget="+(m.getTarget()!=null)+" collides="+!w.noCollision(m,m.getBoundingBox()));
   }
   if(gt-start>=WINDOW)finish("prespecified-window-complete");
  }catch(Throwable x){x.printStackTrace();if(active)finish("hold-exception");}
 }
}
