package privateqa.loot260;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("fourcache260qa") public final class FourCache260 {

 static final UUID ID=UUID.fromString("26000000-0000-4000-8000-000050948123");
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; Connection conn; BlockPos initial;
 boolean active; int ticks;
 static void require(boolean x,String msg){if(!x)throw new IllegalStateException(msg);}
 static void log(String x){System.out.println("FOURCACHE260_"+x);}
 public FourCache260(){if(Boolean.getBoolean("fourcache260qa")){
  var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);bus.addListener(this::birth);bus.addListener(this::join);bus.addListener(this::injury);
 }}
 void start(ServerStartedEvent e){
  try {
   var server=e.getServer();w=server.overworld();
   require(server.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Abyss50CountSynthetic")
    &&w.getSeed()==948123&&w.players().isEmpty()&&w.getForcedChunks().isEmpty()&&w.getDifficulty()==Difficulty.NORMAL
    &&!java.nio.file.Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat")),"private same untouched seed and ordinary mode");
   p=new ServerPlayer(server,w,new GameProfile(ID,"FourCache260"));
   initial=new BlockPos(-2343, 62, -422);
   p.moveTo(-2342.5,62,-421.5,0,0);
   conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
   server.getPlayerList().placeNewPlayer(conn,p);server.getConnection().getConnections().add(conn);
   require(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.blockPosition().equals(initial)&&p.getInventory().isEmpty(),"one disclosed initial setup only");
   p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
   p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
   p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));p.getInventory().setItem(0,new ItemStack(Items.IRON_SWORD));
   p.getInventory().setItem(1,new ItemStack(Items.BREAD,16));p.getInventory().selected=0;
   boolean priorCycle=w.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT); if(!priorCycle)w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,server); log("COPY_RESTORE_NORMAL_DAY_CYCLE prior="+priorCycle+" preservedGameTime="+w.getGameTime()+" preservedDayTime="+w.getDayTime()+" originalDonorHistoricallyControlled=true");
   active=true;log("START controlled ordinary ecology observer at a previously verified native near-water ordinary seed observation; no ecosystem intervention");
  } catch(Throwable t){finish(false,"setup "+t);}
 }
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();Object x;while((x=wire.readOutbound())!=null)try{
  if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
  else if(x instanceof ClientboundPlayerPositionPacket t)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
 }finally{ReferenceCountUtil.release(x);}}


 static final BlockPos CAVE=new BlockPos(-2343, 35, -422);
 final Map<UUID,String> births=new LinkedHashMap<>(), counts=new LinkedHashMap<>();
 final Set<UUID> joined=new LinkedHashSet<>();
 final Map<UUID,String> qualifications=new LinkedHashMap<>();
 static final Set<String> VANILLA_WATER=Set.of("minecraft:cod","minecraft:salmon","minecraft:pufferfish","minecraft:tropical_fish","minecraft:squid","minecraft:glow_squid","minecraft:dolphin","minecraft:axolotl","minecraft:tadpole");
 static final Set<String> MOD_WATER=Set.of("riftstrata:lantern_jelly","riftstrata:abyss_stalker");
 long window=-1;
 int breadBefore=16,damageEvents=0;boolean observedShield;
 void injury(net.minecraftforge.event.entity.living.LivingHurtEvent e){
  if(!active||p==null||e.getEntity()!=p)return;
  var t=e.getSource().getEntity();var v=e.getSource().getDirectEntity();damageEvents++;
  log("HURT actorHPbefore="+p.getHealth()+" damage="+e.getAmount()+" source="+e.getSource().getMsgId()+
       " attacker="+(t==null?"none":ForgeRegistries.ENTITY_TYPES.getKey(t.getType())+" "+t.getUUID()+" "+t.position())+
       " direct="+(v==null?"none":ForgeRegistries.ENTITY_TYPES.getKey(v.getType()))+" shielding="+p.isBlocking()+" gameTime="+w.getGameTime());
  if(t!=null&&t!=p)p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,t.position());
 }
 void defense(){
  p.doTick();
  int bread=p.getInventory().getItem(1).getCount();
  if(bread<breadBefore){log("FOOD actual bread="+breadBefore+"->"+bread+" foodLevel="+p.getFoodData().getFoodLevel());breadBefore=bread;}
  if(p.isBlocking()&&!observedShield){observedShield=true;log("SHIELD actual isBlocking=true, no target edits");}
  if(p.getHealth()<15&&p.getFoodData().needsFood()&&bread>0){
   if(p.getUsedItemHand()==InteractionHand.OFF_HAND&&p.isUsingItem())p.releaseUsingItem();
   if(!p.isUsingItem()){p.getInventory().selected=1;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);}
  }else if(!p.isUsingItem()){
   p.getInventory().selected=0;p.gameMode.useItem(p,w,p.getOffhandItem(),InteractionHand.OFF_HAND);
  }
 }

 void birth(net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn e){
   if(window<0||e.getLevel().getLevel()!=w||e.getSpawnType()!=MobSpawnType.NATURAL||
      e.getEntity().position().distanceToSqr(Vec3.atCenterOf(CAVE))>128*128)return;
   String species=String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(e.getEntity().getType())); UUID id=e.getEntity().getUUID(); births.put(id,species); BlockPos pos=e.getEntity().blockPosition();
   qualifications.put(id,"species="+species+" at="+pos+" wet="+w.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)+" biome="+w.getBiome(pos).unwrapKey()+" category="+e.getEntity().getType().getCategory()+" reason="+e.getSpawnType());
 }
 void join(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
   if(window>=0&&e.getLevel()==w&&!e.isCanceled()&&!e.loadedFromDisk()&&births.containsKey(e.getEntity().getUUID()))joined.add(e.getEntity().getUUID());
 }
 void tick(TickEvent.LevelTickEvent e){
   if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
   try {
    ticks++; drain();
    require(ticks<1300&&p.isAlive()&&p.getHealth()>=9&&w.getForcedChunks().isEmpty(),"native survival/time/no tickets hp="+p.getHealth()+" ticks="+ticks+" forced="+w.getForcedChunks().size());
    if(w.isPositionEntityTicking(initial)){
      if(p.getY()<62.03)p.move(MoverType.PLAYER,new Vec3(0,Math.min(.095,62.10-p.getY()),0));
      defense();
      require(p.getAirSupply()>=200,"ordinary swim safety: no potion or air grant");
    }
    if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
    boolean ticking=w.isPositionEntityTicking(CAVE)&&w.isPositionEntityTicking(initial)&&w.getChunkSource().getChunkNow(CAVE.getX()>>4,CAVE.getZ()>>4)!=null;
    if(window<0){
     if(!ticking || ticks<100)return;
     require(p.blockPosition().getX()==initial.getX()&&p.blockPosition().getZ()==initial.getZ()&&p.isInWater()&&p.getAirSupply()>270&&!p.isUnderWater(),"live head-above-water ordinary surface anchor "+p.position());
     var key=w.getBiome(CAVE).unwrapKey().orElseThrow().location();
     require(key.toString().startsWith("minecraft:deep_")&&key.toString().endsWith("ocean"),"actual native deep ocean "+key);
     require(w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING),"normal unmodified spawning");
     log("ORDINARY_START native cave="+CAVE+" actor="+p.position()+" gameTime="+w.getGameTime()+" biome="+key+" health="+p.getHealth()+" untouched time/weather/population");
     window=w.getGameTime();return;
    }
    require(ticking,"entity ticking expired; incomplete denominator");
    for(Iterator<UUID> it=joined.iterator();it.hasNext();){UUID id=it.next();if(w.getEntity(id) instanceof Mob m &&m.isAlive()&&!m.isRemoved()){counts.put(id,births.get(id));log("ACTUAL_NATURAL_JOIN uuid="+id+" "+qualifications.get(id)+" live="+m.position()+" loadedFromDisk=false");it.remove();}}
    if(w.getGameTime()-window>=600){
     var by=new TreeMap<String,Integer>();counts.values().forEach(n->by.merge(n,1,Integer::sum));
     int mod=by.entrySet().stream().filter(x->x.getKey().startsWith("riftstrata:")).mapToInt(Map.Entry::getValue).sum();
     int aquaticVanilla=by.entrySet().stream().filter(x->VANILLA_WATER.contains(x.getKey())).mapToInt(Map.Entry::getValue).sum();
     int aquaticMod=by.entrySet().stream().filter(x->MOD_WATER.contains(x.getKey())).mapToInt(Map.Entry::getValue).sum();
     log("AQUATIC_COUNTS seed="+w.getSeed()+" aquaticVanilla="+aquaticVanilla+" aquaticMod="+aquaticMod+" aquaticTotal="+(aquaticVanilla+aquaticMod)+" drownedSeparate="+by.getOrDefault("minecraft:drowned",0)+" hermitSeparate="+by.getOrDefault("riftstrata:wreck_hermit",0)+" ratio="+(aquaticVanilla+aquaticMod==0?"UNDEFINED_NO_AQUATIC_SAMPLE":Double.toString((double)aquaticMod/(aquaticVanilla+aquaticMod)))+" noCapTurnover=true");
     require(aquaticVanilla+aquaticMod>0,"no aquatic denominator sample at natural clock (all zero cannot be interpreted as share)");
     log("ORDINARY_COUNTS ticks="+(w.getGameTime()-window)+" observedMod="+mod+" observedVanilla="+(counts.size()-mod)+" shield="+observedShield+" damageEvents="+damageEvents+" breadConsumed="+(16-breadBefore)+" species="+by);
     finish(true,"ordinary denominator actual NATURAL events, native joins and same UUID read back; no population turnover");
    }
   }catch(Throwable t){finish(false,t.toString());}
 }
 void finish(boolean ok,String msg){active=false;log((ok?"PASS ":"HOLD ")+msg);if(p!=null&&p.connection!=null){w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}log("COMPLETE_FOR_STOP");}
}
