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
public final class Stealth254 {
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
 private static final boolean FIXED=Boolean.getBoolean("riftstrata.qa.stealth.fixed");
 private static final UUID A=UUID.fromString("c1e38343-ae96-48d1-b7d8-2e8e1945bd11");
 private static final UUID B=UUID.fromString("c1e38343-ae96-48d1-b7d8-2e8e1945bd12");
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
 private static void isolatedSound()throws Exception{
  wall(true);move(main,6,0);move(rival,9,2);
  main.player.setShiftKeyDown(false);main.player.setSprinting(true);
  stimulus(main,GameEvent.STEP);assertTrue(cue()==null,"native dispatcher: wool occludes sprint at six blocks");
  wall(false);main.player.setSprinting(false);main.player.setShiftKeyDown(true);
  stimulus(main,GameEvent.STEP);assertTrue(cue()==null,"native dispatcher: crouch quiet at six blocks");
  main.player.setShiftKeyDown(false);main.player.setSprinting(true);
  stimulus(main,GameEvent.STEP);
  var first=cue();assertTrue(first!=null&&first.origin().distanceTo(main.player.position())<.01&&miner.getTarget()==null,
      "sprint behind stone heard only as location, no wallhack combat target");
  move(rival,5,2);rival.player.setSprinting(true);
  stimulus(rival,GameEvent.STEP);
  var next=cue();assertTrue(next!=null&&next.origin().distanceTo(rival.player.position())<.01&&miner.getTarget()==null,
     "two actual players: closer sprint wins location, not target");
  main.player.setSprinting(false);rival.player.setSprinting(false);main.player.setShiftKeyDown(true);
  started=w.getGameTime();phase=2;
 }
 private static void beginVisual(){
  miner.discard();miner=miner(0,0);
  for(int z=-5;z<=5;z++)for(int y=0;y<=3;y++)w.setBlockAndUpdate(origin.offset(3,y,z),Blocks.AIR.defaultBlockState());
  move(main,2,0);move(rival,10,8);main.player.setShiftKeyDown(false);
  started=w.getGameTime();phase=4;
 }
 private static void runTick() throws Exception{
  long dt=w.getGameTime()-started;
  switch(phase){
   case 1->{if(dt>=32){assertTrue(digging(),"native idle starting pickaxe cycle");isolatedSound();}}
   case 2->{if(dt>=12){assertTrue(!digging()&&miner.getTarget()==null,"heard sound stops mining and does not lock target");
      move(main,6,0);openNativeChest(main);
      var open=cue();assertTrue(open!=null&&open.category()==SoundMemory.Category.ACTION&&miner.getTarget()==null,"native chest use remains audible while crouching");
      main.player.closeContainer();phase=3;started=w.getGameTime();}}
   case 3->{if(dt>=85){assertTrue(cue()==null,"native short-lived sound cue expires");
    for(int x=-2;x<=2;x++)for(int y=0;y<4;y++)w.setBlockAndUpdate(origin.offset(x,y,3),Blocks.STONE.defaultBlockState());
    move(main,0,7);main.player.setYRot(180F);main.player.setXRot(0F);
    var shot=new ItemStack(Items.SNOWBALL);
    main.player.setItemInHand(InteractionHand.MAIN_HAND,shot);
    assertTrue(main.player.gameMode.useItem(main.player,w,shot,InteractionHand.MAIN_HAND).consumesAction(),"native snowball item use sends projectile");
    started=w.getGameTime();phase=7;}}
   case 7->{var land=cue();
    if(land!=null&&land.category()==SoundMemory.Category.IMPACT){
      assertTrue(Math.abs(land.origin().z-(origin.getZ()+3.5))<1.3&&miner.getTarget()==null,"actual snowball landing on side wall stores hit location and no target");
      for(int x=-2;x<=2;x++)for(int y=0;y<4;y++)w.setBlockAndUpdate(origin.offset(x,y,3),Blocks.AIR.defaultBlockState());
      beginVisual();
    }else if(dt>35)throw new AssertionError("native snowball collision never reached listener");}
   case 4->{if(miner.getTarget()==main.player){
      home=miner.position();lastVisible=main.player.position();assertTrue(cue()==null,"genuine close sight acquisition with empty acoustic state");
      move(main,7,0);wall(false);main.player.setShiftKeyDown(true);phase=5;started=w.getGameTime();
      nearestLast=nearestHidden=1e9;
     }else if(dt>50)throw new AssertionError("visual target never acquired");}
   case 5->{
    if(dt>=12){assertTrue(miner.getTarget()==null,"real visual target cleared behind stone");
     assertTrue(cue()==null,"visual-loss route receives no hearing cue");phase=6;}
   }
   case 6->{nearestLast=Math.min(nearestLast,miner.position().distanceTo(lastVisible));
      nearestHidden=Math.min(nearestHidden,miner.position().distanceTo(main.player.position()));
      undiggingRun=digging()?0:undiggingRun+1;
      if(undiggingRun>=6)investigation=true;
      if(dt>=140){
       assertTrue(investigation==FIXED,"visual-only search occurs only with fix, native phase observed="+investigation);
       assertTrue(nearestHidden>3,"never approaches the actual hidden player location");
       assertTrue(digging()&&miner.position().distanceTo(home)<3,"returns to ordinary mining near pursuit origin");
       finish(true);}
   }
   default->{}
  }
 }
 @SubscribeEvent public static void command(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("miner254recovery").requires(s->s.hasPermission(4)&&Boolean.getBoolean("riftstrata.qa.stealth"))
   .executes(c->{
    w=c.getSource().getServer().overworld();
    try{var root=w.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();var marker=root.getParent().resolve("private-miner254.sentinel");
     if(!root.equals(root.toRealPath())||!root.getFileName().toString().equals("Stealth254Synthetic")||!root.getParent().getFileName().toString().matches("native-(base|fixed)-[a-z0-9]{1,16}")||!java.nio.file.Files.isRegularFile(marker)||java.nio.file.Files.isSymbolicLink(marker)||!java.nio.file.Files.readAllLines(marker).equals(List.of("MINER254_PRIVATE_RECOVERY",root.toString(),"12001"))||w.getSeed()!=12001||!w.getForcedChunks().isEmpty()||!w.getServer().getPlayerList().getPlayers().isEmpty())throw new IllegalStateException("private isolated world only");
    }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
    var pos=w.getSharedSpawnPos();origin=new BlockPos(pos.getX(),Math.min(155,Math.max(pos.getY()+20,100)),pos.getZ());
    main=join(A,"StealthPrimary",origin.offset(6,0,0));rival=join(B,"StealthRival",origin.offset(9,0,2));phase=0;recoveryArm=Integer.getInteger("private254.startArm",0);if(recoveryArm!=0&&(FIXED||recoveryArm!=1))throw new IllegalArgumentException("only stock blocked-only continuation");if(recoveryArm==1)System.out.println("MINER254_BASE_ARM0_PRIOR_HOLD_NOT_REPEATED");
    return 1;}));
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(main==null||e.phase!=TickEvent.Phase.END)return;
  try{
   drain(main);if(rival!=null)drain(rival);
   if(++age>1700)throw new IllegalStateException("test deadline");
   if(age<35||!w.hasChunkAt(origin))return;
   if(phase==0){beginRecoveryArm();return;}
   recoveryTick();
  }catch(Throwable t){t.printStackTrace();finish(false);}
 }
 private static void finish(boolean pass){
  System.out.println((pass?"STEALTH254_PASS ":"STEALTH254_HOLD ")+"arm="+(FIXED?"fixed":"base")+" checks="+count+" nearestLast="+nearestLast+" nearestHidden="+nearestHidden);
  if(miner!=null)miner.discard();
  for(Actor a:List.of(main,rival)){
   w.getServer().getConnection().getConnections().remove(a.connection);
   w.getServer().getPlayerList().remove(a.player);
   a.wire.finishAndReleaseAll();
  }
  main=null;rival=null;
 }
 private static int recoveryArm, recoveryAge, stableWork, modeClear=-1;
 private static long armStarted,closedAt,modeAt;
 private static boolean crossed,closed,impactSeen;
 private static BlockPos oldWall,oldStand,recoveredWall;
 private static Vec3 beforeMode,actualLastVisible;
 private static BlockPos workAnchor() throws Exception {var f=SilentMiner.class.getDeclaredField("workStand");f.setAccessible(true);return (BlockPos)f.get(miner);}
 private static String goalPhase() throws Exception {var f=SilentMiner.class.getDeclaredField("investigate");f.setAccessible(true);Object g=f.get(miner);var c=g.getClass().getDeclaredField("current");c.setAccessible(true);return String.valueOf(c.get(g));}
 private static Vec3 lastVisibleActual() throws Exception {var f=SilentMiner.class.getDeclaredField("lastVisiblePosition");f.setAccessible(true);return (Vec3)f.get(miner);}
 private static void realRecoveryHall(){makeHall();for(int y=0;y<=4;y++){for(int x=-6;x<14;x++){w.setBlockAndUpdate(origin.offset(x,y,-8),Blocks.STONE.defaultBlockState());w.setBlockAndUpdate(origin.offset(x,y,11),Blocks.STONE.defaultBlockState());}for(int z=-8;z<12;z++){w.setBlockAndUpdate(origin.offset(-6,y,z),Blocks.STONE.defaultBlockState());w.setBlockAndUpdate(origin.offset(13,y,z),Blocks.STONE.defaultBlockState());}}for(int x=-4;x<=12;x+=4)for(int z=-6;z<=10;z+=4)w.setBlockAndUpdate(origin.offset(x,5,z),Blocks.GLOWSTONE.defaultBlockState());for(int y=0;y<=2;y++)w.setBlockAndUpdate(origin.offset(-1,y,0),Blocks.STONE.defaultBlockState());for(int y=0;y<=3;y++)w.setBlockAndUpdate(origin.offset(7,y,0),Blocks.STONE.defaultBlockState());}
 private static void beginRecoveryArm(){if(miner!=null)miner.discard();realRecoveryHall();main.player.setGameMode(GameType.SURVIVAL);main.player.setShiftKeyDown(false);main.player.setSprinting(false);rival.player.setShiftKeyDown(true);rival.player.setSprinting(false);move(main,10,0);move(rival,12,8);miner=miner(0,0);oldWall=origin.offset(-1,1,0);oldStand=origin;recoveryAge=stableWork=0;crossed=closed=impactSeen=false;recoveredWall=null;closedAt=0;armStarted=w.getGameTime();phase=20;System.out.println("MINER254_ARM index="+recoveryArm+" mode="+(recoveryArm==0?"unblocked":recoveryArm==1?"blocked":"invalid-mode")+" exactHome="+oldStand+" oldWall="+oldWall);}
 private static void nextRecoveryArm(){recoveryArm++;if(recoveryArm==3){finish(true);return;}beginRecoveryArm();}
 private static void closeRecoveryPartition(){assertTrue(miner.getBoundingBox().minX>origin.getX()+4.0 && oldStand.distSqr(miner.blockPosition())<=64,"actual miner crossed future barrier and old anchor in legacy radius");for(int z=-8;z<12;z++)for(int y=0;y<=4;y++)w.setBlockAndUpdate(origin.offset(3,y,z),Blocks.STONE.defaultBlockState());closed=true;closedAt=w.getGameTime();System.out.println("MINER254_CONTROLLED_PARTITION at="+closedAt+" miner="+miner.position()+" oldAnchor="+oldStand+" retainedWall="+w.getBlockState(oldWall));}
 private static void recoveryTick() throws Exception {
  recoveryAge++;assertRuntimeState();long now=w.getGameTime();
  if(phase==20){if(miner.workingWall().filter(oldWall::equals).isEmpty()){if(recoveryAge>100)throw new AssertionError("fixture old actual working wall never admitted "+miner.position()+" anchor="+workAnchor());return;}assertTrue(oldStand.equals(workAnchor())&&miner.getTarget()==null,"actual old working wall and real stored work anchor");if(recoveryArm==2){move(main,2,0);main.player.setShiftKeyDown(false);phase=30;armStarted=now;return;}
    var shot=new ItemStack(Items.SNOWBALL);main.player.setItemInHand(InteractionHand.MAIN_HAND,shot);main.player.setYRot(90F);main.player.setXRot(0F);assertTrue(main.player.gameMode.useItem(main.player,w,shot,InteractionHand.MAIN_HAND).consumesAction()&&main.player.getMainHandItem().isEmpty(),"actual ordinary snowball use consumes one");move(main,12,9);phase=21;armStarted=now;return;}
  if(phase==21){long dt=now-armStarted;var c=cue();if(!impactSeen&&c!=null&&c.category()==SoundMemory.Category.IMPACT){assertTrue(Math.abs(c.origin().x-(origin.getX()+8))<1.3&&miner.getTarget()==null,"actual snowball strikes intended stone face, position-only cue");impactSeen=true;System.out.println("MINER254_ACTUAL_IMPACT at="+c.origin()+" emitter="+c.emitter()+" time="+c.time());}if(!impactSeen&&dt>40)throw new AssertionError("no genuine landed projectile cue");if(!crossed&&miner.getBoundingBox().minX>origin.getX()+4.0){assertTrue(impactSeen&&oldStand.equals(workAnchor()),"actual native investigation crossed before fixture barrier");crossed=true;if(recoveryArm==1)closeRecoveryPartition();else closedAt=now;phase=22;System.out.println("MINER254_NATIVE_CROSSED arm="+recoveryArm+" at="+miner.position()+" anchor="+workAnchor());}if(!crossed&&dt>150)throw new AssertionError("native investigation never crossed "+miner.position());return;}
  if(phase==22){long dt=now-closedAt;var live=miner.workingWall();if(dt%20==0)System.out.println("MINER254_SAMPLE arm="+recoveryArm+" t="+dt+" pos="+miner.position()+" oldAnchor="+workAnchor()+" currentWall="+live+" phase="+goalPhase()+" navDone="+miner.getNavigation().isDone()+" target="+miner.getTarget());assertTrueQuiet(miner.getTarget()==null,"sound route never acquires player");if(live.isPresent()){BlockPos q=live.get();boolean match=recoveryArm==0?q.equals(oldWall):!q.equals(oldWall)&&q.getX()>=origin.getX()+3;if(match){if(q.equals(recoveredWall))stableWork++;else{stableWork=1;recoveredWall=q;}}else stableWork=0;}else stableWork=0;
    if(recoveryArm==0 && stableWork>=16&&cue()==null){assertTrue(w.getBlockState(oldWall).is(Blocks.STONE)&&oldWall.equals(recoveredWall)&&miner.position().distanceToSqr(Vec3.atBottomCenterOf(oldStand))<2.0,"unblocked real return and stable original mining");System.out.println("MINER254_UNBLOCKED_PASS t="+dt+" wall="+recoveredWall+" anchor="+workAnchor());nextRecoveryArm();return;}
    if(recoveryArm==1&&FIXED&&stableWork>=16&&cue()==null){assertTrue(closed&&w.getBlockState(oldWall).is(Blocks.STONE)&&w.getBlockState(origin.offset(3,1,0)).is(Blocks.STONE)&&!oldWall.equals(recoveredWall)&&miner.position().x>origin.getX()+4,"fixed recovers real alternate wall without modifying either old wall or barrier");System.out.println("MINER254_BLOCKED_FIXED_PASS t="+dt+" wall="+recoveredWall+" anchor="+workAnchor());nextRecoveryArm();return;}
    if(recoveryArm==1&&!FIXED&&stableWork>=16)throw new AssertionError("base unexpectedly recovered alternate wall; do not claim bug "+recoveredWall);
    if(recoveryArm==1&&!FIXED&&dt>=360){assertTrue(cue()==null&&closed&&oldStand.equals(workAnchor())&&miner.workingWall().isEmpty()&&w.getBlockState(oldWall).is(Blocks.STONE)&&miner.position().x>origin.getX()+4,"base retains unreachable old work stand and no resumed mining after bounded native window");System.out.println("MINER254_BLOCKED_BASE_REPRO t="+dt+" anchor="+workAnchor()+" wall="+miner.workingWall());nextRecoveryArm();return;}
    if(dt>=420)throw new AssertionError("recovery timeout arm="+recoveryArm+" wall="+live+" anchor="+workAnchor());return;}
  if(phase==30){if(miner.getTarget()==main.player){assertTrue(miner.hasLineOfSight(main.player),"native valid survival target acquired without fixture target assignment");move(main,6,0);phase=31;armStarted=now;return;}if(now-armStarted>50)throw new AssertionError("native survival sight admission failed");return;}
  if(phase==31){if(miner.getTarget()==main.player&&!miner.getNavigation().isDone()&&miner.hasLineOfSight(main.player)&&lastVisibleActual()!=null){actualLastVisible=lastVisibleActual();beforeMode=miner.position();main.player.setGameMode(GameType.CREATIVE);modeAt=now;modeClear=-1;phase=32;System.out.println("MINER254_MODE_SWITCH actualActiveNav=true lastSeen="+actualLastVisible+" from="+beforeMode);return;}if(now-armStarted>100)throw new AssertionError("fixture failed to establish active melee path before mode switch");return;}
  if(phase==32){long dt=now-modeAt;if(modeClear<0&&miner.getTarget()==null){modeClear=(int)dt;System.out.println("MINER254_MODE_CLEARED ticks="+modeClear+" phase="+goalPhase()+" cue="+cue());}if(FIXED&&dt>=6&&modeClear<0)throw new AssertionError("fixed invalid target survived 5-tick owner admission poll");if(dt>=35){if(FIXED)assertTrue(modeClear>=0&&modeClear<=6&&miner.getTarget()==null,"invalid actual creative target cleared by local owner, no re-target");else System.out.println("MINER254_MODE_BASE observedClear="+modeClear+" currentTarget="+miner.getTarget()+" no mandatory failure claim");nextRecoveryArm();}return;}
 }
 private static void assertRuntimeState(){if(!miner.isAlive()||!w.getForcedChunks().isEmpty())throw new AssertionError("private living miner/zero force required");}
 private static void assertTrueQuiet(boolean b,String s){if(!b)throw new AssertionError(s);}
}
