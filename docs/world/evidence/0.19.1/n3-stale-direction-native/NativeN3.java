package privateqa.n3stale;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import dev.riftstrata.world.wayfinding.Wayfinding;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("nativestalen3271")
public final class NativeN3 {
 static final BlockPos NEAR=new BlockPos(137,98,-262), FAR=new BlockPos(128,98,-252), STAND=new BlockPos(138,98,-259);
 static final BlockPos ATTACH=new BlockPos(137,97,-263);
 static final ResourceLocation TARGET=new ResourceLocation("riftstrata","corruption_ravine");
 private ServerLevel w;private ServerPlayer p;private EmbeddedChannel channel;
 private int stage,worldTicks,actorAt,breakEvents;private boolean b;private final List<String> visible=new ArrayList<>();
 public NativeN3(){
  if(Boolean.getBoolean("riftstalen3.native")){
   MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);
   MinecraftForge.EVENT_BUS.addListener(this::onBreak);
  }
 }
 static void out(String s){System.out.println("NATIVE_N3_STALE "+s);}
 static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
 void onBreak(BlockEvent.BreakEvent e){if(e.getLevel()==w)breakEvents++;}
 void start(ServerStartedEvent event){
  var s=event.getServer();
  require(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("N3Stale271Synthetic"),"private only");
  w=s.overworld();require(w.getSeed()==2029&&w.getForcedChunks().isEmpty(),"right native source, every tick no forced tickets");
  b=Boolean.getBoolean("riftstalen3.expectFixed");
  p=new ServerPlayer(s,w,new GameProfile(UUID.fromString("66e0cf94-7d87-4684-a87e-ebc920bb3271"),"NativeStaleN3271"));
  // New private actor only. Production event below receives an ordinary ServerPlayer.
  p.moveTo(STAND.getX()+.5,STAND.getY(),STAND.getZ()+.5,0,-85);
  var c=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);
  channel.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
  p.teleportTo(w,STAND.getX()+.5,STAND.getY(),STAND.getZ()+.5,0,-85);w.getChunkSource().move(p);
  require(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"ordinary Survival");
  var food=ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata","worm_food"));
  require(food!=null&&food!=Items.AIR,"registered actual worm food");
  p.getInventory().setItem(0,new ItemStack(food,2));p.getInventory().selected=0;
  p.setShiftKeyDown(true);stage=1;
  out("JOIN natural near and far directory from real earlier follow; only disclosed fixture player/materials and controlled block edits");
 }
 void drain(){
  channel.runPendingTasks();Object q;
  while((q=channel.readOutbound())!=null)try{
   if(q instanceof ClientboundPlayerPositionPacket pos)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
   else if(q instanceof ClientboundKeepAlivePacket keep)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
   else if(q instanceof ClientboundSystemChatPacket m&&m.overlay())visible.add(Component.Serializer.toJson(m.content()));
   else if(q instanceof ClientboundSetActionBarTextPacket m)visible.add(Component.Serializer.toJson(m.getText()));
  }finally{ReferenceCountUtil.release(q);}
 }
 boolean ready(){
  return w.isPositionEntityTicking(STAND)&&w.isPositionEntityTicking(NEAR)&&w.isPositionEntityTicking(FAR);
 }
 boolean groundedProof(BlockPos v){
  if(!w.getBlockState(v).isAir()||!w.getBlockState(v.above()).isAir())return false;
  for(int i=1;i<=3;i++)if(!w.getBlockState(v.below(i)).is(Blocks.LADDER)||!w.getFluidState(v.below(i)).isEmpty())return false;
  return true;
 }
 String sense(){
  drain();visible.clear();
  require(p.blockPosition().equals(STAND)&&p.pick(p.getBlockReach(),1,false).getType()==HitResult.Type.MISS,
       "same stable position and actual air ray");
  int before=p.getMainHandItem().getCount();p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);drain();
  var clues=visible.stream().filter(m->m.contains("riftstrata.summon_sensing.")).toList();
  require(before==2&&p.getMainHandItem().getCount()==before&&clues.size()==1,"original gesture no consumption and one true actionbar "+clues);
  actorAt=p.tickCount;return clues.get(0);
 }
 void tick(TickEvent.ServerTickEvent event){
  if(event.phase!=TickEvent.Phase.END||stage==0)return;
  try{
   p.doTick();drain();require(++worldTicks<1800&&p.isAlive()&&w.getForcedChunks().isEmpty(),"bounded normal player/no force");
   if(worldTicks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
   if(!ready()||p.tickCount-actorAt<36)return;
   if(stage==1){
    require(groundedProof(NEAR)&&groundedProof(FAR),"both natural ladders real");
    require(NEAR.equals(Wayfinding.resolve(w,STAND,TARGET).position()),"first saved clue is near ladder");
    require(sense().contains("riftstrata.direction_cue.north"),"near actual undamaged baseline");
    w.setBlockAndUpdate(NEAR.above(),Blocks.DIRT.defaultBlockState());stage=2;return;
   }
   if(stage==2){
    var cue=sense();out("TEMPORARY_HEAD cue="+cue);
    require(cue.contains(b?"riftstrata.direction_cue.southwest":"riftstrata.direction_cue.north"),
         "plain A uses stale north / fixed B uses actual southwest");
    require(!Wayfinding.isDemolished(w,TARGET,NEAR),"head blocker never permanent");
    require(p.gameMode.destroyBlock(NEAR.above())&&w.getBlockState(NEAR.above()).isAir(),"native ordinary player removes temporary dirt");
    stage=3;return;
   }
   if(stage==3){
    if(!NEAR.equals(Wayfinding.resolve(w,STAND,TARGET).position()))return;
    require(sense().contains("riftstrata.direction_cue.north"),"restored old entrance reports actual north again");
    var ladder=w.getBlockState(NEAR.below());
    require(ladder.is(Blocks.LADDER)&&NEAR.below().relative(ladder.getValue(LadderBlock.FACING).getOpposite()).equals(ATTACH)
         && w.getBlockState(ATTACH).is(Blocks.TUFF),"registered exact real mounting support exists");
    w.removeBlock(ATTACH,false);actorAt=p.tickCount;stage=4;return;
   }
   require(w.getBlockState(ATTACH).isAir()&&w.getBlockState(NEAR.below()).isAir()&&breakEvents==1
        &&groundedProof(FAR),"native neighbor update removed rung with no player break (only prior dirt placement-control broken)");
   var before=Wayfinding.resolve(w,STAND,TARGET);
   require(NEAR.equals(before.position()),"stale directory untouched by entityless support mutation before use");
   var outcome=sense();out("SUPPORT_UPDATE actionbar="+outcome+" playerBreakEvents="+breakEvents);
   require(outcome.contains(b?"riftstrata.direction_cue.southwest":"riftstrata.direction_cue.north"),
        "actual A gives stale north; B suppresses it in favor of still-accessible known real southwest");
   require(Wayfinding.resolve(w,STAND,TARGET).position().equals(b?FAR:NEAR),"directory after actual gesture");
   out(b?"B_PASS":"A_REPRODUCED");stop();
  }catch(Throwable t){out("HOLD "+t);t.printStackTrace();stop();}
 }
 void stop(){
  stage=0;if(p!=null){w.getServer().getPlayerList().remove(p);p=null;}
  if(channel!=null){channel.finishAndReleaseAll();channel=null;}out("STOP_NOW");
 }
}
