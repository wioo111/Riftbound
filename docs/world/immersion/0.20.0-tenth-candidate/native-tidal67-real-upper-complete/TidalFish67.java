package privateqa.tidal;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.animal.AbstractSchoolingFish;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("tidalfish67qa") public final class TidalFish67 {
 static final BlockPos CORE=new BlockPos(898,28,-1840), GAP=new BlockPos(898,28,-1838), BASE=GAP.below(), STAND=new BlockPos(897,28,-1839), UPPER=new BlockPos(898,57,-1840);
 static final UUID ID=UUID.fromString("67000000-0000-4000-8000-000000500067");
 static final MethodLookup LEDGER=new MethodLookup();
 static final class MethodLookup {
   java.lang.reflect.Method get;
   CompoundTag row(ServerLevel w)throws ReflectiveOperationException{
    if(get==null){get=Class.forName("dev.riftstrata.world.echoes.TidalEcho$Data").getDeclaredMethod("get",ServerLevel.class);get.setAccessible(true);}
    var ledger=(net.minecraft.world.level.saveddata.SavedData)get.invoke(null,w);
    var rows=ledger.save(new CompoundTag()).getList("Cores",Tag.TAG_COMPOUND);
    for(Tag t:rows)if(t instanceof CompoundTag q&&q.getLong("Pos")==CORE.asLong()&&q.getLong("Gap")==GAP.asLong())return q;
    return new CompoundTag();
   }
 }
 record Fish(AbstractSchoolingFish mob,Vec3 position,Vec3 velocity,Vec3 want,boolean natural){}
 static final Set<UUID> ORIGINAL=Set.of(UUID.fromString("a3818313-dfab-4917-b23e-9e6659dc73b4"),UUID.fromString("bf0a88e4-1ef6-4b63-8e6c-272ce4a326b7"),UUID.fromString("f40217ca-3f0d-4de1-8d09-54c687b039d7"),UUID.fromString("3cfd4f25-536b-4cc2-896d-acb08b82c266"));
 final Set<UUID> coldKnown=new HashSet<>();
 record Track(Vec3 before,Vec3 toward,long tick){}
 final Set<UUID> queued=new HashSet<>(), natural=new HashSet<>();
 final Map<UUID,Fish> before=new LinkedHashMap<>(); final Map<UUID,Track> motion=new HashMap<>();
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; long start,phaseStart,expiry,expect; int phase,wildAdmitted,positive,actualMovement,baseline,pulses,afterExpiry,deepEligible;
 boolean cold,originalPulse;
 public TidalFish67(){if(Boolean.getBoolean("riftstrata.qa.tidalfish67")){
  var b=MinecraftForge.EVENT_BUS;
  b.addListener(this::setup);b.addListener(this::finalizeSpawn);b.addListener(this::join);
  b.addListener(EventPriority.HIGHEST,this::beforeEnd);
  b.addListener(EventPriority.LOWEST,this::afterEnd);
 }}

 static void log(String x){System.out.println("TIDALFISH67_"+x);}
 static void need(boolean t,String reason){if(!t)throw new IllegalStateException(reason);}
 void finalizeSpawn(MobSpawnEvent.FinalizeSpawn e){if(w!=null&&e.getLevel()==w&&e.getSpawnType()==MobSpawnType.NATURAL&&e.getEntity() instanceof AbstractSchoolingFish m
   &&m.distanceToSqr(Vec3.atCenterOf(CORE))<64*64&&queued.size()<256)queued.add(m.getUUID());}
 void join(EntityJoinLevelEvent e){if(e.getLevel()!=w||e.isCanceled())return;var id=e.getEntity().getUUID();if(e.loadedFromDisk()&&ORIGINAL.contains(id)){coldKnown.add(id);log("ORIGINAL_DISK_JOIN uuid="+id+" pos="+e.getEntity().position());}else if(!e.loadedFromDisk()&&queued.remove(id)&&natural.size()<256)natural.add(id);}
 void setup(net.minecraftforge.event.server.ServerStartedEvent e){try{
   w=e.getServer().overworld();
   need(w.getSeed()==-50119&&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("TidalFish67Synthetic")&&w.getForcedChunks().isEmpty()&&w.players().isEmpty()&&!java.nio.file.Files.exists(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat")),"sealed natural thermal donor");
   boolean day=w.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);if(!day)w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,e.getServer());
   p=new ServerPlayer(e.getServer(),w,new GameProfile(ID,"TidalFish67"));p.moveTo(897.5,28,-1838.5,0,0);
   var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
   e.getServer().getPlayerList().placeNewPlayer(conn,p);e.getServer().getConnection().getConnections().add(conn);
   need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.blockPosition().equals(STAND)&&p.getInventory().isEmpty(),"ordinary submerged actor exact initial stand");
   p.getInventory().setItem(0,PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.LONG_WATER_BREATHING));p.getInventory().setItem(1,new ItemStack(Items.PRISMARINE));p.getInventory().selected=0;
   need(p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND).consumesAction(),"native drink supplied standard potion");
   start=phaseStart=w.getGameTime();phase=1;log("SETUP seed=-50119 original fish only/new actual NATURAL, ordinary one potion and one repair block; no fish spawned or moved by QA");
  }catch(Throwable f){end("HOLD setup "+f);}}
 boolean active(){return w.getBlockEntity(CORE) instanceof ConduitBlockEntity c&&c.isActive();}
 void drain(){
  wire.runPendingTasks();Object o;ClientboundPlayerPositionPacket t=null;
  while((o=wire.readOutbound())!=null)try{
   if(o instanceof ClientboundPlayerPositionPacket x)t=x;
   if(o instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
   if(o instanceof ClientboundLevelParticlesPacket q&&q.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.BUBBLE
      &&q.getCount()==8&&q.getX()==898.5&&q.getY()==28.6&&q.getZ()==-1839.5)pulses++;
  }finally{ReferenceCountUtil.release(o);}
  if(t!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
 }
 List<AbstractSchoolingFish> close(){
  return w.getEntitiesOfClass(AbstractSchoolingFish.class,new AABB(UPPER).inflate(5),f->f.isAlive());
 }
 void beforeEnd(TickEvent.LevelTickEvent e){
  if(e.phase!=TickEvent.Phase.END||w==null||e.level!=w||phase<=0||!w.isPositionEntityTicking(CORE))return;
  before.clear();long now=w.getGameTime();deepEligible=0;
  for(var f:w.getEntitiesOfClass(AbstractSchoolingFish.class,new AABB(CORE).inflate(5),this::free)){
   Vec3 d=Vec3.atCenterOf(CORE).subtract(f.position()).multiply(1,.2,1);
   if(d.lengthSqr()>2&&d.lengthSqr()<=25&&clearSweep(f,f.getDeltaMovement().add(d.normalize().scale(.09)).scale(.95)))deepEligible++;
  }
  for(var f:close()){
   Track t=motion.remove(f.getUUID());
   if(t!=null&&now==t.tick()+1){
    double dot=f.position().subtract(t.before()).dot(t.toward());
    log("DISPLACEMENT uuid="+f.getUUID()+" toward="+dot+" pos="+f.position());
    if(dot>1.0e-5)actualMovement++;
   }
   if(now%20!=0||!free(f))continue;
   Vec3 d=Vec3.atCenterOf(UPPER).subtract(f.position()).multiply(1,0,1);
   if(d.lengthSqr()<=2||d.lengthSqr()>25)continue;
   Vec3 want=f.getDeltaMovement().add(d.normalize().scale(.09)).scale(.95);
   if(!clearSweep(f,want))continue;
   before.put(f.getUUID(),new Fish(f,f.position(),f.getDeltaMovement(),want,(natural.contains(f.getUUID())||coldKnown.contains(f.getUUID()))&&w.getEntity(f.getUUID())==f));
  }
 }
 boolean free(AbstractSchoolingFish f){return f.isAlive()&&f.isInWater()&&!f.fromBucket()&&!f.isPersistenceRequired()&&!f.hasCustomName();}
 boolean clearSweep(AbstractSchoolingFish fish,Vec3 want){
  Vec3 tr=want.scale(4);if(tr.lengthSqr()>1.5625)return false;
  AABB b=fish.getBoundingBox().expandTowards(tr);
  for(int x=(int)Math.floor(b.minX);x<(int)Math.ceil(b.maxX);x++)for(int y=(int)Math.floor(b.minY);y<(int)Math.ceil(b.maxY);y++)for(int z=(int)Math.floor(b.minZ);z<(int)Math.ceil(b.maxZ);z++){
   BlockPos cell=new BlockPos(x,y,z);var chunk=w.getChunkSource().getChunkNow(x>>4,z>>4);
   if(chunk==null||w.isOutsideBuildHeight(cell)||!w.getWorldBorder().isWithinBounds(cell)||!chunk.getBlockState(cell).is(Blocks.WATER))return false;
  }return true;
 }
 void place(){
  p.getInventory().selected=1;need(p.getMainHandItem().is(Items.PRISMARINE)&&p.getMainHandItem().getCount()==1,"real isolated repair stock");
  need(!active()&&w.getBlockState(GAP).is(Blocks.WATER)&&w.getBlockState(BASE).is(Blocks.SHROOMLIGHT),"original naturally generated repair socket");
  Vec3 eye=p.getEyePosition();Vec3 aim=new Vec3(898.72,27.98,-1837.62);
  var hit=w.clip(new ClipContext(eye,aim,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
  need(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(BASE)&&hit.getDirection()==net.minecraft.core.Direction.UP&&eye.distanceToSqr(hit.getLocation())<=20.25,"live clear native ray into authentic bottom repair face; actual "+hit.getBlockPos()+" "+hit.getDirection());
  var r=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
  need(r.consumesAction()&&p.getMainHandItem().isEmpty()&&w.getBlockState(GAP).is(Blocks.PRISMARINE),"true one prismarine debit and ordinary placement");
  log("PLACEMENT face="+hit.getDirection()+" actualBlock="+w.getBlockState(GAP)+" game="+w.getGameTime());
 }
 void afterEnd(TickEvent.LevelTickEvent e){
  if(e.phase!=TickEvent.Phase.END||w==null||e.level!=w||phase<=0)return;
  try{
   long now=w.getGameTime();need(now-start<2050,"wall of native game tickets bounded");
   drain();need(p.isAlive()&&p.getHealth()>=12&&w.getForcedChunks().isEmpty(),"actor safety and no forced coverage");
   if(!w.isPositionEntityTicking(CORE)||!w.isPositionEntityTicking(STAND))return;
   p.setDeltaMovement(Vec3.ZERO);p.doTick();
   if(now%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
   if(now%20!=0)return;
   var row=LEDGER.row(w);boolean has=row.contains("Expiry",Tag.TAG_LONG);
   if(phase==1&&cold){
    if(now-start<60)return;
    need(active()&&has&&row.getBoolean("Active")&&row.getLong("Expiry")==expect&&now<expect,"cold same real core original active TTL");
    expiry=expect;phase=3;log("COLD originalExpires="+expiry+" at="+now);return;
   }
   if(phase==1){
    need(!has&&!active(),"no baseline ecological record/active conduit");
    for(var f:before.values())if(f.natural()&&f.velocity().distanceToSqr(f.mob().getDeltaMovement())<1e-13){baseline++;log("PRE_REPAIR_ACTUAL_VELOCITY uuid="+f.mob().getUUID()+" pos="+f.position()+" before="+f.velocity()+" after="+f.mob().getDeltaMovement()+" deepEligible="+deepEligible+" game="+now);}
    if(now-start<100)return;
    need(p.hasEffect(MobEffects.WATER_BREATHING),"actual potion took effect");
    place();phaseStart=now;phase=2;return;
   }
   if(phase==2){
    if(!active()||!has||!row.getBoolean("Active")){need(now-phaseStart<110,"no real conduit activation or active ledger");return;}
    expiry=row.getLong("Expiry");need(expiry-now==1200,"native exact 1200 tick live ecology deadline at start");
    phase=3;log("RESTORED firstTick="+now+" expiry="+expiry+" beforeNaturalUnchanged="+baseline); 
   }
   if(phase==3&&now<expiry){
    need(has&&row.getLong("Expiry")==expiry,"original active expiry must not refresh");
    if((expiry-now)%100==0){
     int upperChanged=0;int upperEligible=before.size();
     for(var f:before.values()){
      if(f.natural())wildAdmitted++;
      if(f.want().distanceToSqr(f.mob().getDeltaMovement())<1e-12&&f.velocity().distanceToSqr(f.mob().getDeltaMovement())>1e-10){
       upperChanged++;
       need(deepEligible==0,"upper fallback must not accompany valid deep fish");
       if(f.natural()){positive++;motion.put(f.mob().getUUID(),new Track(f.position(),Vec3.atCenterOf(UPPER).subtract(f.position()).multiply(1,0,1).normalize(),now));}
       log("EXACT_UPPER_NUDGE uuid="+f.mob().getUUID()+" sourceNaturalOrKnownCold="+f.natural()+" pos="+f.position()+" deltaBefore="+f.velocity()+" expected="+f.want()+" deltaAfter="+f.mob().getDeltaMovement()+" horizontalAdded=true loadedPlainWaterSweep=true game="+now);
      }
     }
     need(upperChanged<=3,"same pulse more than 3 fish");log("PULSE_EXACT upperChanged="+upperChanged+" actualDeepEligible="+deepEligible+" accurateUpperEligible="+upperEligible+" game="+now);
    }
    if((expiry-now)%100==0)log("PULSE_ACCOUNT game="+now+" deepEligible="+deepEligible+" upperEligible="+before.size());
    return;
   }
   if(phase==3&&now>=expiry){
    need(!has&&active()&&w.getBlockState(GAP).is(Blocks.PRISMARINE),"original ecology gone at deadline, original conduit/frame intact");
    if(!originalPulse){originalPulse=true;afterExpiry=pulses;log("NATURAL_EXPIRE at="+now+" original="+expiry+" priorPulses="+pulses);}
    need(pulses==afterExpiry,"no repeated ecological bubble pulse after deadline");
    for(var f:before.values())need(f.velocity().distanceToSqr(f.mob().getDeltaMovement())<1e-13,"no upper current after expiration");
    if(now>=expiry+200){log("WARM_RESULT naturalFinalizedAndJoined="+natural.size()+" oldColdNaturalIdentities="+coldKnown+" naturalEligiblePulses="+wildAdmitted+" exactNaturalNudges="+positive+" actualTowardNextTicks="+actualMovement+" baselineSameTick="+baseline+" pulses="+pulses+" expiry="+expiry+" postExpiryTicks="+(now-expiry));
    end((positive>0&&actualMovement>0?"PASS_ACTUAL_UPPER":"HOLD_NO_UPPER_EFFECT")+" actual native expiry and no repeat, actorHP="+p.getHealth());}
   }
  }catch(Throwable f){end("HOLD "+f);}
 }
 void end(String s){
  phase=-1;log(s);
  if(p!=null&&wire!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(p.connection.connection);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;}log("COMPLETE_FOR_STOP");
 }
}
