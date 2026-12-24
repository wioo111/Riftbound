package privateqa.lift66;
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
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("lift66qa")
public final class LiftProbe {
 static final int CX=-310,CZ=472;
 static final UUID UID=UUID.fromString("66006600-0000-4000-8000-000000000066");
 final String mode=System.getProperty("lift66.mode","");
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;
 BlockPos origin;Rotation rotation;int phase,age,t,wi,moves,nativeUpTicks,ladderTicks,stepStall;
 double highest,lowerY;List<BlockPos> path=List.of();
 static BlockPos b(int x,int y,int z){return new BlockPos(x,y,z);}
 BlockPos at(int x,int y,int z){return origin.offset(StructureTemplate.transform(b(x,y,z),Mirror.NONE,rotation,BlockPos.ZERO));}
 Vec3 point(int x,int y,int z){return Vec3.atBottomCenterOf(at(x,y,z));}
 static void ck(boolean yes,String s){if(!yes)throw new IllegalStateException(s);}
 static void say(String s){System.out.println("NATIVE_LIFT66 "+s);}
 public LiftProbe(){if(Boolean.getBoolean("lift66.native")){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 void start(ServerStartedEvent e){try{
  ck(Set.of("descending","cold").contains(mode),"explicit scope");var s=e.getServer();
  ck(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Lift66Synthetic"),"private copy");
  w=s.overworld();ck(w.getSeed()==948123L&&w.getForcedChunks().isEmpty(),"seed and no forced");
  p=new ServerPlayer(s,w,new GameProfile(UID,"Lift66QA"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
  s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
  ck(!p.isCreative()&&!p.isSpectator()&&p.isAlive(),"same actual saved survivor, no reposition");
  if(mode.equals("descending")){
    ck(p.position().distanceTo(new Vec3(-4967.416795911443,84.86999999403953,7565.500000376456))<.01&&p.getHealth()==20&&p.getAirSupply()==300,"exact actual R2 saved ladder actor");
    ck(p.getInventory().getItem(0).is(Items.IRON_PICKAXE)&&p.getInventory().getItem(0).getDamageValue()==1&&p.getInventory().getItem(1).is(Items.CRACKED_DEEPSLATE_BRICKS)&&p.getInventory().getItem(1).getCount()==1,"exact original earned inventory");
    // Hold the original ladder while its player ticket warms; release before actual descent.
    p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY));
    say("R3_EXACT_SAVED_ACTOR "+p.position()+" inventory="+p.getInventory().save(new net.minecraft.nbt.ListTag()));
  }
  phase=1;
 }catch(Throwable x){hold(x);}}
 void drain(){wire.runPendingTasks();Object q;while((q=wire.readOutbound())!=null)try{
  if(q instanceof ClientboundPlayerPositionPacket p1)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p1.getId()));
  else if(q instanceof ClientboundKeepAlivePacket ping)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(ping.getId()));
 }finally{ReferenceCountUtil.release(q);}}
 void next(int i){phase=i;t=0;wi=0;stepStall=0;}
 void route(int i,int... xyz){var list=new ArrayList<BlockPos>();for(int k=0;k<xyz.length;k+=3)list.add(at(xyz[k],xyz[k+1],xyz[k+2]));path=list;next(i);}
 boolean findRoot(){var ch=w.getChunkSource().getChunkNow(CX,CZ);if(ch==null)return false;
  var id=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata","facility/water_lift_station"));
  var root=ch.getStartForStructure(id);if(root==null||!root.isValid())return false;
  ck(root.getPieces().size()==1&&root.getPieces().get(0) instanceof PoolElementStructurePiece,"native single station root");var piece=(PoolElementStructurePiece)root.getPieces().get(0);
  origin=piece.getPosition();rotation=piece.getRotation();
  for(int x=-1;x<=20;x+=21)for(int z=-1;z<=22;z+=23)if(w.getChunkSource().getChunkNow(at(x,0,z).getX()>>4,at(x,0,z).getZ()>>4)==null)return false;
  say("TRUE_NATURAL_ROOT origin="+origin+" rotation="+rotation+" box="+piece.getBoundingBox());
  return true;
 }
 boolean moveToward(Vec3 target,boolean allowVertical){var old=p.position();Vec3 delta=target.subtract(old),flat=delta.multiply(1,0,1);
  if(flat.lengthSqr()<.012&&Math.abs(delta.y)<.10)return true;
  ck(allowVertical||Math.abs(delta.y)<.16,"flat-only original path");
  boolean descend=delta.y<-.05;double dy=delta.y>.05?Math.min(.4,delta.y+.02):descend&&flat.lengthSqr()<.014?Math.max(-.20,delta.y):0;
  Vec3 step=flat.lengthSqr()<.012?Vec3.ZERO:flat.normalize().scale(Math.min(flat.length(),.14));var dest=old.add(step).add(0,dy,0);
  if(!w.noCollision(p,p.getBoundingBox().move(dest.subtract(old)))){if(dy<=0)return false;dest=old.add(0,dy,0);if(!w.noCollision(p,p.getBoundingBox().move(dest.subtract(old))))return false;}
  p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(dest.x,dest.y,dest.z,dy==0&&!descend));
  if(p.position().distanceToSqr(old)>.00002)moves++;return false;
 }
 boolean walk(){if(wi>=path.size())return true;var a=path.get(wi);ck(w.hasChunkAt(a),"loaded actual route");
  ck(++stepStall<=40,"native per-node stall "+a+" actual "+p.position()+" lower="+w.getBlockState(a)+" head="+w.getBlockState(a.above()));
  if(moveToward(Vec3.atBottomCenterOf(a),true)){stepStall=0;say("NATIVE_STAND phase="+phase+" "+a+" actual="+p.position()+" hp="+p.getHealth());wi++;}
  return wi>=path.size();
 }
 BlockHitResult rayTo(BlockPos pos,Direction face){
  var state=w.getBlockState(pos);var shape=state.getShape(w,pos,net.minecraft.world.phys.shapes.CollisionContext.of(p));
  for(var box:shape.toAabbs()){
   Vec3 target=box.getCenter().add(pos.getX(),pos.getY(),pos.getZ());
   if(face==Direction.UP)target=new Vec3(target.x,pos.getY()+box.maxY-.01,target.z);
   Vec3 delta=target.subtract(p.getEyePosition());
   if(delta.length()>4.5)continue;
   var hit=w.clip(new ClipContext(p.getEyePosition(),target.add(delta.normalize().scale(.015)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
   if(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos)&&(face==null||hit.getDirection()==face))return hit;
  }throw new IllegalStateException("no actual native reach to "+pos+" from "+p.position());
 }
 void select(Item it){for(int i=0;i<9;i++)if(p.getInventory().getItem(i).is(it)){p.getInventory().selected=i;return;}throw new IllegalStateException("missing "+it);}
 RandomizableContainerBlockEntity barrel(){var pos=at(6,1,10);ck(w.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity,"native barrel");return (RandomizableContainerBlockEntity)w.getBlockEntity(pos);}
 int count(Item it){int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(it))n+=p.getInventory().getItem(i).getCount();return n;}
 void obtain(){p.getInventory().selected=1;ck(barrel().getItem(0).is(Items.SOUL_SAND)&&barrel().getItem(0).getCount()==1,"one original soul sand");
  ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,rayTo(at(6,1,10),null)).consumesAction()&&p.containerMenu!=p.inventoryMenu,"normal barrel opened");
  for(int i=0;i<27;i++)if(p.containerMenu.getSlot(i).getItem().is(Items.SOUL_SAND)){ck(!p.containerMenu.quickMoveStack(p,i).isEmpty(),"real pickup");break;}
  p.closeContainer();ck(count(Items.SOUL_SAND)==1&&barrel().isEmpty(),"one earned original repair material");say("NATIVE_ORIGINAL_SOUL_SAND acquired1");
 }
 boolean bubbles(){for(int y=2;y<=9;y++){var s=w.getBlockState(at(8,y,15));if(!s.is(Blocks.BUBBLE_COLUMN)||s.getValue(BubbleColumnBlock.DRAG_DOWN))return false;}return true;}
 boolean dry(){for(int y=1;y<=10;y++)if(!w.getBlockState(at(5,y,16)).is(Blocks.LADDER)||!w.getFluidState(at(5,y,16)).isEmpty())return false;return w.getFluidState(at(8,9,13)).isEmpty()&&w.getFluidState(at(8,1,12)).isEmpty();}
 boolean tank(){var a=at(8,2,15);return Math.abs(p.getX()-(a.getX()+.5))<.25&&Math.abs(p.getZ()-(a.getZ()+.5))<.25;}
 String digest(){try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest((p.getInventory().save(new net.minecraft.nbt.ListTag()).toString()+"|"+barrel().saveWithFullMetadata().getList("Items",10).toString()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception x){throw new IllegalStateException(x);}}
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase==0)return;try{
  double pre=p.getY();p.doTick();drain();t++;ck(++age<6000&&p.isAlive()&&w.getForcedChunks().isEmpty(),"bounded real actor");
  if(age%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
  switch(phase){
   case 1:if(t<20)return;if(!findRoot()){ck(t<800,"bounded fixed native root not sampled");return;}
    if(mode.equals("cold")){ck(p.position().distanceTo(point(8,1,10))<.25&&bubbles()&&dry()&&barrel().isEmpty()&&w.getBlockState(at(8,1,15)).is(Blocks.SOUL_SAND),"same actor cold original lift");ck(digest().equals(System.getProperty("lift66.warmDigest","")),"same cold inventory and empty barrel");say("COLD_PASS digest="+digest()+" 8 bubbles and dry ladder unchanged");finish();return;}
    ck(bubbles()&&dry()&&barrel().isEmpty()&&w.getBlockState(at(8,1,15)).is(Blocks.SOUL_SAND)&&count(Items.SOUL_SAND)==0,"same actual native repairs");
    var ladder=point(5,9,16);
    ck(Math.abs(p.getX()-ladder.x)<.25&&Math.abs(p.getZ()-ladder.z)<.25&&p.getY()>origin.getY()+7&&p.getY()<origin.getY()+10,"actual ladder overlap horizontal and measured vertical band");
    ck(p.onClimbable()&&w.getFluidState(p.blockPosition()).isEmpty(),"actual saved actor native ladder admission");
    p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));
    say("R3_NATIVE_LADDER_ADMITTED pos="+p.position()+" climbable="+p.onClimbable());
    next(13);break;
   case 2:if(t>=20){obtain();route(3,8,1,11,8,1,12,8,2,13,8,2,14);}break;
   case 3:if(walk()){select(Items.IRON_PICKAXE);var hit=rayTo(at(8,1,15),null);p.gameMode.handleBlockBreakAction(at(8,1,15),ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,hit.getDirection(),w.getMaxBuildHeight(),1);say("NATIVE_MINE_START cracked base");next(4);}break;
   case 4:if(t>=100){var pos=at(8,1,15);if(!w.getBlockState(pos).isAir()&&!w.getBlockState(pos).is(Blocks.WATER))p.gameMode.handleBlockBreakAction(pos,ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,Direction.UP,w.getMaxBuildHeight(),2);next(5);}break;
   case 5:if(t>=5){ck(!w.getBlockState(at(8,1,15)).is(Blocks.CRACKED_DEEPSLATE_BRICKS),"original base really mined");select(Items.SOUL_SAND);var hit=rayTo(at(8,0,15),Direction.UP);ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction(),"actual source placement");ck(w.getBlockState(at(8,1,15)).is(Blocks.SOUL_SAND)&&count(Items.SOUL_SAND)==0,"exact one material consumed");say("NATIVE_REPAIR real placement");route(6,8,2,13);}break;
   case 6:if(walk())next(7);break;
   case 7:if(t>=80){ck(bubbles()&&dry(),"all eight actual upward bubbles and dry ladder");lowerY=origin.getY()+2;highest=p.getY();route(8,8,2,14,8,2,15);}break;
   case 8:{
     // Enter horizontally. Do not servo the Y coordinate down against the real bubble.
     var center=point(8,2,15);var delta=center.subtract(p.position()).multiply(1,0,1);
     if(delta.lengthSqr()<.0225){ck(tank(),"inside authentic water column");next(9);}
     else {var old=p.position();var dest=old.add(delta.normalize().scale(Math.min(.10,delta.length())));ck(w.noCollision(p,p.getBoundingBox().move(dest.subtract(old))),"original sign entry collision");p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(dest.x,dest.y,dest.z,false));}
     break;}
   case 9:{
     ck(tank(),"same true bubble column");double y=p.getY();highest=Math.max(highest,y);
     if(y>=origin.getY()+9.05){ck(nativeUpTicks>0&&highest-lowerY>=7,"physical rise at least seven from real bubble");say("NATIVE_ASCENT lower="+lowerY+" high="+highest+" poweredTicks="+nativeUpTicks);next(10);break;}
     // No fabricated velocity. Vanilla push creates the positive motion. A networkless actor
     // may not simulate its own travel; emulate its native client movement using ONLY measured
     // upward velocity, with the actual collision/server move packet and no fixed y jump.
     double vy=p.getDeltaMovement().y;
     if(vy>0){nativeUpTicks++;if(p.getY()-pre<.01){var old=p.position();var dest=old.add(0,Math.min(vy,.22),0);if(w.noCollision(p,p.getBoundingBox().move(dest.subtract(old))))p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(dest.x,dest.y,dest.z,false));}}
     ck(t<240,"no native bubble rise within bounded window; do not invent motion");break;}
   case 10:{
    var dest=point(8,9,14);var delta=dest.subtract(p.position()).multiply(1,0,1);
    if(delta.lengthSqr()<.012){route(11,8,9,13,8,9,12,9,9,12,10,9,12,11,9,12,12,9,12,13,9,12);}
    else{var old=p.position();var q=old.add(delta.normalize().scale(Math.min(.10,delta.length())));if(w.noCollision(p,p.getBoundingBox().move(q.subtract(old))))p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(q.x,q.y,q.z,false));}
    ck(t<100,"native lateral upper exit");break;}
   case 11:if(walk()){ck(w.getFluidState(p.blockPosition()).isEmpty(),"dry upper corridor");say("NATIVE_EAST_UPPER_EXIT "+p.position());route(12,12,9,13,11,9,13,10,9,13,9,9,13,9,9,12,8,9,12,7,9,12,6,9,12,5,9,12,5,9,13,5,9,14,5,9,15,5,9,16);}break;
   case 12:if(walk())next(13);break;
   case 13:{// ordinary downward movement while actually overlapping native ladder, never outside
    if(p.getY()<=origin.getY()+1.1){ck(ladderTicks>=20,"actual ladder descent");say("NATIVE_DRY_LADDER downTicks="+ladderTicks+" y="+p.getY());route(14,6,1,16,6,1,15,6,1,14,6,1,13,7,1,13,7,1,12,8,1,12,8,1,11,8,1,10);break;}
    ck(p.onClimbable()&&w.getFluidState(p.blockPosition()).isEmpty(),"actual native ladder contact");ladderTicks++;var old=p.position();var dest=old.add(0,-.12,0);ck(w.noCollision(p,p.getBoundingBox().move(dest.subtract(old))),"dry ladder movement");p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(dest.x,dest.y,dest.z,false));ck(t<180,"bounded ladder");break;}
   case 14:if(walk()){ck(p.position().distanceTo(point(8,1,10))<.22&&bubbles()&&dry(),"actual complete return");say("DESCEND_PASS digest="+digest()+" native moves="+moves+" dryDownTicks="+ladderTicks+" hp="+p.getHealth()+" air="+p.getAirSupply());finish();}break;
  }
 }catch(Throwable x){hold(x);}}
 void hold(Throwable x){say("HOLD phase="+phase+" age="+age+" "+x);finish();}
 void finish(){phase=0;if(p!=null){if(p.containerMenu!=p.inventoryMenu)p.closeContainer();w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}say("STOP_NOW");}
}
