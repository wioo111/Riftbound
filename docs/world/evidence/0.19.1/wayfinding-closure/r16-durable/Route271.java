package qa.route271;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import java.util.*;

@Mod("route271qa")
public final class Route271 {
 final BlockPos anchor=new BlockPos(1321,64,-1878);
 final ResourceLocation target=VillageWayfinding.CORRUPTION;
 ServerLevel level;ServerPlayer actor; EmbeddedChannel channel;
 net.minecraft.world.level.block.state.BlockState rung,air,cover; int stage,age;boolean forced;
 record Joined(ServerPlayer player, EmbeddedChannel channel) {}
 Joined join(UUID uuid,String name){
 var server=level.getServer(); var p=new ServerPlayer(server,level,new GameProfile(uuid,name));
 var wire=new Connection(PacketFlow.SERVERBOUND); var ch=new EmbeddedChannel(wire); wire.setProtocol(net.minecraft.network.ConnectionProtocol.PLAY); ch.runPendingTasks();
 server.getPlayerList().placeNewPlayer(wire,p); p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); return new Joined(p,ch);
 }

 public Route271(){MinecraftForge.EVENT_BUS.register(this);}
 static void check(boolean ok,String label){System.out.println("ROUTE271_RECHART "+label+"="+ok);if(!ok)throw new IllegalStateException(label);}
 @SubscribeEvent public void cmd(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("route271qa").requires(q->q.hasPermission(4)).executes(c->{
 level=c.getSource().getServer().overworld();check(level.getSeed()==2029&&level.getForcedChunks().isEmpty(),"true seed with empty tickets");
 forced=level.setChunkForced(anchor.getX()>>4,anchor.getZ()>>4,true);stage=1;return 1;}));}
 void finish(boolean ok,String why){
 if(rung!=null)level.setBlockAndUpdate(anchor.below(),rung);
 if(air!=null)level.setBlockAndUpdate(anchor,air);if(cover!=null)level.setBlockAndUpdate(anchor.above(),cover);
 if(actor!=null){level.getServer().getPlayerList().remove(actor);channel.finishAndReleaseAll();}
 if(forced)level.setChunkForced(anchor.getX()>>4,anchor.getZ()>>4,false);
 stage=-1;System.out.println("ROUTE271_END "+(ok?"PASS":"HOLD")+" forced="+level.getForcedChunks().size()+" "+why);}
 boolean lost(){return dev.riftstrata.world.wayfinding.Wayfinding.isDemolished(level,target,anchor);}
 boolean invalid(){return dev.riftstrata.world.wayfinding.Wayfinding.isInvalidated(level,target,anchor);}
 net.minecraft.world.level.block.state.BlockState obstacle(){return net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();}
 @SubscribeEvent public void tick(TickEvent.ServerTickEvent e){
 if(e.phase!=TickEvent.Phase.END||stage<=0)return;
 try{if(++age>800)throw new IllegalStateException("bounded stage="+stage);
 if(stage==1){
 if(!level.hasChunkAt(anchor)||!level.isPositionEntityTicking(anchor))return;
 if(!dev.riftstrata.world.wayfinding.Wayfinding.resolve(level,anchor,target).status().equals(dev.riftstrata.world.wayfinding.Wayfinding.Status.ENTRANCE))return;
 rung=level.getBlockState(anchor.below());air=level.getBlockState(anchor);cover=level.getBlockState(anchor.above());
 check(rung.is(net.minecraft.world.level.block.Blocks.LADDER)&&air.isAir()&&cover.isAir(),"natural ladder and clear headroom");
 var j=join(UUID.fromString("371a551e-6005-4813-a81d-61d167a6712b"),"Route271Rechart");actor=j.player();channel=j.channel();
 actor.teleportTo(level,anchor.getX()+1.5,anchor.getY()-1,anchor.getZ()+.5,0,0);
 check(!invalid()&&!lost(),"original entrance valid");
 level.setBlockAndUpdate(anchor.above(),obstacle());stage=2;return;}
 if(stage==2){check(invalid()&&!lost(),"ordinary blocked headroom cannot rechart");
 level.setBlockAndUpdate(anchor.above(),cover);
 check(actor.gameMode.destroyBlock(anchor.below()),"native survival ladder break");stage=3;return;}
 if(stage==3){check(invalid()&&lost(),"real ladder demolition persisted");
 level.setBlockAndUpdate(anchor.below(),rung);
 level.setBlockAndUpdate(anchor.above(),obstacle());stage=4;return;}
 if(stage==4){check(invalid(),"still blocked after restoring ladder");
 check(lost(),"transient revisit preserves previous demolition until positive recovery");
 level.setBlockAndUpdate(anchor.above(),cover);stage=5;return;}
 if(stage==5){check(!invalid()&&!lost(),"actual original entrance recovery clears flag");finish(true,"native survival demolition, blocked and restored control");}
 }catch(Exception x){finish(false,x.toString());}
 }
}
