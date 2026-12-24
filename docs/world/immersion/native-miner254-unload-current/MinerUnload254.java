package privateqa.stealth254;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.world.stealth.SoundMemory;
import dev.riftstrata.world.wildlife.SilentMiner;

@Mod("privatestealthqa") @Mod.EventBusSubscriber(modid="privatestealthqa")
public final class MinerUnload254 {
 private static ServerLevel w;
 private static Actor main, rival;
 private static BlockPos origin;
 private static SilentMiner miner;
 private static int age, phase, count;
 private static long started;
 private static Vec3 lastVisible, home;
 private static double nearestLast, nearestHidden;
 private static boolean investigation;
 private static int undiggingRun;
 private static final String ARM=System.getProperty("private254.unloadArm","");
 private static boolean warmDone,coldDone;private static UUID saved;private static boolean realImpact=false;private static int stableWork;
 private static final UUID A=UUID.fromString("c1e38343-ae96-48d1-b7d8-2e8e1945bd21");
 private static final UUID B=UUID.fromString("c1e38343-ae96-48d1-b7d8-2e8e1945bd22");
 private record Actor(ServerPlayer player,Connection connection,EmbeddedChannel wire){}
 private static void assertTrue(boolean ok,String s){if(!ok)throw new AssertionError(s);System.out.println("STEALTH254_ASSERT "+(++count)+" "+s);}
 private static Actor join(UUID id,String name,BlockPos spot){
  var p=new ServerPlayer(w.getServer(),w,new GameProfile(id,name));
  var c=new Connection(PacketFlow.SERVERBOUND);var socket=new EmbeddedChannel(c);
  c.setProtocol(ConnectionProtocol.PLAY);socket.runPendingTasks();
  w.getServer().getPlayerList().placeNewPlayer(c,p);w.getServer().getConnection().getConnections().add(c);
  p.setGameMode(GameType.SURVIVAL);p.setInvulnerable(true);p.connection.teleport(spot.getX()+.5,spot.getY(),spot.getZ()+.5,0,0);
  return new Actor(p,c,socket);
 }
 private static void drain(Actor a){
  a.wire.runPendingTasks();Object q;
  while((q=a.wire.readOutbound())!=null){
   if(q instanceof ClientboundPlayerPositionPacket x)a.player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(x.getId()));
   if(q instanceof ClientboundKeepAlivePacket x)a.player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(x.getId()));
   ReferenceCountUtil.release(q);
  }
 }
 private static void move(Actor a,int x,int z){
  var p=origin.offset(x,0,z);
  a.player.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
  a.player.setDeltaMovement(Vec3.ZERO);
 }
 private static void makeHall(){
  for(int x=-6;x<14;x++)for(int z=-8;z<12;z++){
   w.setBlockAndUpdate(origin.offset(x,-1,z),Blocks.STONE.defaultBlockState());
   for(int y=0;y<=4;y++)w.setBlockAndUpdate(origin.offset(x,y,z),Blocks.AIR.defaultBlockState());
   w.setBlockAndUpdate(origin.offset(x,5,z),Blocks.STONE.defaultBlockState());
  }
 }
 private static void wall(boolean wool){
  for(int z=-5;z<=5;z++)for(int y=0;y<=3;y++)w.setBlockAndUpdate(origin.offset(3,y,z),
      wool?Blocks.WHITE_WOOL.defaultBlockState():Blocks.STONE.defaultBlockState());
 }
 private static SilentMiner miner(int x,int z){
  var t=Objects.requireNonNull(ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","silent_miner")));
  var m=(SilentMiner)t.create(w);
  var pos=origin.offset(x,0,z);m.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);m.setPersistenceRequired();
  assertTrue(w.addFreshEntity(m),"native miner inserted in fixture");
  return m;
 }
 private static SoundMemory.Cue cue() throws Exception{
  var f=SilentMiner.class.getDeclaredField("memory");f.setAccessible(true);
  return ((SoundMemory)f.get(miner)).current(w.getGameTime());
 }
 private static boolean digging() throws Exception{
  var f=SilentMiner.class.getDeclaredMethod("digging");f.setAccessible(true);return (boolean)f.invoke(miner);
 }
 private static void stimulus(Actor a,GameEvent e){
  // This is a controlled world-dispatch stimulus; native projectile, movement and AI are observed separately.
  w.gameEvent(e,a.player.position(),GameEvent.Context.of(a.player));
 }
 private static void openNativeChest(Actor a){
  var pos=origin.offset(5,0,0);
  w.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
  var hand=a.player.getMainHandItem();
  a.player.gameMode.useItemOn(a.player,w,hand,InteractionHand.MAIN_HAND,
      new BlockHitResult(Vec3.atCenterOf(pos),net.minecraft.core.Direction.UP,pos,false));
 }
 private static BlockPos workAnchor() throws Exception {var f=SilentMiner.class.getDeclaredField("workStand");f.setAccessible(true);return (BlockPos)f.get(miner);}
 private static String goalPhase() throws Exception {var f=SilentMiner.class.getDeclaredField("investigate");f.setAccessible(true);Object g=f.get(miner);var c=g.getClass().getDeclaredField("current");c.setAccessible(true);return String.valueOf(c.get(g));}
 private static Vec3 lastVisibleActual() throws Exception {var f=SilentMiner.class.getDeclaredField("lastVisiblePosition");f.setAccessible(true);return (Vec3)f.get(miner);}
 private static void realRecoveryHall(){makeHall();for(int y=0;y<=4;y++){for(int x=-6;x<14;x++){w.setBlockAndUpdate(origin.offset(x,y,-8),Blocks.STONE.defaultBlockState());w.setBlockAndUpdate(origin.offset(x,y,11),Blocks.STONE.defaultBlockState());}for(int z=-8;z<12;z++){w.setBlockAndUpdate(origin.offset(-6,y,z),Blocks.STONE.defaultBlockState());w.setBlockAndUpdate(origin.offset(13,y,z),Blocks.STONE.defaultBlockState());}}for(int x=-4;x<=12;x+=4)for(int z=-6;z<=10;z+=4)w.setBlockAndUpdate(origin.offset(x,5,z),Blocks.GLOWSTONE.defaultBlockState());for(int y=0;y<=2;y++)w.setBlockAndUpdate(origin.offset(-1,y,0),Blocks.STONE.defaultBlockState());for(int y=0;y<=3;y++)w.setBlockAndUpdate(origin.offset(7,y,0),Blocks.STONE.defaultBlockState());}
 private static BlockPos oldWall; private static long armStarted;
 private static void leave(){
  for(Actor a:new Actor[]{main,rival}) if(a!=null){
   w.getServer().getConnection().getConnections().remove(a.connection);
   w.getServer().getPlayerList().remove(a.player);a.wire.finishAndReleaseAll();
  } main=null;rival=null;
 }
 @SubscribeEvent public static void command(RegisterCommandsEvent e){
  if(!List.of("warm","cold").contains(ARM))return;
  e.getDispatcher().register(Commands.literal("miner254unload").requires(c->c.hasPermission(4)&&c.getEntity()==null).executes(c->{
   try{
    w=c.getSource().getServer().overworld();
    var root=w.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
    var marker=root.getParent().resolve("private-miner254.sentinel");
    assertTrue(root.equals(root.toRealPath())&&root.getFileName().toString().equals("Stealth254Synthetic")&&root.getParent().getFileName().toString().equals("world-run")&&java.nio.file.Files.readAllLines(marker).equals(List.of("MINER254_PRIVATE_UNLOAD",root.toString(),"12001"))&&w.getSeed()==12001&&w.getForcedChunks().isEmpty()&&w.getServer().getPlayerList().getPlayers().isEmpty(),"sealed private donor clone only");
    var sp=w.getSharedSpawnPos();origin=new BlockPos(sp.getX(),Math.min(155,Math.max(sp.getY()+20,100)),sp.getZ());
    oldWall=origin.offset(-1,1,0);
    if(ARM.equals("warm")){
     main=join(A,"MinerWarm254",origin.offset(10,0,0));rival=join(B,"MinerRival254",origin.offset(12,0,8));phase=0;
    }else{
     saved=UUID.fromString(System.getProperty("private254.minerId"));
     main=join(A,"MinerWarm254",origin.offset(12,0,9));phase=10;
     main.player.setShiftKeyDown(true);
    }
    armStarted=w.getGameTime();
   }catch(Throwable t){System.out.println("MINER_UNLOAD_HOLD "+t);leave();}
   return 1;
  }));
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(main==null||e.phase!=TickEvent.Phase.END)return;
  try{
   drain(main);if(rival!=null)drain(rival);
   long dt=w.getGameTime()-armStarted;
   assertTrueQuiet(w.getForcedChunks().isEmpty(),"no force");
   if(phase==0){
    if(dt<35||!w.hasChunkAt(origin)){assertTrueQuiet(dt<120,"fixture normal chunk readiness");return;}
    realRecoveryHall();main.player.setShiftKeyDown(false);main.player.setSprinting(false);rival.player.setShiftKeyDown(true);rival.player.setSprinting(false);move(main,10,0);move(rival,12,8);
    miner=miner(0,0);phase=1;armStarted=w.getGameTime();return;
   }
   if(phase==1){
    if(miner.workingWall().filter(oldWall::equals).isEmpty()){assertTrueQuiet(dt<100,"actual old wall admitted");return;}
    assertTrue(origin.equals(workAnchor())&&miner.getTarget()==null,"actual working wall and stored old anchor before real projectile");
    var shot=new ItemStack(Items.SNOWBALL);main.player.setItemInHand(InteractionHand.MAIN_HAND,shot);main.player.setYRot(90F);main.player.setXRot(0F);
    assertTrue(main.player.gameMode.useItem(main.player,w,shot,InteractionHand.MAIN_HAND).consumesAction()&&main.player.getMainHandItem().isEmpty(),"actual snowball consumed");
    move(main,12,9);phase=2;armStarted=w.getGameTime();return;
   }
   if(phase==2){
    var cue=cue();
    if(!realImpact&&cue!=null&&cue.category()==SoundMemory.Category.IMPACT){
     assertTrue(Math.abs(cue.origin().x-(origin.getX()+8))<1.3&&miner.getTarget()==null,"actual snowball landed stone face, position only");realImpact=true;
    }
    if(realImpact&&cue!=null&&cue.category()==SoundMemory.Category.IMPACT&&goalPhase().equals("APPROACH")&&!miner.getNavigation().isDone()&&miner.getTarget()==null){
     saved=miner.getUUID();warmDone=true;
     System.out.println("MINER_UNLOAD_WARM_ACTIVE uuid="+saved+" pos="+miner.position()+" phase="+goalPhase()+" cue="+cue.origin()+" activeNativeNav=true target=null");
     leave();return;
    }
    assertTrueQuiet(dt<100,"native active investigation not reached");return;
   }
   if(phase==10){
    var found=w.getEntity(saved);
    if(found==null){assertTrueQuiet(dt<100,"same cold miner not loaded");return;}
    assertTrue(found instanceof SilentMiner&&found.isAlive(),"actual same persisted miner loaded");
    miner=(SilentMiner)found;
    assertTrue(cue()==null&&miner.getTarget()==null&&goalPhase().equals("IDLE"),"cold investigation resets without stale location or combat target");
    System.out.println("MINER_UNLOAD_COLD_ID uuid="+miner.getUUID()+" pos="+miner.position()+" phase="+goalPhase()+" cue=null target=null");
    phase=11;armStarted=w.getGameTime();return;
   }
   if(phase==11){
    assertTrueQuiet(cue()==null&&miner.getTarget()==null&&goalPhase().equals("IDLE"),"cold never replayed stale cue");
    if(miner.workingWall().isPresent()){stableWork++;}else stableWork=0;
    if(stableWork>=16){
     assertTrue(miner.getUUID().equals(saved)&&miner.isAlive()&&miner.workingWall().isPresent(),"same native miner recovered stable real mining");
     System.out.println("MINER_UNLOAD_COLD_PASS uuid="+saved+" actualWall="+miner.workingWall()+" ticks="+dt+" stable="+stableWork+" oldCue=null target=null zeroTickets=true");
     coldDone=true;leave();return;
    }
    assertTrueQuiet(dt<280,"cold working recovery deadline");
   }
  }catch(Throwable t){System.out.println("MINER_UNLOAD_HOLD "+t);t.printStackTrace();leave();}
 }
 @SubscribeEvent public static void stopping(net.minecraftforge.event.server.ServerStoppingEvent e){
  if(!ARM.equals("warm")||!warmDone)return;
  try{
   var c=cue();
   boolean valid=miner.isAlive()&&miner.getUUID().equals(saved)&&goalPhase().equals("APPROACH")&&!miner.getNavigation().isDone()&&miner.getTarget()==null&&c!=null&&c.category()==SoundMemory.Category.IMPACT;
   System.out.println("MINER_UNLOAD_WARM_STOP uuid="+saved+" actualActive="+valid+" phase="+goalPhase()+" cue="+(c==null?"null":c.category())+" noDiscard=true");
  }catch(Throwable t){System.out.println("MINER_UNLOAD_HOLD stopping "+t);}
 }
 private static void assertTrueQuiet(boolean b,String s){if(!b)throw new AssertionError(s);}
}
