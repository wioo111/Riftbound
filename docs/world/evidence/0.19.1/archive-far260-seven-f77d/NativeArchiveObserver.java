package privateqa.wild275;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Independent natural FULL old sites from actual resident cold saves; no direct damage or block modifications. */
@Mod("riftwild275qa") public final class NativeArchiveObserver {
 record Site(String name,String key,String table,int cx,int cz,int rootX,int rootY,int rootZ,int sign,int entry,int exteriorZ,long seed){}
 static final Site LA=new Site("libraryA","shallow_library","library",-108,-68,-1729,56,-1086,1,9,-1,-336178953724604972L);
 static final Site PA=new Site("prisonA","expansion_prison","iron_cells",67,154,1071,72,2473,1,9,-1,146369938439606846L);
 static final Site LB=new Site("libraryB","shallow_library","library",-197,-82,-3153,64,-1310,-1,14,-1,2856605304502864688L);
 static final Site PB=new Site("prisonB","expansion_prison","iron_cells",-464,-614,-7402,76,-9817,-1,14,0,1481762711330404172L);
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;Connection connection;Site[] selected;Site s;List<BlockPos> route;List<String> moved;int current=-1,tick,phase,index,stuck,walked,stairWitness,defense,savedSuccess;boolean active;
 public NativeArchiveObserver(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String v){System.out.println("WILD275_NATIVE ARCHIVE260 "+v);}
 BlockPos loc(int x,int y,int z){return new BlockPos(s.rootX+x*s.sign,s.rootY+y,s.rootZ+z*s.sign);}
 void start(ServerStartedEvent e){var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.overworld();if(w.getSeed()!=2029L)throw new IllegalStateException("exact real donor seed required");String suite=System.getProperty("riftwild275qa.suite","");selected=suite.equals("archive-first")?new Site[]{LA,PA}:suite.equals("archive-second")?new Site[]{LB,PB}:new Site[0];if(selected.length==0)throw new IllegalArgumentException("explicit route suite required");active=true;next();}
 List<BlockPos> route(){var r=new ArrayList<BlockPos>();r.add(loc(s.entry,8,s.exteriorZ));if(s.exteriorZ<0)r.add(loc(s.entry,8,0));for(int z=1;z<=7;z++)r.add(loc(s.entry,9-z,z));for(int x=s.entry;x>=4;x--)r.add(loc(x,1,8));for(int z=9;z<=11;z++)r.add(loc(4,1,z));for(int z=11;z<=17;z++)r.add(loc(5,1,z));r.add(loc(4,1,17));r.add(loc(3,1,17));return List.copyOf(r);}
 void close(){if(p!=null){w.getServer().getPlayerList().remove(p);w.getServer().getConnection().getConnections().remove(connection);wire.finishAndReleaseAll();p=null;}}
 void next(){close();current++;if(current>=selected.length){out("SUMMARY completeSites="+savedSuccess+" total="+selected.length+" independentInitialPositionings=true");active=false;out("COMPLETE_FOR_STOP");return;}s=selected[current];route=route();moved=new ArrayList<>();tick=phase=index=stuck=walked=stairWitness=defense=0;
  var server=w.getServer();UUID id=UUID.nameUUIDFromBytes(("Archive260-"+s.name).getBytes(java.nio.charset.StandardCharsets.UTF_8));p=new ServerPlayer(server,w,new GameProfile(id,"Archive260"+current));connection=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(connection);connection.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(connection,p);server.getConnection().getConnections().add(connection);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));p.getInventory().add(new ItemStack(Items.BREAD,16));BlockPos a=route.get(0);p.teleportTo(w,a.getX()+.5,a.getY(),a.getZ()+.5,Set.of(),0,0);w.getChunkSource().move(p);out("SITE_START name="+s.name+" uuid="+p.getUUID()+" pos="+p.position()+" independentOneInitialPositioning=true ordinaryIron=true rawNativeTableSeed="+s.seed);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object q=wire.readOutbound();if(q==null)break;if(q instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(q instanceof ClientboundPlayerPositionPacket k)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(k.getId()));ReferenceCountUtil.release(q);}}
 boolean select(Item item){for(int i=0;i<9;i++)if(p.getInventory().items.get(i).is(item)){p.getInventory().selected=i;return true;}return false;}
 boolean ordinarySafety(){if(p.isUsingItem())return true;if(p.getHealth()<12&&p.getFoodData().needsFood()&&select(Items.BREAD)){p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);out("REAL_FOOD "+p.getHealth());return true;}if(p.getAttackStrengthScale(0)>.95F){var threats=w.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(3),m->m.isAlive()&&m.getTarget()==p&&p.hasLineOfSight(m)&&p.distanceTo(m)<=2.8);if(!threats.isEmpty()&&select(Items.IRON_SWORD)){var m=threats.get(0);float before=m.getHealth();p.attack(m);if(m.getHealth()<before)defense++;out("REAL_DEFENSE "+m.getUUID()+" "+before+"->"+m.getHealth());}}return false;}
 boolean nativeStart(){var c=w.getChunkSource().getChunkNow(s.cx,s.cz);if(c==null)return false;var st=c.getAllStarts().values().stream().filter(v->v.isValid()&&("riftstrata:"+s.key).equals(String.valueOf(w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(v.getStructure())))).findFirst().orElse(null);if(st==null)return false;out("NATIVE_FULL_STRUCTURE name="+s.name+" actualRoot="+c.getPos()+" box="+st.getBoundingBox());return true;}
 boolean isStair(BlockPos q){return w.getBlockState(q.below()).is(Blocks.DEEPSLATE_BRICK_STAIRS);}
 boolean move(BlockPos next){Vec3 goal=Vec3.atBottomCenterOf(next);Vec3 delta=goal.subtract(p.position());boolean stair=isStair(next);
   if(delta.horizontalDistance()<.075&&Math.abs(delta.y)<(stair?.57:.18)){if(stair)stairWitness++;walked++;out("ACTUAL_STEP name="+s.name+" phase="+phase+" index="+index+" pos="+p.position()+" target="+next+" nativeStair="+stair+" onGround="+p.onGround()+" hp="+p.getHealth());return true;}
   p.setShiftKeyDown(!stair&&next.getY()==s.rootY+1);Vec3 before=p.position();p.move(MoverType.SELF,new Vec3(0,-.08,0));delta=goal.subtract(p.position());Vec3 h=new Vec3(delta.x,0,delta.z);if(h.lengthSqr()>.00001)p.move(MoverType.SELF,h.normalize().scale(Math.min(.13,h.length())));
   if(before.distanceTo(p.position())<.003)stuck++;else stuck=0;
   return false;}
 boolean cache(boolean first){BlockPos pos=loc(3,1,18);var be=w.getBlockEntity(pos);if(be==null)return false;var tag=be.saveWithoutMetadata();if(first&&(!tag.getString("LootTable").equals("riftstrata:chests/wilderness/"+s.table)||tag.getLong("LootTableSeed")!=s.seed))return false;if(!first&&(tag.contains("LootTable")||!tag.getList("Items",10).isEmpty()))return false;var ray=w.clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(pos),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));if(!ray.getBlockPos().equals(pos))return false;p.setShiftKeyDown(false);var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,ray);if(p.containerMenu==p.inventoryMenu)return false;var taken=new ArrayList<String>();var exact=new ArrayList<String>();for(int i=0;i<p.containerMenu.slots.size()-36;i++){var item=p.containerMenu.slots.get(i).getItem().copy();if(item.isEmpty())continue;taken.add(item.toString());exact.add(ForgeRegistries.ITEMS.getKey(item.getItem())+"="+item.getCount());if(p.containerMenu.quickMoveStack(p,i).isEmpty())return false;}p.closeContainer();var end=be.saveWithoutMetadata();out("ACTUAL_NATIVE_CACHE name="+s.name+" first="+first+" use="+result+" table="+tag.getString("LootTable")+" originalSeed="+tag.getLong("LootTableSeed")+" taken="+taken+" exactIds="+exact+" emptyAfter="+(!end.contains("LootTable")&&end.getList("Items",10).isEmpty()));if(first)moved=taken;return (first?!taken.isEmpty():taken.isEmpty())&&!end.contains("LootTable")&&end.getList("Items",10).isEmpty();}
 void finish(boolean pass,String reason){out("CASE_RESULT name="+s.name+" status="+(pass?"PASS":"HOLD")+" reason="+reason+" actualSteps="+walked+" actualStairSamples="+stairWitness+" defenseHits="+defense+" hp="+p.getHealth()+" pos="+p.position()+" inventory="+p.getInventory().items.stream().filter(i->!i.isEmpty()).map(ItemStack::toString).toList()+" actualMoved="+moved);if(pass)savedSuccess++;next();}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;drain();p.setDeltaMovement(Vec3.ZERO);if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}if(tick<100||!w.isPositionEntityTicking(p.blockPosition()))return;if(!p.isAlive()){finish(false,"actualSurvivalDeath");return;}if(tick>2000||stuck>100){finish(false,"actualMovementTimeout");return;}if(ordinarySafety())return;if(phase==0){if(!nativeStart()){finish(false,"missingNativeStructure");return;}phase=1;}if(phase==1||phase==3){if(move(route.get(index))){if(phase==1){if(++index==route.size()){if(!cache(true)||!cache(false)){finish(false,"actualScopedCacheFailure");return;}phase=3;index=route.size()-1;}}else if(--index<0){finish(walked==route.size()*2&&stairWitness==14,"actualNativeStairsAndReturn");}}}}catch(Throwable x){x.printStackTrace();if(active)finish(false,"exception "+x);}}
}
