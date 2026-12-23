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

 static final String[] IDS={"star_deer","floating_whale","crystal_butterfly","rock_shell","rift_hound","void_eel","lost_sentinel","court_guard"};
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int tick,phase=-1,age;Mob mob;BlockPos base;boolean active,flag,second;float hp0,hp1;Vec3 origin;double maxDistance;int actionAge;List<Mob> extras=new ArrayList<>();
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,new ResourceLocation("riftstrata","far_rift")));if(w==null)throw new IllegalStateException("Far Rift absent");w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"FarRiftFaunaObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.CREATIVE);base=new BlockPos(0,210,0);visit(base.offset(4,1,0));active=true;}
 void visit(BlockPos at){p.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()+.5,Set.of(),90,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 void set(int x,int y,int z,Block b){w.setBlockAndUpdate(base.offset(x,y,z),b.defaultBlockState());}
 void arena(){for(int x=-10;x<=10;x++)for(int z=-8;z<=8;z++){set(x,0,z,Blocks.STONE);for(int y=1;y<=6;y++)set(x,y,z,Blocks.AIR);}}
 Mob make(String id,BlockPos at){Mob m=(Mob)ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",id)).create(w);m.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);m.setPersistenceRequired();w.addFreshEntity(m);return m;}
 Object field(Object o,String name){if(o==null)return null;try{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}catch(Exception x){return null;}}
 int num(Object o,String name){Object f=field(o,name);return f instanceof Number n?n.intValue():0;}
 Object goal(Mob m,String ending){try{for(var f:Mob.class.getDeclaredFields())if(f.getType().getName().equals("net.minecraft.world.entity.ai.goal.GoalSelector")){f.setAccessible(true);var sel=(net.minecraft.world.entity.ai.goal.GoalSelector)f.get(m);for(var q:sel.getAvailableGoals())if(q.getGoal().getClass().getSimpleName().equals(ending))return q.getGoal();}}catch(Exception e){out("GOAL_READ_ERROR "+e);}return null;}
 void next(){if(mob!=null)mob.discard();extras.forEach(Entity::discard);extras.clear();phase++;age=0;flag=second=false;actionAge=0;maxDistance=0;
  if(phase>=IDS.length){active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");return;}
  arena();p.setHealth(20);p.getInventory().clearContent();p.removeAllEffects();p.setShiftKeyDown(false);String id=IDS[phase];p.setGameMode(Set.of("floating_whale","crystal_butterfly","lost_sentinel","rift_hound").contains(id)?GameType.CREATIVE:GameType.SURVIVAL);
  BlockPos at=base.offset(-3,id.equals("floating_whale")||id.equals("crystal_butterfly")||id.equals("void_eel")?3:1,0);
  mob=make(id,at);origin=mob.position();visit(base.offset(id.equals("void_eel")?0:id.equals("court_guard")?-1:1,id.equals("void_eel")?3:1,0));hp0=mob.getHealth();hp1=p.getHealth();
  if(id.equals("star_deer")){p.setShiftKeyDown(true);visit(base.offset(0,1,0));}
  if(id.equals("crystal_butterfly")){set(-2,2,1,Blocks.GLOWSTONE);set(-2,2,-1,Blocks.STONE);}
  if(id.equals("rift_hound")){for(int i=0;i<4;i++)extras.add(make(id,base.offset(-3,1,2+i)));}
  if(id.equals("void_eel"))for(int y=1;y<=5;y++)set(-4,y,0,Blocks.STONE);
  out("FARRIFT_BEHAVIOR_STAGE id="+id+" uuid="+mob.getUUID()+" controlledSpawn=true dimension="+w.dimension().location());
 }
 void result(String id,String detail){out("FARRIFT_BEHAVIOR_RESULT id="+id+" "+detail);next();}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;drain();p.doTick();if(p.getHealth()<5)p.setHealth(20);if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}if(phase<0){if(tick>=100&&w.isPositionEntityTicking(base))next();return;}age++;String id=IDS[phase];maxDistance=Math.max(maxDistance,mob.distanceToSqr(origin.x,origin.y,origin.z));
 if(id.equals("star_deer")){
   if(age==60){out("FARRIFT_DEER crouchingDistance="+mob.distanceToSqr(p)+" mobMove="+maxDistance);p.setShiftKeyDown(false);visit(mob.blockPosition().offset(3,0,0));origin=mob.position();maxDistance=0;}
   if(age>=120)result(id,"standingFleeDistance="+mob.distanceToSqr(p)+" mobMove="+maxDistance);
 }else if(id.equals("floating_whale")){
   if(age%50==0)out("FARRIFT_WHALE pos="+mob.position()+" anchor="+field(mob,"anchor")+" speed="+mob.getDeltaMovement()+" breathTicks="+num(mob,"breathTicks"));
   if(age>=250)result(id,"cruiseDistanceSq="+maxDistance+" anchor="+field(mob,"anchor"));
 }else if(id.equals("crystal_butterfly")){
   if(age%40==0)out("FARRIFT_BUTTERFLY waypoint="+field(mob,"waypoint")+" pos="+mob.position()+" anchor="+field(mob,"anchor"));
   if(age>=240)result(id,"movementDistanceSq="+maxDistance+" waypoint="+field(mob,"waypoint")+" glowstoneIntact="+w.getBlockState(base.offset(-2,2,1)).is(Blocks.GLOWSTONE));
 }else if(id.equals("rock_shell")){
   if(age==20){visit(mob.blockPosition().offset(1,0,0));float before=mob.getHealth();p.attack(mob);hp0=before-mob.getHealth();out("FARRIFT_ROCK initialDamage="+hp0+" guardTicks="+num(mob,"guardTicks"));}
   if(age==43){visit(mob.blockPosition().offset(1,0,0));float before=mob.getHealth();p.attack(mob);hp1=before-mob.getHealth();out("FARRIFT_ROCK guardDamage="+hp1+" guardTicks="+num(mob,"guardTicks"));}
   if(age>=85)result(id,"initialDamage="+hp0+" guardDamage="+hp1+" recovery="+num(mob,"recovery"));
 }else if(id.equals("rift_hound")){
   if(age==20){visit(mob.blockPosition().offset(1,0,0));p.setGameMode(GameType.SURVIVAL);p.attack(mob);long n=extras.stream().filter(m->m.getTarget()==p).count();out("FARRIFT_HOUND immediateAlliesAlerted="+n+" allies="+extras.size()+" primary="+(mob.getTarget()==p));}
   if(age==45){visit(base.offset(8,1,0));for(int y=1;y<=4;y++)for(int z=-7;z<=7;z++)set(4,y,z,Blocks.STONE);}
   if(age>=65)result(id,"afterWallTargetNull="+(mob.getTarget()==null)+" alertedRemaining="+extras.stream().filter(m->m.getTarget()==p).count());
 }else if(id.equals("void_eel")){
   if(num(mob,"windup")>0&&!flag){flag=true;out("FARRIFT_EEL windup="+num(mob,"windup")+" actualTargeting=true");}
   if(num(mob,"strike")>0)second=true;
   if(age>=160)result(id,"windup="+flag+" strike="+second+" playerHP="+hp1+"->"+p.getHealth()+" anchor="+field(mob,"anchor"));
 }else if(id.equals("lost_sentinel")){
   if(age%40==0)out("FARRIFT_SENTINEL pos="+mob.position()+" post="+field(mob,"post")+" phase="+num(mob,"patrolPhase"));
   if(age>=240)result(id,"patrolDistanceSq="+maxDistance+" post="+field(mob,"post")+" targetNull="+(mob.getTarget()==null));
 }else if(id.equals("court_guard")){
   Object goal=goal(mob,"HeavyStrike");
   int wind=num(goal,"windup");if(wind>0&&!flag){flag=true;actionAge=age;p.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(0,0,3));out("FARRIFT_COURT actualWindup="+wind+" dodged=true");}
   if(age>=200||flag&&age-actionAge>35)result(id,"observedWindup="+flag+" hp="+hp1+"->"+p.getHealth());
 }
 }catch(Throwable x){x.printStackTrace();out("FAIL "+x);active=false;out("COMPLETE_FOR_STOP");}}
}
