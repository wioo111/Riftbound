package privateqa.wild275;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Fresh seed only; natural local structure generation, genuine vanilla collisions and barrel interaction.
 * Initial deterministic actor positioning is assistance, not unassisted discovery. */
@Mod("riftwild275qa")
public class WreckPocketNative {
 static final UUID PLAYER=UUID.fromString("ce9189da-bbba-4d68-a48d-ad2c19039109");
 static final int[][] SURFACE_TO_BELL1={{4,48,14},{4,47,14},{4,46,14},{5,46,14},{6,46,14},{7,46,14},{8,46,14},{8,45,14},{8,44,14},{8,43,14},{8,42,14},{8,41,14},{8,40,14},{8,39,14},{8,38,14},{8,37,14},{8,36,14},{7,36,14},{6,36,14},{5,36,14},{5,37,14},{5,38,14},{5,39,14},{5,40,14},{5,40,15}};
 static final int[][] BELL1_TO_BELL2={{5,40,15},{5,40,14},{5,39,14},{5,38,14},{5,37,14},{5,36,14},{6,36,14},{7,36,14},{8,36,14},{8,35,14},{8,34,14},{8,33,14},{8,32,14},{8,31,14},{8,30,14},{8,29,14},{8,28,14},{8,27,14},{8,26,14},{8,25,14},{8,24,14},{9,24,14},{10,24,14},{11,24,14},{12,24,14},{13,24,14},{13,25,14},{13,26,14},{13,27,14},{13,28,14},{13,28,15}};
 static final int[][] BELL2_TO_A={{13,28,15},{13,28,14},{12,28,14},{12,28,13},{12,27,13},{12,26,13},{12,25,13},{12,25,12},{12,25,11},{12,25,10},{12,26,10},{12,27,10},{12,27,9},{12,27,8},{12,27,7},{12,27,6},{12,27,5}};
 static final int[][] HATCH_A={{12,27,5},{12,27,4},{12,27,3},{12,27,2},{11,27,2},{10,27,2},{10,26,2}};
 static final int[][] HATCH_B={{15,27,5},{15,27,4},{15,27,3},{15,27,2},{14,27,2},{13,27,2},{12,27,2},{11,27,2},{10,27,2},{10,26,2}};
 static final int[][] BELL2_TO_B={{13,28,15},{13,28,14},{13,28,13},{13,27,13},{13,26,13},{13,25,13},{14,25,13},{15,25,13},{15,25,12},{15,25,11},{15,25,10},{15,26,10},{15,27,10},{15,27,9},{15,27,8},{15,27,7},{15,27,6},{15,27,5}};
 static int[][] rev(int[][] a){int[][] ret=a.clone();Collections.reverse(Arrays.asList(ret));return ret;}
 static final int[][][] LEGS={SURFACE_TO_BELL1,BELL1_TO_BELL2,BELL2_TO_A,HATCH_A,rev(HATCH_B),rev(BELL2_TO_B),rev(BELL1_TO_BELL2),rev(SURFACE_TO_BELL1)};
 static final int[][] RESUME_TO_A={{12,25,13},{13,25,13},{13,24,13},{13,24,12},{13,24,11},{13,24,10},{13,25,10},{13,25,9},{13,25,8},{12,25,8},{12,25,7},{12,25,6},{12,25,5},{12,26,5},{12,27,5}};
 static final int[][] BARREL_TO_B={{10,26,2},{11,26,2},{12,26,2},{13,26,2},{14,26,2},{15,26,2},{15,27,2},{15,27,3},{15,27,4},{15,27,5}};
 static final int[][] B_TO_BELL2={{15,27,5},{14,27,5},{13,27,5},{13,27,6},{13,27,7},{13,27,8},{13,27,9},{13,27,10},{13,26,10},{13,25,10},{13,24,10},{13,24,11},{13,24,12},{13,24,13},{13,24,14},{13,25,14},{13,26,14},{13,27,14},{13,28,14},{13,28,15}};
 static final int[][][] RESUME_LEGS={RESUME_TO_A,HATCH_A,BARREL_TO_B,B_TO_BELL2,rev(BELL1_TO_BELL2),rev(SURFACE_TO_BELL1)};
 boolean cold=Boolean.getBoolean("wreck.cold"),resume=Boolean.getBoolean("wreck.resume");ServerLevel w;ServerPlayer p;EmbeddedChannel wire;BlockPos anchor,cache;ChunkPos cp;int ticks,leg,index,airMin=300,stalled,wait,actualMoves,wetTicks;boolean active,structure,looted;
 public WreckPocketNative(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE WRECK109 "+s);}
 BlockPos q(int[] a){return anchor.offset(a[0],a[1],a[2]);}
 void start(ServerStartedEvent e){
  var s=e.getServer();w=s.overworld();
  if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic")||!w.getForcedChunks().isEmpty())throw new IllegalStateException("fresh private no tickets");
  long seed=Long.getLong("wreck.seed",Long.MIN_VALUE);if(w.getSeed()!=seed)throw new IllegalStateException("seed mismatch");
  cp=new ChunkPos(Integer.getInteger("wreck.cx"),Integer.getInteger("wreck.cz"));anchor=new BlockPos(cp.getMiddleBlockX()-15,w.getSeaLevel()-48,cp.getMiddleBlockZ()-14);cache=anchor.offset(10,26,1);
  p=new ServerPlayer(s,w,new GameProfile(PLAYER,"WreckStorageNative"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
  if(!cold){p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.TURTLE_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.getInventory().add(net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION),net.minecraft.world.item.alchemy.Potions.LONG_WATER_BREATHING));}
  else {out("COLD_PLAYER sameUuid="+p.getUUID()+" startingInventory="+contents(p.getInventory())+" hp="+p.getHealth()+" position="+p.position()+" coldPreserved=true");if(p.isCreative()||p.isSpectator()||(!resume&&!p.getInventory().getItem(0).is(Items.POTION))||(resume&&(!p.getInventory().getItem(0).is(Items.GLASS_BOTTLE)||!p.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING)||!p.getMainHandItem().isEmpty())))throw new IllegalStateException("cold actor mismatch");}
  BlockPos a=q(SURFACE_TO_BELL1[0]);if(!cold)p.teleportTo(w,a.getX()+.5,a.getY(),a.getZ()+.5,Set.of(),0,0);else if(!p.blockPosition().equals(resume?q(RESUME_TO_A[0]):a))throw new IllegalStateException("cold actor not at exact previous safe voxel");w.getChunkSource().move(p);
  active=true;out("START seed="+seed+" chunk="+cp+" anchor="+anchor+" noStructurePlace=true initialPositionOnly=true");
 }
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 void finish(String reason){out("RESULT "+reason+" leg="+leg+" moves="+actualMoves+" wetTicks="+wetTicks+" minAir="+airMin+" hp="+p.getHealth()+" final="+p.position()+" forced="+w.getForcedChunks().size());active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();System.out.println("WILD275_NATIVE COMPLETE_FOR_STOP");}
 boolean structureCheck(){
  var chunk=w.getChunkSource().getChunkNow(cp.x,cp.z);if(chunk==null)return false;
  var registry=w.registryAccess().registryOrThrow(Registries.STRUCTURE);var spec=registry.get(new ResourceLocation("riftstrata","abyss_trench"));if(spec==null)throw new IllegalStateException("structure registry");
  var st=chunk.getStartForStructure(spec);if(st==null||!st.isValid())return false;
  if(st.getPieces().size()!=1||!(st.getPieces().get(0) instanceof PoolElementStructurePiece pce)||!(pce.getElement() instanceof SinglePoolElement elem))throw new IllegalStateException("not stock generated piece");
  var encoded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,w.registryAccess()),elem).result().orElseThrow();
  String loc=encoded.getAsJsonObject().get("location").getAsString();out("ACTUAL_NATURAL_STRUCTURE template="+loc+" start="+cp+" bounds="+pce.getBoundingBox());
  if(!loc.equals("riftstrata:abyss/trench_living_wreck_pocket"))throw new IllegalStateException("NATIVE_HOLD selected "+loc);
  for(int x:new int[]{12,15})for(int z=3;z<=5;z++)for(int y=27;y<=28;y++){var b=anchor.offset(x,y,z);if(!w.hasChunkAt(b))return false;
    var block=w.getBlockState(b);boolean fluid=block.getFluidState().is(net.minecraft.tags.FluidTags.WATER),collisionFree=block.getCollisionShape(w,b,net.minecraft.world.phys.shapes.CollisionContext.of(p)).isEmpty();
    out("ACTUAL_APERTURE "+b+" block="+block+" actualWaterFluid="+fluid+" nativeCollisionFree="+collisionFree);if(!fluid||!collisionFree)throw new IllegalStateException("actual aperture obstructed "+b);}
  if(!(w.getBlockEntity(cache) instanceof BarrelBlockEntity be))return false;out("ACTUAL_NATURAL_BARREL uuidNA="+cache+" nbt="+be.saveWithoutMetadata());return true;
 }
 Map<String,Integer> contents(net.minecraft.world.Container c){var m=new TreeMap<String,Integer>();for(int i=0;i<c.getContainerSize();i++){var it=c.getItem(i);if(!it.isEmpty())m.merge(ForgeRegistries.ITEMS.getKey(it.getItem()).toString(),it.getCount(),Integer::sum);}return m;}
 boolean barrel(){
  if(!(w.getBlockEntity(cache) instanceof BarrelBlockEntity be)||!p.getMainHandItem().isEmpty())return false;
  var eye=p.getEyePosition();var hit=w.clip(new ClipContext(eye,Vec3.atCenterOf(cache),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));if(hit.getType()!=HitResult.Type.BLOCK||!hit.getBlockPos().equals(cache)||eye.distanceToSqr(hit.getLocation())>=20)return false;
  var old=contents(p.getInventory());var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
  if(!result.consumesAction()||!(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu menu))return false;
  var before=contents(be);for(int i=0;i<be.getContainerSize();i++)if(menu.getSlot(i).hasItem())menu.clicked(i,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,p);
  var now=contents(p.getInventory());var delta=new TreeMap<String,Integer>();now.forEach((k,v)->{int d=v-old.getOrDefault(k,0);if(d>0)delta.put(k,d);});p.closeContainer();
  out("ACTUAL_BARREL_TRANSFER result="+result+" contents="+before+" actualInventoryDelta="+delta+" empty="+be.isEmpty()+" underWater="+p.isUnderWater());
  boolean first=!before.isEmpty()&&before.equals(delta)&&be.isEmpty();
  var reopen=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);boolean emptyAgain=reopen.consumesAction()&&p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu&&be.isEmpty();p.closeContainer();out("ACTUAL_BARREL_REOPEN empty="+emptyAgain);return first&&emptyAgain;
 }
 void tick(TickEvent.ServerTickEvent event){if(!active||event.phase!=TickEvent.Phase.END)return;try{
  ticks++;drain();if(ticks>1800){finish("HOLD bounded");return;}if(!p.isAlive()){finish("HOLD actual death");return;}if(!w.isPositionEntityTicking(p.blockPosition())||ticks<100)return;
  if(!structure){if(!structureCheck())return;structure=true;if(resume){out("RESUME_SAME_REAL_POTION duration="+p.getEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING).getDuration()+" exactPosition="+p.position()+" noNewPotion=true");return;}var item=p.getInventory().getItem(0);if(!item.is(Items.POTION))throw new IllegalStateException("native potion not selected");p.getInventory().selected=0;p.gameMode.useItem(p,w,item,InteractionHand.MAIN_HAND);wait=40;return;}
  if(wait>0){wait--;if(wait==0)p.getInventory().selected=1;return;}
  if(!p.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING)){finish("HOLD ordinary potion did not apply");return;}
  var route=resume?RESUME_LEGS:LEGS;
  if(leg>=route.length){finish(looted&&wetTicks>0&&!p.isUnderWater()?"PASS true natural new pocket both hatches and actual loot+surface":"HOLD incomplete return");return;}
  if(index>=route[leg].length){out("ACTUAL_LEG "+leg+" reached="+p.position()+" air="+p.getAirSupply()+" hp="+p.getHealth());if(leg==(resume?1:3)){looted=barrel();if(!looted){finish("HOLD real chest loot");return;}}leg++;index=0;return;}
  airMin=Math.min(airMin,p.getAirSupply());if(p.isUnderWater())wetTicks++;
  p.setDeltaMovement(Vec3.ZERO);Vec3 goal=Vec3.atBottomCenterOf(q(route[leg][index]));Vec3 delta=goal.subtract(p.position());if(delta.length()<.07){index++;return;}
  Vec3 velocity=delta.length()>.20?delta.normalize().scale(.20):delta;Vec3 prior=p.position();p.move(MoverType.SELF,velocity);w.getChunkSource().move(p);
  if(p.position().distanceTo(prior)<.02){if(++stalled>10){finish("HOLD actual collision at "+goal);return;}}else{stalled=0;actualMoves++;}
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
}
