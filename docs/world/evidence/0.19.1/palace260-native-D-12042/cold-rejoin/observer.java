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

@Mod("riftwild275qa") public final class PalaceLootRouteObserver {
static int[][] path(String coords){return Arrays.stream(coords.split(";")).map(p->Arrays.stream(p.split(",")).mapToInt(Integer::parseInt).toArray()).toArray(int[][]::new);}
static int rootX,rootY,rootZ;static boolean rotation180,rotationCCW,variant0;static int[][] world(int[][] points){return Arrays.stream(points).map(p->rotation180?new int[]{rootX-p[0],rootY+p[1],rootZ-p[2]}:rotationCCW?new int[]{rootX+p[2],rootY+p[1],rootZ-p[0]}:new int[]{rootX-p[2],rootY+p[1],rootZ+p[0]}).toArray(int[][]::new);}
static String dive(){int entry=variant0?5:13;var s=new StringBuilder(); for(int y=63-rootY;y>=4;y--)s.append(entry).append(",").append(y).append(",-2;"); return s.toString()+entry+",4,-1;"+entry+",4,0";}
static int[][] reverse(int[][] p){var q=p.clone();Collections.reverse(Arrays.asList(q));return q;}
static int[][][][] ROUTES; static int[][][][] routes(){if(variant0){String near="5,4,0;6,4,0;6,4,1;6,4,2;6,4,3;6,5,3;6,5,4;6,5,5;6,5,6;6,4,6;6,3,6;6,2,6;6,1,6;5,1,6;4,1,6;4,2,6;4,3,6;4,4,6";
String treasure="4,4,6;4,3,6;4,2,6;4,2,7;4,1,7;5,1,7;6,1,7;7,1,7;8,1,7;9,1,7;9,1,8;9,1,9;9,1,10;9,1,11;9,1,12;9,1,13;9,1,14;9,1,15;9,1,16;9,1,17;9,1,18;9,2,18;9,3,18;9,4,18;9,5,18;9,6,18";
return new int[][][][]{new int[][][]{world(path(dive()+";"+near)),world(path(treasure)),world(reverse(path(treasure))),world(reverse(path(near))),world(reverse(path(dive())))}};}return new int[][][][]{new int[][][]{
world(path(dive()+";14,4,0;14,4,1;14,4,2;14,4,3;14,5,3;14,5,4;14,5,5;14,5,6;14,5,7;14,5,8;14,5,9;14,5,10;14,5,11;14,4,11;14,3,11;14,2,11;14,1,11;14,1,12;14,1,13;14,2,13;14,3,13;14,4,13")),
world(path("14,4,13;14,4,14;14,3,14;14,2,14;14,1,14;13,1,14;12,1,14;11,1,14;10,1,14;9,1,14;9,1,15;9,1,16;9,1,17;9,1,18;9,2,18;9,3,18;9,4,18;9,5,18;9,6,18")),
world(path("9,6,18;9,5,18;9,4,18;9,3,18;9,2,18;8,2,18;7,2,18;6,2,18;5,2,18;4,2,18;3,2,18;3,2,17;3,1,17;3,1,16;3,1,15;3,1,14;3,1,13;3,1,12;3,1,11;3,1,10;3,1,9;3,1,8;3,1,7;3,1,6;3,2,6;3,3,6;3,4,6")),
world(path("3,4,6;4,4,6;4,3,6;4,2,6;4,1,6;5,1,6;6,1,6;7,1,6;8,1,6;9,1,6;9,1,5;9,1,4;9,1,3;10,1,3;11,1,3;12,1,3;13,1,3;13,1,2;13,1,1;13,2,1;13,3,1;13,3,0;13,4,0")),
world(reverse(path(dive())))}};}
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int run=0,leg=0,index=0,tick=0,airMinimum=300,wait=0,age=0;boolean active,drinking=false,drank=false,looted=false,desired=false,oldOpened,cold;String mode;int oldItems;double worst=0;int reached=0;
 public PalaceLootRouteObserver(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 BlockPos point(int[] a){return new BlockPos(a[0],a[1],a[2]);}
 void start(ServerStartedEvent e){var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.overworld();mode=System.getProperty("riftwild275qa.suite","");cold=mode.endsWith(":cold");String site=mode.split(":")[0];oldOpened=site.equals("palace-old-opened");if(site.equals("palace-fresh-A")){rootX=-3224;rootY=36;rootZ=2216;rotation180=false;}else if(site.equals("palace-fresh-B")){rootX=-488;rootY=38;rootZ=-3832;rotation180=true;}else if(site.equals("palace-fresh-C")){rootX=-3208;rootY=37;rootZ=3432;rotation180=false;variant0=true;}else if(site.equals("palace-fresh-D")){rootX=-1032;rootY=36;rootZ=-3224;rotation180=false;rotationCCW=true;variant0=true;}else if(oldOpened){rootX=-2680;rootY=43;rootZ=-2456;rotation180=false;}else throw new IllegalStateException("expected explicit fresh or old opened mode");ROUTES=routes();p=new ServerPlayer(server,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"Palace260Route"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);BlockPos a=point(ROUTES[0][0][0]);if(cold){if(p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL||p.position().distanceTo(Vec3.atBottomCenterOf(a))>1.1||p.getHealth()!=20||p.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING))throw new IllegalStateException("cold actual persisted player is not the prior normal survival return");var held=p.getInventory().items.stream().filter(it->!it.isEmpty()).map(ItemStack::toString).toList();if(held.isEmpty()||!held.toString().equals(System.getProperty("riftwild275qa.expectedInventory","")))throw new IllegalStateException("actual cold inventory differs from true warm terminal receipt: "+held);out("PALACE_COLD_ACTUAL_PLAYER_READBACK uuid="+p.getUUID()+" pos="+p.position()+" items="+held+" hp="+p.getHealth());}else{p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.removeAllEffects();p.teleportTo(w,a.getX()+.5,a.getY(),a.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);}w.getChunkSource().move(p);active=true;out("PALACE_NATIVE_ROUTE_START ordinaryIron=true oneInitialPositioning="+!cold+" noEffectsNoAirSet=true cold="+cold+" pos="+a);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 void finish(String reason){out("PALACE_NATIVE_ROUTE_END run="+run+" completedLegs="+leg+" minAir="+airMinimum+" hp="+p.getHealth()+" reason="+reason+" mode="+mode+" desiredDrownedHeart="+desired+" oldOpened="+oldOpened+" maxStepError="+worst+" position="+p.blockPosition());active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
 void startPotion(){run=1;leg=0;index=0;wait=0;airMinimum=300;worst=0;drinking=true;p.setItemInHand(InteractionHand.MAIN_HAND,net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION),net.minecraft.world.item.alchemy.Potions.WATER_BREATHING));var result=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);out("ABYSS_NATIVE_POTION actualUse="+result+" item="+p.getMainHandItem());}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
 if(tick<100||!w.isPositionEntityTicking(p.blockPosition()))return;
 if(!p.isAlive()){finish("playerDied");return;}
 if(drinking){if(p.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING)){drinking=false;drank=true;out("ABYSS_NATIVE_POTION_EFFECT realPotionEffect=true");}else if(!p.isUsingItem()&&p.getMainHandItem().is(Items.POTION))p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);return;}
 airMinimum=Math.min(airMinimum,p.getAirSupply());if(p.getAirSupply()<5){finish("oxygenTooLow");return;}
 if(tick%60==0)out("PALACE_NATIVE_ROUTE_PROGRESS run="+run+" leg="+leg+" index="+index+" air="+p.getAirSupply()+" inWater="+p.isInWater()+" underwater="+p.isUnderWater()+" hp="+p.getHealth());
 if(leg>=ROUTES[0].length){
   if(!looted || p.getHealth()!=20 || airMinimum>=295 || p.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING)) {finish("missingNativeRouteEvidence");return;}
   finish(cold?"nativeColdReturnedEmptyCacheNoRefill":desired?"nativeFullRoundTripWithDrownedHeart":oldOpened?"nativeOldOpenedCachePreservedThenEmpty":"nativeFullRoundTripNoDrownedHeartRandomResult");return;
 }
 if(index>=ROUTES[0][leg].length){
   boolean dry=!p.isUnderWater(); boolean wantsDry=leg!=3;
   if (wantsDry && (!dry || p.getAirSupply()<295)) {if(wait++<150)return; finish("missingRealAirPocket");return;}
   if(!wantsDry && dry){finish("expectedWaterAtRaisedMouth");return;}
   if(leg==1 && !looted){
       BlockPos barrel = point(world(new int[][]{{10,6,19}})[0]);
       if(!(w.getBlockEntity(barrel) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity b)){finish("missingNaturalBarrel");return;}
       var chunk=w.getChunkSource().getChunkNow(rootX>>4,rootZ>>4);var nativeStart=chunk==null?null:chunk.getAllStarts().values().stream().filter(st->st.isValid()&&"riftstrata:expansion_sunken_palace".equals(String.valueOf(w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(st.getStructure())))).findFirst().orElse(null);if(nativeStart==null){finish("missingActualNativeStructureStart");return;}out("NATIVE_PALACE_REAL_START mode="+mode+" chunk="+chunk.getPos()+" bbox="+nativeStart.getBoundingBox());
       var before=b.saveWithoutMetadata();String table=before.getString("LootTable");long originalSeed=before.getLong("LootTableSeed");
       if(cold){if(before.contains("LootTable")||!before.getList("Items",10).isEmpty()){finish("actualColdOpenedCacheChanged");return;}out("PALACE_COLD_ACTUAL_EMPTY_BEFORE_USE uuid="+p.getUUID()+" pos="+barrel);}else if(oldOpened){var slots=new ArrayList<String>();for(var raw:before.getList("Items",10)){var tag=(net.minecraft.nbt.CompoundTag)raw;slots.add(tag.getByte("Slot")+":"+tag.getString("id")+":"+tag.getByte("Count"));}var expected=List.of("1:minecraft:iron_ingot:3","3:minecraft:emerald:1","6:minecraft:iron_nugget:4","7:minecraft:emerald:2","9:minecraft:iron_ingot:2","10:minecraft:gold_nugget:2","11:minecraft:emerald:1","13:minecraft:iron_nugget:1","14:minecraft:iron_nugget:4","18:minecraft:emerald:1","19:minecraft:iron_nugget:5","20:minecraft:emerald:1","22:minecraft:gold_nugget:2","24:minecraft:iron_ingot:2");oldItems=slots.size();out("ACTUAL_OLD_OPENED_CACHE_NATIVE_READBACK slots="+slots+" table="+table);if(!table.isEmpty()||!slots.equals(expected)){finish("oldOpenedCacheChanged");return;}}
       else if(!table.equals("riftstrata:chests/wilderness/palace")||originalSeed==0){finish("freshNaturalUnopenedCacheMissing");return;}
       var ray=w.clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(barrel),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));if(!ray.getBlockPos().equals(barrel)){finish("actualBarrelRayBlocked "+ray.getBlockPos());return;}
       var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,ray);
       if(!(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu menu)){finish("missingNativeChestMenu");return;}
       var taken=new ArrayList<String>();for(int i=0;i<27;i++){ItemStack item=menu.getSlot(i).getItem().copy();if(item.isEmpty())continue;if("riftstrata:drowned_heart".equals(String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item.getItem()))))desired=true;var moved=menu.quickMoveStack(p,i);if(moved.isEmpty()){finish("nativeTransferFailed "+i);return;}taken.add(item.toString());}if(cold&&!taken.isEmpty()){finish("actualColdRefill "+taken);return;}looted=cold||!taken.isEmpty();out("PALACE_NATIVE_LOOT realBarrelUse="+result+" originalTable="+table+" originalSeed="+originalSeed+" transfer="+taken+" desiredHeart="+desired+" pos="+barrel);p.closeContainer();
       var opened=b.saveWithoutMetadata();if(opened.contains("LootTable")||!opened.getList("Items",10).isEmpty()){finish("nativeBarrelNotActuallyEmpty");return;}
       p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,ray);if(!(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu reopened)){finish("nativeReopenFailed");return;}for(int i=0;i<27;i++)if(!reopened.getSlot(i).getItem().isEmpty()){finish("nativeReopenRefilled");return;}p.closeContainer();out("PALACE_ACTUAL_REOPEN_EMPTY desiredHeart="+desired+" oldOpened="+oldOpened);
   }
   out("PALACE_NATIVE_LEG_RESULT leg="+leg+" air="+p.getAirSupply()+" hp="+p.getHealth()+" actualDry="+dry+" position="+p.blockPosition()+" waited="+wait);
   leg++;index=0;wait=0;return;
 }
 BlockPos next=point(ROUTES[run][leg][index]);Vec3 goal=Vec3.atBottomCenterOf(next);Vec3 delta=goal.subtract(p.position());
 if(delta.length()<.065){index++;return;}
 Vec3 v=delta.length()>.20?delta.normalize().scale(.20):delta;Vec3 prior=p.position();p.move(net.minecraft.world.entity.MoverType.SELF,v);double moved=p.position().distanceTo(prior);
 if(moved<Math.min(.04,v.length()/2)){if(++age>12){finish("actualCollision at "+next);return;}}else age=0;
 worst=Math.max(worst,Math.max(0,v.length()-moved));
 }catch(Throwable t){t.printStackTrace();finish("exception");}}
}
