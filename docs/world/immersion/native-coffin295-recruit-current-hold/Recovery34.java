package privateqa.wild275;
import com.mojang.authlib.GameProfile;import io.netty.channel.embedded.EmbeddedChannel;import io.netty.util.ReferenceCountUtil;import java.util.*;import java.lang.reflect.*;
import net.minecraft.core.*;import net.minecraft.network.*;import net.minecraft.network.protocol.PacketFlow;import net.minecraft.network.protocol.game.*;import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.entity.*;import net.minecraft.world.entity.ai.attributes.Attributes;import net.minecraft.world.level.*;import net.minecraft.world.level.storage.LevelResource;import net.minecraft.world.phys.*;import net.minecraftforge.common.MinecraftForge;import net.minecraftforge.event.TickEvent;import net.minecraftforge.event.server.ServerStartedEvent;import net.minecraftforge.fml.common.Mod;
@Mod("riftwild275qa") public final class Recovery34 {
 static final UUID ACTOR=UUID.fromString("29329429-2026-4000-8000-000000000297"), COFFIN=UUID.fromString("2bce9c9c-3363-4d34-9161-ea8059875ef5"), SHRIEKER=UUID.fromString("95a73561-e6c2-4422-bf27-eb0a395d4799");
 ServerLevel w;ServerPlayer p;Connection c;EmbeddedChannel wire;Mob coffin,shriek;boolean active,coffinDisk,shriekDisk;int ticks,phase,stageAt,stable;Vec3 goal;int prevWind;boolean eligibleAtPrior;long priorGame;int priorRecent;
 public Recovery34(){if(Boolean.getBoolean("qa.night293294295")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::join);bus.addListener(this::tick);}}
 static void log(String x){System.out.println("NIGHT293294295_"+x);}static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static Object get(Object obj,String key)throws Exception{for(Class<?> k=obj.getClass();k!=null;k=k.getSuperclass()){try{Field f=k.getDeclaredField(key);f.setAccessible(true);return f.get(obj);}catch(NoSuchFieldException ignored){}}throw new NoSuchFieldException(key);}
 static int number(Object o,String n)throws Exception{return ((Number)get(o,n)).intValue();}
 Map<?,?> recent()throws Exception{return (Map<?,?>)get(get(shriek,"immersion"),"recent");}
 boolean noForce(){for(var l:w.getServer().getAllLevels())if(!l.getForcedChunks().isEmpty())return false;return true;}
 boolean ticked(Entity e){return e!=null&&e.isAlive()&&!e.isRemoved()&&e.tickCount>0&&w.isPositionEntityTicking(e.blockPosition());}
 void start(ServerStartedEvent e){try{w=e.getServer().overworld();need(w.getSeed()==2029&&w.getDifficulty()==Difficulty.NORMAL&&noForce()&&e.getServer().getWorldPath(LevelResource.ROOT).toString().contains("Night293294295Synthetic"),"same real seed derivative");
 var s=w.getServer();p=new ServerPlayer(s,w,new GameProfile(ACTOR,"NightVillageQA"));c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
 need(p.isAlive()&&p.getHealth()==20&&p.position().distanceTo(new Vec3(1324.5,68.9375,-1829.5))<.2,"same R2 actual cold actor");
 p.setGameMode(GameType.CREATIVE);w.getChunkSource().move(p);active=true;log("R3_COLD same actor "+ACTOR+" actual="+p.position()+" day="+w.getDayTime()+" no new entity/position/health/time writes; creative safety setup only");}catch(Throwable x){x.printStackTrace();finish("HOLD_SETUP "+x);}}
 void join(net.minecraftforge.event.entity.EntityJoinLevelEvent e){if(e.getLevel()!=w||!e.loadedFromDisk()||e.isCanceled())return;Entity q=e.getEntity();if(q instanceof Mob m){if(q.getUUID().equals(COFFIN)){coffin=m;coffinDisk=true;log("R3_ORIGINAL_CONTROLLED_COFFIN_DISK "+q.getUUID()+" pos="+q.position()+" hp="+m.getHealth());}if(q.getUUID().equals(SHRIEKER)){shriek=m;shriekDisk=true;log("R3_ORIGINAL_CONTROLLED_SHRIEKER_DISK "+q.getUUID()+" pos="+q.position()+" hp="+m.getHealth());}}}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 double ownRange(){return coffin.getAttributeValue(Attributes.FOLLOW_RANGE);}
 boolean physical(Vec3 at){BlockPos b=BlockPos.containing(at);if(!w.hasChunkAt(b)||!w.hasChunkAt(b.above()))return false;AABB box=p.getBoundingBox().move(at.subtract(p.position()));return w.noCollision(p,box)&&!w.containsAnyLiquid(box);}
 Vec3 choose(){Vec3 start=p.position();Vec3 best=null;double closest=100;for(double x=1321.5;x<=1325.5;x+=.5){Vec3 v=new Vec3(x,68.9375,-1829.5);if(!physical(v)||coffin.distanceToSqr(v)<=Math.pow(ownRange()+.75,2)||shriek.distanceToSqr(v)>7.95*7.95||shriek.distanceToSqr(v)<4*4||coffin.distanceToSqr(shriek)>=99)continue;
 boolean clear=true;for(double t=.15;t<1;t+=.15)if(!physical(start.lerp(v,t))){clear=false;break;}
 if(clear&&v.distanceToSqr(start)<closest){best=v;closest=v.distanceToSqr(start);}}
 return best;}
 boolean eligible()throws Exception{
 return ticked(coffin)&&ticked(shriek)&&coffin.getTarget()==null&&number(coffin,"windup")==0&&number(coffin,"recovery")==0
  &&coffin.distanceToSqr(p)>Math.pow(ownRange()+.2,2)&&coffin.distanceToSqr(shriek)<100&&coffin.hasLineOfSight(p)&&!recent().containsKey(COFFIN);
 }
 void tick(TickEvent.LevelTickEvent e){if(!active||e.level!=w||e.phase!=TickEvent.Phase.END)return;try{ticks++;drain();need(noForce()&&p.isAlive()&&p.getHealth()>=12,"actual actor safety");if(ticks%10==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
 if(phase==0){if(!coffinDisk||!shriekDisk||!ticked(coffin)||!ticked(shriek)){need(ticks<350,"both existing actual native cold IDs ticking");return;}
 need(coffin.getHealth()>0&&shriek.getHealth()>0,"real current pair alive");if(coffin.getTarget()!=null||shriek.getTarget()!=null||number(coffin,"recovery")>0||number(shriek,"recovery")>0){need(ticks<400,"natural cooldown/target release");return;}
 goal=choose();need(goal!=null,"no actual safe local beyond-own-aggro and within-shriek position");phase=1;stageAt=ticks;log("R3_ACTUAL_LOCAL_GOAL "+goal+" originalCoffinRange="+ownRange()+" coffin="+coffin.position()+" shrieker="+shriek.position());}
 if(phase==1){Vec3 d=goal.subtract(p.position()).multiply(1,0,1);if(d.horizontalDistance()>.10){Vec3 v=d.normalize().scale(Math.min(.105,d.horizontalDistance()));p.move(MoverType.SELF,new Vec3(v.x,-.08,v.z));need(ticks-stageAt<80,"actual local grounded path");return;}
 if(!eligible()||shriek.getTarget()!=null||shriek.distanceToSqr(p)>8*8){need(ticks-stageAt<100,"actual safe admission unchanged and both originally idle");return;}
 p.setGameMode(GameType.SURVIVAL);phase=2;stageAt=ticks;log("R3_NATIVE_SURVIVAL same actor="+ACTOR+" actual="+p.position()+" coffinDistance="+coffin.distanceTo(p)+" shriekDistance="+shriek.distanceTo(p)+" real idle and no injected AI");return;}
 if(phase==2){need(ticked(coffin)&&ticked(shriek)&&ticks-stageAt<160,"bounded actual living recruitment");int wind=number(shriek,"windup");boolean nowEligible=eligible();int n=recent().size();if(wind>0&&shriek.getTarget()==p&&nowEligible)stable++;
 if(recent().containsKey(COFFIN)){
 need(prevWind>0&&wind==0&&number(shriek,"recovery")>0&&eligibleAtPrior&&coffin.getTarget()==p,"actual native release directly records same idle coffin target, previous eligibility");
 long deadline=((Number)recent().get(COFFIN)).longValue();need(deadline-w.getGameTime()>=198&&deadline-w.getGameTime()<=200,"production dedup actual deadline");
 log("R3_ACTUAL_EXISTING_COFFIN_RECRUIT nativeSameCoffin="+COFFIN+" nativeShrieker="+SHRIEKER+" actualTarget="+p.getUUID()+" priorWind="+prevWind+" nowWind="+wind+" shriekRecovery="+number(shriek,"recovery")+" priorGame="+priorGame+" now="+w.getGameTime()+" previousIdleEligible="+eligibleAtPrior+" priorRecent="+priorRecent+" newRecent="+n+" dedupUntil="+deadline+" validWindTicks="+stable+" originalHealth="+coffin.getHealth());
 finish("PASS direct native positive recruitment of exact two previously saved controlled partners; not natural co-spawn");return;}
 if(coffin.getTarget()!=null){finish("HOLD coffin self-acquired or other target before actual recruitment, not attributed to shriek");return;}
 if(ticks%10==0)log("R3_OBSERVE wind="+wind+" actualCoffinIdle="+nowEligible+" coffinDist="+coffin.distanceTo(p)+" shriekDist="+shriek.distanceTo(p)+" recent="+n+" HP="+p.getHealth());
 prevWind=wind;eligibleAtPrior=nowEligible;priorGame=w.getGameTime();priorRecent=n;}
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
 void finish(String s){active=false;log("RESULT "+s+" ticks="+ticks+" coffinDisk="+coffinDisk+" shriekerDisk="+shriekDisk+" noForce="+(w!=null&&noForce()));if(p!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}log("COMPLETE_FOR_STOP");}
}
