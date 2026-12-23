package privateqa.wild275;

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

@Mod("riftwild275qa") public final class Wild275Observer {
static final int[][][][] ROUTES={new int[][][]{new int[][]{{349,63,-536},{349,62,-536},{349,61,-536},{350,61,-536},{351,61,-536},{352,61,-536},{353,61,-536},{353,60,-536},{353,59,-536},{353,58,-536},{353,57,-536},{353,56,-536},{353,55,-536},{353,54,-536},{353,53,-536},{353,52,-536},{353,51,-536},{352,51,-536},{351,51,-536},{350,51,-536},{350,52,-536},{350,53,-536},{350,54,-536},{350,55,-536},{350,55,-535}},new int[][]{{350,55,-535},{350,55,-536},{350,54,-536},{350,53,-536},{350,52,-536},{350,51,-536},{351,51,-536},{352,51,-536},{353,51,-536},{353,50,-536},{353,49,-536},{353,48,-536},{353,47,-536},{353,46,-536},{353,45,-536},{353,44,-536},{353,43,-536},{353,42,-536},{353,41,-536},{353,40,-536},{353,39,-536},{354,39,-536},{355,39,-536},{356,39,-536},{357,39,-536},{358,39,-536},{358,40,-536},{358,41,-536},{358,42,-536},{358,43,-536},{358,43,-535}},new int[][]{{358,43,-535},{358,43,-536},{358,42,-536},{358,41,-536},{358,40,-536},{358,39,-536},{358,39,-537},{358,39,-538},{358,39,-539},{358,39,-540},{358,40,-540},{358,41,-540},{358,41,-541},{358,41,-542},{358,41,-543}},new int[][]{{358,41,-543},{358,40,-543},{358,40,-542},{358,40,-541},{358,40,-540},{358,39,-540},{358,39,-539},{358,39,-538},{358,39,-537},{358,40,-537},{358,41,-537},{358,42,-537},{358,43,-537},{358,43,-536},{358,43,-535}},new int[][]{{358,43,-535},{358,43,-536},{357,43,-536},{356,43,-536},{356,42,-536},{356,41,-536},{356,40,-536},{356,39,-536},{355,39,-536},{354,39,-536},{353,39,-536},{353,40,-536},{352,40,-536},{352,41,-536},{351,41,-536},{351,42,-536},{350,42,-536},{350,43,-536},{350,44,-536},{350,45,-536},{350,46,-536},{350,47,-536},{350,48,-536},{350,49,-536},{350,50,-536},{350,51,-536},{350,52,-536},{350,53,-536},{350,54,-536},{350,55,-536},{350,55,-535}},new int[][]{{350,55,-535},{350,55,-536},{350,54,-536},{350,53,-536},{350,52,-536},{350,51,-536},{351,51,-536},{352,51,-536},{353,51,-536},{353,52,-536},{353,53,-536},{353,54,-536},{353,55,-536},{353,56,-536},{353,57,-536},{353,58,-536},{353,59,-536},{352,59,-536},{351,59,-536},{350,59,-536},{349,59,-536},{349,60,-536},{349,61,-536},{349,62,-536},{349,63,-536}}},new int[][][]{new int[][]{{349,63,-536},{349,62,-536},{349,61,-536},{350,61,-536},{351,61,-536},{352,61,-536},{353,61,-536},{353,60,-536},{353,59,-536},{353,58,-536},{353,57,-536},{353,56,-536},{353,55,-536},{353,54,-536},{353,53,-536},{353,52,-536},{353,51,-536},{352,51,-536},{351,51,-536},{350,51,-536},{350,52,-536},{350,53,-536},{350,54,-536},{350,55,-536},{350,55,-535}},new int[][]{{350,55,-535},{350,55,-536},{350,54,-536},{350,53,-536},{350,52,-536},{350,51,-536},{351,51,-536},{352,51,-536},{353,51,-536},{353,50,-536},{353,49,-536},{353,48,-536},{353,47,-536},{353,46,-536},{353,45,-536},{353,44,-536},{353,43,-536},{353,42,-536},{353,41,-536},{353,40,-536},{353,39,-536},{354,39,-536},{355,39,-536},{356,39,-536},{357,39,-536},{358,39,-536},{358,40,-536},{358,41,-536},{358,42,-536},{358,43,-536},{358,43,-535}},new int[][]{{358,43,-535},{358,43,-536},{358,42,-536},{358,41,-536},{358,40,-536},{358,39,-536},{358,39,-537},{358,39,-538},{358,39,-539},{358,39,-540},{358,40,-540},{358,41,-540},{358,41,-541},{358,41,-542},{358,41,-543}},new int[][]{{358,41,-543},{358,40,-543},{358,40,-542},{358,40,-541},{358,40,-540},{358,39,-540},{358,39,-539},{358,39,-538},{358,39,-537},{358,40,-537},{358,41,-537},{358,42,-537},{358,43,-537},{358,43,-536},{358,43,-535}},new int[][]{{358,43,-535},{358,43,-536},{358,42,-536},{358,41,-536},{358,40,-536},{358,39,-536},{359,39,-536},{360,39,-536},{361,39,-536},{362,39,-536},{363,39,-536},{364,39,-536},{365,39,-536},{365,39,-535},{365,39,-534},{365,39,-533},{365,39,-532},{365,38,-532},{365,37,-532},{365,36,-532},{365,35,-532},{365,34,-532},{365,33,-532},{365,32,-532},{365,31,-532},{365,31,-533},{365,31,-534},{365,31,-535},{365,31,-536},{365,32,-536},{365,33,-536},{365,34,-536},{365,35,-536},{365,35,-535}},new int[][]{{365,35,-535},{365,35,-536},{365,34,-536},{365,33,-536},{365,32,-536},{365,31,-536},{366,31,-536},{366,31,-535},{366,31,-534},{366,31,-533},{366,31,-532},{366,32,-532},{367,32,-532},{368,32,-532},{369,32,-532},{370,32,-532},{370,32,-533},{370,32,-534},{370,32,-535},{370,32,-536},{370,32,-537},{370,32,-538},{370,32,-539},{370,32,-540},{370,32,-541},{370,31,-541},{370,30,-541},{370,29,-541},{370,28,-541},{370,28,-542},{370,28,-543},{369,28,-543}},new int[][]{{369,28,-543},{370,28,-543},{370,28,-542},{370,28,-541},{370,29,-541},{370,30,-541},{370,31,-541},{370,32,-541},{370,32,-540},{369,32,-540},{369,32,-539},{369,32,-538},{369,32,-537},{369,32,-536},{369,32,-535},{368,32,-535},{368,32,-534},{368,32,-533},{368,32,-532},{367,32,-532},{366,32,-532},{365,32,-532},{365,31,-532},{365,31,-533},{365,31,-534},{365,31,-535},{365,31,-536},{365,32,-536},{365,33,-536},{365,34,-536},{365,35,-536},{365,35,-535}},new int[][]{{365,35,-535},{365,35,-536},{364,35,-536},{363,35,-536},{363,34,-536},{363,33,-536},{363,32,-536},{363,31,-536},{362,31,-536},{361,31,-536},{361,31,-535},{361,31,-534},{361,31,-533},{361,31,-532},{361,32,-532},{360,32,-532},{360,33,-532},{359,33,-532},{359,34,-532},{358,34,-532},{358,35,-532},{358,36,-532},{358,37,-532},{358,38,-532},{358,39,-532},{358,39,-533},{358,39,-534},{358,39,-535},{358,39,-536},{358,40,-536},{358,41,-536},{358,42,-536},{358,43,-536},{358,43,-535}},new int[][]{{358,43,-535},{358,43,-536},{357,43,-536},{356,43,-536},{356,42,-536},{356,41,-536},{356,40,-536},{356,39,-536},{355,39,-536},{354,39,-536},{353,39,-536},{353,40,-536},{352,40,-536},{352,41,-536},{351,41,-536},{351,42,-536},{350,42,-536},{350,43,-536},{350,44,-536},{350,45,-536},{350,46,-536},{350,47,-536},{350,48,-536},{350,49,-536},{350,50,-536},{350,51,-536},{350,52,-536},{350,53,-536},{350,54,-536},{350,55,-536},{350,55,-535}},new int[][]{{350,55,-535},{350,55,-536},{350,54,-536},{350,53,-536},{350,52,-536},{350,51,-536},{351,51,-536},{352,51,-536},{353,51,-536},{353,52,-536},{353,53,-536},{353,54,-536},{353,55,-536},{353,56,-536},{353,57,-536},{353,58,-536},{353,59,-536},{352,59,-536},{351,59,-536},{350,59,-536},{349,59,-536},{349,60,-536},{349,61,-536},{349,62,-536},{349,63,-536}}}};

 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int run=0,leg=0,index=0,tick=0,airMinimum=300,wait=0,age=0;boolean active,drinking=false,drank=false;double worst=0;int reached=0;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 BlockPos point(int[] a){return new BlockPos(a[0],a[1],a[2]);}
 void start(ServerStartedEvent e){var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.overworld();p=new ServerPlayer(server,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"AbyssRouteObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.removeAllEffects();BlockPos a=point(ROUTES[0][0][0]);p.teleportTo(w,a.getX()+.5,a.getY(),a.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);active=true;out("ABYSS_NATIVE_ROUTE_START ordinaryIron=true oneInitialPositioning=true noEffectsNoAirSet=true pos="+a);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 void finish(String reason){out("ABYSS_NATIVE_ROUTE_END run="+run+" completedLegs="+leg+" minAir="+airMinimum+" hp="+p.getHealth()+" reason="+reason+" maxStepError="+worst+" position="+p.blockPosition());active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
 void startPotion(){run=1;leg=0;index=0;wait=0;airMinimum=300;worst=0;drinking=true;p.setItemInHand(InteractionHand.MAIN_HAND,net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION),net.minecraft.world.item.alchemy.Potions.WATER_BREATHING));var result=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);out("ABYSS_NATIVE_POTION actualUse="+result+" item="+p.getMainHandItem());}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
 if(tick<100||!w.isPositionEntityTicking(p.blockPosition()))return;
 if(!p.isAlive()){finish("playerDied");return;}
 if(drinking){if(p.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING)){drinking=false;drank=true;out("ABYSS_NATIVE_POTION_EFFECT realPotionEffect=true");}else if(!p.isUsingItem()&&p.getMainHandItem().is(Items.POTION))p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);return;}
 airMinimum=Math.min(airMinimum,p.getAirSupply());if(p.getAirSupply()<5){finish("oxygenTooLow");return;}
 if(tick%60==0)out("ABYSS_NATIVE_ROUTE_PROGRESS run="+run+" leg="+leg+" index="+index+" air="+p.getAirSupply()+" inWater="+p.isInWater()+" underwater="+p.isUnderWater()+" hp="+p.getHealth());
 if(leg>=ROUTES[run].length){
   if(run==0){out("ABYSS_ORDINARY_WRECK_ROUNDTRIP actualComplete=true minAir="+airMinimum+" hp="+p.getHealth()+" final="+p.blockPosition());startPotion();return;}
   finish("completeOrdinaryAndPotionRoutes");return;
 }
 if(index>=ROUTES[run][leg].length){
   // Only wait at actual dry recovery pockets, never magically replenish air.
   boolean dry=!p.isUnderWater();if(dry&&p.getAirSupply()<295&&wait++<120)return;
   out("ABYSS_NATIVE_LEG_RESULT run="+run+" leg="+leg+" air="+p.getAirSupply()+" hp="+p.getHealth()+" actualDry="+dry+" position="+p.blockPosition()+" waited="+wait);
   leg++;index=0;wait=0;return;
 }
 BlockPos next=point(ROUTES[run][leg][index]);Vec3 goal=Vec3.atBottomCenterOf(next);Vec3 delta=goal.subtract(p.position());
 if(delta.length()<.065){index++;return;}
 Vec3 v=delta.length()>.20?delta.normalize().scale(.20):delta;Vec3 prior=p.position();p.move(net.minecraft.world.entity.MoverType.SELF,v);double moved=p.position().distanceTo(prior);
 if(moved<Math.min(.04,v.length()/2)){if(++age>12){finish("actualCollision at "+next);return;}}else age=0;
 worst=Math.max(worst,Math.max(0,v.length()-moved));
 }catch(Throwable t){t.printStackTrace();finish("exception");}}
}
