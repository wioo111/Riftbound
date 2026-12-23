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
static final int[][] ROUTE={{13083,-12,23543},{13082,-12,23543},{13081,-12,23543},{13080,-12,23543},{13079,-12,23543},{13078,-12,23543},{13077,-12,23543},{13077,-12,23544},{13077,-12,23545},{13077,-12,23546},{13077,-12,23547},{13076,-12,23547},{13075,-12,23547},{13074,-12,23547},{13073,-12,23547},{13073,-12,23548}};
ServerLevel w;ServerPlayer p;EmbeddedChannel wire;boolean active,returning,preflight,loot;int index,tick,stuck,wait;double worst; int mineIndex=0,minePhase=0,mineWait=0,seq=0; static final int[][] TIPS={{13081,-12,23543},{13080,-9,23543},{13080,-10,23543},{13080,-11,23543},{13080,-12,23543}};
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 BlockPos point(int[] a){return new BlockPos(a[0],a[1],a[2]);}
 void start(ServerStartedEvent e){var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.overworld();p=new ServerPlayer(server,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"MineRouteObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.removeAllEffects();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));BlockPos a=point(ROUTE[0]);p.teleportTo(w,a.getX()+.5,a.getY(),a.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);active=true;out("MINE_NATIVE_ROUTE_START ordinaryIron=true oneInitialPositioning=true noEffectsNoAirSet=true pos="+a);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}

void finish(String reason){out("MINE_NATIVE_ROUTE_END reason="+reason+" loot="+loot+" hp="+p.getHealth()+" pos="+p.blockPosition()+" index="+index+" error="+worst);active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{
tick++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
if(tick<100||!w.isPositionEntityTicking(p.blockPosition()))return;
if(!preflight){preflight=true;out("MINE_NATIVE_STRUCTURE "+w.getChunk(816,1472).getAllStarts().entrySet().stream().map(v->v.getValue().isValid()+" "+v.getValue().getBoundingBox()).toList());for(BlockPos at:new BlockPos[]{new BlockPos(13079,-12,23543),new BlockPos(13079,-11,23543),new BlockPos(13080,-12,23543),new BlockPos(13081,-12,23543),new BlockPos(13079,-12,23544),new BlockPos(13079,-11,23544),new BlockPos(13079,-10,23544),new BlockPos(13079,-9,23544),new BlockPos(13073,-12,23549)})out("MINE_NATIVE_BLOCK "+at+" "+w.getBlockState(at));}
if(!p.isAlive()){finish("death");return;}
if(index==2&&!returning && mineIndex<TIPS.length){
BlockPos cut=point(TIPS[mineIndex]);var state=w.getBlockState(cut);
if(minePhase==0){
 if(state.isAir()){out("MINE_NATIVE_TIP_ALREADY_CLEAR "+cut);mineIndex++;return;}
 if(!state.is(Blocks.POINTED_DRIPSTONE)||!state.getFluidState().isEmpty()||p.getEyePosition().distanceTo(Vec3.atCenterOf(cut))>4.5){finish("unsafe mining "+cut+" "+state);return;}
 float speed=state.getDestroyProgress(p,w,cut);
 if(speed<=0||speed>=1){finish("unexpected mining progress "+speed);return;}
 p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,cut,Direction.EAST,seq++));
 mineWait=(int)Math.ceil(1f/speed)+2;minePhase=1;out("MINE_NATIVE_START_DIG "+cut+" requiredTicks="+mineWait+" pick="+p.getMainHandItem().getDamageValue());return;
}
if(minePhase==1){if(mineWait-->0)return;
 if(!w.getBlockState(cut).isAir())p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,cut,Direction.EAST,seq++));
 minePhase=2;mineWait=30;return;
}
if(w.getBlockState(cut).isAir()){
 out("MINE_NATIVE_DIG_COMPLETE "+cut+" realToolDamage="+p.getMainHandItem().getDamageValue()+" nearbyDrops="+w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(5)).stream().map(x->x.getItem().toString()).toList());
 mineIndex++;minePhase=0;return;
}
if(mineWait-->0)return;finish("nativeDigFailed "+cut);return;
}
if(index>=ROUTE.length){BlockPos at=new BlockPos(13073,-12,23549);var hit=new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at),Direction.EAST,at,false);var block=w.getBlockEntity(at);String table=block==null?"":block.saveWithoutMetadata().getString("LootTable");out("MINE_NATIVE_UNOPENED_TABLE "+table);var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);if(p.containerMenu==p.inventoryMenu){finish("barrelUnavailable "+result);return;}var ids=new ArrayList<String>();for(int k=0;k<p.containerMenu.slots.size()-36;k++){var item=p.containerMenu.slots.get(k).getItem().copy();if(!item.isEmpty()){ids.add(item.toString());p.containerMenu.quickMoveStack(p,k);}}p.closeContainer();loot=!ids.isEmpty();out("MINE_NATIVE_LOOT result="+result+" items="+ids+" actualInventory="+p.getInventory().items.stream().filter(x->!x.isEmpty()).toList());returning=true;index=ROUTE.length-2;return;}
if(index<0){finish("roundTrip");return;}
BlockPos next=point(ROUTE[index]);Vec3 target=Vec3.atBottomCenterOf(next),delta=target.subtract(p.position());
if(delta.length()<.09){index+=returning?-1:1;return;}
if(tick%60==0)out("MINE_NATIVE_STEP index="+index+" position="+p.position()+" target="+next+" hp="+p.getHealth());
Vec3 v=delta.length()>.15?delta.normalize().scale(.15):delta;
Vec3 before=p.position();p.move(MoverType.SELF,v);double moved=p.position().distanceTo(before);worst=Math.max(worst,Math.max(0,v.length()-moved));if(moved<.004){if(++stuck>30){finish("actualCollision "+next+" block="+w.getBlockState(next));return;}}else stuck=0;
}catch(Throwable t){t.printStackTrace();finish("exception");}}
}
