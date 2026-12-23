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

 static final UUID ID=UUID.fromString("26000000-0000-4000-8000-000049948123");
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; Connection conn; BlockPos initial;
 boolean active; int ticks;
 static void require(boolean x,String msg){if(!x)throw new IllegalStateException(msg);}
 static void log(String x){System.out.println("FOURCACHE260_"+x);}
 public FourCache260(){if(Boolean.getBoolean("fourcache260qa")){
  var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);bus.addListener(this::birth);bus.addListener(this::join);
 }}
 void start(ServerStartedEvent e){
  try {
   var server=e.getServer();w=server.overworld();
   require(server.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Corrupt49RatioSynthetic")
    &&w.getSeed()==948123&&w.players().isEmpty()&&w.getForcedChunks().isEmpty()&&w.getDifficulty()==Difficulty.NORMAL
    &&!java.nio.file.Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat")),"private same untouched seed and ordinary mode");
   p=new ServerPlayer(server,w,new GameProfile(ID,"FourCache260"));
   initial=new BlockPos(-314,102,-506);
   p.moveTo(-313.46,102,-505.5,0,0);
   conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
   server.getPlayerList().placeNewPlayer(conn,p);server.getConnection().getConnections().add(conn);
   require(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.blockPosition().equals(initial)&&p.getInventory().isEmpty(),"one disclosed initial setup only");
   p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
   p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
   p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));p.getInventory().setItem(0,new ItemStack(Items.IRON_SWORD));
   p.getInventory().setItem(1,new ItemStack(Items.BREAD,16));p.getInventory().selected=0;
   active=true;log("START controlled ordinary ecology observer at a previously verified native outdoor shaft ledge");
  } catch(Throwable t){finish(false,"setup "+t);}
 }
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();Object x;while((x=wire.readOutbound())!=null)try{
  if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
  else if(x instanceof ClientboundPlayerPositionPacket t)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
 }finally{ReferenceCountUtil.release(x);}}


 static final BlockPos CAVE=new BlockPos(-290,2,-480);
 final Map<UUID,String> births=new LinkedHashMap<>(), counts=new LinkedHashMap<>();
 final Set<UUID> joined=new LinkedHashSet<>();
 long window=-1;
 void birth(net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn e){
   if(window<0||e.getLevel().getLevel()!=w||e.getSpawnType()!=MobSpawnType.NATURAL||
      e.getEntity().distanceToSqr(p)>128*128)return;
   births.put(e.getEntity().getUUID(),String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(e.getEntity().getType())));
 }
 void join(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
   if(window>=0&&e.getLevel()==w&&!e.loadedFromDisk()&&births.containsKey(e.getEntity().getUUID()))joined.add(e.getEntity().getUUID());
 }
 void tick(TickEvent.LevelTickEvent e){
   if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
   try {
    ticks++; drain(); require(ticks<1300&&p.isAlive()&&p.getHealth()>=9&&w.getForcedChunks().isEmpty(),"native survival/time/no tickets");
    if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
    boolean ticking=w.isPositionEntityTicking(CAVE)&&w.isPositionEntityTicking(initial)&&w.getChunkSource().getChunkNow(CAVE.getX()>>4,CAVE.getZ()>>4)!=null;
    if(window<0){
     if(!ticking || ticks<100)return;
     var key=w.getBiome(CAVE).unwrapKey().orElseThrow().location();
     require(key.toString().equals("riftstrata:corruption"),"native corruption habitat "+key);
     require(w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING),"normal unmodified spawning");
     log("ORDINARY_START native cave="+CAVE+" actor="+p.position()+" gameTime="+w.getGameTime()+" biome="+key+" health="+p.getHealth()+" untouched time/weather/population");
     window=w.getGameTime();return;
    }
    require(ticking,"entity ticking expired; incomplete denominator");
    for(Iterator<UUID> it=joined.iterator();it.hasNext();){UUID id=it.next();if(w.getEntity(id)!=null){counts.put(id,births.get(id));it.remove();}}
    if(w.getGameTime()-window>=300){
     var by=new TreeMap<String,Integer>();counts.values().forEach(n->by.merge(n,1,Integer::sum));
     int mod=by.entrySet().stream().filter(x->x.getKey().startsWith("riftstrata:")).mapToInt(Map.Entry::getValue).sum();
     require(!counts.isEmpty(),"no denominator sample at natural clock");
     log("ORDINARY_COUNTS ticks="+(w.getGameTime()-window)+" observedMod="+mod+" observedVanilla="+(counts.size()-mod)+" species="+by);
     finish(true,"ordinary denominator actual NATURAL events, native joins and same UUID read back; no population turnover");
    }
   }catch(Throwable t){finish(false,t.toString());}
 }
 void finish(boolean ok,String msg){active=false;log((ok?"PASS ":"HOLD ")+msg);if(p!=null&&p.connection!=null){w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}}
}
