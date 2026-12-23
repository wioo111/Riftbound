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
 static final Block[] WALLS={Blocks.GLASS,Blocks.GLASS_PANE,Blocks.RED_STAINED_GLASS_PANE,Blocks.IRON_BARS,Blocks.STONE,Blocks.GLASS_PANE,Blocks.AIR,Blocks.GLASS};
 static final String[] IDS={"glass_block","clear_pane","stained_pane","iron_bars","stone","pane_then_stone","ordinary_air","glass_then_opaque_during_windup"};
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; int tick,phase=-1,age,damage; Mob mob; BlockPos base; boolean active,targetSeen,windSeen,nativeLos,dynamicBlocked; float health; java.lang.reflect.Field windup;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);bus.addListener(this::hurt);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){
  var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("QA synthetic world only");
  w=s.overworld(); w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,s);w.setDayTime(18000);
  p=new ServerPlayer(s,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"CombatObserver"));
  Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);s.getConnection().getConnections().add(c);
  base=w.getSharedSpawnPos().atY(180); visit(base.offset(4,1,0));
  try{Class<?> clazz=Class.forName("dev.riftstrata.world.wildlife.LongNightBeast");windup=clazz.getDeclaredField("windup");windup.setAccessible(true);}catch(Exception x){throw new RuntimeException(x);}
  active=true;
 }
 void visit(BlockPos at){p.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()+.5,Set.of(),90,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 int field(java.lang.reflect.Field f){try{return f.getInt(mob);}catch(Exception e){throw new RuntimeException(e);}}
 void set(int x,int y,int z,Block b){w.setBlockAndUpdate(base.offset(x,y,z),b.defaultBlockState());}
 void wall(){for(int y=1;y<=3;y++)for(int z=-3;z<=3;z++){set(0,y,z,WALLS[phase]);if(phase==5)set(1,y,z,Blocks.STONE);}}
 void arena(){
  for(int x=-7;x<=8;x++)for(int z=-4;z<=4;z++){set(x,0,z,Blocks.STONE);for(int y=1;y<=4;y++)set(x,y,z,(x==-7||x==8||Math.abs(z)==4)?Blocks.STONE:Blocks.AIR);}
 }
 void hurt(net.minecraftforge.event.entity.living.LivingDamageEvent e){if(active&&e.getEntity()==p&&e.getSource().getEntity()==mob&&e.getAmount()>0){damage++;out("WINDOW_ACTUAL_DAMAGE case="+IDS[phase]+" amount="+e.getAmount()+" source="+e.getSource().getMsgId()+" age="+age);}}
 void next(){
  if(mob!=null&&mob.isAlive())mob.discard();phase++;age=0;damage=0;targetSeen=false;windSeen=false;nativeLos=false;dynamicBlocked=false;
  if(phase>=IDS.length){active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");return;}
  arena();wall();p.getInventory().clearContent();p.setHealth(20);p.removeAllEffects();visit(base.offset(3,1,0));
  mob=(Mob)ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","night_hag")).create(w);mob.setPersistenceRequired();BlockPos spawn=base.offset(-2,1,0);mob.moveTo(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5,-90,0);w.addFreshEntity(mob);health=p.getHealth();
  out("WINDOW_CASE name="+IDS[phase]+" wall="+w.getBlockState(base.offset(0,2,0))+" behind="+w.getBlockState(base.offset(1,2,0))+" nativeMob="+mob.getUUID()+" controlledFixture=true");
 }
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;drain();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}if(phase<0){if(tick>=100&&w.isPositionEntityTicking(base))next();return;}age++;targetSeen|=mob.getTarget()==p;windSeen|=field(windup)>0;nativeLos|=mob.hasLineOfSight(p);if(phase==7&&!dynamicBlocked&&field(windup)>0){dynamicBlocked=true;for(int y=1;y<=3;y++)for(int z=-3;z<=3;z++)set(0,y,z,Blocks.STONE);out("ACTUAL_WALL_EDIT duringWindup="+field(windup)+" ordinaryOpaque=true");}if(age%40==0)out("WINDOW_TICK name="+IDS[phase]+" age="+age+" target="+targetSeen+" wind="+field(windup)+" vanillaLOS="+mob.hasLineOfSight(p)+" player="+p.blockPosition()+" mob="+mob.blockPosition()+" hp="+p.getHealth());if(age>=120||damage>0){boolean barrierIntact=w.getBlockState(base.offset(0,2,0)).is(dynamicBlocked?Blocks.STONE:WALLS[phase]);out("WINDOW_RESULT name="+IDS[phase]+" damage="+damage+" hp="+health+"->"+p.getHealth()+" targeted="+targetSeen+" warned="+windSeen+" vanillaLOSAny="+nativeLos+" barrierIntact="+barrierIntact+" oppositeSides="+(mob.getX()<base.getX()&&p.getX()>base.getX())+" dynamicBlocked="+dynamicBlocked+" effect="+p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN));next();}}catch(Throwable x){x.printStackTrace();active=false;out("FAIL "+x);out("COMPLETE_FOR_STOP");}}
}
