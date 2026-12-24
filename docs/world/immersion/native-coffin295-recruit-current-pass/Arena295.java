package privateqa.wild275;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
@Mod("riftwild275qa") public final class Arena295 {
 static final UUID ACTOR=UUID.fromString("29329429-2026-4000-8000-000000000298");
 ServerLevel w;ServerPlayer p;Connection c;EmbeddedChannel wire;Mob coffin,shriek,negative;
 BlockPos origin;boolean active,waiting,terminal;int ticks,stable,prevWind;boolean eligibleAtPrior;long priorGame;
 final Map<BlockPos,BlockState> original=new LinkedHashMap<>();
 public Arena295(){if(Boolean.getBoolean("qa.night293294295")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void log(String x){System.out.println("ARENA295_"+x);}
 static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static Object get(Object obj,String key)throws Exception{for(Class<?> k=obj.getClass();k!=null;k=k.getSuperclass()){try{Field f=k.getDeclaredField(key);f.setAccessible(true);return f.get(obj);}catch(NoSuchFieldException ignored){}}throw new NoSuchFieldException(key);}
 static int number(Object o,String n)throws Exception{return ((Number)get(o,n)).intValue();}
 Map<?,?> recent()throws Exception{return (Map<?,?>)get(get(shriek,"immersion"),"recent");}
 boolean noForce(){for(var l:w.getServer().getAllLevels())if(!l.getForcedChunks().isEmpty())return false;return true;}
 boolean ticked(Entity e){return e!=null&&e.isAlive()&&!e.isRemoved()&&e.tickCount>0&&w.isPositionEntityTicking(e.blockPosition());}
 BlockPos at(int x,int y,int z){return origin.offset(x,y,z);}
 void put(int x,int y,int z,BlockState state){var q=at(x,y,z);need(original.containsKey(q),"bounded fixture");w.setBlock(q,state,3);}
 void start(ServerStartedEvent e){try{
  w=e.getServer().overworld();var root=e.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
  need(w.getSeed()==12001&&w.getDifficulty()==Difficulty.NORMAL&&noForce()&&root.getFileName().toString().equals("Arena295Synthetic")&&root.getParent().getFileName().toString().equals("world-run")&&w.players().isEmpty(),"sealed private original seed clone");
  var marker=root.getParent().resolve("arena295.sentinel");need(java.nio.file.Files.readAllLines(marker).equals(List.of("ARENA295_PRIVATE",root.toString(),"12001")),"fixture sentinel");
  var sp=w.getSharedSpawnPos();origin=new BlockPos((sp.getX()>>4)*16+8,Math.min(w.getMaxBuildHeight()-12,Math.max(260,sp.getY()+48)),(sp.getZ()>>4)*16+8);
  waiting=true;
 }catch(Throwable x){x.printStackTrace();finish("HOLD_SETUP "+x);}}
 boolean loaded(){
  for(int x=-17;x<=10;x+=1)for(int z=-4;z<=4;z+=4){BlockPos q=at(x,0,z);if(w.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4)==null||!w.isPositionEntityTicking(q))return false;}
  return true;
 }
 void cage(int x){
  for(int u=-1;u<=1;u++)for(int z=-1;z<=1;z++)if(u!=0||z!=0)put(x+u,0,z,Blocks.OAK_FENCE.defaultBlockState());
 }
 Mob create(String id,int x){
  var type=Objects.requireNonNull(ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",id)));
  var m=(Mob)type.create(w);need(m!=null,"native entity type");Vec3 at=Vec3.atBottomCenterOf(at(x,0,0));m.moveTo(at.x,at.y,at.z,0,0);m.setPersistenceRequired();
  need(w.noCollision(m,m.getBoundingBox())&&w.addFreshEntity(m),"actual native spawned entity "+id);
  log("SPAWN type="+id+" uuid="+m.getUUID()+" pos="+m.position()+" hp="+m.getHealth());
  return m;
 }
 void setup()throws Exception{
  need(loaded(),"existing spawn chunks only");
  for(int x=-17;x<=10;x++)for(int z=-4;z<=4;z++)for(int y=-1;y<=4;y++){
   var q=at(x,y,z);var state=w.getBlockState(q);need(state.isAir()&&state.getFluidState().isEmpty(),"preexisting sterile sky volume "+q);original.put(q,state);
  }
  // Real opaque roof + perimeter, native source-light floor; actual cage barriers
  // are low enough for eye rays, not collision bypass or injected targeting.
  for(int x=-17;x<=10;x++)for(int z=-4;z<=4;z++){
   put(x,-1,z,Blocks.GLOWSTONE.defaultBlockState());put(x,4,z,Blocks.STONE.defaultBlockState());
   if(x==-17||x==10||z==-4||z==4)for(int y=0;y<4;y++)put(x,y,z,Blocks.STONE.defaultBlockState());
  }
  cage(-8);cage(-14);cage(0);
  // Insert responders BEFORE Shrieker so end-of-tick records native release
  // without a later tick of the target mob potentially clearing its target.
  coffin=create("coffin_revenant",-8);negative=create("coffin_revenant",-14);shriek=create("shriek_wraith",0);
  var s=w.getServer();p=new ServerPlayer(s,w,new GameProfile(ACTOR,"Arena295QA"));c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
  need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&!p.isInvulnerable()&&p.getHealth()==20,"actual ordinary survival target");
  var spot=Vec3.atBottomCenterOf(at(6,0,0));p.connection.teleport(spot.x,spot.y,spot.z,0,0);w.getChunkSource().move(p);drain();
  need(p.position().distanceTo(spot)<.01&&w.noCollision(p,p.getBoundingBox()),"single disclosed initial setup actor relocation");
  need(coffin.getTarget()==null&&shriek.getTarget()==null&&negative.getTarget()==null,"all native actors initially targetless");
  need(coffin.distanceToSqr(p)>Math.pow(ownRange()+1,2)&&coffin.distanceToSqr(shriek)<100&&shriek.distanceToSqr(p)<64&&negative.distanceToSqr(shriek)>100&&negative.distanceToSqr(p)>Math.pow(negative.getAttributeValue(Attributes.FOLLOW_RANGE)+1,2),"actual intended native distances");
  need(clear(coffin,p)&&clear(shriek,p)&&clear(shriek,coffin),"native true unoccluded positive eye rays above cage fences");
  active=true;waiting=false;ticks=0;
  log("SETUP exact survival="+ACTOR+" coffin="+coffin.getUUID()+" shrieker="+shriek.getUUID()+" negative="+negative.getUUID()+" coffinOwnRange="+ownRange()+" coffinToPlayer="+coffin.distanceTo(p)+" coffinToShriek="+coffin.distanceTo(shriek)+" shriekToPlayer="+shriek.distanceTo(p)+" trueEyeRays=true noAiSetter=true noTargetSetter=true noNaturalClaim=true");
 }
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 double ownRange(){return coffin.getAttributeValue(Attributes.FOLLOW_RANGE);}
 boolean clear(LivingEntity a,LivingEntity b){return a.hasLineOfSight(b)&&w.clip(new ClipContext(a.getEyePosition(),b.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()==HitResult.Type.MISS;}
 boolean eligible()throws Exception{
  return ticked(coffin)&&ticked(shriek)&&coffin.getTarget()==null&&number(coffin,"windup")==0&&number(coffin,"recovery")==0&&coffin.distanceToSqr(p)>Math.pow(ownRange()+.2,2)&&coffin.distanceToSqr(shriek)<100&&clear(coffin,p)&&clear(shriek,coffin)&&!recent().containsKey(coffin.getUUID());
 }
 void tick(TickEvent.LevelTickEvent e){if(terminal||e.level!=w||e.phase!=TickEvent.Phase.END)return;try{
  if(waiting){if(loaded()){setup();return;}need(++ticks<60,"ordinary spawn loaded readiness");return;}
  if(!active)return;
  ticks++;p.doTick();drain();need(noForce()&&p.isAlive()&&p.getHealth()>=12&&ticks<=180,"actual survival and bounded window");
  if(ticks%10==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
  if(!ticked(coffin)||!ticked(shriek)||!ticked(negative)){need(ticks<30,"three actual mobs ticking");return;}
  int wind=number(shriek,"windup");boolean nowEligible=eligible();var recent=recent();
  need(negative.getTarget()==null&&!recent.containsKey(negative.getUUID())&&negative.distanceToSqr(shriek)>100,"distinct out-of-radius native negative remained unclaimed");
  if(wind>0&&shriek.getTarget()==p&&nowEligible)stable++;
  if(recent.containsKey(coffin.getUUID())){
   need(prevWind>0&&wind==0&&number(shriek,"recovery")>0&&eligibleAtPrior&&coffin.getTarget()==p&&stable>=15&&recent.size()==1,"actual native release recruited exact idle coffin, no negative or other creature");
   long deadline=((Number)recent.get(coffin.getUUID())).longValue();need(deadline-w.getGameTime()>=198&&deadline-w.getGameTime()<=200,"actual production 200t dedup");
   log("PASS nativeCoffin="+coffin.getUUID()+" nativeShrieker="+shriek.getUUID()+" negative="+negative.getUUID()+" actualTarget="+p.getUUID()+" priorWind="+prevWind+" nowWind="+wind+" shriekRecovery="+number(shriek,"recovery")+" previousIdleEligible="+eligibleAtPrior+" priorGame="+priorGame+" now="+w.getGameTime()+" dedupUntil="+deadline+" eligibleWindTicks="+stable+" actorHP="+p.getHealth()+" recent=1 outsideNegative=true");
   finish("PASS");return;
  }
  need(coffin.getTarget()==null,"coffin self acquired before actual release, cannot attribute");
  if(ticks%10==0)log("OBSERVE wind="+wind+" actualEligible="+nowEligible+" coffinDist="+coffin.distanceTo(p)+" shriekDist="+shriek.distanceTo(p)+" recent="+recent.size()+" HP="+p.getHealth());
  prevWind=wind;eligibleAtPrior=nowEligible;priorGame=w.getGameTime();
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
 void finish(String why){
  active=false;waiting=false;terminal=true;log("RESULT "+why+" ticks="+ticks+" noForce="+(w!=null&&noForce()));
  if(p!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}
  // Explicitly disposable controlled arena; original donor never mutated. Leave
  // spawned native entities and geometry in clone for independent cold audit.
  log("COMPLETE_FOR_STOP");
 }
}
