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
 long start,oldTick,requested; int phase,index,stalled,warning,spentHint; UUID boss; float lowest=20F;
 public CorruptionSeal35(){if(Boolean.getBoolean("riftstrata.qa.corruptionseal35")){MinecraftForge.EVENT_BUS.addListener(this::command); MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 static void log(String x){System.out.println("CORRUPTIONSEAL35_"+x);}
 static void need(boolean t,String reason){if(!t)throw new IllegalStateException(reason);}
 void command(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("corruptionseal35").requires(c->c.getEntity()==null&&c.hasPermission(4)).executes(c->{
   try{w=c.getSource().getServer().overworld();
    need(phase==0&&w.getSeed()==948123&&w.getForcedChunks().isEmpty()&&w.players().isEmpty()&&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("CorruptionSeal35Synthetic"),"sealed synthetic clone only");
    need(!java.nio.file.Files.exists(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ACTOR+".dat")),"new actor only");
    p=new ServerPlayer(w.getServer(),w,new GameProfile(ACTOR,"CorruptionSeal35"));
    p.moveTo(-313.5,102,-505.5,180,0);
    var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
    w.getServer().getPlayerList().placeNewPlayer(conn,p);w.getServer().getConnection().getConnections().add(conn);
    need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getInventory().isEmpty(),"actual empty Survival");
    for(var row:java.util.Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.item.Items.IRON_HELMET,
      net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.item.Items.IRON_CHESTPLATE,
      net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.item.Items.IRON_LEGGINGS,
      net.minecraft.world.entity.EquipmentSlot.FEET,net.minecraft.world.item.Items.IRON_BOOTS).entrySet())p.setItemSlot(row.getKey(),new net.minecraft.world.item.ItemStack(row.getValue()));
    log("SETUP native safe exterior; ordinary iron armor only, empty hand, no terrain/AI/time changes");
    start=w.getGameTime();phase=1;index=1;
   }catch(Throwable f){end("HOLD setup "+f);}return 1;}));}
 void drain(){
   wire.runPendingTasks();Object o;ClientboundPlayerPositionPacket t=null;
   while((o=wire.readOutbound())!=null)try{
     if(o instanceof ClientboundPlayerPositionPacket x)t=x;
     if(o instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
     if(o instanceof ClientboundSystemChatPacket x&&x.overlay()&&x.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tr){
       if(tr.getKey().startsWith("riftstrata.corruption."))log("HINT "+tr.getKey());
       if(tr.getKey().equals("riftstrata.corruption.warning"))warning++;
       if(tr.getKey().equals("riftstrata.corruption.spent"))spentHint++;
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
 void click(){
   var eye=p.getEyePosition();
   var hit=w.clip(new ClipContext(eye,Vec3.atCenterOf(SEAL),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
   need(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(SEAL)&&eye.distanceToSqr(hit.getLocation())<20.25&&p.getMainHandItem().isEmpty(),"real unobstructed seal ray and empty hand");
   need(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction(),"actual seal block native item-on");
   log("CLICK real="+hit.getDirection()+" spent="+spent()+" game="+w.getGameTime());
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
   if(phase==1&&index==ROUTE.length){
    need(p.blockPosition().equals(pt(ROUTE.length-1))&&!spent()&&roots().isEmpty()&&w.getDifficulty()!=Difficulty.PEACEFUL,"actual naturally unspent chamber and no existing Eater");
    click();need(!spent(),"first authentic warning not already consumed");
    requested=now;phase=3;return;
   }
   if(phase==3){
    need(now-requested<=160&&warning<=1,"original native Eater deadline/warning bounded");
    if(!spent())return;
    var entities=roots();need(warning==1&&entities.size()==1&&now-requested>=100,"single true original Eater and real set spent on scheduler start");
    boss=entities.get(0).getUUID();
    log("NATIVE_SPAWN uuid="+boss+" wait="+(now-requested)+" hp="+entities.get(0).getHealth()+" sealSpent=true");
    click();need(roots().size()==1&&roots().get(0).getUUID().equals(boss),"immediate repeat cannot create a second root");
    phase=2;index=ROUTE.length-2;return;
   }
   if(phase==2&&index<0){
    need(p.blockPosition().equals(pt(0))&&p.onGround()&&warning==1&&spentHint==1&&p.getMainHandItem().isEmpty(),"actual grounded returned through same exterior, one warning/one native spent message");
    end("PASS exterior -> natural seal -> original Eater "+boss+" -> returned same exterior no new item; actor="+p.position()+" minHP="+lowest);return;
   }
   var from=pt(index+(phase==1?-1:1));var next=pt(index);
   need(w.hasChunkAt(next)&&w.getFluidState(next).isEmpty()&&w.getFluidState(next.above()).isEmpty(),"actual dry route "+next);
   if(from.getY()!=next.getY())need(ladder(from)||ladder(next)||ladder(from.below())||ladder(next.below()),"native dry climbable ladder limits vertical movement "+next);
   Vec3 delta=Vec3.atBottomCenterOf(next).subtract(p.position());
   if(delta.length()<.056&&!(phase==2&&index==1&&p.getY()<next.getY())){if(index%12==0)log("CHECK phase="+phase+" index="+index+" player="+p.position()+" hp="+p.getHealth());index+=(phase==1?1:-1);stalled=0;return;}
   double n=delta.length(); Vec3 v=n>1.0e-8?delta.scale(Math.min(1.,.16/n)):Vec3.ZERO;
   if(phase==2&&index==0&&p.getY()<next.getY()+.06&&ladder(from)&&delta.length()>.35)v=new Vec3(0,Math.min(.145,next.getY()+.125-p.getY()),0);Vec3 before=p.position();
   p.move(net.minecraft.world.entity.MoverType.PLAYER,v);
   if(phase==2&&index==0&&p.position().distanceTo(Vec3.atBottomCenterOf(next))<.056)p.move(net.minecraft.world.entity.MoverType.PLAYER,new Vec3(0,-.12,0));
   need(p.position().distanceTo(before)<=.17&&w.noCollision(p,p.getBoundingBox()),"vanilla collision movement without clipping "+next);
   if(p.position().distanceTo(before)<.025)need(++stalled<15,"blocked native route "+next+" observed="+p.position());
   else stalled=0;
  }catch(Throwable f){end("HOLD "+f);}
 }
 void end(String s){phase=-1;log(s);if(p!=null&&wire!=null&&p.connection!=null){
  w.getServer().getConnection().getConnections().remove(p.connection.connection);
  w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;
 }}
}
