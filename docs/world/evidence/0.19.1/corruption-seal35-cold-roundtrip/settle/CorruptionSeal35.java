package privateqa.corruption;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("corruptionseal35qa") public final class CorruptionSeal35 {
 static final int[][] ROUTE={{-314,102,-506},{-313,102,-506},{-313,101,-506},{-313,100,-506},{-313,99,-506},{-313,98,-506},{-313,97,-506},{-313,96,-506},{-313,95,-506},{-313,94,-506},{-313,93,-506},{-313,92,-506},{-313,91,-506},{-313,90,-506},{-313,89,-506},{-313,88,-506},{-313,87,-506},{-313,86,-506},{-312,86,-506},{-312,86,-505},{-312,86,-504},{-312,86,-503},{-312,86,-502},{-312,86,-501},{-312,86,-500},{-313,86,-500},{-313,85,-500},{-313,84,-500},{-313,83,-500},{-313,82,-500},{-313,81,-500},{-313,80,-500},{-313,79,-500},{-312,79,-500},{-311,79,-500},{-310,79,-500},{-309,79,-500},{-308,79,-500},{-307,79,-500},{-307,79,-501},{-307,79,-502},{-307,79,-503},{-307,79,-504},{-307,79,-505},{-307,79,-506},{-307,79,-507},{-307,79,-508},{-307,79,-509}};
 static final UUID ACTOR=UUID.fromString("35000000-0000-4000-8000-000000000036");
 static final BlockPos SEAL=new BlockPos(-307,79,-511);
 static final net.minecraft.world.level.block.state.properties.BooleanProperty SPENT=net.minecraft.world.level.block.state.properties.BooleanProperty.create("spent");
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire;
 long start,oldTick; int phase,index,stalled,newRoots,sealCues;
 final UUID expected=UUID.fromString("86011d50-02c3-4fd4-9c57-ec0aa1703563"); boolean lipLift; UUID boss; float lowest=20F;
 public CorruptionSeal35(){if(Boolean.getBoolean("riftstrata.qa.corruptionseal35")){MinecraftForge.EVENT_BUS.addListener(this::command); MinecraftForge.EVENT_BUS.addListener(this::tick);MinecraftForge.EVENT_BUS.addListener(this::joined);}}
 static void log(String x){System.out.println("CORRUPTIONSEAL35_"+x);}
 static void need(boolean t,String reason){if(!t)throw new IllegalStateException(reason);}
 void command(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("corruptionseal35").requires(c->c.getEntity()==null&&c.hasPermission(4)).executes(c->{
   try{w=c.getSource().getServer().overworld();
    need(phase==0&&w.getSeed()==948123&&w.getForcedChunks().isEmpty()&&w.players().isEmpty()&&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("CorruptionSeal35Synthetic"),"sealed synthetic clone only");
    need(java.nio.file.Files.exists(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ACTOR+".dat")),"same certified cold QA actor");
    p=new ServerPlayer(w.getServer(),w,new GameProfile(ACTOR,"CorruptionSeal35"));
    var net=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(net);net.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
    w.getServer().getPlayerList().placeNewPlayer(net,p);w.getServer().getConnection().getConnections().add(net);
    need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.position().distanceTo(new Vec3(-313.46000000000015,102.0,-505.5))<.003&&p.getHealth()==20&&p.getMainHandItem().isEmpty(),"same unmodified cold mid-route native position/health/empty hand");
    start=w.getGameTime();phase=3;index=24;boss=expected;log("COLD_JOIN saved same UUID="+ACTOR+" pos="+p.position()+", no relocation, no item use");
   }catch(Throwable f){end("HOLD setup "+f);}return 1;}));}
 void drain(){
   wire.runPendingTasks();Object o;ClientboundPlayerPositionPacket t=null;
   while((o=wire.readOutbound())!=null)try{
     if(o instanceof ClientboundPlayerPositionPacket x)t=x;
     if(o instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
     if(o instanceof ClientboundSystemChatPacket x&&x.overlay()&&x.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tr){
       if(tr.getKey().startsWith("riftstrata.corruption."))log("HINT "+tr.getKey());
       if(tr.getKey().startsWith("riftstrata.corruption."))sealCues++;
     }
   }finally{ReferenceCountUtil.release(o);}
   if(t!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
 }
 java.util.List<dev.riftstrata.Eater> roots(){
   return w.getEntitiesOfClass(dev.riftstrata.Eater.class,p.getBoundingBox().inflate(48),m->m.isAlive()&&m.getType()==dev.riftstrata.Riftstrata.EATER.get());
 }
 boolean spent(){
   var s=w.getBlockState(SEAL);
   need(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(s.getBlock()).toString().equals("riftstrata:corruption_seal")&&s.hasProperty(SPENT),"canonical native seal block with real property");
   return s.getValue(SPENT);
 }
 static BlockPos pt(int i){var q=ROUTE[i];return new BlockPos(q[0],q[1],q[2]);}
 boolean ladder(BlockPos q){return w.hasChunkAt(q)&&w.getBlockState(q).is(Blocks.LADDER)&&w.getFluidState(q).isEmpty();}
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase<=0||p==null)return;
  try {drain();long now=w.getGameTime();if(now==oldTick)return;oldTick=now;
   need(now-start<3100,"route time cap phase="+phase+" index="+index);
   need(p.isAlive()&&p.level()==w&&p.getHealth()>=10&&p.getActiveEffects().isEmpty()&&w.getForcedChunks().isEmpty(),"safe living actor, no potion effects or tickets");
   lowest=Math.min(lowest,p.getHealth());
   if(!w.isPositionEntityTicking(p.blockPosition()))return;
   p.setDeltaMovement(Vec3.ZERO);p.doTick();
   if(now%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
   if(phase==3){
    if(!w.isPositionEntityTicking(SEAL))return;
    var seen=roots();if(seen.isEmpty()&&now-start<220)return;
    need(spent()&&seen.size()==1&&seen.get(0).getUUID().equals(expected)&&seen.get(0).getHealth()==12&&newRoots==0&&sealCues==0,
         "cold original spent and actual same unique saved root, no summon replay; roots="+seen.stream().map(q->q.getUUID()+":"+q.getHealth()).toList());
    phase=2;log("COLD_ORIGINAL spent=true root="+expected+" hp="+seen.get(0).getHealth()+" actual no replay");return;
   }
   var exit=pt(0); var q=p.blockPosition();
   boolean exact=q.equals(exit), sky=w.canSeeSky(exit), groundedBefore=p.onGround();
   boolean floor=w.getBlockState(exit.below()).isFaceSturdy(w,exit.below(),net.minecraft.core.Direction.UP);
   boolean body=w.getBlockState(exit).isAir()&&w.getBlockState(exit.above()).isAir()
      &&w.getFluidState(exit).isEmpty()&&w.getFluidState(exit.above()).isEmpty();
   boolean sealBefore=spent(), empty=p.getMainHandItem().isEmpty();
   var found=roots();
   boolean rootSame=found.size()==1&&found.get(0).getUUID().equals(expected)&&found.get(0).getHealth()==12;
   log("EXIT_BEFORE actualBlock="+q+" exact="+exact+" grounded="+groundedBefore+" sky="+sky+" floor="+floor+" dryBody="+body+" sealSpent="+sealBefore+" sameLiveRoot="+rootSame+" newRoots="+newRoots+" sealCues="+sealCues+" empty="+empty);
   need(exact&&sky&&floor&&body&&sealBefore&&rootSame&&newRoots==0&&sealCues==0&&empty,"all independent exit predicates other than ground confirmed");
   Vec3 prev=p.position();
   p.move(net.minecraft.world.entity.MoverType.PLAYER,new Vec3(0,-.03125,0));
   log("EXIT_SETTLED actual="+p.position()+" grounded="+p.onGround()+" hp="+p.getHealth()+" noOverlap="+w.noCollision(p,p.getBoundingBox())+" root="+expected+" spent="+spent());
   need(p.onGround()&&p.blockPosition().equals(exit)&&p.position().distanceTo(prev)<.00001&&w.noCollision(p,p.getBoundingBox())&&p.getHealth()==20,
     "native collision settled unchanged known safe exit position; no jiggle, injection, or stepping away needed");
   end("PASS original outdoor natural platform, genuinely grounded at "+p.position()+" hp="+p.getHealth()+" original active Eater="+expected+" spent=true and zero repeat");
  }catch(Throwable f){end("HOLD "+f);}
 }
 void joined(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
  if(e.getLevel()==w&&e.getEntity().getType()==dev.riftstrata.Riftstrata.EATER.get()&&!e.loadedFromDisk()){
   newRoots++;log("UNEXPECTED_NEW_EATER "+e.getEntity().getUUID());
  }
 }
 void end(String s){phase=-1;log(s);if(p!=null&&wire!=null&&p.connection!=null){
  w.getServer().getConnection().getConnections().remove(p.connection.connection);
  w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;
 }}
}
