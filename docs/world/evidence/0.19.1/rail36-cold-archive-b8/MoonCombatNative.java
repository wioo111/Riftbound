package privatemoonqa;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.storage.LevelResource;
import java.io.IOException;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ServerboundKeepAlivePacket;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import io.netty.util.ReferenceCountUtil;
import java.util.HashMap;
import java.util.Map;
import io.netty.channel.embedded.EmbeddedChannel;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

@Mod("privatemoonqa")
@Mod.EventBusSubscriber(modid="privatemoonqa")
public final class MoonCombatNative {
    private record LocalClient(ServerPlayer player, EmbeddedChannel channel) {}
    private static final Map<UUID,LocalClient> LOCAL_CLIENTS=new HashMap<>();
    /** Consume actual outbound packets and acknowledge the real teleport packet on the owning server thread. */
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        for(var local:LOCAL_CLIENTS.values()) {
            local.channel().runPendingTasks();
            ClientboundPlayerPositionPacket teleport=null;
            ClientboundKeepAlivePacket keepalive=null;
            Object message;
            while((message=local.channel().readOutbound())!=null) {
                if(message instanceof ClientboundPlayerPositionPacket pos)teleport=pos;
                if(message instanceof ClientboundKeepAlivePacket keep)keepalive=keep;
                ReferenceCountUtil.release(message);
            }
            var connection=local.player().connection;
            if(teleport!=null)connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(teleport.getId()));
            if(keepalive!=null)connection.handleKeepAlive(new ServerboundKeepAlivePacket(keepalive.getId()));
        }
    }
    /** In-process server connection: no socket, client authentication or fake teleport implementation. */
    private static ServerPlayer join(ServerLevel spawn, GameProfile profile, BlockPos physicalStand) {
        var server=spawn.getServer();
        var p=new ServerPlayer(server,spawn,profile);
        p.moveTo(physicalStand.getX()+.5,physicalStand.getY(),physicalStand.getZ()+.5,0,0);
        var wire=new Connection(PacketFlow.SERVERBOUND);
        var ch=new EmbeddedChannel(wire);
        wire.setProtocol(ConnectionProtocol.PLAY);
        ch.runPendingTasks();
        server.getPlayerList().placeNewPlayer(wire,p);
        LOCAL_CLIENTS.put(profile.getId(),new LocalClient(p,ch));
        server.getConnection().getConnections().add(wire); // native packet-listener and player tick scheduling
        return p;
    }







 static ServerLevel w;static ServerPlayer p;static net.minecraft.world.entity.vehicle.Minecart cart;
 static final BlockPos WEST=new BlockPos(2,90,3062), EAST=new BlockPos(22,90,3064), ARCHIVE=new BlockPos(22,99,3063), GAP=new BlockPos(11,90,3063);
 static final UUID CART=UUID.fromString("4dfbaca5-c2e1-4b85-969f-67d8e2a7e0ce");
 static final UUID ACTOR=UUID.fromString("36003600-0000-4000-8000-000000000036");
 static final BlockPos[] PATH={new BlockPos(22,90,3064),new BlockPos(21,90,3064),new BlockPos(20,90,3064),new BlockPos(19,90,3064),new BlockPos(18,90,3064),new BlockPos(17,90,3064),new BlockPos(16,90,3064),new BlockPos(15,90,3064),new BlockPos(14,90,3064),new BlockPos(14,90,3065),new BlockPos(14,90,3066),new BlockPos(14,90,3067),new BlockPos(14,91,3068),new BlockPos(15,92,3068),new BlockPos(16,93,3068),new BlockPos(17,94,3068),new BlockPos(18,95,3068),new BlockPos(19,96,3068),new BlockPos(20,97,3068),new BlockPos(21,98,3068),new BlockPos(22,99,3068),new BlockPos(22,100,3067),new BlockPos(22,99,3066),new BlockPos(22,99,3065),new BlockPos(22,99,3064)};
 static int phase,age,since,i,movements;static boolean fromDisk,eastCross,westCross;
 static void ck(boolean ok,String s){if(!ok)throw new IllegalStateException(s);}
 static void say(String s){System.out.println("RAIL36_"+s);}
 static void go(int s){phase=s;since=age;}
 @SubscribeEvent public static void load(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
   if(e.loadedFromDisk()&&e.getEntity().getUUID().equals(CART)&&e.getEntity() instanceof net.minecraft.world.entity.vehicle.Minecart m){cart=m;fromDisk=true;say("EXACT_NATIVE_CART_LOAD uuid="+CART+" pos="+m.position());}
 }
 @SubscribeEvent public static void cmd(net.minecraftforge.event.RegisterCommandsEvent e){
   e.getDispatcher().register(net.minecraft.commands.Commands.literal("rail36qa").requires(c->c.hasPermission(4)&&Boolean.getBoolean("riftstrata.qa.rail36")).executes(c->{
      w=c.getSource().getServer().overworld();ck(w.getSeed()==12001&&w.getForcedChunks().isEmpty(),"sealed ordinary source world");
      p=join(w,new GameProfile(ACTOR,"Rail36Cold"),WEST);
      p.setGameMode(GameType.SURVIVAL);p.connection.teleport(2.5,90,3062.5,0,0); // controlled initial position only
      go(1);return 1;}));
 }
 static boolean walk(BlockPos b){
   if(!w.hasChunkAt(b))return false;
   var pos=p.position();var c=Vec3.atBottomCenterOf(b);var planar=c.subtract(pos).multiply(1,0,1);
   double y=c.y-pos.y;
   if(planar.lengthSqr()<.012&&Math.abs(y)<.10)return true;
   boolean descend=y<-.05;
   double dy=y>.05?Math.min(.40,y+.02):descend&&planar.lengthSqr()<.014?Math.max(-.28,y):0;
   var next=pos.add(planar.lengthSqr()<.012?Vec3.ZERO:planar.normalize().scale(Math.min(planar.length(),.16))).add(0,dy,0);
   if(!w.noCollision(p,p.getBoundingBox().move(next.subtract(pos)))){
      if(dy<=0)return false;
      next=pos.add(0,dy,0);
      ck(w.noCollision(p,p.getBoundingBox().move(next.subtract(pos))),"natural geometry blocked "+b+" pos "+pos);
   }
   p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(next.x,next.y,next.z,dy==0&&!descend));
   if(p.position().distanceToSqr(pos)>.00002)movements++;
   return false;
 }
 static void click(BlockPos b,Direction side){
   var eye=p.getEyePosition();
   var state=w.getBlockState(b);
   var shape=state.getShape(w,b,net.minecraft.world.phys.shapes.CollisionContext.of(p));
   ck(!shape.isEmpty(),"original click target outline exists "+state);
   net.minecraft.world.phys.BlockHitResult hit=null;
   for(var box:shape.toAabbs()){
      var point=box.getCenter().add(b.getX(),b.getY(),b.getZ());
      var delta=point.subtract(eye);
      if(delta.length()>4.5)continue;
      var actual=w.clip(new net.minecraft.world.level.ClipContext(eye,point.add(delta.normalize().scale(.02)),
           net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
      if(actual.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&actual.getBlockPos().equals(b)){hit=actual;break;}
   }
   ck(hit!=null,"strict outline visible "+b+" state "+state+" eye="+eye+" pos="+p.position());
   say("REAL_OUTLINE_HIT block="+b+" eye="+eye+" actual="+hit.getLocation()+" mounted="+(p.getVehicle()==cart));
   var used=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
   ck(used.consumesAction(),"actual native block interaction "+b);
 }
 static boolean powered(BlockPos b){var st=w.getBlockState(b);return st.is(Blocks.POWERED_RAIL)
   &&st.getValue(net.minecraft.world.level.block.PoweredRailBlock.POWERED);}
 static void nativeRide(){ck(p.canReach(cart,0)&&p.interactOn(cart,InteractionHand.MAIN_HAND).consumesAction()&&p.getVehicle()==cart,"ordinary interaction with same cold cart");}
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent ev){
  if(ev.phase!=TickEvent.Phase.END||phase<=0)return;
  try{
   ck(++age<2100&&p.isAlive()&&p.level()==w&&w.getForcedChunks().isEmpty(),"bounded private same actor no forced loading");
   if(phase==1){
     if(!fromDisk||!w.isPositionEntityTicking(WEST)||!p.onGround()){ck(age<430,"real cold cart and actor local loading");return;}
     ck(w.getEntity(CART)==cart&&cart.getX()<3&&powered(GAP)&&w.getBlockState(GAP.north()).is(Blocks.REDSTONE_TORCH),"original earlier repaired realistic powered rail and torch survive cold");
     ck(p.getInventory().isEmpty(),"actor starts without archive loot");
     nativeRide();click(new BlockPos(2,90,3064),Direction.UP);ck(powered(new BlockPos(2,90,3063)),"native west click energized same launch rail");go(2);return;
   }
   if(phase==2){
     ck(age-since<230,"bounded east ride");
     if(cart.getX()>=16&&p.getVehicle()==cart)eastCross=true;
     if(cart.getX()<22||Math.abs(cart.getDeltaMovement().x)>.012)return;
     ck(eastCross&&p.getVehicle()==cart,"true cold cart passes east cross chunk then stops");
     say("NATIVE_EAST uuid="+cart.getUUID()+" pos="+cart.position());
     p.stopRiding();i=0;go(3);return;
   }
   if(phase==3||phase==4){
     ck(age-since<520,"bounded actual archive stairs / walk phase "+phase+" index "+i+" actual "+p.position());
     if(!walk(PATH[i]))return;
     say("FEET dir="+phase+" index="+i+" pos="+p.position());
     if(phase==3&&++i<PATH.length)return;
     if(phase==4&&--i>=0)return;
     if(phase==3){
        var be=(net.minecraft.world.level.block.entity.BarrelBlockEntity)w.getBlockEntity(ARCHIVE);
        ck(be!=null&&be.saveWithoutMetadata().getString("LootTable").equals("riftstrata:chests/ancient/archive"),"unclaimed actual naturally placed archive barrel");
        click(ARCHIVE,Direction.NORTH);ck(p.containerMenu!=p.inventoryMenu,"real original archive opens native menu");
        int found=-1;for(int ix=0;ix<27;ix++)if(be.getItem(ix).is(Items.COMPASS)){found=ix;break;}
        ck(found>=0,"original guaranteed compass generated on actual menu open");
        p.containerMenu.clicked(found,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,p);
        ck(p.getInventory().countItem(Items.COMPASS)==1&&be.getItem(found).isEmpty(),"one native quick-move and exact item debit");
        p.closeContainer();say("LOOT_ARCHIVE exact=1 vanilla compass from actual unclaimed archive");i=PATH.length-2;go(4);return;
     }
     nativeRide();click(new BlockPos(22,90,3064),Direction.UP);ck(powered(new BlockPos(22,90,3063)),"native east click energized same launch rail");go(5);return;
   }
   if(phase==5){
     ck(age-since<230,"bounded west ride");
     if(cart.getX()<16&&p.getVehicle()==cart)westCross=true;
     if(cart.getX()>3||Math.abs(cart.getDeltaMovement().x)>.012)return;
     ck(westCross&&p.getVehicle()==cart&&p.getInventory().countItem(Items.COMPASS)==1,"same cold cart and native returned compass");
     p.stopRiding();say("NATIVE_WEST uuid="+cart.getUUID()+" pos="+cart.position());say("END PASS actual cold original cart, archive stair 24 out/back, native compass plus occupied rail both directions; movement="+movements);phase=-1;
   }
  }catch(Throwable t){phase=-1;say("END HOLD "+t);t.printStackTrace();}
 }
}
