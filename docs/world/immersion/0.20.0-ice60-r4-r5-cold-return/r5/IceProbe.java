package privateqa.ice60;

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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("ice60qa") public final class IceProbe {
 record Site(String name,int[] barrel,int[][] route,String missing){}
 static final List<Site> SITES=List.of(new Site("ice",new int[]{5437,94,3648},new int[][]{
 {5435,99,3649},{5436,99,3649},{5436,98,3649},{5436,97,3649},{5436,96,3649},{5436,95,3649},{5436,94,3649},{5435,94,3649},{5435,94,3648},{5435,94,3647},{5435,94,3648},{5436,94,3648}
 },"record_snowline"));
 static final UUID ID=UUID.fromString("26000000-0000-4000-8000-000060050119");
 static final BlockPos ORIGIN=new BlockPos(5435,99,3649);
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; Connection conn;
 int site,index=0,direction=1,ticks,stalled,nativeMoves,nativeClimb,nodeTicks; double minHp=20; boolean active,preflight,initialEscape=false,lampValidated;long lampWait=-1;
 final String mode=System.getProperty("ice60.mode",""); String digest="";
 final Set<String> opened=new LinkedHashSet<>(),acquired=new LinkedHashSet<>();
 static void require(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 static void log(String s){System.out.println("NATIVE_ICE60 "+s);}
 static BlockPos at(int[] a){return new BlockPos(a[0],a[1],a[2]);}
 public IceProbe(){if(Boolean.getBoolean("ice60qa")){
  var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);
 }}
 void start(ServerStartedEvent e){
  try {
   var server=e.getServer();w=server.overworld();
   require(server.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Ice60Synthetic")
    &&w.getSeed()==-50119&&w.players().isEmpty()&&w.getForcedChunks().isEmpty()&&mode.equals("resume")
    &&java.nio.file.Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat")),"private same untouched seed and ordinary mode");
   p=new ServerPlayer(server,w,new GameProfile(ID,"IceProbe"));
   conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
   server.getPlayerList().placeNewPlayer(conn,p);server.getConnection().getConnections().add(conn);
   require(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getHealth()==20&&p.position().distanceTo(new Vec3(5435.5,94.0,3647.540000000002))<.01,"same exact original saved R4 actor and position; no initial reposition");
   require(digest().equals(System.getProperty("ice60.warmDigest","")),"same original R4 loot, gear and inventory");
   holdLadder(false);w.getChunkSource().move(p);index=10;direction=1;
   active=true;log("START private R5 cold same saved actor pos="+p.position()+" digest="+digest()+" no teleport, original barrel already spent");
  } catch(Throwable t){finish(false,"setup "+t);}
 }
 void holdLadder(boolean on){if(p.isShiftKeyDown()!=on)p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,on?ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY:ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));require(p.isShiftKeyDown()==on,"native hold/release ladder");}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();Object x;while((x=wire.readOutbound())!=null)try{
  if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
  else if(x instanceof ClientboundPlayerPositionPacket t)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
 }finally{ReferenceCountUtil.release(x);}}
 static String key(ItemStack s){return ForgeRegistries.ITEMS.getKey(s.getItem())+"|"+s.getOrCreateTag().copy();}
 Map<String,Integer> stock(){Map<String,Integer> a=new TreeMap<>();for(ItemStack s:p.getInventory().items)if(!s.isEmpty())a.merge(key(s.copy()),s.getCount(),Integer::sum);return a;}
 void loot(Site c){
  BlockPos u=at(c.barrel());require(!opened.contains(c.name()),"never independently reroll cache");
  var entity=w.getBlockEntity(u);require(entity instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity,"native barrel loaded "+u);
  var raw=entity.saveWithoutMetadata();
  if(mode.equals("resume")){require(!raw.contains("LootTable")&&raw.getList("Items",10).isEmpty(),"same original spent barrel");var before=stock();var eye=p.getEyePosition();var hit=w.clip(new ClipContext(eye,Vec3.atCenterOf(u),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));require(hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&hit.getBlockPos().equals(u),"actual cold re-open ray");require(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction()&&p.containerMenu!=p.inventoryMenu,"native cold barrel open");for(int k=0;k<27;k++)require(p.containerMenu.getSlot(k).getItem().isEmpty(),"cold no refill");p.closeContainer();require(before.equals(stock()),"cold no new items");opened.add(c.name());log("COLD_REOPEN_EMPTY "+u);return;}
  String table="riftstrata:chests/crafts/ice_temple_record";
  require(raw.getString("LootTable").equals(table)&&raw.contains("LootTableSeed",4)&&raw.getLong("LootTableSeed")==2351166111727656350L&&!raw.contains("Items"),"authored original untouched loot "+u);
  var eye=p.getEyePosition();var hit=w.clip(new ClipContext(eye,Vec3.atCenterOf(u),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
  require(hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&hit.getBlockPos().equals(u)&&eye.distanceToSqr(hit.getLocation())<=20.25,"true visible in reach "+u+" hit="+hit);
  var old=stock();var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
  require(result.consumesAction()&&p.containerMenu!=p.inventoryMenu&&p.containerMenu.slots.size()==63,"true original native barrel menu");
  Map<String,Integer> expected=new TreeMap<>(old); List<String> items=new ArrayList<>(); boolean desired=false;
  for(int k=0;k<27;k++){
   ItemStack item=p.containerMenu.slots.get(k).getItem().copy();if(item.isEmpty())continue;
   String id=String.valueOf(ForgeRegistries.ITEMS.getKey(item.getItem()));
   if(id.startsWith("riftstrata:"))acquired.add(id);
   if(id.equals("riftstrata:"+c.missing()))desired=true;
   items.add(item.save(new net.minecraft.nbt.CompoundTag()).toString());
   expected.merge(key(item.copy()),item.getCount(),Integer::sum);
   require(!p.containerMenu.quickMoveStack(p,k).isEmpty()&&p.containerMenu.slots.get(k).getItem().isEmpty(),"native slot transfer fully completed "+k);
  }
  p.closeContainer();require(expected.equals(stock()),"full tagged item inventory delta after original rolls");
  log("LOOT "+c.name()+" pos="+u+" table="+table+" nativeItems="+items+" desired="+c.missing()+" found="+desired+" originalOpenOnce=true");
  var empty=entity.saveWithoutMetadata();require(!empty.contains("LootTable")&&empty.getList("Items",10).isEmpty(),"loot persisted spent");
  p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
  require(p.containerMenu!=p.inventoryMenu&&p.containerMenu.slots.size()==63,"ordinary re-open without any RNG");
  for(int k=0;k<27;k++)require(p.containerMenu.slots.get(k).getItem().isEmpty(),"opened cache cannot refill");
  p.closeContainer();require(expected.equals(stock()),"reopen no item duplication");opened.add(c.name());log("REOPEN_EMPTY "+c.name()+" pos="+u);
 }
 void leverAndWater(){
  var lever=new BlockPos(5436,95,3647);var lamp=new BlockPos(5436,95,3646);
  var powered=net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;
  var lit=net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
  require(w.getBlockState(lever).is(net.minecraft.world.level.block.Blocks.LEVER)&&w.getBlockState(lamp).is(net.minecraft.world.level.block.Blocks.REDSTONE_LAMP),"actual stock lamp and lever");
  boolean a=w.getBlockState(lever).getValue(powered), b=w.getBlockState(lamp).getValue(lit);
  require(a==mode.equals("resume")&&b==mode.equals("resume"),"actual persisted control state");
  var eye=p.getEyePosition();BlockHitResult hit=null;
  seek:for(double x:new double[]{.2,.5,.8})for(double y:new double[]{.15,.4,.65,.85})for(double z:new double[]{.2,.5,.8}){
    var e=Vec3.atLowerCornerOf(lever).add(x,y,z);
    var r=w.clip(new ClipContext(eye,e,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
    if(r.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&r.getBlockPos().equals(lever)&&eye.distanceToSqr(r.getLocation())<20.25){hit=r;break seek;}
  }
  require(hit!=null,"true vanilla lever collision hit");
  var use=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
  require(use.consumesAction()&&w.getBlockState(lever).getValue(powered)==!a&&w.getBlockState(lamp).getValue(lit)==!b,"physical switch changes native lamp");
  for(int z=3642;z<=3644;z++)require(w.getFluidState(new BlockPos(5437,94,z)).isSource(),"natural isolated stock water "+z);
  log("NATIVE_LEVER_AND_WATER vanillaSwitchPowered="+!a+" lamp="+!b+" blueIceReturnAndBypass observedWaterSources=3");
 }
 void tick(TickEvent.LevelTickEvent e){
  if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
  try {
   ticks++;drain();minHp=Math.min(minHp,p.getHealth());
   require(ticks<1400&&p.getHealth()>=9&&p.isAlive()&&w.getForcedChunks().isEmpty(),"survival/elapsed/no force gate HP="+p.getHealth());
   p.doTick();
   if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
   if(!w.isPositionEntityTicking(p.blockPosition())){require(ticks<120,"cold actual ladder chunk not ticking");return;}
   if(!preflight){
    var chunk=w.getChunkSource().getChunkNow(340,227);if(chunk==null)return;
    var reg=w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
    require(chunk.getAllStarts().values().stream().anyMatch(st->st.isValid()&&"riftstrata:shallow_ice_temple".equals(String.valueOf(reg.getKey(st.getStructure())))),"same natural FULL start");
    require(chunk.getAllStarts().values().stream().anyMatch(st->st.isValid()&&st.getPieces().stream().anyMatch(pc->pc instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pool&&pool.getElement().toString().contains("micro_ice_temple_1")&&pool.getRotation()==net.minecraft.world.level.block.Rotation.CLOCKWISE_90&&pool.getPosition().equals(new BlockPos(5439,93,3640)))),"same exact current original v1");
    if(mode.equals("resume"))require(digest().equals(System.getProperty("ice60.warmDigest","")),"cold exact original inventory");
    require(w.getBlockState(new BlockPos(5436,98,3649)).is(Blocks.LADDER)&&w.getFluidState(new BlockPos(5436,98,3649)).isEmpty(),"actual original upper ladder");preflight=true;
   }
   if(!lampValidated){
    var lever=new BlockPos(5436,95,3647);var lamp=new BlockPos(5436,95,3646);
    if(!w.isPositionEntityTicking(lamp))return;
    require(w.getBlockState(lever).is(Blocks.LEVER)&&!w.getBlockState(lever).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)&&w.getBlockState(lamp).is(Blocks.REDSTONE_LAMP),"same already-off original lever, no further click");
    if(lampWait<0){lampWait=w.getGameTime();log("COLD_LAMP_WAIT game="+lampWait+" lit="+w.getBlockState(lamp).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)+" original R4 scheduled off tick retained");}
    if(w.getGameTime()-lampWait<8)return;
    require(!w.getBlockState(lamp).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT),"actual original scheduled lamp off after native tick, no synthetic toggle");
    for(int z=3642;z<=3644;z++)require(w.getFluidState(new BlockPos(5437,94,z)).isSource(),"same actual original isolated source water");
    for(int z=3647;z<=3649;z++)require(w.getBlockState(new BlockPos(5435,93,z)).is(Blocks.BLUE_ICE),"same natural blue ice tread");
    lampValidated=true;log("COLD_LAMP_OFF actual original lever false and lamp false after "+(w.getGameTime()-lampWait)+" native ticks; three source waters intact, no duplicate click");
   }
   if(p.isUsingItem())return;
   if(p.getHealth()<15&&p.getFoodData().needsFood()&&p.getInventory().getItem(1).is(Items.BREAD)){
    p.getInventory().selected=1;if(p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND).consumesAction())return;
   }
   p.getInventory().selected=0;
   if(site>=SITES.size()){require(p.blockPosition().equals(ORIGIN)&&opened.size()==1&&lampValidated&&nativeMoves>0&&nativeClimb>0&&digest().equals(System.getProperty("ice60.warmDigest","")),"single ice temple native loop returned original inventory exact");finish(true,"original cold escape plus genuine empty-barrel revisit and return");return;}
   Site c=SITES.get(site);BlockPos q=at(c.route()[index]);
   require(w.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4)!=null&&w.getFluidState(q).isEmpty()&&w.getFluidState(q.above()).isEmpty(),"real loaded dry path "+q);
   require(++nodeTicks<60,"bounded waypoint index="+index+" direction="+direction+" at="+q+" actual="+p.position()+" onClimbable="+p.onClimbable());
   var goal=Vec3.atBottomCenterOf(q);
   // One-layer natural snow has no raised collision floor in 1.20.1.
   // The air at the ladder lip likewise uses y99, never a synthetic +.125 target.
   Vec3 old=p.position(),delta=goal.subtract(old),flat=delta.multiply(1,0,1);
   boolean climb=p.onClimbable()||w.getBlockState(q).is(Blocks.LADDER);
   boolean upperLip=direction<0&&index==0&&flat.lengthSqr()>=.012&&p.onClimbable()&&Math.abs(old.x-5436.5)<.35&&Math.abs(old.z-3649.5)<.15;
   if(flat.lengthSqr()<.012&&Math.abs(delta.y)<.17){
    if(direction<0&&index==0){holdLadder(false);p.move(MoverType.PLAYER,new Vec3(0,-.20,0));require(p.onGround()&&p.blockPosition().equals(ORIGIN),"real grounded return outside dry shaft");}
    log("STEP "+c.name()+" goal="+q+" actual="+p.position()+" direction="+direction+" hp="+p.getHealth()+" waypointTicks="+nodeTicks+" onClimbable="+p.onClimbable());
    stalled=0;nodeTicks=0;
    if(direction>0&&index==9){for(int z=3647;z<=3649;z++)require(w.getBlockState(new BlockPos(5435,93,z)).is(Blocks.BLUE_ICE),"actual original blue ice tread "+z);leverAndWater();}
    if(direction>0&&index==c.route().length-1){loot(c);direction=-1;index--;return;}
    if(direction<0&&index==0){require(p.blockPosition().equals(ORIGIN),"physical route returns to original street");
     if(initialEscape){require(digest().equals(System.getProperty("ice60.warmDigest","")),"no loss or grants during genuine cold escape");initialEscape=false;direction=1;index=1;log("COLD_ESCAPE_PASS original exterior HP="+p.getHealth()+" retained same R3 original loot");return;}
     site++;direction=1;return;}
    index+=direction;return;
   }
   boolean descend=delta.y<-.05;
   // Native crouch arrests downward sliding on the actual ladder. For the ascending
   // arm only, this is held until the real supported exit has been reached.
   if(direction<0&&climb)holdLadder(true);else if(direction>0&&p.isShiftKeyDown())holdLadder(false);
   double dy=delta.y>.05?Math.min(climb?.20:.4,delta.y+.03):descend&&flat.lengthSqr()<.014?Math.max(climb?-.14:-.20,delta.y):0;
   // Actual climbable top lip: only while still touching the native ladder, raise the feet
   // enough to cross the adjacent natural support; never teleport or set velocity.
   if(upperLip){holdLadder(true);require(w.getBlockState(ORIGIN.below()).isFaceSturdy(w,ORIGIN.below(),net.minecraft.core.Direction.UP),"actual natural lip support");dy=Math.min(.20,Math.max(0,99.14-old.y));}
   var dest=old.add(flat.lengthSqr()<.012?Vec3.ZERO:flat.normalize().scale(Math.min(.14,flat.length()))).add(0,dy,0);
   if(!w.noCollision(p,p.getBoundingBox().move(dest.subtract(old)))){
    if(dy<=0){require(++stalled<20,"actual blocked waypoint "+q+" at "+p.position());return;}
    dest=old.add(0,dy,0);if(!w.noCollision(p,p.getBoundingBox().move(dest.subtract(old)))){require(++stalled<20,"actual blocked vertical waypoint "+q+" at "+p.position());return;}
   }
   p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(dest.x,dest.y,dest.z,dy==0&&!descend&&!climb));
   require(w.noCollision(p,p.getBoundingBox()),"native collision after motion");
   if(p.position().distanceTo(old)<.004)require(++stalled<20,"physical route blocked "+q+" at "+p.position());
   else{stalled=0;nativeMoves++;if(climb)nativeClimb++;}

  }catch(Throwable t){finish(false,t.toString());}
 }
 String digest(){try{return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(p.getInventory().save(new net.minecraft.nbt.ListTag()).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
 void finish(boolean ok,String reason){
  active=false;log((ok?(mode.equals("resume")?"RESUME_PASS ":"HOLD "):"HOLD ")+reason+" opened="+opened+" collected="+acquired+" minHP="+minHp+" actualMoveTicks="+nativeMoves+" ladderTicks="+nativeClimb
   +(p==null?"":" finalPos="+p.position()+" hp="+p.getHealth()+" digest="+digest()+" inventoryNBT="+p.getInventory().save(new net.minecraft.nbt.ListTag())));
  if(p!=null&&wire!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(conn);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}log("STOP_NOW");
 }
}
