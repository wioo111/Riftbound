package privateqa.crimson;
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
@Mod("crimsonwest35qa") public final class CrimsonWest35 {
 static final int[][] ROUTE={{-274,64,1315},{-274,64,1316},{-274,63,1316},{-274,62,1316},{-274,61,1316},{-274,60,1316},{-274,59,1316},{-274,58,1316},{-274,57,1316},{-274,56,1316},{-274,55,1316},{-274,54,1316},{-274,53,1316},{-274,52,1316},{-274,51,1316},{-274,50,1316},{-274,49,1316},{-274,48,1316},{-274,47,1316},{-274,47,1317},{-274,47,1318},{-274,47,1319},{-274,47,1320},{-274,47,1321},{-274,47,1322},{-275,47,1322},{-276,47,1322},{-276,47,1323},{-276,47,1324},{-276,47,1325},{-276,47,1326},{-277,47,1326},{-278,47,1326},{-279,47,1326},{-280,47,1326},{-280,47,1325},{-280,47,1324},{-280,47,1323},{-280,47,1322},{-280,46,1322},{-280,45,1322},{-280,44,1322},{-280,43,1322},{-280,42,1322},{-280,41,1322},{-280,40,1322},{-280,39,1322},{-280,38,1322},{-280,37,1322},{-280,36,1322},{-280,35,1322},{-280,34,1322},{-280,33,1322},{-280,32,1322},{-280,31,1322},{-280,30,1322},{-280,29,1322},{-280,28,1322},{-280,27,1322},{-280,26,1322},{-280,25,1322},{-280,24,1322},{-280,23,1322},{-280,22,1322},{-280,21,1322},{-280,20,1322},{-280,19,1322},{-280,18,1322},{-280,17,1322},{-280,16,1322},{-280,15,1322},{-280,14,1322},{-280,13,1322},{-280,12,1322},{-280,11,1322},{-280,10,1322},{-280,9,1322},{-280,8,1322},{-280,7,1322},{-280,6,1322},{-280,5,1322},{-280,4,1322},{-280,3,1322},{-280,2,1322},{-280,1,1322},{-280,0,1322},{-280,-1,1322},{-280,-2,1322},{-280,-3,1322},{-280,-4,1322},{-280,-5,1322},{-280,-6,1322},{-280,-7,1322},{-280,-8,1322},{-280,-9,1322},{-280,-10,1322},{-280,-11,1322},{-280,-12,1322},{-280,-13,1322},{-280,-14,1322},{-280,-15,1322},{-280,-16,1322},{-280,-17,1322},{-280,-18,1322},{-280,-19,1322},{-280,-20,1322},{-280,-21,1322},{-280,-22,1322},{-280,-23,1322},{-280,-24,1322},{-280,-25,1322},{-280,-26,1322},{-280,-27,1322},{-280,-28,1322},{-280,-29,1322},{-280,-30,1322},{-280,-31,1322},{-280,-32,1322},{-280,-33,1322},{-280,-34,1322},{-280,-35,1322},{-280,-36,1322},{-280,-37,1322},{-280,-38,1322},{-280,-39,1322},{-280,-40,1322},{-280,-41,1322},{-280,-41,1323},{-279,-41,1323},{-278,-41,1323},{-277,-41,1323},{-276,-41,1323},{-275,-41,1323},{-274,-41,1323},{-273,-41,1323},{-273,-41,1324},{-273,-41,1325},{-273,-41,1326},{-273,-41,1327}};
 static final UUID ACTOR=UUID.fromString("35000000-0000-4000-8000-000000000035");
 static final net.minecraft.resources.ResourceLocation CRIMSON = new net.minecraft.resources.ResourceLocation("riftstrata","crimson");
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire;
 long start,oldTick; int phase,index,stalled; UUID brain; float lowest=20F;
 public CrimsonWest35(){if(Boolean.getBoolean("riftstrata.qa.crimsonwest35")){MinecraftForge.EVENT_BUS.addListener(this::command); MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 static void log(String x){System.out.println("CRIMSONWEST35_"+x);}
 static void need(boolean t,String reason){if(!t)throw new IllegalStateException(reason);}
 void command(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("crimsonwest35").requires(c->c.getEntity()==null&&c.hasPermission(4)).executes(c->{
   try{w=c.getSource().getServer().overworld();
    need(phase==0&&w.getSeed()==948123&&w.getForcedChunks().isEmpty()&&w.players().isEmpty()&&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("CrimsonWest35Synthetic"),"sealed synthetic clone only");
    need(!java.nio.file.Files.exists(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ACTOR+".dat")),"new actor only");
    p=new ServerPlayer(w.getServer(),w,new GameProfile(ACTOR,"CrimsonWest35"));
    p.moveTo(-273.5,64,1315.5,0,0);
    var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
    w.getServer().getPlayerList().placeNewPlayer(conn,p);w.getServer().getConnection().getConnections().add(conn);
    need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getInventory().isEmpty(),"actual empty Survival");
    var spine=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","bloody_spine"));
    need(spine!=null,"exact registered original spine");
    p.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(spine,2));
    p.getInventory().selected=0;
    for(var row:java.util.Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.item.Items.IRON_HELMET,
      net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.item.Items.IRON_CHESTPLATE,
      net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.item.Items.IRON_LEGGINGS,
      net.minecraft.world.entity.EquipmentSlot.FEET,net.minecraft.world.item.Items.IRON_BOOTS).entrySet())p.setItemSlot(row.getKey(),new net.minecraft.world.item.ItemStack(row.getValue()));
    log("SETUP native safe surface; kit iron and two provided normal spines, no terrain/AI/time changes");
    start=w.getGameTime();phase=1;index=1;
   }catch(Throwable f){end("HOLD setup "+f);}return 1;}));}
 void drain(){
   wire.runPendingTasks();Object o;ClientboundPlayerPositionPacket t=null;
   while((o=wire.readOutbound())!=null)try{if(o instanceof ClientboundPlayerPositionPacket x)t=x;if(o instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));}finally{ReferenceCountUtil.release(o);}
   if(t!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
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
    need(p.blockPosition().equals(pt(ROUTE.length-1))&&w.getBiome(p.blockPosition()).is(CRIMSON)&&!w.canSeeSky(p.blockPosition())&&w.getFluidState(p.blockPosition()).isEmpty(),"actual natural Crimson hall, sheltered dry below y35");
    need(w.getDifficulty()!=Difficulty.PEACEFUL&&w.getEntitiesOfClass(dev.riftstrata.brain.CthulhuBrain.class,p.getBoundingBox().inflate(48),x->x.isAlive()).isEmpty(),"original empty living boss range");
    need(p.getMainHandItem().getCount()==2,"two provided normal spines");
    var r=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
    var alive=w.getEntitiesOfClass(dev.riftstrata.brain.CthulhuBrain.class,p.getBoundingBox().inflate(20),x->x.isAlive());
    log("SPINE use="+r+" after="+p.getMainHandItem().getCount()+" roots="+alive.stream().map(x->x.getUUID()).toList());
    need(r.consumesAction()&&p.getMainHandItem().getCount()==1&&alive.size()==1,"one ordinary real used spine and unique live boss");
    brain=alive.get(0).getUUID();phase=2;index=ROUTE.length-2;return;
   }
   if(phase==2&&index<0){need(p.blockPosition().equals(pt(0))&&p.getMainHandItem().getCount()==1,"actual returned original outside mouth with remaining spine");
    end("PASS same survival actor dry native down / real Spine / same route up; boss="+brain+" minHP="+lowest);return;}
   var from=pt(index+(phase==1?-1:1));var next=pt(index);
   need(w.hasChunkAt(next)&&w.getFluidState(next).isEmpty()&&w.getFluidState(next.above()).isEmpty(),"actual dry route "+next);
   if(from.getY()!=next.getY())need(ladder(from)||ladder(next)||ladder(from.below())||ladder(next.below()),"native dry climbable ladder limits vertical movement "+next);
   Vec3 delta=Vec3.atBottomCenterOf(next).subtract(p.position());
   if(delta.length()<.056){if(index%12==0)log("CHECK phase="+phase+" index="+index+" player="+p.position()+" hp="+p.getHealth());index+=(phase==1?1:-1);stalled=0;return;}
   Vec3 v=delta.scale(Math.min(1.,.16/delta.length()));Vec3 before=p.position();
   p.move(net.minecraft.world.entity.MoverType.PLAYER,v);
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
