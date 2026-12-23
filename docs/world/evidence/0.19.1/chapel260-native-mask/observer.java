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

@Mod("riftwild275qa") public final class ChapelLootObserver {
static int[][] ROUTE={{5610,79,782},{5609,79,782},{5608,79,782},{5608,79,781},{5608,79,780},{5608,79,779},{5608,79,778},{5608,79,777},{5608,79,776},{5607,79,776},{5607,79,775},{5607,79,774},{5607,79,773},{5607,78,772},{5607,77,772},{5607,76,772},{5607,75,772},{5607,74,772},{5607,73,772},{5607,73,771},{5608,73,771},{5609,73,771},{5608,73,771},{5607,73,771},{5607,73,772},{5607,74,772},{5607,75,772},{5607,76,772},{5607,77,772},{5607,78,772},{5607,79,773},{5607,79,774},{5607,79,775},{5607,79,776},{5608,79,776},{5608,79,777},{5608,79,778},{5608,79,779},{5608,79,780},{5608,79,781},{5608,79,782},{5609,79,782}};
static int[][] LOOT={{21,5609,73,770}};
static final String[] LOOT_NAMES={"chapel"}; long seed; int sx,sy,sz; long lootSeed; boolean mask; int[] transform(int x,int y,int z){return new int[]{sx-(800-z),sy+y-72,sz+5616-x};}
int looted=0;
ServerLevel w;ServerPlayer p;EmbeddedChannel wire;boolean active,returning,preflight,loot;int index,tick,stuck,wait;double worst;
 public ChapelLootObserver(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 BlockPos point(int[] a){return new BlockPos(a[0],a[1],a[2]);}
 void start(ServerStartedEvent e){var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.overworld();seed=w.getSeed();if(seed==735){sx=-2032;sy=87;sz=-4560;lootSeed=6113095031447151318L;}else if(seed==-50119){sx=-352;sy=70;sz=1600;lootSeed=-7788777106387262736L;}else throw new IllegalStateException("exact unopened natural mother required");for(int i=0;i<ROUTE.length;i++){int[] a=ROUTE[i];ROUTE[i]=transform(a[0],a[1],a[2]);}for(var a:LOOT){int[] t=transform(a[1],a[2],a[3]);System.arraycopy(t,0,a,1,3);}p=new ServerPlayer(server,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"Chapel260"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.removeAllEffects();p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));p.getInventory().add(new ItemStack(Items.BREAD,16));BlockPos a=point(ROUTE[0]);p.teleportTo(w,a.getX()+.5,a.getY(),a.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);active=true;out("CRYPT_NATIVE_ROUTE_START ordinaryIron=true oneInitialPositioning=true noEffectsNoAirSet=true pos="+a);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}

void finish(String reason){out("CRYPT_NATIVE_ROUTE_END reason="+reason+" loot="+loot+" hollowMask="+mask+" seed="+seed+" hp="+p.getHealth()+" pos="+p.blockPosition()+" index="+index+" error="+worst);active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{
tick++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
if(tick<100||!w.isPositionEntityTicking(p.blockPosition()))return;
if(!preflight){preflight=true;var c=w.getChunkSource().getChunkNow(sx>>4,sz>>4);if(c==null||c.getAllStarts().values().stream().noneMatch(st->st.isValid()&&"riftstrata:wild_badlands_settlement".equals(String.valueOf(w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(st.getStructure()))))){finish("missingNaturalSettlement");return;}out("CHAPEL_NATIVE_STRUCT "+c.getAllStarts().values().stream().map(v->v.getBoundingBox()).toList());}
if(!p.isAlive()){finish("death");return;}
if(p.isUsingItem()) return;
if(p.getHealth()<12 && p.getFoodData().needsFood()){
  int num=-1;for(int j=0;j<9;j++)if(p.getInventory().items.get(j).is(Items.BREAD)){num=j;break;}
  if(num>=0){p.getInventory().selected=num;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);out("CRYPT_NATIVE_FOOD rawHealth="+p.getHealth());return;}
}
if(index>=ROUTE.length){finish(looted==LOOT.length?"nativeChapelRoundTrip":"lootIncomplete");return;}
if(index<0){finish("roundTrip");return;}
BlockPos next=point(ROUTE[index]);Vec3 target=Vec3.atBottomCenterOf(next),delta=target.subtract(p.position());
if(delta.length()<.09){
 if(looted<LOOT.length&&LOOT[looted][0]==index){
   int[] a=LOOT[looted];BlockPos at=new BlockPos(a[1],a[2],a[3]);
   var block=w.getBlockEntity(at);String table=block==null?"":block.saveWithoutMetadata().getString("LootTable");
   if(block==null||!table.equals("riftstrata:chests/wilderness/chapel")||block.saveWithoutMetadata().getLong("LootTableSeed")!=lootSeed){finish("actualNaturalUnopenedSeedMismatch");return;}
   var hit=w.clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(at),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));if(!hit.getBlockPos().equals(at)){finish("actualCacheRayBlocked "+hit.getBlockPos());return;}
   var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
   if(p.containerMenu==p.inventoryMenu){finish("barrelUnavailable "+LOOT_NAMES[looted]+" "+result);return;}
   var ids=new ArrayList<String>();for(int k=0;k<p.containerMenu.slots.size()-36;k++){var item=p.containerMenu.slots.get(k).getItem().copy();if(!item.isEmpty()){ids.add(item.toString());if("riftstrata:hollow_mask".equals(String.valueOf(ForgeRegistries.ITEMS.getKey(item.getItem()))))mask=true;if(p.containerMenu.quickMoveStack(p,k).isEmpty()){finish("actualTransferFailure");return;}}}
   p.closeContainer();out("CRYPT_NATIVE_LOOT name="+LOOT_NAMES[looted]+" table="+table+" taken="+ids+" actualInventory="+p.getInventory().items.stream().filter(x->!x.isEmpty()).toList());
   if(ids.isEmpty()){finish("emptyLoot "+LOOT_NAMES[looted]);return;}
   var after=block.saveWithoutMetadata();if(after.contains("LootTable")||!after.getList("Items",10).isEmpty()){finish("cacheNotEmpty");return;}
   p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);if(p.containerMenu==p.inventoryMenu){finish("nativeReopenUnavailable");return;}for(int k=0;k<p.containerMenu.slots.size()-36;k++)if(!p.containerMenu.slots.get(k).getItem().isEmpty()){finish("nativeReopenRefilled");return;}p.closeContainer();out("CHAPEL_NATIVE_REOPEN_EMPTY pos="+at+" hollowMask="+mask);
   looted++;loot=true;
 }
 index++;return;
}
if(tick%60==0)out("CRYPT_NATIVE_STEP index="+index+" position="+p.position()+" target="+next+" hp="+p.getHealth());
if((index==30||index==79)&&delta.horizontalDistance()>.12){
if(p.getY()<target.y+.001&&p.onClimbable()){p.move(MoverType.SELF,new Vec3(0,Math.min(.15,target.y+.015-p.getY()),0));}
if(p.getY()>=target.y-.0001){var flat=new Vec3(delta.x,0,delta.z);p.move(MoverType.SELF,flat.normalize().scale(Math.min(.15,flat.length())));}
if(++stuck>100){finish("upper ladder edge timeout "+p.position());return;}
return;
}
Vec3 v=delta.length()>.15?delta.normalize().scale(.15):delta;
// Enter the real shaft from the adjacent face before descending or climbing.
if(Math.abs(delta.y)>.1 && delta.horizontalDistance()>.12 && !p.onClimbable()) {
 v=new Vec3(delta.x,0,delta.z).normalize().scale(Math.min(.15,delta.horizontalDistance()));
}
if(Math.abs(delta.y)>.1 && delta.horizontalDistance()<.2 && !p.onClimbable() && delta.y>0) {
 finish("vertical route without climbable ladder at "+next);return;
}
if(tick%20==0&&p.onClimbable())out("CRYPT_NATIVE_NATIVE_LADDER actualClimb=true y="+p.getY());
Vec3 before=p.position();p.move(MoverType.SELF,v);double moved=p.position().distanceTo(before);worst=Math.max(worst,Math.max(0,v.length()-moved));if(moved<.004){if(++stuck>30){finish("actualCollision "+next+" block="+w.getBlockState(next));return;}}else stuck=0;
}catch(Throwable t){t.printStackTrace();finish("exception");}}
}
