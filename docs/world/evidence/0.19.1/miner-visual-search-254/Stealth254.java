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
  e.getDispatcher().register(Commands.literal("stealth254qa").requires(s->s.hasPermission(4)&&Boolean.getBoolean("riftstrata.qa.stealth"))
   .executes(c->{
    w=c.getSource().getServer().overworld();
    if(!w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"))throw new IllegalStateException("private isolated world only");
    var pos=w.getSharedSpawnPos();origin=new BlockPos(pos.getX(),Math.min(155,Math.max(pos.getY()+20,100)),pos.getZ());
    main=join(A,"StealthPrimary",origin.offset(6,0,0));rival=join(B,"StealthRival",origin.offset(9,0,2));
    return 1;}));
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(main==null||e.phase!=TickEvent.Phase.END)return;
  try{
   drain(main);if(rival!=null)drain(rival);
   if(++age>700)throw new IllegalStateException("test deadline");
   if(age<35||!w.hasChunkAt(origin))return;
   if(phase==0){makeHall();miner=miner(0,0);move(main,6,0);move(rival,9,2);started=w.getGameTime();phase=1;return;}
   runTick();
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
}

