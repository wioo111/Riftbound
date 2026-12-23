package privateqa.wild275;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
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
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.world.riftlife.*;

@Mod("riftwild275qa")
public class WhaleFollowObserver {
 static final UUID PLAYER=UUID.fromString("ce9189da-bbba-4d68-a48d-ad2c19039321");
 static final UUID WHALE=UUID.fromString("3096f679-9546-4241-9a64-23dec3228986");
 static final Set<UUID> PRIOR_BUTTERFLIES=Set.of(UUID.fromString("2e7307ad-cf26-4027-81ad-ee0fc43a57bf"),UUID.fromString("476bf4e0-805d-43d6-91a4-a766e3b108f2"),UUID.fromString("408e05b9-ee9c-46ae-b751-3a6fc8e01727"),UUID.fromString("0d96a4cb-58dd-4745-9d68-cd92329107fb"),UUID.fromString("7d357ce8-718b-431c-a001-91f781a0c0ee"),UUID.fromString("167f9d03-e4f3-47b0-8ad0-752d143d97a9"));
 static final Vec3 OBSERVER=new Vec3(345.5,69,-54.5);
 // Actual prior f9 native whale location (366.0285,84.798,-19.9995).
 // Only use this as a controlled starting area; never teleport the whale.
 static final Vec3 HISTORICAL=new Vec3(366.02853360796126,84.79802115569584,-19.999460057561123);
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;
 boolean active,positioned,controlled=Boolean.getBoolean("whale.follow.controlled"),placementUsed;
 UUID placed; boolean spawnWindow,spawnedCommand,actualControlledButterfly; final Map<UUID,MobSpawnType> finalized=new HashMap<>();int ticks,ready,playerTicks,adultTicks,signalTicks,signalAbsent,entered,exited,followingTicks;double travel,whaleTravel;
 Vec3 previousFollow,firstWhale;UUID followed;boolean actualDiskWhale,actualDiskButterfly;
 final Map<UUID,Boolean> disk=new HashMap<>(); final Map<UUID,String> state=new HashMap<>();
 public WhaleFollowObserver(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(EventPriority.LOWEST,this::join);bus.addListener(this::finalized);bus.addListener(this::tick);bus.addListener(this::playertick);}}
 static void out(String s){System.out.println("WHALE_FOLLOW8 "+s);}
 static Object field(Object o,String name)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
 static boolean loaded(ServerLevel w,AABB box){
  return box.minY>=w.getMinBuildHeight()&&box.maxY<w.getMaxBuildHeight()&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
 }
 void finalized(MobSpawnEvent.FinalizeSpawn e){
  if(spawnWindow&&e.getEntity() instanceof CrystalButterfly)finalized.put(e.getEntity().getUUID(),e.getSpawnType());
 }
 void join(EntityJoinLevelEvent e){
  if(!(e.getLevel() instanceof ServerLevel level)||!level.dimension().location().equals(new ResourceLocation("riftstrata","far_rift")))return;
  Entity mob=e.getEntity();
  if(mob.getUUID().equals(WHALE)||PRIOR_BUTTERFLIES.contains(mob.getUUID())){
   disk.put(mob.getUUID(),e.loadedFromDisk());
   out("HISTORICAL_JOIN id="+mob.getType()+" uuid="+mob.getUUID()+" disk="+e.loadedFromDisk()+" pos="+mob.position()+" tick="+mob.tickCount);
  }
  if(spawnWindow&&!e.loadedFromDisk()&&mob instanceof CrystalButterfly b){
   if(placed!=null)throw new IllegalStateException("more than one controlled butterfly");
   placed=b.getUUID();spawnedCommand=finalized.get(placed)==MobSpawnType.COMMAND;
   out("CONTROLLED_JOIN uuid="+placed+" type="+finalized.get(placed)+" loadedFromDisk=false tick="+b.tickCount+" pos="+b.position()+" noAI="+b.isNoAi());
  }
 }
 void spawnOne(FloatingWhale whale,Vec3 signal){
  if(placementUsed||!controlled)return;
  // Authored largest butterfly body fits this real loaded clear box. One actual
  // vanilla COMMAND spawn, no NBT override, no setPos/AI/anchor/partner writes.
  Vec3 motion=whale.getDeltaMovement().normalize();
  Vec3 lateral=new Vec3(-motion.z,0,motion.x).normalize();
  for(Vec3 point:List.of(signal.add(lateral.scale(2)),signal.subtract(lateral.scale(2)),signal.add(0,-1.6,0),signal.add(motion.scale(-2)))){
   AABB box=new AABB(point.x-.25,point.y,point.z-.25,point.x+.25,point.y+.5,point.z+.25);
   if(!loaded(w,box)||!w.getWorldBorder().isWithinBounds(box)||!w.noCollision(box)||w.containsAnyLiquid(box)||whale.getBoundingBox().intersects(box)||!w.hasChunkAt(BlockPos.containing(point))||!w.isPositionEntityTicking(BlockPos.containing(point)))continue;
   if(w.clip(new ClipContext(point.add(0,.35,0),whale.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,whale)).getType()!=HitResult.Type.MISS)continue;
   placementUsed=true;spawnWindow=true;
   try{
    String cmd=String.format(Locale.ROOT,"summon riftstrata:crystal_butterfly %.6f %.6f %.6f",point.x,point.y,point.z);
    int result=w.getServer().getCommands().performPrefixedCommand(w.getServer().createCommandSourceStack().withLevel(w).withPosition(point),cmd);
    out("CONTROLLED_COMMAND result="+result+" uuid="+placed+" actualSignal="+signal+" actualWhaleBox="+whale.getBoundingBox()+" start="+point+" forced="+w.getForcedChunks().size());
   }finally{spawnWindow=false;}
   return;
  }
 }
 void start(ServerStartedEvent e){
  var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private world");
  w=Objects.requireNonNull(s.getLevel(ResourceKey.create(Registries.DIMENSION,new ResourceLocation("riftstrata","far_rift"))));
  if(w.getSeed()!=12001||!w.getForcedChunks().isEmpty()||!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))throw new IllegalStateException("wrong donor/rules");
  p=new ServerPlayer(s,w,new GameProfile(PLAYER,"WhaleFollowNative"));
  Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
  p.setGameMode(GameType.CREATIVE);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));p.setShiftKeyDown(true);
  p.teleportTo(w,OBSERVER.x,OBSERVER.y,OBSERVER.z,Set.of(),90,0);w.getChunkSource().move(p);
  active=true;out("START seed=12001 observer="+OBSERVER+" controlled="+controlled+" observerMode=CREATIVE-for-ecology-only forced=0");
 }
 void playertick(TickEvent.PlayerTickEvent e){if(active&&e.phase==TickEvent.Phase.END&&e.player==p)playerTicks++;}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 void finish(String why){
  boolean pass=why.equals("completed")&&actualDiskWhale&&actualControlledButterfly&&adultTicks>0&&signalTicks>0&&signalAbsent>0&&entered>0&&followingTicks>=4&&travel>.12&&exited>0&&w.getForcedChunks().isEmpty()&&controlled&&placementUsed&&spawnedCommand;
  out("RESULT pass="+pass+" reason="+why+" ticks="+ticks+" observing="+ready+" playerTicks="+playerTicks+" adultTicks="+adultTicks+" signalTicksOutside="+signalTicks+" signalAbsent="+signalAbsent+" historicalWhaleDisk="+actualDiskWhale+" historicalButterflyDisk="+actualDiskButterfly+" actualControlledButterfly="+actualControlledButterfly+" commandOrigin="+spawnedCommand+" entered="+entered+" followedTicks="+followingTicks+" actualFollowingDistance="+travel+" actualWhaleDisplacement="+whaleTravel+" relationExited="+exited+" followedUUID="+followed+" controlledPlacement="+placementUsed+" placedUUID="+placed+" forced="+w.getForcedChunks().size()+" HP="+p.getHealth());
  active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");
 }
 void tick(TickEvent.ServerTickEvent e){
  if(!active||e.phase!=TickEvent.Phase.END)return;
  try {
   ++ticks;drain();if(!p.isAlive()){finish("HOLD observer died");return;}
   if(!w.getForcedChunks().isEmpty()){finish("HOLD nonzero forced chunks");return;}
   if(ticks>1850){finish("HOLD absolute bound");return;}
   if(ticks<60||!w.isPositionEntityTicking(p.blockPosition()))return;
   if(!positioned){
    boolean safe=w.noCollision(p,p.getBoundingBox())&&w.getBlockState(p.blockPosition().below()).isFaceSturdy(w,p.blockPosition().below(),Direction.UP);
    if(!safe){finish("HOLD initial stand");return;}positioned=true;
   }
   ++ready;Entity entity=w.getEntity(WHALE);
   if(!(entity instanceof FloatingWhale whale)||!whale.isAlive()||!w.isPositionEntityTicking(whale.blockPosition())){if(ready>=900)finish("HOLD historic whale missing/tick unavailable");return;}
   actualDiskWhale=Boolean.TRUE.equals(disk.get(WHALE));if(whale.isNoAi()){finish("HOLD whale disabled AI");return;}
   if(firstWhale==null)firstWhale=whale.position();whaleTravel=Math.max(whaleTravel,whale.position().distanceTo(firstWhale));
   if(whale.bodyScale()>=.8F){
    adultTicks++;
    Optional<Vec3> signal=whale.flightSignal();
    if(signal.isPresent()){
     Vec3 at=signal.get();
     if(whale.getBoundingBox().contains(at)||at.y>=whale.getBoundingBox().minY){finish("HOLD actual signal inside adult AABB/not below "+at);return;}
     if(!w.hasChunkAt(BlockPos.containing(at))||!w.getBlockState(BlockPos.containing(at)).isAir()){finish("HOLD signal not loaded native air");return;}
     signalTicks++;if(signalTicks>=4&&!placementUsed)spawnOne(whale,at);if(signalTicks<=3||signalTicks%40==0)out("ACTUAL_SIGNAL uuid="+WHALE+" point="+at+" whaleBox="+whale.getBoundingBox()+" velocity="+whale.getDeltaMovement()+" actualTick="+whale.tickCount);
    }else signalAbsent++;
   }
   // Direct lookup of only previously natural UUIDs, never whole-world scanning.
   for(UUID u:placed==null?Set.<UUID>of():Set.of(placed)){
    Entity raw=w.getEntity(u);if(!(raw instanceof CrystalButterfly b)||!b.isAlive()||b.isNoAi()||!w.isPositionEntityTicking(b.blockPosition())||!spawnedCommand)continue;
    if(controlled&& !u.equals(placed))continue;
    actualControlledButterfly=true;
    Object relation=field(b,"relation"),other=field(b,"partner");
    boolean isFollowing=String.valueOf(relation).equals("WHALE")&&other==whale;
    String prior=state.put(u,isFollowing?"WHALE":"OTHER");
    if(isFollowing&&followed==null){
     followed=u;entered++;previousFollow=b.position();out("ACTUAL_RELATION_ENTER uuid="+u+" partner="+WHALE+" pos="+b.position()+" slot="+field(b,"relationSlot")+" home="+field(b,"anchor")+" tick="+b.tickCount);
    }
    if(u.equals(followed)){
     if(isFollowing){
      if(whale.getBoundingBox().intersects(b.getBoundingBox())){finish("HOLD following butterfly intersects adult core");return;}
      followingTicks++;if(previousFollow!=null)travel+=b.position().distanceTo(previousFollow);previousFollow=b.position();
      if(followingTicks<=4||followingTicks%16==0)out("ACTUAL_FOLLOW uuid="+u+" pos="+b.position()+" velocity="+b.getDeltaMovement()+" relation="+relation+" signal="+whale.flightSignal()+" tick="+b.tickCount);
     }else if("WHALE".equals(prior)){
      exited++;out("ACTUAL_RELATION_EXIT uuid="+u+" actualNewRelation="+relation+" partner="+other+" tick="+b.tickCount+" signal="+whale.flightSignal());finish("completed");return;
     }
    }
   }
   if(ready>=900)finish("HOLD no complete relationship within bounded window");
  }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}
 }
}
