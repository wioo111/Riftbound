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

@Mod("riftwild275qa")
public final class Wild275Observer {
 static final int[][] ROUTE={{5610,79,782},{5609,79,782},{5608,79,782},{5607,79,782},{5606,79,782},{5605,79,782},{5604,79,782},{5603,79,782},{5602,79,782},{5601,79,782},{5600,79,782},{5599,79,782},{5598,79,782},{5597,79,782},{5596,79,782},{5595,79,782},{5594,79,782},{5593,79,782},{5592,79,782},{5592,79,783},{5592,79,784},{5592,79,785},{5592,79,786},{5592,79,787},{5592,79,788},{5592,79,789},{5592,78,790},{5592,77,791},{5592,76,792},{5592,75,793},{5592,74,794},{5592,73,795},{5593,73,795},{5594,73,795},{5595,73,795},{5595,73,796},{5595,73,795},{5594,73,795},{5593,73,795},{5592,73,795},{5592,74,794},{5592,75,793},{5592,76,792},{5592,77,791},{5592,78,790},{5592,79,789},{5592,79,788},{5592,79,787},{5592,79,786},{5592,79,785},{5592,79,784},{5592,79,783},{5592,79,782},{5591,79,782},{5590,79,782},{5589,79,782},{5588,79,782},{5587,79,782},{5586,79,782},{5585,79,782},{5584,79,782},{5583,79,782},{5582,79,782},{5582,79,783},{5582,79,784},{5582,79,785},{5582,79,786},{5582,79,787},{5582,79,788},{5582,79,789},{5582,79,788},{5582,79,787},{5582,79,786},{5582,79,785},{5582,79,784},{5582,79,783},{5582,79,782},{5583,79,782},{5584,79,782},{5585,79,782},{5586,79,782},{5587,79,782},{5588,79,782},{5589,79,782},{5590,79,782},{5591,79,782},{5592,79,782},{5593,79,782},{5594,79,782},{5595,79,782},{5596,79,782},{5597,79,782},{5598,79,782},{5599,79,782},{5600,79,782},{5601,79,782},{5602,79,782},{5603,79,782},{5604,79,782},{5605,79,782},{5606,79,782},{5607,79,782},{5608,79,782},{5609,79,782},{5610,79,782}};
 static final int[] LOOT_AT={35,69};
 static final BlockPos[] BARRELS={new BlockPos(5595,73,797),new BlockPos(5584,80,791)};
 static final String[] LOOT_NAMES={"mine","wagon"};
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;boolean active,preflight;int tick,index,looted,stuck;double walked;int stairPoints;float startHp;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 BlockPos point(int[] a){return new BlockPos(a[0],a[1],a[2]);}
 void start(ServerStartedEvent e){
  var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");
  w=server.overworld();p=new ServerPlayer(server,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"MineWagonObserver"));
  Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);
  p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.removeAllEffects();p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));p.getInventory().add(new ItemStack(Items.BREAD,16));
  BlockPos a=point(ROUTE[0]);p.teleportTo(w,a.getX()+.5,a.getY(),a.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);startHp=p.getHealth();active=true;
  out("MINE_WAGON_NATIVE_START ordinaryIron=true oneInitialPositioning=true noEffectsNoAirSet=true pos="+a+" routeLength="+ROUTE.length);
 }
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 void finish(String reason){out("MINE_WAGON_NATIVE_END reason="+reason+" rewards="+looted+" hp="+p.getHealth()+" startHP="+startHp+" pos="+p.blockPosition()+" index="+index+" walked="+walked+" stairPoints="+stairPoints);active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
 void inspectNative(){
  out("MINE_WAGON_NATIVE_STRUCTURE "+w.getChunk(351,50).getAllStarts().entrySet().stream().map(v->v.getValue().isValid()+" "+v.getValue().getBoundingBox()).toList());
  for(int z=788;z<=794;z++){
    int y=switch(z){case 788,789->78;case 790->77;case 791->76;case 792->75;case 793->74;default->73;};
    BlockPos q=new BlockPos(5592,y,z);out("MINE_NATIVE_TREAD "+q+" "+w.getBlockState(q)+" clearance="+w.getBlockState(q.above())+"/"+w.getBlockState(q.above(2)));
  }
  for(BlockPos wheel:new BlockPos[]{new BlockPos(5583,79,789),new BlockPos(5586,79,789),new BlockPos(5583,79,793),new BlockPos(5586,79,793),new BlockPos(5584,79,791)}){
    int contiguous=0,holes=0;boolean gap=false;List<String> cells=new ArrayList<>();
    for(int y=78;y>=72;y--){BlockPos q=new BlockPos(wheel.getX(),y,wheel.getZ());var st=w.getBlockState(q);boolean solid=st.isFaceSturdy(w,q,Direction.UP);cells.add(y+":"+st.getBlock()+":"+solid);if(!solid){holes++;gap=true;}else if(!gap)contiguous++;}
    out("WAGON_NATIVE_SUPPORT wheelOrBed="+wheel+" block="+w.getBlockState(wheel)+" contiguousGroundBelow="+contiguous+" holesAboveNativeBase="+holes+" cells="+cells);
  }
  for(int i=0;i<BARRELS.length;i++){
   var b=w.getBlockEntity(BARRELS[i]);out("MINE_WAGON_NATIVE_UNOPENED "+LOOT_NAMES[i]+" pos="+BARRELS[i]+" loot="+(b==null?"":b.saveWithoutMetadata().getString("LootTable")));
  }
 }
 boolean take(int i){
  BlockPos at=BARRELS[i];var be=w.getBlockEntity(at);String table=be==null?"":be.saveWithoutMetadata().getString("LootTable");
  Vec3 end=i==0?Vec3.atCenterOf(at).add(0,0,-.49):Vec3.atCenterOf(at).add(-.49,0,0);
  double reach=p.getEyePosition().distanceTo(end);
  var ray=w.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),end,net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
  out("MINE_WAGON_NATIVE_REACH name="+LOOT_NAMES[i]+" eye="+p.getEyePosition()+" distance="+reach+" ray="+ray.getType()+" hit="+ray.getBlockPos()+" expected="+at);
  if(reach>4.5||ray.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK||!ray.getBlockPos().equals(at)||!table.equals("riftstrata:chests/wild_badlands/"+LOOT_NAMES[i]))return false;
  var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,ray);
  if(p.containerMenu==p.inventoryMenu)return false;
  var ids=new ArrayList<String>();for(int k=0;k<p.containerMenu.slots.size()-36;k++){var item=p.containerMenu.slots.get(k).getItem().copy();if(!item.isEmpty()){ids.add(item.toString());p.containerMenu.quickMoveStack(p,k);}}
  p.closeContainer();out("MINE_WAGON_NATIVE_LOOT name="+LOOT_NAMES[i]+" table="+table+" useResult="+result+" taken="+ids+" inventory="+p.getInventory().items.stream().filter(x->!x.isEmpty()).toList());
  return !ids.isEmpty();
 }
 void tick(TickEvent.LevelTickEvent e){
 if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
 try{
  tick++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();
  if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
  if(tick<100||!w.isPositionEntityTicking(p.blockPosition()))return;
  if(!preflight){preflight=true;inspectNative();}
  if(!p.isAlive()){finish("death");return;}
  if(p.isUsingItem())return;
  if(p.getHealth()<12&&p.getFoodData().needsFood()){
    int num=-1;for(int j=0;j<9;j++)if(p.getInventory().items.get(j).is(Items.BREAD)){num=j;break;}
    if(num>=0){p.getInventory().selected=num;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);out("MINE_WAGON_NATIVE_FOOD hp="+p.getHealth());return;}
  }
  if(index>=ROUTE.length){finish(looted==2?"mineAndWagonRoundTrip":"lootIncomplete");return;}
  BlockPos next=point(ROUTE[index]);Vec3 target=Vec3.atBottomCenterOf(next);Vec3 delta=target.subtract(p.position());
  boolean stair=next.getX()==5592&&next.getZ()>=788&&next.getZ()<=794;
  if(delta.horizontalDistance()<.075&&Math.abs(delta.y)<(stair?.56:.16)){
    if(stair){stairPoints++;out("MINE_NATIVE_STAIR_REACHED index="+index+" target="+target+" actual="+p.position()+" grounded="+p.onGround());}
    if(looted<LOOT_AT.length&&LOOT_AT[looted]==index){if(!take(looted)){finish("lootUnavailable "+LOOT_NAMES[looted]);return;}looted++;}
    index++;return;
  }
  // Only horizontal input plus a small downward gravity step. The original
  // Minecraft collision/step-up routine performs all staircase ascent.
  Vec3 before=p.position();p.move(MoverType.SELF,new Vec3(0,-.08,0));
  delta=target.subtract(p.position());Vec3 flat=new Vec3(delta.x,0,delta.z);
  if(flat.length()>.001)p.move(MoverType.SELF,flat.normalize().scale(Math.min(.13,flat.length())));
  double moved=p.position().distanceTo(before);walked+=moved;
  if(tick%60==0)out("MINE_WAGON_NATIVE_STEP index="+index+" pos="+p.position()+" target="+target+" grounded="+p.onGround()+" horizCollision="+p.horizontalCollision+" hp="+p.getHealth());
  if(moved<.003){if(++stuck>80){finish("collisionAt "+next+" actual="+p.position()+" feet="+w.getBlockState(p.blockPosition())+" below="+w.getBlockState(p.blockPosition().below()));return;}}else stuck=0;
 }catch(Throwable t){t.printStackTrace();finish("exception "+t);}
 }
}
