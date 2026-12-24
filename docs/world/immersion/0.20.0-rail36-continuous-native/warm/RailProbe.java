package privateqa.rail36;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("rail36qa")
public final class RailProbe {
 static BlockPos b(int x,int y,int z){return new BlockPos(x,y,z);}
 static final BlockPos ROOT=b(0,88,3056), BARREL=b(3,90,3061), GAP=b(11,90,3063), WEST=b(2,90,3063), EAST=b(22,90,3063), ANCHOR=b(11,115,3076);
 static final UUID UID=UUID.fromString("36003600-0000-4000-8000-000000000036");
 static final List<BlockPos> ROUTE=List.of(b(11,115,3076),b(11,115,3075),b(11,115,3074),b(11,115,3073),b(11,114,3072),b(11,115,3071),b(11,115,3070),b(11,115,3069),b(11,116,3068),b(11,117,3067),b(11,118,3066),b(11,118,3065),b(12,118,3065),b(13,118,3065),b(14,118,3065),b(14,118,3064),b(14,118,3063),b(14,118,3062),b(13,119,3062),b(12,119,3062),b(11,118,3062),b(11,117,3062),b(11,116,3062),b(11,115,3062),b(11,114,3062),b(11,113,3062),b(11,112,3062),b(11,111,3062),b(11,110,3062),b(11,109,3062),b(11,108,3062),b(11,107,3062),b(11,106,3062),b(11,105,3062),b(11,104,3062),b(11,103,3062),b(11,102,3062),b(11,101,3062),b(11,100,3062),b(11,99,3063),b(11,99,3064),b(11,99,3065),b(11,99,3066),b(11,99,3067),b(10,99,3067),b(9,99,3067),b(8,99,3067),b(7,99,3067),b(6,99,3067),b(5,99,3067),b(4,99,3067),b(3,99,3067),b(3,98,3068),b(4,97,3068),b(5,96,3068),b(6,95,3068),b(7,94,3068),b(8,93,3068),b(9,92,3068),b(10,91,3068),b(10,90,3067),b(10,90,3066),b(10,90,3065),b(9,90,3065),b(8,90,3065),b(7,90,3065),b(6,90,3065),b(5,90,3065),b(4,90,3065),b(3,90,3065),b(2,90,3065),b(1,90,3065),b(1,90,3064),b(1,91,3063),b(1,90,3062),b(2,90,3062),b(3,90,3062));
 net.minecraft.world.entity.vehicle.Minecart cart; UUID cartId; boolean crossed; int stall,legs; 
 final String mode=System.getProperty("rail36.mode","");
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int phase,t,age,wi,moves,changed;List<BlockPos> path=List.of();
 static void ck(boolean ok,String s){if(!ok)throw new IllegalStateException(s);}
 static void say(String s){System.out.println("NATIVE_RAIL36 "+s);}
 public RailProbe(){if(Boolean.getBoolean("rail36.native")){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 void start(ServerStartedEvent e){try{
  ck(Set.of("warm","cold").contains(mode),"explicit mode");var s=e.getServer();
  ck(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Rail36Synthetic"),"disposable copy only");
  w=s.overworld();ck(w.getSeed()==12001L&&w.getForcedChunks().isEmpty(),"true seed no forced");
  p=new ServerPlayer(s,w,new GameProfile(UID,"Rail36QA"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
  s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);ck(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"ordinary Survival");
  if(mode.equals("warm")){ck(p.getInventory().isEmpty(),"no gifted items");p.teleportTo(w,ANCHOR.getX()+.5,ANCHOR.getY(),ANCHOR.getZ()+.5,0,0);w.getChunkSource().move(p);say("ONE_CONTROLLED_ADMISSION natural exterior admission outside root "+ANCHOR);}
  phase=1;
 }catch(Throwable e1){hold(e1);}}
 void drain(){wire.runPendingTasks();Object q;while((q=wire.readOutbound())!=null)try{
  if(q instanceof ClientboundPlayerPositionPacket pos)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
  else if(q instanceof ClientboundKeepAlivePacket ping)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(ping.getId()));
 }finally{ReferenceCountUtil.release(q);}}
 void crouch(boolean yes){p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,yes?ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY:ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));ck(p.isShiftKeyDown()==yes,"native crouch");}
 void next(int i){phase=i;t=0;wi=0;stall=0;}
 void go(int i,List<BlockPos> v){path=v;next(i);}
 static List<BlockPos> reverse(List<BlockPos> v){var r=new ArrayList<>(v);Collections.reverse(r);return r;}
 boolean ladder(BlockPos q){return w.hasChunkAt(q)&&w.getBlockState(q).is(Blocks.LADDER)&&w.getFluidState(q).isEmpty();}
 boolean space(BlockPos q){var st=w.getBlockState(q);return st.isAir()||st.is(Blocks.SNOW)||ladder(q);}
 boolean walk(){if(wi==path.size())return true;BlockPos pos=path.get(wi);ck(w.hasChunkAt(pos)&&w.isPositionEntityTicking(pos),"actual loaded "+pos);
  ck(++stall<80,"bounded node "+pos+" actual="+p.position());
  ck(space(pos)&&space(pos.above())&&(ladder(pos)||w.getBlockState(pos.below()).isFaceSturdy(w,pos.below(),Direction.UP)),"original dry feet/head/support "+pos);
  var st=w.getBlockState(pos);double snow=st.is(Blocks.SNOW)?st.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS)*.125:0; 
  Vec3 target=Vec3.atBottomCenterOf(pos).add(0,snow,0),old=p.position(),delta=target.subtract(old),flat=delta.multiply(1,0,1);
  if(flat.lengthSqr()<.012&&Math.abs(delta.y)<.17){stall=0;say("NATIVE_STAND phase="+phase+" index="+wi+" "+pos+" hp="+p.getHealth());wi++;return wi==path.size();}
  boolean descend=delta.y<-.05,climb=ladder(pos)||p.onClimbable();
  if(p.isShiftKeyDown())crouch(false);
  double dy=delta.y>.05?Math.min(climb?.18:.4,delta.y+.02):descend&&flat.lengthSqr()<.014?Math.max(climb?-.14:-.20,delta.y):0;
  var dest=old.add(flat.lengthSqr()<.012?Vec3.ZERO:flat.normalize().scale(Math.min(.14,flat.length()))).add(0,dy,0);
  if(!w.noCollision(p,p.getBoundingBox().move(dest.subtract(old)))){if(dy<=0)return false;dest=old.add(0,dy,0);if(!w.noCollision(p,p.getBoundingBox().move(dest.subtract(old))))return false;}
  p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(dest.x,dest.y,dest.z,dy==0&&!descend&&!climb));
  if(p.position().distanceToSqr(old)>.00002)moves++;
  return false;
 }
 void empty(){for(int i=0;i<9;i++)if(p.getInventory().getItem(i).isEmpty()){p.getInventory().selected=i;return;}throw new IllegalStateException("empty hands unavailable");}
 void click(BlockPos pos){var state=w.getBlockState(pos);var shape=state.getShape(w,pos,net.minecraft.world.phys.shapes.CollisionContext.of(p));
  for(var box:shape.toAabbs()){var point=box.getCenter().add(pos.getX(),pos.getY(),pos.getZ());var delta=point.subtract(p.getEyePosition());
   if(delta.length()>4.5)continue;var hit=w.clip(new ClipContext(p.getEyePosition(),point.add(delta.normalize().scale(.02)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
   if(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos)){ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction(),"native click "+pos);return;}}
  throw new IllegalStateException("no reachable outline "+pos);
 }
 RandomizableContainerBlockEntity barrel(){var be=w.getBlockEntity(BARREL);ck(be instanceof RandomizableContainerBlockEntity,"native barrel");return (RandomizableContainerBlockEntity)be;}
 void select(Item item){for(int i=0;i<9;i++)if(p.getInventory().getItem(i).is(item)){p.getInventory().selected=i;return;}throw new IllegalStateException("missing earned "+item);}
 int count(Item item){int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(item))n+=p.getInventory().getItem(i).getCount();return n;}
 void take(){var d=barrel().saveWithFullMetadata();ck(d.getString("LootTable").equals("riftstrata:chests/ancient/rail_repair")&&d.getLong("LootTableSeed")==3910320632194595870L,"unopened original barrel");empty();click(BARREL);ck(p.containerMenu!=p.inventoryMenu,"native menu");for(int i=0;i<27;i++)if(!p.containerMenu.getSlot(i).getItem().isEmpty()){ck(!p.containerMenu.quickMoveStack(p,i).isEmpty(),"real pickup");}p.closeContainer();ck(count(Items.POWERED_RAIL)==1&&count(Items.REDSTONE_TORCH)==1&&count(Items.MINECART)==1&&barrel().isEmpty(),"three original earned items");say("NATIVE_ORIGINAL_REPAIR_LOOT three items");}
 String hash(String text){try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception x){throw new IllegalStateException(x);}}
 String digest(){return hash(p.getInventory().save(new net.minecraft.nbt.ListTag()).toString()+"|"+barrel().saveWithFullMetadata().getList("Items",10)+"|"+cartId);}
 boolean powered(BlockPos q){var st=w.getBlockState(q);return st.is(Blocks.POWERED_RAIL)&&st.getValue(BlockStateProperties.POWERED);}
 boolean repaired(){return powered(GAP)&&w.getBlockState(GAP.north().above()).getValue(BlockStateProperties.LIT)&&w.getBlockState(GAP.north()).is(Blocks.REDSTONE_TORCH);}
 void place(BlockPos target,Item item){select(item);BlockPos floor=target.below();Vec3 aim=Vec3.atCenterOf(floor).add(0,.499,0),eye=p.getEyePosition();var hit=w.clip(new ClipContext(eye,aim.add(aim.subtract(eye).normalize().scale(.015)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));ck(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(floor)&&hit.getDirection()==Direction.UP&&eye.distanceToSqr(hit.getLocation())<=20.25,"original floor real ray "+target+" got "+hit);ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction()&&count(item)==0,"actual placement "+item);}
 void roots(){var ch=w.getChunkSource().getChunkNow(0,191);var type=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata","ancient_waystation"));ck(ch!=null&&ch.getStartForStructure(type)!=null&&ch.getStartForStructure(type).isValid(),"original root");}
 void mount(){ck(cart!=null&&cart.isAlive()&&cart.getPassengers().isEmpty()&&cart.distanceToSqr(p)<9&&p.hasLineOfSight(cart),"actual same accessible cart");empty();ck(p.interactOn(cart,InteractionHand.MAIN_HAND).consumesAction()&&p.getVehicle()==cart,"native interaction mounted original cart");}
 void launch(BlockPos rail,int ph){empty();click(rail.south());ck(powered(rail),"actual button powers adjacent rail");crossed=false;next(ph);}
 boolean arrived(boolean east){ck(p.getVehicle()==cart&&cart.getUUID().equals(cartId),"actual occupied same cart");if(east?cart.getX()>=16:cart.getX()<16)crossed=true;boolean end=(east?cart.getX()>22:cart.getX()<3)&&Math.abs(cart.getDeltaMovement().x)<.01;if(end){ck(crossed,"crossed native chunk edge");legs++;say("NATIVE_OCCUPIED_LEG "+legs+" "+cartId+" "+cart.position());}return end;}
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase==0)return;try{
 p.doTick();drain();t++;ck(++age<7000&&p.isAlive()&&w.getForcedChunks().isEmpty(),"bounded live actor");
 if(age%20==0&&p.getVehicle()==null){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
 if(!w.isPositionEntityTicking(BARREL)||!w.isPositionEntityTicking(EAST))return;
 switch(phase){
 case 1:if(t<80)return;roots();ck(p.position().distanceTo(Vec3.atBottomCenterOf(ANCHOR))<.25,"actual exterior");if(mode.equals("warm"))ck(w.getBlockState(GAP).isAir()&&w.getBlockState(GAP.north()).isAir(),"both original open repair sockets");go(2,ROUTE);break;
 case 2:if(walk()){if(mode.equals("warm")){take();go(3,List.of(b(4,90,3062),b(5,90,3062),b(5,90,3061),b(6,90,3061),b(7,90,3061),b(7,90,3062),b(8,90,3062),b(9,90,3062),b(10,90,3062)));}else{ck(repaired()&&barrel().isEmpty(),"cold repaired sockets and emptied original barrel");cartId=UUID.fromString(System.getProperty("rail36.cart",""));ck(w.getEntity(cartId) instanceof net.minecraft.world.entity.vehicle.Minecart,"same actual parked saved cart");cart=(net.minecraft.world.entity.vehicle.Minecart)w.getEntity(cartId);ck(digest().equals(System.getProperty("rail36.warmDigest","")),"same original actor inventory and cart");go(5,List.of(WEST.north()));}}break;
 case 3:if(walk()){place(GAP,Items.POWERED_RAIL);place(GAP.north(),Items.REDSTONE_TORCH);next(4);}break;
 case 4:if(t>=10){ck(repaired(),"actual torch power and repair lamp");go(5,List.of(b(9,90,3062),b(8,90,3062),b(7,90,3062),b(7,90,3061),b(6,90,3061),b(5,90,3061),b(5,90,3062),b(4,90,3062),b(3,90,3062),WEST.north()));}break;
 case 5:if(walk()){if(mode.equals("warm")){select(Items.MINECART);click(WEST);ck(count(Items.MINECART)==0,"original minecart used");var cs=w.getEntitiesOfClass(net.minecraft.world.entity.vehicle.Minecart.class,new AABB(WEST).inflate(2));ck(cs.size()==1,"one actual minecart");cart=cs.get(0);cartId=cart.getUUID();}mount();launch(WEST,6);}break;
 case 6:ck(t<400,"bounded east cart");if(arrived(true))launch(EAST,7);break;
 case 7:ck(t<400,"bounded west cart");if(arrived(false)){p.stopRiding();ck(p.getVehicle()==null,"native dismount");go(8,List.of(WEST.north(),b(3,90,3062)));}break;
 case 8:if(walk())go(9,reverse(ROUTE));break;
 case 9:if(walk()){ck(repaired()&&barrel().isEmpty()&&p.position().distanceTo(Vec3.atBottomCenterOf(ANCHOR))<.25,"same actual exterior full return");say((mode.equals("warm")?"WARM_PASS":"COLD_PASS")+" digest="+digest()+" cart="+cartId+" legs="+legs+" moves="+moves+" hp="+p.getHealth());finish();}break;
 }
 }catch(Throwable x){hold(x);}}
 void hold(Throwable x){say("HOLD phase="+phase+" tick="+age+" "+x);finish();}
 void finish(){phase=0;if(p!=null){if(p.containerMenu!=p.inventoryMenu)p.closeContainer();w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}say("STOP_NOW");}
}
