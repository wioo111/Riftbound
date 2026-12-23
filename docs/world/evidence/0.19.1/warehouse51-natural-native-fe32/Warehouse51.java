package privateqa.ecology;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.Container;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("warehouse51qa") public class Warehouse51 {
 static final long SEED=12001L;static final String WORLD="Warehouse51Synthetic";
 static final BlockPos TRACK=new BlockPos(13,91,3054), HOPPER=TRACK.below(), OUTPUT=new BlockPos(14,90,3054), START=new BlockPos(12,90,3057), STOCK_TRACK=new BlockPos(11,90,3051);
 static final UUID PLAYER=UUID.fromString("49505100-0000-4000-8000-0000000000a1"), SCOUT=UUID.fromString("49505100-0000-4000-8000-0000000000a2");
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; MinecartChest cart;
 long until,checkpoint; int phase; boolean scoutReady;
 static void ask(boolean test,String detail){if(!test)throw new IllegalStateException(detail);}
 static void log(String value){System.out.println("WAREHOUSE51_"+value);}
 public Warehouse51(){if(Boolean.getBoolean("riftstrata.qa.warehouse51")){MinecraftForge.EVENT_BUS.addListener(this::commands);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 void commands(RegisterCommandsEvent e){
  for(String s:List.of("scout","arm","cold"))e.getDispatcher().register(Commands.literal("warehouse51"+s).requires(c->c.getEntity()==null&&c.hasPermission(4)).executes(c->{
   try{w=c.getSource().getServer().overworld();ask(w.getSeed()==SEED&&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals(WORLD)&&w.getForcedChunks().isEmpty(),"authorized seed and no forced tickets");
   if(s.equals("scout")){ask(p==null,"one scout");join(SCOUT,new BlockPos(0,128,3056));log("SCOUT native player chunk residency");}
   if(s.equals("arm")){ask(p!=null&&p.getUUID().equals(SCOUT)&&scoutReady,"native residency scout");site();leave();join(PLAYER,START);phase=1;checkpoint=w.getGameTime()+8;}
   if(s.equals("cold")){ask(p==null,"fresh process");ask(java.nio.file.Files.isRegularFile(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(PLAYER+".dat")),"warm actor must exist");join(PLAYER,null);phase=8;checkpoint=w.getGameTime()+160;}
   }catch(Throwable t){fail(t);}
   return 1;
  }));
 }
 void join(UUID id,BlockPos at){
  var server=w.getServer(); p=new ServerPlayer(server,w,new GameProfile(id,id.equals(PLAYER)?"WarehouseWorker":"WarehouseScout"));
  if(at!=null)p.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
  var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
  server.getPlayerList().placeNewPlayer(c,p);server.getConnection().getConnections().add(c);
  ask(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"native survival");
 }
 void leave(){
  w.getServer().getConnection().getConnections().remove(p.connection.connection);
  w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;wire=null;
 }
 void pump(){wire.runPendingTasks();Object o;ClientboundPlayerPositionPacket pos=null;
  while((o=wire.readOutbound())!=null)try{
   if(o instanceof ClientboundPlayerPositionPacket q)pos=q;
   if(o instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
  }finally{ReferenceCountUtil.release(o);}
  if(pos!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
 }
 void site(){
  var ch=w.getChunkSource().getChunkNow(0,191);ask(ch!=null&&w.isPositionEntityTicking(STOCK_TRACK),"native FULL origin and entity-ticking track");
  var type=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata","ancient_waystation"));
  var start=ch.getStartForStructure(type);ask(start!=null&&start.isValid(),"valid natural ancient start");
  var parts=start.getPieces().stream().filter(PoolElementStructurePiece.class::isInstance).map(PoolElementStructurePiece.class::cast).filter(s->s.getElement().toString().contains("riftstrata:ancient/living_storage")).toList();
  ask(parts.size()==1&&parts.get(0).getPosition().equals(new BlockPos(9,89,3047))&&parts.get(0).getRotation()==Rotation.NONE,"exact same natural wing and transform");
  for(int z=3049;z<=3057;z++){var a=new BlockPos(12,90,z);ask(w.getBlockState(a).isAir()&&w.getBlockState(a.above()).isAir()&&w.getBlockState(a.below()).isFaceSturdy(w,a.below(),Direction.UP),"dry original aisle "+a);}
  for(var b:List.of(new BlockPos(14,90,3049),new BlockPos(13,90,3051),new BlockPos(14,90,3053)))ask(w.getBlockEntity(b) instanceof BarrelBlockEntity,"original barrels preserved "+b);
  ask(w.getBlockState(STOCK_TRACK).is(Blocks.RAIL)&&w.getBlockState(STOCK_TRACK).canSurvive(w,STOCK_TRACK),"stock center rail supported");
  log("SITE genuine original natural wing "+parts.get(0).getBoundingBox()+" hopper="+w.getBlockState(HOPPER)+" output="+w.getBlockState(OUTPUT));
 }
 BlockHitResult ray(BlockPos target,Vec3 goal){
  var eye=p.getEyePosition();var r=w.clip(new ClipContext(eye,goal,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
  ask(r.getType()==HitResult.Type.BLOCK&&r.getBlockPos().equals(target)&&eye.distanceToSqr(r.getLocation())<20,"real click ray to "+target+" got "+r.getType()+" pos="+r.getBlockPos()+" direction="+r.getDirection());
  return r;
 }
 int count(Container c,Item item){int n=0;for(int i=0;i<c.getContainerSize();i++){var s=c.getItem(i);if(s.is(item))n+=s.getCount();}return n;}
 MinecartChest cart(){
  var c=w.getEntitiesOfClass(MinecartChest.class,new AABB(TRACK).inflate(1.35),v->v.isAlive());
  ask(c.size()==1,"exactly one real cart");return c.get(0);
 }
 AbstractContainerMenu openCart(){
  ask(cart.isAlive()&&p.distanceToSqr(cart)<16&&p.hasLineOfSight(cart),"visible reached cart");
  var eye=p.getEyePosition();var point=cart.getBoundingBox().getCenter();
  var ray=w.clip(new ClipContext(eye,point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
  ask(ray.getType()==HitResult.Type.MISS&&cart.getBoundingBox().inflate(.03).clip(eye,point).isPresent(),"real actor to cart ray");
  p.interactOn(cart,InteractionHand.MAIN_HAND);
  ask(p.containerMenu instanceof ChestMenu,"actual chest minecart menu");return p.containerMenu;
 }
 void nativePlace(Item item,BlockPos target,Vec3 point,Direction face,BlockPos expected,Block block,boolean crouch){
  ask(p.getMainHandItem().isEmpty(),"no unrelated held item");
  var r=ray(target,point);ask(r.getDirection()==face,"native target face "+r);
  p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item));
  p.setShiftKeyDown(crouch);
  try {
   var use=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,r);
   ask(use.consumesAction()&&p.getMainHandItem().isEmpty()&&w.getBlockState(expected).is(block),"native player placement "+expected+" debit result="+use);
  }finally{p.setShiftKeyDown(false);}
  log("PLAYER_PLACED item="+item+" at="+expected+" realFace="+face);
 }
 void installDock(){
  for(var q:List.of(HOPPER,OUTPUT,TRACK,TRACK.above()))ask(w.getBlockState(q).isAir(),"additive dock requires native empty space "+q);
  var floor=OUTPUT.below();
  ask(w.getBlockState(floor).isFaceSturdy(w,floor,Direction.UP),"native warehouse floor support");
  nativePlace(Items.BARREL,floor,Vec3.atCenterOf(floor).add(0,.499,0),Direction.UP,OUTPUT,Blocks.BARREL,false);
  nativePlace(Items.HOPPER,OUTPUT,Vec3.atCenterOf(OUTPUT).add(-.499,.24,0),Direction.WEST,HOPPER,Blocks.HOPPER,true);
  ask(w.getBlockState(HOPPER).getValue(HopperBlock.FACING)==Direction.EAST,"native hopper faces receiver");
  nativePlace(Items.RAIL,HOPPER,Vec3.atCenterOf(HOPPER).add(-.43,.499,0),Direction.UP,TRACK,Blocks.RAIL,true);
  ask(w.getBlockState(TRACK).canSurvive(w,TRACK),"additive dock rail holds");
 }
 void placeCart(){
  ask(w.getEntitiesOfClass(MinecartChest.class,new AABB(TRACK).inflate(2)).isEmpty(),"no authored empty cart");
  var hit=ray(TRACK,Vec3.atLowerCornerOf(TRACK).add(.5,.03,.5));
  p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.CHEST_MINECART));
  var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
  ask(result.consumesAction()&&p.getMainHandItem().isEmpty(),"actual native chest minecart placement and debit");
  cart=cart();ask(count(cart,Items.BRICK)==0,"empty parked cart");log("CART uuid="+cart.getUUID()+" pos="+cart.position());
 }
 void fill(){
  for(int i=0;i<27;i++)ask(p.getInventory().add(new ItemStack(Items.BRICK,64)),"controlled brick testing stack "+i);
  var menu=openCart();
  for(int i=27;i<menu.slots.size();i++){
   if(menu.getSlot(i).getItem().is(Items.BRICK))menu.clicked(i,0,ClickType.QUICK_MOVE,p);
  }
  p.closeContainer();ask(count(cart,Items.BRICK)==1728,"actual native quick move filled all 27 cart slots");log("FULL actual placed cart native menu 1728="+count(cart,Items.BRICK));
 }
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||p==null)return;
  try{
   pump();
   if(phase==0){
    if(p.getUUID().equals(SCOUT)&&!scoutReady&&w.getChunkSource().getChunkNow(0,191)!=null&&w.isPositionEntityTicking(STOCK_TRACK)){
     site();scoutReady=true;log("SCOUT_READY");
    }
    return;
   }
   long now=w.getGameTime();if(now<checkpoint)return;
   ask(p.isAlive()&&p.level()==w,"actual living actor");
   if(phase==1){
    double z=p.getZ(); if(z>3054.55){double next=Math.max(3054.5,z-.22);
     p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(12.5,90,next,true));
     ask(Math.abs(p.getZ()-next)<.03&&p.getY()>=89.99,"real collision-backed aisle step rejected");return;
    }
    log("TRAVERSE native packet 3-block aisle entry-to-dock pos="+p.position());installDock();placeCart();phase=2;checkpoint=now+32;return;
   }
   boolean b=true;
   var h=w.getBlockEntity(HOPPER); var o=w.getBlockEntity(OUTPUT);
   if(phase==2){
    ask(count(cart,Items.BRICK)==0,"empty cart remains empty");
    if(b)ask(h instanceof HopperBlockEntity&&o instanceof BarrelBlockEntity&&count((Container)h,Items.BRICK)==0&&count((Container)o,Items.BRICK)==0,"natural empty hopper and receiver");
    else ask(h==null&&o==null,"exact unpatched absence");
    fill();phase=3;checkpoint=now+(b?200:100);until=now+300;return;
   }
   if(phase==3){
    if(!b){ask(count(cart,Items.BRICK)==1728&&h==null&&o==null,"control cart stays full without transfer");log("PASS A full cart unchanged and no loader");phase=0;return;}
    ask(h instanceof HopperBlockEntity&&o instanceof BarrelBlockEntity,"native authored containers");
    int c=count(cart,Items.BRICK),m=count((Container)h,Items.BRICK),r=count((Container)o,Items.BRICK);
    ask(c>0&&c<1728&&r>=12&&c+m+r==1728&&now<=until,"real sustained unload and conservation "+c+"/"+m+"/"+r);
    ask(p.getInventory().countItem(Items.BRICK)==0,"no item reward");
    log("PASS B warm uuid="+cart.getUUID()+" cart="+c+" hopper="+m+" output="+r+" hp="+p.getHealth()+"; stop clean and cold sample not yet claimed");phase=0;return;
   }
   if(phase==8){
    site();cart=cart();ask(h instanceof HopperBlockEntity&&o instanceof BarrelBlockEntity&&p.distanceToSqr(cart)<16,"native saved actor and storage trio");
    int c=count(cart,Items.BRICK),m=count((Container)h,Items.BRICK),r=count((Container)o,Items.BRICK);
    ask(c>0&&r>=12&&c+m+r==1728,"conservation after cold");
    log("COLD_BEGIN uuid="+cart.getUUID()+" cart="+c+" hopper="+m+" output="+r);phase=9;checkpoint=now+100;coldOutput=r;return;
   }
   if(phase==9){
    var hit=ray(OUTPUT,Vec3.atCenterOf(OUTPUT).add(0,.48,0));
    var use=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    ask(use.consumesAction()&&p.containerMenu instanceof ChestMenu,"real receiving barrel menu");
    var menu=p.containerMenu;var receive=(BarrelBlockEntity)o;int c=count(cart,Items.BRICK),m=count((Container)h,Items.BRICK),r=count(receive,Items.BRICK);
    ask(r>coldOutput&&c+m+r==1728,"continued flow after cold");
    int empty=0;for(int i=0;i<27;i++)if(menu.getSlot(i).getItem().isEmpty())empty++;
    ask(empty>0&&r<64,"cold bounded partial output for saturation probe");
    filler=empty*64;
    for(int i=0;i<empty;i++)ask(p.getInventory().add(new ItemStack(Items.COBBLESTONE,64)),"controlled ordinary filler");
    for(int i=27;i<menu.slots.size();i++)if(menu.getSlot(i).getItem().is(Items.COBBLESTONE))menu.clicked(i,0,ClickType.QUICK_MOVE,p);
    p.closeContainer();ask(count(receive,Items.COBBLESTONE)==filler,"native menu filled every originally empty receiving slot");
    phase=10;checkpoint=now+180;until=now+650;return;
   }
   if(phase==10){
    int c=count(cart,Items.BRICK),m=count((Container)h,Items.BRICK),r=count((Container)o,Items.BRICK);
    ask(c+m+r==1728&&now<=until,"cold backpressure probe bounded and conservative");
    if(r<64)return;
    ask(count((Container)o,Items.COBBLESTONE)==filler&&filler+r==1728,"actual receiver capacity occupied");
    log("CAPACITY full receiver 1728 total, brick="+r+" filler="+filler+" cart="+c+" hopper="+m);
    phase=11;checkpoint=now+120;return;
   }
   if(phase==11){
    var receive=(BarrelBlockEntity)o;
    ask(count(receive,Items.BRICK)==64&&count(receive,Items.COBBLESTONE)==filler,"120 tick full destination stable");
    var hit=ray(OUTPUT,Vec3.atCenterOf(OUTPUT).add(0,.48,0));
    var use=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    ask(use.consumesAction()&&p.containerMenu instanceof ChestMenu,"native reopen output");
    var menu=p.containerMenu;
    for(int i=0;i<27;i++)if(menu.getSlot(i).getItem().is(Items.COBBLESTONE))menu.clicked(i,0,ClickType.QUICK_MOVE,p);
    p.closeContainer();ask(p.getInventory().countItem(Items.COBBLESTONE)==filler&&count(receive,Items.COBBLESTONE)==0,"real filler withdrawal");
    phase=12;checkpoint=now+100;return;
   }
   if(phase==12){
    int c=count(cart,Items.BRICK),m=count((Container)h,Items.BRICK),r=count((Container)o,Items.BRICK);
    ask(r>64&&c+m+r==1728,"movement resumes after real capacity release");
    var hit=ray(OUTPUT,Vec3.atCenterOf(OUTPUT).add(0,.48,0));
    var use=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    ask(use.consumesAction()&&p.containerMenu instanceof ChestMenu,"real native output retrieval menu");
    var menu=p.containerMenu;
    for(int i=0;i<27;i++)if(menu.getSlot(i).getItem().is(Items.BRICK))menu.clicked(i,0,ClickType.QUICK_MOVE,p);
    p.closeContainer();ask(p.getInventory().countItem(Items.BRICK)==r&&count((Container)o,Items.BRICK)==0,"real brick withdrawal from receiver");
    log("PASS B cold uuid="+cart.getUUID()+" releasedCapacity="+filler+" resumed="+r+" nativeInventory="+p.getInventory().countItem(Items.BRICK));phase=0;
   }
  }catch(Throwable t){fail(t);}
 }
 int coldOutput,filler;
 void fail(Throwable t){log("HOLD "+t);phase=0;}
}
