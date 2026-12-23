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
 final List<BlockPos> path=List.of(new BlockPos(349,64,-535),new BlockPos(349,64,-536),new BlockPos(349,63,-536),new BlockPos(349,62,-536),new BlockPos(349,61,-536),new BlockPos(350,61,-536),new BlockPos(351,61,-536),new BlockPos(352,61,-536),new BlockPos(353,61,-536),new BlockPos(353,60,-536),new BlockPos(353,59,-536),new BlockPos(353,58,-536),new BlockPos(353,57,-536),new BlockPos(353,56,-536),new BlockPos(353,55,-536),new BlockPos(353,54,-536),new BlockPos(353,53,-536),new BlockPos(353,52,-536),new BlockPos(353,51,-536),new BlockPos(352,51,-536),new BlockPos(351,51,-536),new BlockPos(350,51,-536),new BlockPos(350,52,-536),new BlockPos(350,53,-536),new BlockPos(350,54,-536),new BlockPos(350,55,-536),new BlockPos(350,55,-535));
 final Set<net.minecraft.world.level.ChunkPos> tickets=new HashSet<>();
 ServerLevel level;ServerPlayer actor; EmbeddedChannel channel; int stage,index,age,stuck,water,spent,minAir=300;
 record Joined(ServerPlayer player, EmbeddedChannel channel) {}
 Joined join(UUID uuid,String name){
 var server=level.getServer(); var p=new ServerPlayer(server,level,new GameProfile(uuid,name));
 var wire=new Connection(PacketFlow.SERVERBOUND); var ch=new EmbeddedChannel(wire); wire.setProtocol(net.minecraft.network.ConnectionProtocol.PLAY); ch.runPendingTasks();
 server.getPlayerList().placeNewPlayer(wire,p); p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); return new Joined(p,ch);
 }

 public Route271(){MinecraftForge.EVENT_BUS.register(this);}
 static void need(boolean b,String why){if(!b)throw new IllegalStateException(why);}
 @SubscribeEvent public void commands(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("route271qa").requires(q->q.hasPermission(4)).executes(c->{
 level=c.getSource().getServer().overworld();need(level.getSeed()==12001L&&level.getForcedChunks().isEmpty(),"seed and fresh tickets");
 for(var p:path){var cp=new net.minecraft.world.level.ChunkPos(p);if(tickets.add(cp))need(level.setChunkForced(cp.x,cp.z,true),"new bounded ticket");}stage=1;return 1;}));}
 void close(boolean pass,String why){for(var c:tickets)level.setChunkForced(c.x,c.z,false);
 if(actor!=null){level.getServer().getPlayerList().remove(actor);channel.finishAndReleaseAll();}
 stage=-1;System.out.println("ROUTE271_END "+(pass?"PASS":"HOLD")+" forced="+level.getForcedChunks().size()+" "+why);}
 @SubscribeEvent public void tick(TickEvent.ServerTickEvent e){
 if(e.phase!=TickEvent.Phase.END||stage<=0)return;
 try{need(++age<1800,"bounded "+stage+"/"+index);
 if(actor!=null) actor.doTick(); var buoy=path.get(0);var bell=path.get(path.size()-1);
 if(stage==1){
 if(path.stream().anyMatch(p->!level.hasChunkAt(p)))return;
 need(level.getBlockState(buoy.below()).is(net.minecraft.world.level.block.Blocks.STRIPPED_SPRUCE_LOG)&&level.getBlockState(bell.below()).is(net.minecraft.world.level.block.Blocks.SMOOTH_STONE)&&level.getBlockState(bell).isAir()&&level.getBlockState(bell.above()).isAir(),"native buoy and dry bell");
 var joined=join(UUID.fromString("34ee3ef1-d882-4f7f-b5a3-877a5ff71138"),"Route271Swimmer");actor=joined.player();channel=joined.channel();actor.teleportTo(level,buoy.getX()+.5,buoy.getY(),buoy.getZ()+.5,0,0);stage=2;index=1;return;}
 if(stage==3){need(actor.distanceToSqr(Vec3.atBottomCenterOf(bell))<1.5,"dry bell actor");if(actor.getAirSupply()<=spent)return;
 System.out.println("ROUTE271_BELL air="+spent+"->"+actor.getAirSupply()+" underwaterTicks="+water+" location="+actor.position());
 stage=4;index=path.size()-2;return;}
 if(stage==2&&index==path.size()){need(water>0&&minAir<300,"underwater and air consumed water="+water+" min="+minAir+" arrival="+actor.getAirSupply());spent=minAir;stage=3;return;}
 if(stage==4&&index<0){close(true,"collision-based submerged forward and return to native buoy, no relocation after initial setup");return;}
 if(actor.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)){water++;minAir=Math.min(minAir,actor.getAirSupply());}
 var from=actor.position();var to=Vec3.atBottomCenterOf(path.get(index)).add(0,.06,0);var delta=to.subtract(from);
 if(delta.lengthSqr()<.09){index+=stage==2?1:-1;stuck=0;return;}
 actor.setSprinting(true);actor.setSwimming(actor.isInWater());actor.setDeltaMovement(Vec3.ZERO);actor.move(MoverType.SELF,delta.normalize().scale(Math.min(.20,delta.length())));
 if(actor.position().distanceToSqr(from)<.0001)need(++stuck<35,"native collision "+from+" toward "+to);else stuck=0;
 }catch(Exception x){close(false,x.toString());}
 }
}
