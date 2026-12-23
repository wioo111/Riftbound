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






 static final boolean CONTROL=Boolean.getBoolean("riftstrata.sky64.arc.single");
 static final boolean EXPECT=Boolean.getBoolean("riftstrata.sky64.arc.patched")&&!CONTROL;
 static final BlockPos SITE=CONTROL?new BlockPos(-17,77,3):new BlockPos(-98,69,80);
 static final Vec3 HOME=Vec3.atBottomCenterOf(SITE), DIR=new Vec3(1,0,-1).normalize();
 static final UUID P=UUID.fromString("64646403-0000-4000-8000-000000000064");
 static final java.lang.reflect.Field PHASE;
 static {try{PHASE=dev.riftstrata.boss.skywhale.SkyWhale.class.getDeclaredField("PHASE");PHASE.setAccessible(true);}catch(Exception x){throw new RuntimeException(x);}}
 static ServerLevel w; static ServerPlayer p; static dev.riftstrata.boss.skywhale.SkyWhale boss;
 static int tick,stage,since,voidSamples,solidOther,death;static boolean returned;static double maxRange;static Vec3 last;
 static void ck(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static void say(String s){System.out.println("SKYARC_"+s);}
 static int act() throws Exception{return boss.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<Integer>)PHASE.get(null));}
 static int top(int x,int z){var c=w.getChunkSource().getChunkNow(x>>4,z>>4);ck(c!=null,"native FULL natural flight sample");return c.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,x&15,z&15);}
 @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(net.minecraft.commands.Commands.literal("skyarcqa").requires(c->c.hasPermission(4)&&Boolean.getBoolean("riftstrata.qa.skyarc")).executes(c->{
   var dim=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,new net.minecraft.resources.ResourceLocation("riftstrata:far_rift"));
   w=c.getSource().getServer().getLevel(dim);ck(w!=null&&w.getSeed()==735&&w.getForcedChunks().isEmpty(),"seed735 no forced chunks");
   p=join(w,new GameProfile(P,"Sky64Arc"),SITE);
   p.setGameMode(GameType.SURVIVAL);p.teleportTo(w,HOME.x,HOME.y,HOME.z,0,0);
   stage=1;return 1;
  }));
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||stage<=0)return;
  try{
   ck(++tick<1950 && w.getForcedChunks().isEmpty()&&p.isAlive()&&!p.isFallFlying(),"bounded ordinary site, no flight for actor");
   if(stage==1){
    if(tick<50||w.getGameTime()<6499||!p.onGround()||!w.isPositionEntityTicking(SITE))return;
    if(!CONTROL){
     for(int i=4;i<=11;i++)ck(top(-98+i,80-i)<w.getMinBuildHeight(),"actual columns entirely empty below planned flight");
     ck(top(-86,68)==67,"distinct native destination support");
    }
    ck(w.canSeeSky(SITE),"ordinary clear launch");
    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SPYGLASS));p.setXRot(-65);
    var r=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
    ck(r.consumesAction()&&p.getMainHandItem().getCount()==1,"real original spyglass retained");
    p.stopUsingItem();since=tick;stage=2;return;
   }
   if(stage==2){
    var list=w.getEntitiesOfClass(dev.riftstrata.boss.skywhale.SkyWhale.class,p.getBoundingBox().inflate(28),x->x.isAlive());
    if(list.isEmpty()){ck(tick-since<250,"actual native scheduled whale from naturally valid site");return;}
    ck(list.size()==1&&list.get(0).getHealth()==200,"one native full HP whale");
    boss=list.get(0);ck(boss.saveWithoutId(new CompoundTag()).getLong("SkyHome")==SITE.asLong(),"true managed home in this terrain");
    last=boss.position();since=tick;stage=3;say("START "+boss.getUUID()+" "+last);return;
   }
   var now=boss.position();var d=now.subtract(HOME);double proj=d.dot(DIR);
   ck(boss.isAlive()&&boss.getHealth()==200&&now.distanceTo(last)<=.401,"no teleport, health staging, or unusual movement");
   maxRange=Math.max(maxRange,d.horizontalDistance());
   if(!CONTROL && act()==0 && Math.abs(d.x+d.z)<1.25){
    if(proj>5&&proj<15&&top(boss.blockPosition().getX(),boss.blockPosition().getZ())<w.getMinBuildHeight())voidSamples++;
    if(proj>16.2&&top(boss.blockPosition().getX(),boss.blockPosition().getZ())>=67)solidOther++;
   }
   if(solidOther>0&&d.horizontalDistance()<1.2)returned=true;
   if(act()==0){last=now;return;}
   ck(act()==1&&tick-since>=124&&tick-since<=127,"same native CRUISE timing into WIND");
   if(EXPECT)ck(solidOther>0&&voidSamples>=8&&returned,"true live second landfall, intervening empty columns and return before warning");
   else ck(solidOther==0&&maxRange<=10.6,"old ordinary orbit or fallback unchanged");
   say("END PASS expectedBridge="+EXPECT+" actualOtherSamples="+solidOther+" voidSamples="+voidSamples+" returned="+returned+" maxRange="+maxRange+" windStart="+(tick-since));
   stage=-1;
  }catch(Throwable x){stage=-1;say("END HOLD "+x);x.printStackTrace();}
 }
}
