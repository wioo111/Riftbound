package privateqa.worldevents;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.world.riftlife.RiftHound;

@Mod("privateworldeventqa")
@Mod.EventBusSubscriber(modid="privateworldeventqa")
public final class HoundAlarmNative {
 static final UUID ACTOR=UUID.fromString("68000000-0000-4000-8000-000000000074");
 static final ResourceLocation CHANNEL=new ResourceLocation("geckolib","main");
 static ServerLevel world; static ServerPlayer actor;static EmbeddedChannel wire;
 static RiftHound caller;static final List<RiftHound> allies=new ArrayList<>();
 static final Set<Integer> tracked=new HashSet<>();static final List<Integer> answers=new ArrayList<>();
 static final Map<String,Integer> packets=new TreeMap<>(); static int stage;static long begin;static boolean running,patched;static BlockPos origin;
 static void need(boolean b,String why){if(!b)throw new IllegalStateException(why);}
 static void cuePacket(ClientboundCustomPayloadPacket p){
  if(!p.getIdentifier().equals(CHANNEL))return;
  // GeckoLib4.8.6 exact init registration: EntityAnimTriggerPacket discriminator4.
  // Its native codec writes entity VarInt, replacement Boolean, controller UTF, animation UTF.
  var b=new FriendlyByteBuf(p.getData().copy());
  try{
   if(b.readVarInt()!=4)return;
   int id=b.readVarInt();boolean replaced=b.readBoolean();String ctl=b.readUtf(),anim=b.readUtf();
   if(ctl.equals("signal")&&anim.equals("answer_alarm")){
    need(!replaced&&b.readableBytes()==0,"exact entity trigger packet");
    answers.add(id);System.out.println("HOUND68_PACKET entity="+id+" controller="+ctl+" animation="+anim+" tick="+world.getGameTime());
   }
  }finally{b.release();}
 }
 static void drain(){
  wire.runPendingTasks();Object x;ClientboundPlayerPositionPacket tp=null;ClientboundKeepAlivePacket keep=null;
  while((x=wire.readOutbound())!=null)try{
   if(x instanceof ClientboundPlayerPositionPacket p)tp=p;
   else if(x instanceof ClientboundKeepAlivePacket p)keep=p;
   else inspect(x);
  }finally{ReferenceCountUtil.release(x);}
  if(tp!=null)actor.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(tp.getId()));
  if(keep!=null)actor.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
 }
 static void inspect(Object packet){
  packets.merge(packet.getClass().getName(),1,Integer::sum);
  // 1.20.1 native pairing often wraps AddEntity and initialization in BundlePacket.
  if(packet instanceof net.minecraft.network.protocol.BundlePacket<?> bundle){
   for(var nested:bundle.subPackets())inspect(nested);
  }else if(packet instanceof ClientboundAddEntityPacket p)tracked.add(p.getId());
  else if(packet instanceof ClientboundCustomPayloadPacket p)cuePacket(p);
 }
 static Object field(Object object,String mapped,String srg)throws Exception{
  java.lang.reflect.Field f;
  try{f=object.getClass().getDeclaredField(mapped);}catch(NoSuchFieldException missing){f=object.getClass().getDeclaredField(srg);}
  f.setAccessible(true);return f.get(object);
 }
 static boolean actuallyTracked(RiftHound h)throws Exception{
  Object map=field(world.getChunkSource(),"chunkMap","f_8325_");
  var entities=(it.unimi.dsi.fastutil.ints.Int2ObjectMap<?>)field(map,"entityMap","f_140150_");
  Object entry=entities.get(h.getId());
  return entry!=null&&((Set<?>)field(entry,"seenBy","f_140475_")).contains(actor.connection);
 }
 static void setupDiagnostic(long elapsed)throws Exception{
  var rows=new ArrayList<String>();
  var all=new ArrayList<RiftHound>();all.add(caller);all.addAll(allies);
  for(RiftHound h:all){
   if(h==null)continue;rows.add(h.getId()+":"+h.position()+":alive="+h.isAlive()+":chunk="+world.hasChunkAt(h.blockPosition())+":tracked="+actuallyTracked(h)+":spawnPkt="+tracked.contains(h.getId())+":target="+h.getTarget());
  }
  System.out.println("HOUND68_SETUP_DIAG tick="+elapsed+" stage="+stage+" actor="+actor.position()+" rows="+rows+" packets="+packets);
 }
 static RiftHound spawn(int dx,int dz){
  var type=BuiltInRegistries.ENTITY_TYPE.get(new ResourceLocation("riftstrata","rift_hound"));
  var e=type.create(world);need(e instanceof RiftHound,"registered hound");
  var h=(RiftHound)e;Vec3 pos=Vec3.atBottomCenterOf(origin.offset(dx,0,dz));
  h.moveTo(pos.x,pos.y,pos.z,0,0);need(world.noCollision(h,h.getBoundingBox()),"actual spawn body clear");
  need(world.addFreshEntity(h),"controlled registered hound added");return h;
 }
 static void finish(String s){
  running=false;System.out.println("HOUND68_TERMINAL "+s);
  // All these explicitly controlled test entities only; original world populations untouched.
  if(caller!=null)caller.discard();for(var h:allies)h.discard();
  if(actor!=null){world.getServer().getConnection().getConnections().remove(actor.connection.connection);world.getServer().getPlayerList().remove(actor);wire.finishAndReleaseAll();}
 }
 @SubscribeEvent public static void register(RegisterCommandsEvent e){
  if(!Boolean.getBoolean("riftstrata.qa.hound68"))return;
  e.getDispatcher().register(net.minecraft.commands.Commands.literal("hound68qa").requires(c->c.hasPermission(4)).executes(c->{
   var server=c.getSource().getServer();world=server.overworld();
   need(server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("HoundAlarm68Synthetic"),"disposable native world");
   world.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
   patched=Boolean.getBoolean("riftstrata.qa.hound68.patched");
   origin=world.getSharedSpawnPos();actor=new ServerPlayer(server,world,new GameProfile(ACTOR,"Hound68Actor"));
   var at=Vec3.atBottomCenterOf(origin);actor.moveTo(at.x,at.y,at.z,0,0);
   var c1=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c1);c1.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
   server.getPlayerList().placeNewPlayer(c1,actor);server.getConnection().getConnections().add(c1);
   // Spectator only during disclosed controlled placement so native aggro does not preempt the relay.
   actor.setGameMode(GameType.SPECTATOR);actor.connection.teleport(at.x,at.y,at.z,0,0);
   begin=world.getGameTime();stage=0;running=true;return 1;
  }));
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(!running||e.phase!=TickEvent.Phase.END)return;
  try{
   drain();long now=world.getGameTime();
   if(now-begin>240){setupDiagnostic(now-begin);finish("HOLD bounded setup stage="+stage);return;}
   if(stage==0&&now-begin>=30){
    caller=spawn(2,0);allies.add(spawn(3,2));allies.add(spawn(3,-2));allies.add(spawn(5,0));
    allies.add(spawn(14,0));
    // Controlled stone partition for the independent blocked ally (not a production world edit).
    for(int x=-2;x<=0;x++)for(int y=0;y<=2;y++)
     world.setBlockAndUpdate(origin.offset(x,y,2),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
    allies.add(spawn(-2,4));stage=1;setupDiagnostic(now-begin);return;
   }
   if(stage==1){
    if((now-begin)%20==0)setupDiagnostic(now-begin);
    // Actual native tracking pairs, independent of vanilla or Forge spawn packet representation.
    if(!actuallyTracked(caller))return;
    for(var h:allies)if(!actuallyTracked(h))return;
    setupDiagnostic(now-begin);
    need(caller.getTarget()==null&&allies.stream().allMatch(h->h.getTarget()==null),"real initial idle; no AI override");
    actor.setGameMode(GameType.SURVIVAL);
    need(actor.isAlive()&&actor.distanceToSqr(caller)<=9&&caller.hasLineOfSight(actor),"actual caller in ordinary reach");
    long eligible=allies.stream().filter(h->h.distanceToSqr(caller)<=36&&h.distanceToSqr(actor)<=100&&h.hasLineOfSight(caller)&&h.hasLineOfSight(actor)).count();
    need(eligible>=3&&allies.get(3).distanceToSqr(actor)>100&&(!allies.get(4).hasLineOfSight(actor)||!allies.get(4).hasLineOfSight(caller)),"3 eligible, out-of-range and real blocked negative");
    answers.clear();float hp=caller.getHealth();actor.attack(caller);
    need(caller.getHealth()<hp&&caller.getTarget()==actor,"real native attack/caller target");
    Set<Integer> recruited=new HashSet<>();for(var h:allies)if(h.getTarget()==actor)recruited.add(h.getId());
    drain();need(recruited.size()==2&&!recruited.contains(allies.get(3).getId())&&!recruited.contains(allies.get(4).getId()),"original two eligible relay cap");
    need(answers.size()==(patched?2:0)&&new HashSet<>(answers).size()==answers.size()&&(!patched||new HashSet<>(answers).equals(recruited)),"actual packet recipient entities equal recruited target identities "+answers+" vs "+recruited);
    System.out.println("HOUND68_RELAY candidate="+patched+" caller="+caller.getId()+" recruited="+recruited+" packets="+answers+" callerHP="+caller.getHealth()+" eligible="+eligible);
    // Real second native hurt while cooldown remains; no target/phase writes. Direct controlled
    // DamageSource invocation tests exactly the relay's accepted-harm boundary, distinct from the first ordinary attack.
    answers.clear();begin=now;stage=2;return;
   }
   if(stage==2&&now-begin>=20){
    need(actor.isAlive()&&caller.isAlive()&&caller.distanceToSqr(actor)<=100&&caller.hasLineOfSight(actor),"repeat actual live same caller");
    float hp=caller.getHealth();
    need(caller.hurt(actor.damageSources().playerAttack(actor),1)&&caller.getHealth()<hp,"actual second accepted harm");
    drain();need(answers.isEmpty(),"no repeated alarm within existing 100 tick cooldown");
    System.out.println("HOUND68_REPEAT actualDamage="+(hp-caller.getHealth())+" tick="+(now-begin)+" packets="+answers);
    finish("PASS real tracked recipient identity and original relay cap/cooldown; controlled spawn/actor, no GUI");
   }
  }catch(Throwable t){t.printStackTrace();finish("HOLD "+t);}
 }
}
