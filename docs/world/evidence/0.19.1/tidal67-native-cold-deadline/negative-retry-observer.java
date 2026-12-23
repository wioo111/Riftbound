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
 static final BlockPos CORE=new BlockPos(370,28,-544), GAP=new BlockPos(370,28,-542), BASE=GAP.below(), STAND=new BlockPos(369,28,-543);
 static final UUID ID=UUID.fromString("67000000-0000-4000-8000-000000000067");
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
 record Track(Vec3 before,Vec3 toward,long tick){}
 final Set<UUID> queued=new HashSet<>(), natural=new HashSet<>();
 final Map<UUID,Fish> before=new LinkedHashMap<>(); final Map<UUID,Track> motion=new HashMap<>();
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; long start,phaseStart,expiry,expect; int phase,wildAdmitted,positive,actualMovement,baseline,pulses,afterExpiry;
 boolean cold,originalPulse;
 public TidalFish67(){if(Boolean.getBoolean("riftstrata.qa.tidalfish67")){
  var b=MinecraftForge.EVENT_BUS;
  b.addListener(this::command);b.addListener(this::finalizeSpawn);b.addListener(this::join);
  b.addListener(EventPriority.HIGHEST,this::diagBefore);
  b.addListener(EventPriority.HIGHEST,this::beforeEnd);
  b.addListener(EventPriority.LOWEST,this::diagAfter);
  b.addListener(EventPriority.LOWEST,this::afterEnd);
 }}

 static final boolean DIAG=Boolean.getBoolean("riftstrata.qa.tidalfish67.diagnose");
 static final BlockPos FRAME=new BlockPos(370,28,-546), ROOT=new BlockPos(352,28,-544);
 java.lang.reflect.Method canonical;
 long firstDiag=-1;
 String chunk67(ServerLevel level,BlockPos at) {
    var p=new net.minecraft.world.level.ChunkPos(at);
    var ch=level.getChunkSource().getChunkNow(p.x,p.z);
    return p+":"+(ch==null?"unavailable":ch.getFullStatus()+":"+ch.getBlockState(at).getBlock())
       +":blocktick="+level.shouldTickBlocksAt(p.toLong())+":entitytick="+level.isPositionEntityTicking(at);
 }
 void diagBefore(TickEvent.LevelTickEvent e){diag(e,"BEFORE");}
 void diagAfter(TickEvent.LevelTickEvent e){diag(e,"AFTER");}
 void diag(TickEvent.LevelTickEvent e,String side) {
  if(!DIAG||e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel level)
    ||!level.dimension().equals(Level.OVERWORLD)||level.getSeed()!=12001
    ||!level.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("TidalFish67Synthetic"))return;
  long now=level.getGameTime();
  if(firstDiag<0)firstDiag=now;
  if(now%20!=0||now-firstDiag>220)return;
  try{
   var ch=level.getChunkSource().getChunkNow(CORE.getX()>>4,CORE.getZ()>>4);
   // Observational only. Calling getBlockEntity here can promote pending NBT and mask the race.
   var be=ch==null?null:ch.getBlockEntities().get(CORE);
   boolean active=be instanceof ConduitBlockEntity c&&c.isActive();
   if(canonical==null){canonical=Class.forName("dev.riftstrata.world.echoes.TidalEcho").getDeclaredMethod("naturalCoreForGap",ServerLevel.class,BlockPos.class);canonical.setAccessible(true);}
   Object site=canonical.invoke(null,level,GAP);
   log("DIAG "+side+" t="+now+" players="+level.players().size()+" forced="+level.getForcedChunks().size()
      +" core="+chunk67(level,CORE)+" gap="+chunk67(level,GAP)+" north="+chunk67(level,FRAME)+" root="+chunk67(level,ROOT)
      +" BE="+(be==null?"absent":be.getType()+":"+System.identityHashCode(be)+":removed="+be.isRemoved())
      +" active="+active+" canonical="+site+" ledger="+LEDGER.row(level));
  }catch(ReflectiveOperationException ex){log("DIAG_ERROR "+ex); }
 }
 static void log(String x){System.out.println("TIDALFISH67_"+x);}
 static void need(boolean t,String reason){if(!t)throw new IllegalStateException(reason);}
 void finalizeSpawn(MobSpawnEvent.FinalizeSpawn e){if(w!=null&&e.getLevel()==w&&e.getSpawnType()==MobSpawnType.NATURAL&&e.getEntity() instanceof AbstractSchoolingFish m
   &&m.distanceToSqr(Vec3.atCenterOf(CORE))<64*64&&queued.size()<256)queued.add(m.getUUID());}
 void join(EntityJoinLevelEvent e){if(e.getLevel()==w&&!e.loadedFromDisk()&&queued.remove(e.getEntity().getUUID())&&natural.size()<256)natural.add(e.getEntity().getUUID());}
 void command(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("tidalfish67").requires(c->c.getEntity()==null&&c.hasPermission(4)).executes(c->{
  try{
   w=c.getSource().getServer().overworld();cold=Boolean.getBoolean("riftstrata.qa.tidalfish67.cold");expect=Long.getLong("riftstrata.qa.tidalfish67.expiry",0L);
   boolean has=java.nio.file.Files.isRegularFile(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat"));
   need(w.getSeed()==12001&&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("TidalFish67Synthetic")&&w.getForcedChunks().isEmpty()&&w.players().isEmpty()&&has==cold,"sealed seed12001; same QA identity exists only in cold");
   p=new ServerPlayer(w.getServer(),w,new GameProfile(ID,"TidalFish67"));
   if(!cold)p.moveTo(369.5,28,-542.5,0,0);
   var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
   w.getServer().getPlayerList().placeNewPlayer(conn,p);w.getServer().getConnection().getConnections().add(conn);
   need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.blockPosition().equals(STAND),"ordinary native submerged actor exact cold stand");
   if(!cold){
    need(p.getInventory().isEmpty(),"fresh QA inventory");
    p.getInventory().setItem(0,PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.LONG_WATER_BREATHING));
    p.getInventory().setItem(1,new ItemStack(Items.PRISMARINE));p.getInventory().selected=0;
    need(p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND).consumesAction(),"native drink supplied standard potion");
   }
   start=phaseStart=w.getGameTime();phase=1;
   log("SETUP cold="+cold+" gameTick="+start+" expiryExpected="+expect+" artificial supplies ordinary Water Breathing potion and one repair block; no fish spawned or moved by QA");
  }catch(Throwable f){end("HOLD setup "+f);}return 1;}));}
 boolean active(){return w.getBlockEntity(CORE) instanceof ConduitBlockEntity c&&c.isActive();}
 void drain(){
  wire.runPendingTasks();Object o;ClientboundPlayerPositionPacket t=null;
  while((o=wire.readOutbound())!=null)try{
   if(o instanceof ClientboundPlayerPositionPacket x)t=x;
   if(o instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
   if(o instanceof ClientboundLevelParticlesPacket q&&q.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.BUBBLE
      &&q.getCount()==8&&q.getX()==370.5&&q.getY()==28.6&&q.getZ()==-543.5)pulses++;
  }finally{ReferenceCountUtil.release(o);}
  if(t!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
 }
 List<AbstractSchoolingFish> close(){
  return w.getEntitiesOfClass(AbstractSchoolingFish.class,new AABB(CORE).inflate(5),f->f.isAlive());
 }
 void beforeEnd(TickEvent.LevelTickEvent e){
  if(e.phase!=TickEvent.Phase.END||w==null||e.level!=w||phase<=0||!w.isPositionEntityTicking(CORE))return;
  before.clear();long now=w.getGameTime();
  for(var f:close()){
   Track t=motion.remove(f.getUUID());
   if(t!=null&&now==t.tick()+1){
    double dot=f.position().subtract(t.before()).dot(t.toward());
    log("DISPLACEMENT uuid="+f.getUUID()+" toward="+dot+" pos="+f.position());
    if(dot>1.0e-5)actualMovement++;
   }
   if(now%20!=0||!f.isInWater()||f.fromBucket()||f.isPersistenceRequired()||f.hasCustomName())continue;
   Vec3 d=Vec3.atCenterOf(CORE).subtract(f.position()).multiply(1,.2,1);
   if(d.lengthSqr()<=2||d.lengthSqr()>25)continue;
   Vec3 want=f.getDeltaMovement().add(d.normalize().scale(.09)).scale(.95);
   if(want.scale(4).lengthSqr()>1.5625)continue;
   before.put(f.getUUID(),new Fish(f,f.position(),f.getDeltaMovement(),want,natural.contains(f.getUUID())));
  }
 }
 void place(){
  p.getInventory().selected=1;need(p.getMainHandItem().is(Items.PRISMARINE)&&p.getMainHandItem().getCount()==1,"real isolated repair stock");
  need(!active()&&w.getBlockState(GAP).is(Blocks.WATER)&&w.getBlockState(BASE).is(Blocks.SHROOMLIGHT),"original naturally generated repair socket");
  Vec3 eye=p.getEyePosition();Vec3 aim=new Vec3(370.72,27.98,-541.62);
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
    need(has&&row.getBoolean("Active")&&row.getLong("Expiry")==expect&&now<expect,"cold same original TTL");
    if(!active()){need(now-start<220,"native conduit never became active during bounded resume");return;}
    
    expiry=expect;phase=4;phaseStart=now;
    need(p.distanceToSqr(Vec3.atCenterOf(GAP))<9&&w.getBlockState(GAP).is(Blocks.PRISMARINE),"reachable genuine repaired prismarine");
    need(p.gameMode.destroyBlock(GAP)&&!w.getBlockState(GAP).is(Blocks.PRISMARINE),"genuine Survival player removed repaired prismarine");
    log("FRAME_REMOVED t="+now+" expiry="+expiry+" conduitTransientActive="+active()+" stillLedger="+has);return;
   }
   if(phase==1){
    need(!has&&!active(),"no baseline ecological record/active conduit");
    for(var f:before.values())if(f.natural()&&f.velocity().distanceToSqr(f.mob().getDeltaMovement())<1e-13)baseline++;
    if(now-start<220)return;
    need(p.hasEffect(MobEffects.WATER_BREATHING),"actual potion took effect");
    place();phaseStart=now;phase=2;return;
   }
   if(phase==2){
    if(!active()||!has||!row.getBoolean("Active")){need(now-phaseStart<110,"no real conduit activation or active ledger");return;}
    expiry=row.getLong("Expiry");need(expiry-now==1200,"native exact 1200 tick live ecology deadline at start");
    phase=3;log("RESTORED firstTick="+now+" expiry="+expiry+" beforeNaturalUnchanged="+baseline); 
   }
   if(phase==4){
    need(now<=phaseStart+20&&!has&&now<expiry&&w.getBlockState(CORE).is(Blocks.CONDUIT),
         "actual removal clears ledger by next poll, ahead of expiry, with real core retained");
    end("PASS COLD BREAK frame removal t="+phaseStart+" cleared t="+now+" originalExpiry="+expiry);return;
   }
   if(phase==3&&now<expiry){
    need(has&&row.getLong("Expiry")==expiry,"original active expiry must not refresh");
    if((expiry-now)%100==0){
     for(var f:before.values()){
      if(!f.natural())continue;wildAdmitted++;
      if(f.want().distanceToSqr(f.mob().getDeltaMovement())<1e-12&&f.velocity().distanceToSqr(f.mob().getDeltaMovement())>1e-10){
       positive++;motion.put(f.mob().getUUID(),new Track(f.position(),Vec3.atCenterOf(CORE).subtract(f.position()).normalize(),now));
       log("TRUE_NATURAL_NUDGE uuid="+f.mob().getUUID()+" pos="+f.position()+" deltaBefore="+f.velocity()+" deltaAfter="+f.mob().getDeltaMovement()+" game="+now);
      }
     }
    }
    if(!cold&&expiry-now<=600){
     log("WARM_RESULT naturalFinalizedAndJoined="+natural.size()+" naturalEligiblePulses="+wildAdmitted+" exactNaturalNudges="+positive+" actualTowardNextTicks="+actualMovement+" baselineSameTick="+baseline+" pulses="+pulses+" expiry="+expiry);
     need(pulses>0&&active(),"true ecological bubble pulses and real active conduit while saving");
     end((positive>0&&actualMovement>0?"PASS":"NO_FISH_SAMPLE")+" WARM sealed original expiry="+expiry);return;
    }
    return;
   }
   if(cold&&now>=expiry){
    need(!has&&active()&&w.getBlockState(GAP).is(Blocks.PRISMARINE),"original ecology gone at deadline, original conduit/frame intact");
    if(!originalPulse){originalPulse=true;afterExpiry=pulses;log("NATURAL_EXPIRE at="+now+" original="+expiry+" priorPulses="+pulses);}
    need(pulses==afterExpiry,"no repeated ecological bubble pulse after deadline");
    if(now>=expiry+200)end("PASS COLD original deadline no repeat and native core still active");
   }
  }catch(Throwable f){end("HOLD "+f);}
 }
 void end(String s){
  phase=-1;log(s);
  if(p!=null&&wire!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(p.connection.connection);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;}
 }
}
