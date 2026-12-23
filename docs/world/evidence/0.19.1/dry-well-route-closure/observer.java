package privateqa.wild275;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("riftwild275qa") public final class Wild275Observer {
static final int[][] ROUTE={{5610,79,782},{5609,79,782},{5608,79,782},{5607,79,782},{5606,79,782},{5605,79,782},{5604,79,782},{5603,79,782},{5602,79,782},{5601,79,782},{5600,79,782},{5599,79,782},{5598,79,782},{5597,79,782},{5596,79,782},{5595,79,782},{5594,79,782},{5593,79,782},{5592,79,782},{5591,79,782},{5590,79,782},{5589,79,782},{5588,79,782},{5588,79,783},{5588,79,784},{5588,79,785},{5588,79,786},{5588,79,787},{5588,79,788},{5588,79,789},{5588,79,790},{5588,79,791},{5588,79,792},{5588,79,793},{5588,79,794},{5588,79,795},{5588,79,796},{5588,79,797},{5588,79,798},{5588,78,798},{5588,77,798},{5588,76,798},{5588,75,798},{5588,74,798},{5588,73,798},{5588,74,798},{5588,75,798},{5588,76,798},{5588,77,798},{5588,78,798},{5588,79,798},{5588,79,797},{5588,79,796},{5588,79,795},{5588,79,794},{5588,79,793},{5588,79,792},{5588,79,791},{5588,79,790},{5588,79,789},{5588,79,788},{5588,79,787},{5588,79,786},{5588,79,785},{5588,79,784},{5588,79,783},{5588,79,782},{5589,79,782},{5590,79,782},{5591,79,782},{5592,79,782},{5593,79,782},{5594,79,782},{5595,79,782},{5596,79,782},{5597,79,782},{5598,79,782},{5599,79,782},{5600,79,782},{5601,79,782},{5602,79,782},{5603,79,782},{5604,79,782},{5605,79,782},{5606,79,782},{5607,79,782},{5608,79,782},{5609,79,782},{5610,79,782}};
ServerLevel w;ServerPlayer p;EmbeddedChannel wire;boolean active,returning,preflight,loot;int index,tick,stuck,wait;double worst;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 BlockPos point(int[] a){return new BlockPos(a[0],a[1],a[2]);}
 void start(ServerStartedEvent e){var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.overworld();p=new ServerPlayer(server,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"WellRouteObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.removeAllEffects();BlockPos a=point(ROUTE[0]);p.teleportTo(w,a.getX()+.5,a.getY(),a.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);active=true;out("WELL_NATIVE_ROUTE_START ordinaryIron=true oneInitialPositioning=true noEffectsNoAirSet=true pos="+a);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}

void finish(String reason){out("WELL_NATIVE_ROUTE_END reason="+reason+" loot="+loot+" hp="+p.getHealth()+" pos="+p.blockPosition()+" index="+index+" error="+worst);active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{
tick++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
if(tick<100||!w.isPositionEntityTicking(p.blockPosition()))return;
if(!preflight){preflight=true;out("WELL_NATIVE_STRUCTURE "+w.getChunk(351,50).getAllStarts().entrySet().stream().map(v->v.getValue().isValid()+" "+v.getValue().getBoundingBox()).toList());for(BlockPos at:new BlockPos[]{new BlockPos(5588,78,797),new BlockPos(5588,78,789),new BlockPos(5588,79,788),new BlockPos(5587,79,787),new BlockPos(5588,73,798)})out("WELL_NATIVE_BLOCK "+at+" "+w.getBlockState(at));}
if(!p.isAlive()){finish("death");return;}
if(index>=ROUTE.length){finish("wellRoundTrip");return;}
if(index<0){finish("roundTrip");return;}
BlockPos next=point(ROUTE[index]);Vec3 target=Vec3.atBottomCenterOf(next),delta=target.subtract(p.position());
if(delta.length()<.09){if(next.getX()==5588&&next.getZ()==798)out("WELL_NATIVE_LADDER index="+index+" climb="+p.onClimbable()+" y="+p.getY());index+=returning?-1:1;return;}
if(tick%60==0)out("WELL_NATIVE_STEP index="+index+" position="+p.position()+" target="+next+" hp="+p.getHealth());
Vec3 v=delta.length()>.15?delta.normalize().scale(.15):delta;
if(Math.abs(v.y)>.001 && next.getX()==5588&&next.getZ()==798 && !p.onClimbable()){finish("notOnNativeLadder at "+next);return;}
Vec3 before=p.position();p.move(MoverType.SELF,v);double moved=p.position().distanceTo(before);worst=Math.max(worst,Math.max(0,v.length()-moved));if(moved<.004){if(++stuck>30){finish("actualCollision "+next+" block="+w.getBlockState(next));return;}}else stuck=0;
}catch(Throwable t){t.printStackTrace();finish("exception");}}
}
