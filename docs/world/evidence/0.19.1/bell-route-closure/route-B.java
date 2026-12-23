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
static final int[][] ROUTE={{5610,79,782},{5610,79,783},{5610,79,784},{5610,79,785},{5610,79,786},{5610,79,787},{5609,79,787},{5609,79,788},{5609,79,789},{5609,79,790},{5609,79,791},{5609,79,792},{5610,79,792},{5610,79,793},{5610,79,794},{5610,80,794},{5610,81,794},{5610,82,794},{5610,83,794},{5610,84,794},{5610,85,794},{5609,85,794},{5609,85,793},{5609,85,792}};
ServerLevel w;ServerPlayer p;EmbeddedChannel wire;boolean active,returning,preflight,loot;int index,tick,stuck,wait;double worst;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 BlockPos point(int[] a){return new BlockPos(a[0],a[1],a[2]);}
 void start(ServerStartedEvent e){var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.overworld();p=new ServerPlayer(server,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"BellRouteObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.removeAllEffects();BlockPos a=point(ROUTE[0]);p.teleportTo(w,a.getX()+.5,a.getY(),a.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);active=true;out("BELL_NATIVE_ROUTE_START ordinaryIron=true oneInitialPositioning=true noEffectsNoAirSet=true pos="+a);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}

void finish(String reason){out("BELL_NATIVE_ROUTE_END reason="+reason+" loot="+loot+" hp="+p.getHealth()+" pos="+p.blockPosition()+" index="+index+" error="+worst);active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{
tick++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
if(tick<100||!w.isPositionEntityTicking(p.blockPosition()))return;
if(!preflight){preflight=true;out("BELL_NATIVE_STRUCTURE "+w.getChunk(351,50).getAllStarts().entrySet().stream().map(v->v.getValue().isValid()+" "+v.getValue().getBoundingBox()).toList());for(BlockPos at:new BlockPos[]{new BlockPos(5609,79,790),new BlockPos(5609,80,790),new BlockPos(5611,80,790),new BlockPos(5611,79,790),new BlockPos(5608,85,792)})out("BELL_NATIVE_BLOCK "+at+" "+w.getBlockState(at));}
if(!p.isAlive()){finish("death");return;}
if(index==10&&!returning&&wait++<80){if(wait%20==1){var box=p.getBoundingBox().inflate(16);var keep=w.getEntitiesOfClass(Mob.class,box,x->String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(x.getType())).contains("bell_keeper"));out("BELL_NATIVE_KEEPER "+keep.stream().map(x->x.blockPosition()+" sees="+x.hasLineOfSight(p)+" target="+(x.getTarget()==p)).toList()+" bell="+(w.getBlockEntity(new BlockPos(5609,79,793)) instanceof net.minecraft.world.level.block.entity.BellBlockEntity b ? "shaking="+b.shaking+" ticks="+b.ticks : "absent"));}return;}
if(index>=ROUTE.length){BlockPos at=new BlockPos(5608,85,792);var hit=new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at),Direction.EAST,at,false);var result=p.gameMode.useItemOn(p,w,ItemStack.EMPTY,InteractionHand.MAIN_HAND,hit);if(p.containerMenu==p.inventoryMenu){finish("barrelUnavailable "+result);return;}var ids=new ArrayList<String>();for(int k=0;k<p.containerMenu.slots.size()-36;k++){var item=p.containerMenu.slots.get(k).getItem().copy();if(!item.isEmpty()){ids.add(item.toString());p.containerMenu.quickMoveStack(p,k);}}p.closeContainer();loot=!ids.isEmpty();out("BELL_NATIVE_LOOT result="+result+" items="+ids+" actualInventory="+p.getInventory().items.stream().filter(x->!x.isEmpty()).toList());returning=true;index=ROUTE.length-2;return;}
if(index<0){finish("roundTrip");return;}
BlockPos next=point(ROUTE[index]);Vec3 target=Vec3.atBottomCenterOf(next),delta=target.subtract(p.position());
if(delta.length()<.09){if(index>=15&&index<=19)out("BELL_NATIVE_LADDER index="+index+" climb="+p.onClimbable()+" y="+p.getY());index+=returning?-1:1;return;}
if(tick%60==0)out("BELL_NATIVE_STEP index="+index+" position="+p.position()+" target="+next+" hp="+p.getHealth());
Vec3 v=delta.length()>.15?delta.normalize().scale(.15):delta;
if(delta.y>.15&&delta.horizontalDistance()>.1&&index<15){v=new Vec3(0,Math.min(.15,delta.y),0);}else if(delta.y<-.15&&delta.horizontalDistance()>.1&&index<15){v=new Vec3(v.x,0,v.z);}
if(v.y>.001 && index>=15 && index<=19 && !p.onClimbable()){finish("notOnNativeLadder at "+next);return;}
Vec3 before=p.position();p.move(MoverType.SELF,v);double moved=p.position().distanceTo(before);worst=Math.max(worst,Math.max(0,v.length()-moved));if(moved<.004){if(++stuck>30){finish("actualCollision "+next+" block="+w.getBlockState(next));return;}}else stuck=0;
}catch(Throwable t){t.printStackTrace();finish("exception");}}
}
