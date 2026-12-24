package privateqa.farrift;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.world.farrift.FarRiftPortal;
import dev.riftstrata.encounter.BloodNight;
@Mod("farrift62coldqa") @Mod.EventBusSubscriber(modid="farrift62coldqa")
public final class ActiveCancel59 {
 static final UUID ID=UUID.fromString("788f03bf-0f1f-48de-a543-dadc6248434f");
 static final BlockPos GATE=new BlockPos(-16,80,-96), STAND=new BlockPos(-16,80,-93), ARRIVAL=new BlockPos(0,124,0);
 static MinecraftServer server;static ServerLevel over,far;static ServerPlayer p;static Connection conn;static EmbeddedChannel wire;
 static boolean running,cancelArmed,cold;static int age,phase,returnChanges,cancelChanges;
 static long due,expires,cancelTick,next,landedAt;
 static final Map<String,Integer> cues=new HashMap<>();
 static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static CompoundTag travel(){return p.getPersistentData().getCompound("riftstrata_far_rift");}
 static CompoundTag slot(){try{
  var k=Class.forName("dev.riftstrata.encounter.EncounterSavedData");var method=k.getDeclaredMethod("peek",ServerLevel.class,String.class);method.setAccessible(true);
  var data=(net.minecraft.world.level.saveddata.SavedData)method.invoke(null,over,"riftstrata_world_events");
  return data==null?new CompoundTag():data.save(new CompoundTag());
 }catch(ReflectiveOperationException x){throw new IllegalStateException(x);}}
 static boolean originalItems(){return p.getMainHandItem().is(Items.AMETHYST_SHARD)&&p.getMainHandItem().getCount()==2&&p.getInventory().items.stream().filter(s->!s.isEmpty()).count()==1&&p.getInventory().offhand.stream().allMatch(ItemStack::isEmpty)&&p.getInventory().armor.stream().allMatch(ItemStack::isEmpty);}
 static boolean cleared(CompoundTag s,long n){return !s.hasUUID("Owner")&&!s.contains("Site")&&!s.contains("TideChest")&&s.getLong("Due")==0&&s.getLong("Expires")==0&&s.getLong("Next")==n;}
 static void pump(){wire.runPendingTasks();Object x;ClientboundPlayerPositionPacket pos=null;
  while((x=wire.readOutbound())!=null)try{
   if(x instanceof ClientboundPlayerPositionPacket a)pos=a;
   if(x instanceof ClientboundKeepAlivePacket a)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(a.getId()));
   if(x instanceof ClientboundSystemChatPacket a&&a.overlay()&&a.content().getContents() instanceof TranslatableContents t&&t.getKey().startsWith("riftstrata.world_event.starfall.")){cues.merge(t.getKey(),1,Integer::sum);System.out.println("CANCEL59_CUE "+t.getKey()+" game="+over.getGameTime());}
  }finally{ReferenceCountUtil.release(x);}
  if(pos!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
 }
 static void click(BlockPos q){var eye=p.getEyePosition();var hit=p.serverLevel().clip(new ClipContext(eye,Vec3.atCenterOf(q).add(0,.49,0),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
  need(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(q)&&eye.distanceToSqr(hit.getLocation())<=20,"actual original right-click reachable "+hit);
  var result=p.gameMode.useItemOn(p,p.serverLevel(),p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
  System.out.println("CANCEL59_NATIVE_USE "+q+" result="+result+" dimension="+p.serverLevel().dimension()+" current="+over.getGameTime());
 }
 static void finish(){running=false;if(p!=null){server.getConnection().getConnections().remove(conn);server.getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;}}
 @SubscribeEvent public static void command(RegisterCommandsEvent e){
  if(!Boolean.getBoolean("riftstrata.qa.cancel59"))return;
  e.getDispatcher().register(Commands.literal("cancel59qa").requires(c->c.hasPermission(4)&&c.getEntity()==null).executes(c->{try{
   server=c.getSource().getServer();over=server.overworld();far=server.getLevel(FarRiftPortal.DIMENSION);
   cold=Boolean.getBoolean("riftstrata.qa.cancel59cold");
   var root=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
   need(root.getFileName().toString().equals("Rift62Synthetic")&&java.nio.file.Files.isRegularFile(root.resolveSibling("cancel59-private-sentinel")),"private copied save sentinel");

   need(far!=null&&over.getSeed()==735&&server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().endsWith("Rift62Synthetic")&&over.players().isEmpty()&&far.players().isEmpty()&&over.getForcedChunks().isEmpty()&&far.getForcedChunks().isEmpty(),"exact isolated closed native donor");
   if(!cold){
   need(over.getDifficulty()==net.minecraft.world.Difficulty.EASY&&over.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)&&Math.floorMod(over.getDayTime(),24000L)>=13000&&Math.floorMod(over.getDayTime(),24000L)<17500&&!over.isThundering()&&BloodNight.phase(over)==BloodNight.Phase.NONE,"original uninterrupted eligible night, no time/weather command");
   var s=slot();need(!s.hasUUID("Owner")&&s.getLong("Next")<=over.getGameTime(),"no active local event, no prior cooldown");
   }else{
    next=Long.parseLong(System.getProperty("riftstrata.qa.cancel59next","-1"));
    need(next>over.getGameTime()&&cleared(slot(),next),"exact native cold cancellation ledger");
   }
   p=new ServerPlayer(server,over,new GameProfile(ID,"Rift62ColdQA"));conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(conn,p);server.getConnection().getConnections().add(conn);
   need(p.serverLevel()==far&&p.position().distanceTo(new Vec3(.5,124,.5))<.1&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getHealth()==20&&originalItems()&&travel().getBoolean("pair")&&!travel().getBoolean("pending")&&BlockPos.of(travel().getLong("gate")).equals(GATE)&&BlockPos.of(travel().getLong("stand")).equals(STAND)&&BlockPos.of(travel().getLong("rift_departure")).equals(ARRIVAL),"actual original cold living actor and pair");
   running=true;
   if(cold){phase=5;System.out.println("CANCEL59_COLD_JOIN actual actor="+ID+" position="+p.position()+" next="+next+" inventory=2");}
  }catch(Throwable t){System.out.println("CANCEL59_HOLD "+t);t.printStackTrace();finish();}return 1;}));
 }
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void crossed(PlayerEvent.PlayerChangedDimensionEvent e){
  if(!running||e.getEntity()!=p)return;
  if(e.getFrom().equals(FarRiftPortal.DIMENSION)&&e.getTo().equals(Level.OVERWORLD))returnChanges++;
  else if(e.getFrom().equals(Level.OVERWORLD)&&e.getTo().equals(FarRiftPortal.DIMENSION)&&cancelArmed){
   cancelChanges++;cancelTick=over.getGameTime();next=cancelTick+48000;
   System.out.println("CANCEL59_FORGE_DIMENSION event="+e.getFrom()+" -> "+e.getTo()+" uuid="+ID+" game="+cancelTick+" after="+slot());
  }
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(!running||e.phase!=TickEvent.Phase.END)return;
  try{
   pump();need(++age<5500&&p.isAlive()&&p.getHealth()>=9&&originalItems()&&over.getForcedChunks().isEmpty()&&far.getForcedChunks().isEmpty(),"bound, actual survivor and original two shards/no reward/no tickets");
   long now=over.getGameTime();var s=slot();
   if(phase==5){
    need(p.serverLevel()==far&&p.blockPosition().equals(ARRIVAL)&&cleared(s,next)&&cues.isEmpty()
        &&travel().getBoolean("pair")&&!travel().getBoolean("pending"),"actual cold same actor no replay");
    if(!far.isPositionEntityTicking(ARRIVAL))return;
    if(landedAt==0)landedAt=now;
    if(now-landedAt<120)return;
    System.out.println("CANCEL59_COLD_PASS uuid="+ID+" next="+next+" ticks="+(now-landedAt)+" originalShards=2 noReplay=true");
    finish();return;
   }
   if(phase==0){
    if(age<40||!far.isPositionEntityTicking(ARRIVAL))return;
    need(p.serverLevel()==far&&p.blockPosition().equals(ARRIVAL)&&far.getBlockState(ARRIVAL.below()).is(Blocks.STONE)&&!p.isShiftKeyDown(),"true saved safe departure");
    click(ARRIVAL.below());need(p.serverLevel()==over&&travel().getBoolean("pending"),"actual native shard return begins");phase=1;return;
   }
   if(phase==1){
    if(travel().getBoolean("pending"))return;
    need(returnChanges==1&&p.serverLevel()==over&&p.blockPosition().equals(STAND)&&over.getBlockState(STAND.below()).is(Blocks.STONE)&&over.getBlockState(GATE).is(Blocks.LODESTONE)&&over.canSeeSky(STAND)&&over.isPositionEntityTicking(STAND),"actual original paired safe stand and sky");
    System.out.println("CANCEL59_RETURN actual pair uuid="+ID+" stand="+STAND+" day="+over.getDayTime()+" clock="+now+" originalShards=2");
    phase=2;return;
   }
   if(phase==2){
    need(p.serverLevel()==over&&p.blockPosition().equals(STAND)&&over.canSeeSky(STAND)&&BloodNight.phase(over)==BloodNight.Phase.NONE&&!over.isThundering(),"actual ordinary eligible Starfall night");
    if(!s.hasUUID("Owner")){
     if(Math.floorMod(over.getDayTime(),24000L)>19300){System.out.println("CANCEL59_NO_SAMPLE original bounded night ended without event, no reroll");finish();}
     return;
    }
    need(s.getUUID("Owner").equals(ID)&&s.getInt("WorldEventKind")==0&&!s.contains("Site")&&s.getLong("Due")>now,"actual native Starfall reserved by random acquisition");
    due=s.getLong("Due");expires=s.getLong("Expires");need(due-now<=200&&expires-due==1600,"original event schedule");
    System.out.println("CANCEL59_WARN actual state="+s+" now="+now);phase=3;return;
   }
   if(phase==3){
    need(p.serverLevel()==over&&p.blockPosition().equals(STAND)&&s.hasUUID("Owner")&&s.getUUID("Owner").equals(ID)&&s.getLong("Expires")==expires&&now<expires,"actual original owner remains active");
    if(now<due||s.getLong("Due")!=0)return;
    if(cues.getOrDefault("riftstrata.world_event.starfall.start",0)!=1)return;
    need(cues.getOrDefault("riftstrata.world_event.starfall.warn",0)==1,"real warning and beginning packet");
    System.out.println("CANCEL59_ACTIVE before="+s+" now="+now+" real owner="+ID);
    cancelArmed=true;click(GATE);
    need(p.serverLevel()==far&&travel().getBoolean("pending")&&cancelChanges==1&&cancelTick==now&&cleared(slot(),next),"genuine native portal dimension event clears prior owner and cooldown exactly once");
    phase=4;return;
   }
   if(phase==4){
    need(cancelChanges==1&&p.serverLevel()==far&&cleared(s,next)&&cues.getOrDefault("riftstrata.world_event.starfall.end",0)==0,"no duplicate finish, reward or old owner after cross");
    if(travel().getBoolean("pending"))return;
    need(travel().getBoolean("pair")&&BlockPos.of(travel().getLong("gate")).equals(GATE)&&p.blockPosition().equals(ARRIVAL)&&far.getBlockState(ARRIVAL.below()).is(Blocks.STONE),"actual same original paired arrival safe");
    if(landedAt==0)landedAt=now;
    if(now-landedAt<120)return;
    System.out.println("CANCEL59_PASS uuid="+ID+" actualDimensionChanges="+returnChanges+","+cancelChanges+" cancel="+cancelTick+" next="+next+" oldOwnerAndSiteCleared=true originalShards=2 noReplay=true");finish();
   }
  }catch(Throwable t){System.out.println("CANCEL59_HOLD "+t);t.printStackTrace();finish();}
 }
}
