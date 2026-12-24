package privateqa.archive19;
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
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("archive19qa")
public final class ArchiveProbe {
 static final BlockPos ROOT=b(0,88,3056), SENSOR=b(15,99,3062), DISP=b(15,99,3063), SUP=b(17,99,3062), DUST=b(17,99,3063), LEVER=b(16,99,3063), DOOR=b(19,99,3063), WOOL=b(14,99,3065);
 static final UUID UUID_USER=UUID.fromString("19003600-0000-4000-8000-000000001936");
 final String mode=System.getProperty("archive19.mode","");
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; int phase, age, t, wi, movements, impact, arrows, activeTicks, fourthStart,ordinarySteps,walkStartSteps; double hitDist; List<BlockPos> path=List.of();
 static BlockPos b(int x,int y,int z){return new BlockPos(x,y,z);}
 static BlockPos f(int x,int z){return b(x,99,z);}
 static void ck(boolean yes,String s){if(!yes)throw new IllegalStateException(s);}
 static void say(String s){System.out.println("NATIVE_ARCHIVE19 "+s);}
 public ArchiveProbe(){if(Boolean.getBoolean("archive19.native")){
  MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);MinecraftForge.EVENT_BUS.addListener(this::impact);MinecraftForge.EVENT_BUS.addListener(this::joined);MinecraftForge.EVENT_BUS.addListener(this::gameEvent);
 }}
 void gameEvent(VanillaGameEvent e){if(p==null||e.getLevel()!=w||e.getCause()!=p)return;
  if(e.getVanillaEvent()==GameEvent.STEP){if(!p.isShiftKeyDown())ordinarySteps++;say("NATIVE_EVENT STEP phase="+phase+" shift="+p.isShiftKeyDown()+" pos="+e.getEventPosition()+" walkDist="+p.walkDist+" moveDist="+p.moveDist);}
  if(e.getVanillaEvent()==GameEvent.PROJECTILE_SHOOT||e.getVanillaEvent()==GameEvent.PROJECTILE_LAND)say("NATIVE_EVENT projectile phase="+phase+" pos="+e.getEventPosition());
 }
 void joined(EntityJoinLevelEvent e){if(p!=null&&e.getLevel()==w&&e.getEntity() instanceof net.minecraft.world.entity.projectile.Arrow a&&a.getOwner()==null&&a.position().distanceTo(Vec3.atCenterOf(DISP))<2){arrows++;say("NATIVE_DISPENSER_ARROW uuid="+a.getUUID()+" count="+arrows+" pos="+a.position());}}
 void impact(ProjectileImpactEvent e){if(p!=null&&e.getProjectile() instanceof Snowball sb&&sb.getOwner()==p&&e.getRayTraceResult().getType()!=HitResult.Type.MISS){
   impact++;hitDist=e.getRayTraceResult().getLocation().distanceTo(Vec3.atCenterOf(SENSOR));say("NATIVE_SNOWBALL_IMPACT pos="+e.getRayTraceResult().getLocation()+" dist="+hitDist+" uuid="+sb.getUUID());
 }}
 void start(ServerStartedEvent e){try{
  ck(Set.of("warm","cold").contains(mode),"mode");var s=e.getServer();
  ck(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Archive19Synthetic"),"disposable world");
  w=s.overworld();ck(w.getSeed()==12001L&&w.getForcedChunks().isEmpty(),"natural donor");
  p=new ServerPlayer(s,w,new GameProfile(UUID_USER,"Archive19QA"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
  s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);p.setGameMode(GameType.SURVIVAL);
  // Single initial position on actual wool, cold same actor must not be repositioned.
  if(mode.equals("warm")){ck(p.getInventory().isEmpty(),"fresh actor");p.teleportTo(w,13.5,99,3066.5,0,0);w.getChunkSource().move(p);p.getInventory().setItem(0,new ItemStack(Items.SNOWBALL,1));say("CONTROL initial actor wool stance and one ordinary snowball only");}
  phase=1;
 }catch(Throwable x){hold(x);}}
 void drain(){wire.runPendingTasks();Object q;while((q=wire.readOutbound())!=null)try{
  if(q instanceof ClientboundPlayerPositionPacket pos)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
  else if(q instanceof ClientboundKeepAlivePacket ping)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(ping.getId()));
 }finally{ReferenceCountUtil.release(q);}}
 void next(int i){phase=i;t=0;wi=0;}
 void walkTo(int i,BlockPos... points){path=List.of(points);next(i);}
 void crouch(boolean yes){p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,yes?ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY:ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));ck(p.isShiftKeyDown()==yes,"native shift state");}
 boolean walk(){if(wi==path.size())return true;BlockPos pos=path.get(wi);ck(w.hasChunkAt(pos)&&w.isPositionEntityTicking(pos),"loaded path "+pos);
  Vec3 target=Vec3.atBottomCenterOf(pos),delta=target.subtract(p.position());ck(Math.abs(delta.y)<.16,"level floor");
  Vec3 flat=delta.multiply(1,0,1);if(flat.lengthSqr()<.014){wi++;return wi==path.size();}
  var old=p.position();var dest=old.add(flat.normalize().scale(Math.min(.13,flat.length())));
  ck(w.noCollision(p,p.getBoundingBox().move(dest.subtract(old))),"actual dry route collision "+dest);
  p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(dest.x,dest.y,dest.z,true));if(p.position().distanceToSqr(old)>.00002)movements++;
  return false;
 }
 int ammo(){var tile=w.getBlockEntity(DISP);ck(tile instanceof DispenserBlockEntity,"original dispenser");var d=(DispenserBlockEntity)tile;int n=0;for(int i=0;i<d.getContainerSize();i++)if(d.getItem(i).is(Items.ARROW))n+=d.getItem(i).getCount();return n;}
 boolean door(){return w.getBlockState(DOOR).getValue(BlockStateProperties.OPEN);}
 void unchanged(int expected){ck(ammo()==expected,"native ammo expected "+expected+" got "+ammo());}
 void select(Item item){for(int i=0;i<9;i++)if(p.getInventory().getItem(i).is(item)){p.getInventory().selected=i;return;}throw new IllegalStateException("earned item absent "+item);}
 void empty(){for(int i=0;i<9;i++)if(p.getInventory().getItem(i).isEmpty()){p.getInventory().selected=i;return;}throw new IllegalStateException("empty hand unavailable");}
 void click(BlockPos pos){var state=w.getBlockState(pos);var shape=state.getShape(w,pos,net.minecraft.world.phys.shapes.CollisionContext.of(p));
  for(var box:shape.toAabbs()){var point=box.getCenter().add(pos.getX(),pos.getY(),pos.getZ());var delta=point.subtract(p.getEyePosition());
   if(delta.length()>4.5)continue;var hit=w.clip(new ClipContext(p.getEyePosition(),point.add(delta.normalize().scale(.02)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
   if(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos)){ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction(),"actual click "+pos);return;}}
  throw new IllegalStateException("no visible outline "+pos);
 }
 void place(BlockPos at,Item item){select(item);BlockPos base=at.below();Vec3 eye=p.getEyePosition(),point=Vec3.atCenterOf(base).add(0,.51,0);var hit=w.clip(new ClipContext(eye,point.subtract(0,.04,0),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
  ck(eye.distanceTo(point)<4.5&&hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(base)&&hit.getDirection()==Direction.UP,"native top-face hit "+at+" "+hit);
  ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction(),"native placement");
 }
 void takeSupplies(){empty();click(SUP);ck(p.containerMenu!=p.inventoryMenu&&p.containerMenu.slots.size()>=27,"real supply menu");int dust=0,wool=0;
  for(int i=0;i<27;i++){var stack=p.containerMenu.getSlot(i).getItem();if(stack.is(Items.REDSTONE)||stack.is(Items.YELLOW_WOOL)){if(stack.is(Items.REDSTONE))dust+=stack.getCount();else wool+=stack.getCount();ck(!p.containerMenu.quickMoveStack(p,i).isEmpty(),"native pickup");}}
  p.closeContainer();ck(dust==3&&wool==3,"original guaranteed normal supplies");say("NATIVE_SUPPLY redstone="+dust+" wool="+wool);
 }
 void verifyRoot(){var ch=w.getChunkSource().getChunkNow(ROOT.getX()>>4,ROOT.getZ()>>4);var type=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata","ancient_waystation"));
  ck(ch!=null&&ch.getStartForStructure(type)!=null&&ch.getStartForStructure(type).isValid(),"natural root");
  ck(w.getBlockState(SENSOR).is(Blocks.SCULK_SENSOR)&&w.getBlockState(DISP).is(Blocks.DISPENSER)&&w.getBlockState(DOOR).is(Blocks.IRON_DOOR),"actual original blocks");
 }
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase==0)return;try{
  p.doTick();drain();t++;ck(++age<2400&&p.isAlive()&&w.getForcedChunks().isEmpty(),"bounded native actor");
  if(age%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
  if(!w.isPositionEntityTicking(SENSOR)||!w.isPositionEntityTicking(DOOR))return;
  if(w.getBlockState(SENSOR).hasProperty(net.minecraft.world.level.block.SculkSensorBlock.PHASE)&&w.getBlockState(SENSOR).getValue(net.minecraft.world.level.block.SculkSensorBlock.PHASE)==net.minecraft.world.level.block.state.properties.SculkSensorPhase.ACTIVE)activeTicks++;
  switch(phase){
   case 1:if(t<80)return;verifyRoot();if(mode.equals("cold")){unchanged(0);ck(!door()&&w.getBlockState(DUST).isAir()&&w.getBlockState(WOOL).is(Blocks.YELLOW_WOOL),"cold real edits same end state");say("COLD_PASS actor="+p.getUUID()+" pos="+p.position());finish();return;}
    unchanged(3);ck(!door()&&w.getBlockState(DUST).isAir(),"original broken gate");crouch(true);walkTo(2,f(14,3066));break;
   case 2:if(walk()){crouch(false);walkTo(3,f(13,3066),f(14,3066));}break;
   case 3:if(walk()){next(4);}break;
   case 4:if(t>=70){unchanged(3);say("NATIVE_WOOL quiet crouch and ordinary wool motion ammo3");crouch(true);walkTo(5,f(14,3065),f(14,3064),f(13,3064));}break;
   case 5:if(walk()){next(6);}break;
   case 6:if(t>=70){unchanged(3);say("NATIVE_CROUCH stone no shot");crouch(false);walkStartSteps=ordinarySteps;walkTo(7,f(14,3064),f(15,3064),f(16,3064),f(17,3064));}break;
   case 7:if(ammo()<3||walk()){crouch(true);next(8);}break;
   case 8:if(t>=70){ck(ordinarySteps>walkStartSteps,"ordinary route produced real STEP, not just movement stats");unchanged(2);say("NATIVE_STEP ammo3->2");walkTo(9,f(16,3064),f(15,3064),f(14,3064),f(13,3064),f(12,3064),f(11,3064),f(10,3064),f(9,3064),f(8,3064),f(7,3064),f(6,3064));}break;
   case 9:if(walk())next(10);break;
   case 10:if(t>=70){unchanged(2);ck(p.distanceToSqr(Vec3.atCenterOf(SENSOR))>64,"launch outside sensor range");select(Items.SNOWBALL);p.setYRot(-90);p.setXRot(9);ck(p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND).consumesAction(),"native throw");next(11);}break;
   case 11:if(t>=90){ck(impact==1&&hitDist<8,"real own snowball landed within original range");unchanged(1);say("NATIVE_LURE ammo2->1 actual unique impact");walkTo(12,f(7,3064),f(8,3064),f(9,3064),f(10,3064),f(11,3064),f(12,3064),f(13,3064));}break;
   case 12:if(walk())next(13);break;
   case 13:if(t>=70){unchanged(1);crouch(false);walkStartSteps=ordinarySteps;walkTo(14,f(14,3064),f(15,3064),f(16,3064),f(17,3064));}break;
   case 14:if(ammo()<1||walk()){crouch(true);next(15);}break;
   case 15:if(t>=70){ck(ordinarySteps>walkStartSteps,"third real ordinary STEP");unchanged(0);ck(arrows==3,"three real original arrows");fourthStart=activeTicks;say("NATIVE_THIRD ammo1->0");crouch(false);walkStartSteps=ordinarySteps;walkTo(16,f(16,3064),f(15,3064),f(14,3064),f(13,3064));}break;
   case 16:if(walk()){crouch(true);next(17);}break;
   case 17:if(t>=70){unchanged(0);ck(ordinarySteps>walkStartSteps&&activeTicks>fourthStart&&arrows==3,"fourth actual sensor activation without arrow");say("NATIVE_FOURTH exhausted actual activeTicks="+(activeTicks-fourthStart));walkTo(18,f(14,3064),f(15,3064),f(16,3064),f(17,3064));}break;
   case 18:if(walk()){crouch(false);takeSupplies();place(DUST,Items.REDSTONE);ck(w.getBlockState(DUST).is(Blocks.REDSTONE_WIRE),"native repaired wire");empty();click(LEVER);next(19);}break;
   case 19:if(t>=8){ck(door(),"actual powered archive door");say("NATIVE_GATE repaired open");empty();
     var hit=w.clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(DUST).subtract(0,.43,0),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));ck(hit.getBlockPos().equals(DUST),"visible wire break");
     p.gameMode.handleBlockBreakAction(DUST,ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,hit.getDirection(),w.getMaxBuildHeight(),1);next(20);}break;
   case 20:if(t>=10){ck(w.getBlockState(DUST).isAir()&&!door(),"native broken wire closes door");say("NATIVE_GATE broken closed");walkTo(21,f(16,3064),f(15,3064),f(14,3064),f(13,3064),f(13,3065));}break;
   case 21:if(walk()){place(WOOL,Items.YELLOW_WOOL);ck(w.getBlockState(WOOL).is(Blocks.YELLOW_WOOL),"earned ordinary wool placed");walkTo(22,f(13,3064),f(14,3064),f(15,3064),f(16,3064),f(17,3064),f(18,3064),f(18,3065),f(19,3065),f(20,3065),f(21,3065));}break;
   case 22:if(walk()){ck(!door()&&ammo()==0,"bypass closed gate");say("WARM_PASS native bypass movements="+movements+" health="+p.getHealth()+" final="+p.position());finish();}break;
  }
 }catch(Throwable x){hold(x);}}
 void hold(Throwable x){say("HOLD phase="+phase+" tick="+age+" realOrdinarySteps="+ordinarySteps+" sensorActiveTicks="+activeTicks+" arrows="+arrows+" "+x);finish();}
 void finish(){phase=0;if(p!=null){if(p.containerMenu!=p.inventoryMenu)p.closeContainer();w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}say("STOP_NOW");}
}
