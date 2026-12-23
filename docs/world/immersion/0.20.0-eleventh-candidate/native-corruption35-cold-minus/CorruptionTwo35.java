package privateqa.corrtwo;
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
@Mod("corruptiontwo35qa") public final class CorruptionTwo35 {
 static final int[][] ROUTE12001={{-218,72,262},{-217,72,262},{-217,71,262},{-217,70,262},{-217,69,262},{-217,68,262},{-217,67,262},{-217,66,262},{-217,65,262},{-217,64,262},{-217,63,262},{-217,62,262},{-217,61,262},{-217,60,262},{-217,59,262},{-217,58,262},{-217,57,262},{-217,56,262},{-216,56,262},{-216,56,263},{-216,56,264},{-216,56,265},{-216,56,266},{-216,56,267},{-216,56,268},{-217,56,268},{-217,55,268},{-217,54,268},{-217,53,268},{-217,52,268},{-217,51,268},{-217,50,268},{-217,49,268},{-217,49,267},{-217,49,266},{-217,49,265},{-217,49,264},{-217,49,263},{-217,49,262},{-217,49,261},{-217,49,260},{-217,49,259},{-217,49,258},{-217,49,257},{-216,49,257},{-215,49,257},{-214,49,257},{-213,49,257}}, ROUTEMINUS={{-410,130,-458},{-409,130,-458},{-409,129,-458},{-409,128,-458},{-409,127,-458},{-409,126,-458},{-409,125,-458},{-409,124,-458},{-409,123,-458},{-409,122,-458},{-409,121,-458},{-409,120,-458},{-409,119,-458},{-409,118,-458},{-409,117,-458},{-409,116,-458},{-409,115,-458},{-409,114,-458},{-408,114,-458},{-408,114,-457},{-408,114,-456},{-408,114,-455},{-408,114,-454},{-408,114,-453},{-408,114,-452},{-409,114,-452},{-409,113,-452},{-409,112,-452},{-409,111,-452},{-409,110,-452},{-409,109,-452},{-409,108,-452},{-409,107,-452},{-409,107,-453},{-409,107,-454},{-409,107,-455},{-409,107,-456},{-409,107,-457},{-409,107,-458},{-409,107,-459},{-409,107,-460},{-409,107,-461},{-409,107,-462},{-409,107,-463},{-408,107,-463},{-407,107,-463},{-406,107,-463},{-405,107,-463}};
 int[][] ROUTE; BlockPos SEAL; boolean trigger,initialSpent,lipLift;
 static final UUID ORIGINAL=UUID.fromString("c606a0ec-2a22-4b8c-865e-d13184431a69");
 static final UUID ACTOR=UUID.fromString("35000000-0000-4000-8000-000000000037");
 static final net.minecraft.world.level.block.state.properties.BooleanProperty SPENT=net.minecraft.world.level.block.state.properties.BooleanProperty.create("spent");
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire;
 long start,oldTick,requested; int phase,index,stalled,warning,spentHint; UUID boss; float lowest=20F;
 public CorruptionTwo35(){if(Boolean.getBoolean("riftstrata.qa.corruptiontwo35")){MinecraftForge.EVENT_BUS.addListener(this::command); MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 static void log(String x){System.out.println("CORRUPTIONTWO35_"+x);}
 static void need(boolean t,String reason){if(!t)throw new IllegalStateException(reason);}
 void command(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("corruptiontwo35").requires(c->c.getEntity()==null&&c.hasPermission(4)).executes(c->{
   try{w=c.getSource().getServer().overworld();
    need(phase==0&&w.getSeed()==-50119L&&w.getForcedChunks().isEmpty()&&w.players().isEmpty()&&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("CorruptionTwo35Synthetic"),"sealed synthetic clone only");
    need(java.nio.file.Files.isRegularFile(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ACTOR+".dat")),"original persisted actor required");
    p=new ServerPlayer(w.getServer(),w,new GameProfile(ACTOR,"CorruptionTwo35"));
    trigger=w.getSeed()==-50119L; ROUTE=trigger?ROUTEMINUS:ROUTE12001;SEAL=trigger?new BlockPos(-403,107,-463):new BlockPos(-211,49,257);
    
    var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
    w.getServer().getPlayerList().placeNewPlayer(conn,p);w.getServer().getConnection().getConnections().add(conn);
    need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.position().distanceTo(new Vec3(-409.46,130,-457.5))<.08&&p.getMainHandItem().isEmpty()&&p.getHealth()==20,"same original cold actor; no relocation or equipment changes");
    for(var slot:java.util.List.of(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET))need(!p.getItemBySlot(slot).isEmpty(),"retained native armor");
    log("COLD_LOGIN same="+p.getUUID()+" pos="+p.position()); start=w.getGameTime();phase=4;index=1;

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
 BlockPos pt(int i){var q=ROUTE[i];return new BlockPos(q[0],q[1],q[2]);}
 boolean ladder(BlockPos q){return w.hasChunkAt(q)&&w.getBlockState(q).is(Blocks.LADDER)&&w.getFluidState(q).isEmpty();}
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase<=0||p==null)return;
  try {drain();long now=w.getGameTime();if(now==oldTick)return;oldTick=now;
   need(now-start<3100,"route time cap phase="+phase+" index="+index);
   need(p.isAlive()&&p.level()==w&&p.getHealth()>=10&&p.getActiveEffects().isEmpty()&&w.getForcedChunks().isEmpty(),"safe living actor, no potion effects or tickets");
   lowest=Math.min(lowest,p.getHealth());
   if(!w.isPositionEntityTicking(p.blockPosition()))return;
   p.setDeltaMovement(Vec3.ZERO);
   if(now%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
   var liveRoots=roots();need(liveRoots.size()<=1&&liveRoots.stream().allMatch(r->r.getUUID().equals(ORIGINAL)),"unexpected new live root");
   if(phase==4){
    if(liveRoots.isEmpty()){need(now-start<100,"original boss not actually loaded; HOLD");return;}
    if(!w.hasChunkAt(SEAL)){need(now-start<100,"seal not player-loaded");return;}
    need(spent(),"original spent seal retained");boss=liveRoots.get(0).getUUID();log("COLD_LIVE_ROOT same="+boss+" hp="+liveRoots.get(0).getHealth()+" spent=true");phase=1;return;
   }
   if(phase==1&&index==ROUTE.length){
    need(p.blockPosition().equals(pt(ROUTE.length-1))&&w.getDifficulty()!=Difficulty.PEACEFUL,"genuine natural approach and supported difficulty");
    need(spent()&&p.getMainHandItem().isEmpty(),"original spent seal, empty hand");initialSpent=true;click();need(spent(),"retry unchanged spent");requested=now;phase=3;return;
   }
   if(phase==3){
    need(spent()&&warning==0&&spentHint<=1,"no repeat warning or reactivation");
    if(now-requested<120)return;
    need(spentHint==1&&p.getMainHandItem().isEmpty(),"one genuine spent hint, no new resource");
    log("COLD_RETRY_NO_DUPLICATE original="+boss+" actualStillPresent="+!roots().isEmpty()+" spent=true warning=0 ticks=120");phase=2;index=ROUTE.length-2;return;
   }
   if(phase==2&&index<0){
    var exit=pt(0);boolean exact=p.blockPosition().equals(exit),sky=w.canSeeSky(exit),floor=w.getBlockState(exit.below()).isFaceSturdy(w,exit.below(),net.minecraft.core.Direction.UP);
    need(exact&&sky&&floor&&spent()&&warning==0&&spentHint==1&&p.getMainHandItem().isEmpty(),"same safe original outside stand, authentic state, no extra actions");
    var previous=p.position();p.move(net.minecraft.world.entity.MoverType.PLAYER,new Vec3(0,-.03125,0));
    need(p.onGround()&&previous.distanceTo(p.position())<.001&&w.noCollision(p,p.getBoundingBox()),"real same-tick grounded at exterior");
    end("PASS seed="+w.getSeed()+" native exterior -> original seal -> returned same outdoor stand "+p.position()+" minHP="+lowest+" coldRetry=true originalRootLoaded="+(boss!=null)+" boss="+boss);return;
   }
   var from=pt(index+(phase==1?-1:1));var next=pt(index);
   need(w.hasChunkAt(next)&&w.getFluidState(next).isEmpty()&&w.getFluidState(next.above()).isEmpty(),"actual dry route "+next);
   if(from.getY()!=next.getY())need(ladder(from)||ladder(next)||ladder(from.below())||ladder(next.below()),"native ladder required for vertical movement "+next);
   Vec3 aim=Vec3.atBottomCenterOf(next),horizontal=new Vec3(aim.x-p.getX(),0,aim.z-p.getZ()),delta=aim.subtract(p.position());
   boolean lip=phase==2&&from.getY()==next.getY()&&ladder(from)&&!ladder(next)&&w.getBlockState(next.below()).isFaceSturdy(w,next.below(),net.minecraft.core.Direction.UP);
   if(lip&&horizontal.length()>.045){
    if(!lipLift){
     var q=p.blockPosition();need(p.onClimbable()&&q.getX()==from.getX()&&q.getZ()==from.getZ(),"take finishing lift only from actual ladder "+q);
     double lift=next.getY()+.125-p.getY();need(lift>=.03&&lift<=.2,"small original top ladder lift "+lift);
     p.move(net.minecraft.world.entity.MoverType.PLAYER,new Vec3(0,lift,0));
     need(p.getY()>=next.getY()+.08&&w.noCollision(p,p.getBoundingBox()),"above true supported lip without clipping");
     lipLift=true;return;
    }
    need(p.getY()>=next.getY(),"feet clear lip before lateral step");
    var before=p.position();p.move(net.minecraft.world.entity.MoverType.PLAYER,horizontal.scale(Math.min(1.,.16/horizontal.length())));
    need(p.position().distanceTo(before)>.02&&w.noCollision(p,p.getBoundingBox()),"real lateral platform crossing "+p.position());return;
   }
   if(lip){p.move(net.minecraft.world.entity.MoverType.PLAYER,new Vec3(0,-.16,0));
    need(p.blockPosition().equals(next)&&p.onGround()&&Math.abs(p.getY()-next.getY())<.001,"actual sturdy landing "+p.position());
    log("LIP_LANDED point="+next+" native="+p.position()+" hp="+p.getHealth());index--;stalled=0;lipLift=false;return;
   }
   if(delta.length()<.056){if(index%8==0)log("CHECK phase="+phase+" index="+index+" player="+p.position()+" hp="+p.getHealth());index+=phase==1?1:-1;stalled=0;return;}
   Vec3 v=delta.scale(Math.min(1.,.16/delta.length()));var before=p.position();
   p.move(net.minecraft.world.entity.MoverType.PLAYER,v);
   need(p.position().distanceTo(before)<=.17&&w.noCollision(p,p.getBoundingBox()),"vanilla collision movement without clipping "+next);
   if(p.position().distanceTo(before)<.025)need(++stalled<15,"blocked native route "+next+" observed="+p.position());else stalled=0;
  }catch(Throwable f){end("HOLD "+f);}
 }
 void end(String s){phase=-1;log(s);if(p!=null&&wire!=null&&p.connection!=null){
  w.getServer().getConnection().getConnections().remove(p.connection.connection);
  w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;
 }}
}
