package privateqa.farrift;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.encounter.BloodNight;
@Mod("farrift62coldqa") @Mod.EventBusSubscriber(modid="farrift62coldqa")
public final class Peaceful274{
 static final UUID ID=UUID.fromString("f9b9d491-4e60-423c-9611-000000000159");
 static final BlockPos STAND=new BlockPos(5430,104,3655);
 static MinecraftServer server;static ServerLevel w;static ServerPlayer p;static Connection conn;static EmbeddedChannel wire;
 static boolean running,peace;static long g0,d0;static int age,polls,joins,raiders;static final List<String> hints=new ArrayList<>();static final List<BloodNight.Phase> views=new ArrayList<>();
 static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static void drain(){
   wire.runPendingTasks();Object msg;
   while((msg=wire.readOutbound())!=null)try{
    if(msg instanceof ClientboundPlayerPositionPacket a)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(a.getId()));
    else if(msg instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
    else if(msg instanceof ClientboundSystemChatPacket a&&a.overlay()&&a.content().getContents() instanceof TranslatableContents t&&(t.getKey().startsWith("riftstrata.world_event.blood.")||t.getKey().startsWith("riftstrata.nighttool.")))hints.add(t.getKey());
    else if(msg instanceof ClientboundCustomPayloadPacket a&&a.getIdentifier().toString().equals("riftstrata:blood_night")){
     var data=a.getData();try{need(data.readVarInt()==0&&data.readVarInt()==p.getId(),"real phase packet owner");views.add(data.readEnum(BloodNight.Phase.class));need(!data.isReadable(),"no payload trailer");}finally{data.release();}
    }
   }finally{ReferenceCountUtil.release(msg);}
 }
 static void finish(){running=false;if(p!=null){server.getConnection().getConnections().remove(conn);server.getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;}}
 @SubscribeEvent public static void register(RegisterCommandsEvent e){
   if(!Boolean.getBoolean("riftstrata.qa.peaceful274"))return;
   e.getDispatcher().register(Commands.literal("peaceful274qa").requires(c->c.hasPermission(4)&&c.getEntity()==null).executes(c->{try{
    server=c.getSource().getServer();w=server.overworld();
    need(w.getSeed()==-50119&&server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().endsWith("ColdConflictNativeSynthetic"),"exact private original warm source");
    need(w.players().isEmpty()&&w.getForcedChunks().isEmpty()&&w.getDifficulty()==Difficulty.NORMAL&&w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)&&w.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)&&BloodNight.phase(w)==BloodNight.Phase.RISING,"actual still active selected normal night before difficulty command");
    p=new ServerPlayer(server,w,new GameProfile(ID,"ColdConflictNativeActor"));conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(conn,p);server.getConnection().getConnections().add(conn);
    need(p.serverLevel()==w&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getHealth()==20&&p.position().distanceTo(new Vec3(5430.5,104,3655.5))<.1&&p.getInventory().items.stream().allMatch(ItemStack::isEmpty),"same native original saved survival actor");
    drain();hints.clear();views.clear();running=true;
   }catch(Throwable t){System.out.println("PEACE274_HOLD "+t);t.printStackTrace();finish();}return 1;}));
 }
 @SubscribeEvent public static void join(EntityJoinLevelEvent e){
   if(!running||!peace||e.loadedFromDisk()||e.getLevel()!=w)return;
   if(e.getEntity() instanceof Mob m&&m.getPersistentData().getBoolean("RiftstrataBloodNightSpawn"))joins++;
   if(e.getEntity() instanceof Raider)raiders++;
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(!running||e.phase!=TickEvent.Phase.END)return;
  try{
   drain();need(++age<600&&p.isAlive()&&p.getHealth()>=16&&w.getForcedChunks().isEmpty(),"bounded actual actor safety/no tickets");
   if(!peace){
    if(!w.isPositionEntityTicking(STAND))return;
    need(BloodNight.phase(w)==BloodNight.Phase.RISING&&w.getRaidAt(STAND)==null&&w.canSeeSky(STAND),"eligible original active normal stage and actual local natural stand");
    var tagged=w.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(40,16,40),m->m.getPersistentData().getBoolean("RiftstrataBloodNightSpawn"));
    System.out.println("PEACE274_ACTIVE before=RISING uuid="+ID+" day="+w.getDayTime()+" game="+w.getGameTime()+" oldTagged="+tagged.stream().map(m->m.getUUID().toString()).toList());
    hints.clear();views.clear();g0=w.getGameTime();d0=w.getDayTime();peace=true;
    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"difficulty peaceful");
    need(w.getDifficulty()==Difficulty.PEACEFUL&&BloodNight.phase(w)==BloodNight.Phase.NONE,"actual vanilla command disables active event");
    // Isolated, disclosed one vanilla clock input fixture, no other inventory or world changes.
    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.CLOCK));p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));
    var result=p.gameMode.useItem(p,w,p.getItemInHand(InteractionHand.MAIN_HAND),InteractionHand.MAIN_HAND);drain();
    need(result==net.minecraft.world.InteractionResult.PASS&&p.getItemInHand(InteractionHand.MAIN_HAND).is(Items.CLOCK)&&p.getItemInHand(InteractionHand.MAIN_HAND).getCount()==1&&!p.getCooldowns().isOnCooldown(Items.CLOCK)&&hints.stream().noneMatch(x->x.startsWith("riftstrata.nighttool.")),"ordinary clock use untouched");
    System.out.println("PEACE274_ORDINARY_CLOCK result="+result+" count=1 no_special_hint=true");
    return;
   }
   long g=w.getGameTime(),d=w.getDayTime(),elapsed=g-g0;
   need(w.getDifficulty()==Difficulty.PEACEFUL&&BloodNight.phase(w)==BloodNight.Phase.NONE&&w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)&&w.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)&&d-d0==elapsed&&d%24000>=13000&&d%24000<17500,"true non-paused night, no active event");
   need(w.getRaidAt(STAND)==null&&joins==0&&raiders==0&&w.isPositionEntityTicking(STAND),"no new tagged event mobs or raider joins, no local active raid, actual ticking stand");
   need(w.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(40,16,40),BloodNight::isEventSpawn).isEmpty(),"no live event mobs under Peaceful");
   if(g%200==0){polls++;System.out.println("PEACE274_POLL game="+g+" day="+d+" stage=NONE eventJoins="+joins+" raiderJoins="+raiders);}
   if(elapsed>=420){
     need(polls>=2&&views.size()>=3&&views.stream().allMatch(v->v==BloodNight.Phase.NONE)&&Collections.frequency(hints,"riftstrata.world_event.blood.quiet")==1&&hints.size()==1,"only single actual quiet overlay and NONE phase packets after switch");
     need(p.getItemInHand(InteractionHand.MAIN_HAND).is(Items.CLOCK)&&p.getItemInHand(InteractionHand.MAIN_HAND).getCount()==1,"ordinary clock original stack kept");
     System.out.println("PEACE274_PASS ticks="+elapsed+" dayDelta="+(d-d0)+" polls="+polls+" views="+views+" hints="+hints+" joins="+joins+" raidJoins="+raiders+" difficulty=PEACEFUL HP="+p.getHealth());finish();
   }
  }catch(Throwable t){System.out.println("PEACE274_HOLD "+t);t.printStackTrace();finish();}
 }
}
