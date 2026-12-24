package privateqa.farm66;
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

@Mod("farm66qa")
public final class FarmProbe {
 static final int CX=8,CZ=85;
 static final UUID UID=UUID.fromString("66006600-0000-4000-8000-000000000198");
 final String mode=System.getProperty("farm66.mode","");
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;
 BlockPos origin;Rotation rotation;int phase,age,t,wi,moves,nativeUpTicks,ladderTicks,stepStall;
 double highest,lowerY;List<BlockPos> path=List.of();
 static BlockPos b(int x,int y,int z){return new BlockPos(x,y,z);}
 BlockPos at(int x,int y,int z){return origin.offset(StructureTemplate.transform(b(x,y,z),Mirror.NONE,rotation,BlockPos.ZERO));}
 Vec3 point(int x,int y,int z){return Vec3.atBottomCenterOf(at(x,y,z));}
 static void ck(boolean yes,String s){if(!yes)throw new IllegalStateException(s);}
 static void say(String s){System.out.println("NATIVE_FARM66 "+s);}
 public FarmProbe(){if(Boolean.getBoolean("farm66.native")){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 void start(ServerStartedEvent e){try{
  ck(Set.of("resume","cold").contains(mode),"explicit scope");var s=e.getServer();
  ck(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Farm66Synthetic"),"private copy");
  w=s.overworld();ck(w.getSeed()==2029L&&w.getForcedChunks().isEmpty(),"seed and no forced");
  p=new ServerPlayer(s,w,new GameProfile(UID,"Farm66QA"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
  s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
  ck(!p.isCreative()&&!p.isSpectator()&&p.isAlive(),"same actual saved survival actor");
  if(mode.equals("resume")) {
   ck(p.position().distanceTo(new Vec3(129.47921693954737,68,1359.500831322418))<.01&&p.getHealth()==20&&p.getAirSupply()==300,"same sealed R2 position");
   ck(count(Items.WATER_BUCKET)==1&&count(Items.BUCKET)==0&&count(Items.WHEAT_SEEDS)==6&&count(Items.WOODEN_HOE)==1&&p.getInventory().getItem(7).getDamageValue()==32,"same actual original inventory");
   say("NATIVE_RESUME exact prior actor "+p.position()+" inventory="+p.getInventory().save(new net.minecraft.nbt.ListTag()));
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
  var id=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata","facility/abandoned_farm"));
  var root=ch.getStartForStructure(id);if(root==null||!root.isValid())return false;
  ck(root.getPieces().size()==1&&root.getPieces().get(0) instanceof PoolElementStructurePiece,"native single station root");var piece=(PoolElementStructurePiece)root.getPieces().get(0);
  origin=piece.getPosition();rotation=piece.getRotation();
  for(int x=-1;x<=16;x+=17)for(int z=-1;z<=18;z+=19)if(w.getChunkSource().getChunkNow(at(x,0,z).getX()>>4,at(x,0,z).getZ()>>4)==null)return false;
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
  ck(++stepStall<=40,"native per-node stall "+a+" actual "+p.position());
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
 RandomizableContainerBlockEntity barrel(){var pos=at(3,2,15);ck(w.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity,"native barrel");return (RandomizableContainerBlockEntity)w.getBlockEntity(pos);}
 int count(Item it){int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(it))n+=p.getInventory().getItem(i).getCount();return n;}
 boolean source(BlockPos a){return w.getFluidState(a).isSource()&&w.getFluidState(a).is(net.minecraft.tags.FluidTags.WATER);}
 int ageOf(BlockPos a){var state=w.getBlockState(a);return state.is(Blocks.WHEAT)?state.getValue(CropBlock.AGE):-1;}
 int wheatBefore,seedBefore;boolean harvested;BlockPos harvestedPos;int maxWest,maxEast;
 BlockPos west(){return at(6,2,10);}BlockPos east(){return at(10,2,10);}
 void obtain(){
  ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,rayTo(at(3,2,15),null)).consumesAction()&&p.containerMenu!=p.inventoryMenu,"real original barrel opened");
  for(int i=0;i<27;i++)if(!p.containerMenu.getSlot(i).getItem().isEmpty())ck(!p.containerMenu.quickMoveStack(p,i).isEmpty(),"real original pickup");
  p.closeContainer();ck(count(Items.WHEAT_SEEDS)==6&&count(Items.WOODEN_HOE)==1&&barrel().isEmpty(),"original seeds and hoe earned");say("NATIVE_BARREL seeds6 hoe1 actual original loot");
 }
 void aim(Vec3 pos){
  var v=pos.subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));float pitch=(float)-Math.toDegrees(Math.atan2(v.y,Math.sqrt(v.x*v.x+v.z*v.z)));
  p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,p.onGround()));
 }
 void bucket(BlockPos a,boolean get){
  select(get?Items.BUCKET:Items.WATER_BUCKET);
  var target=Vec3.atCenterOf(get?a:a.below());
  boolean found=false;
  // Read-only finite look-direction samples. Aim at upper interior of actual source or basin floor face.
  sample: for(double dy:get?new double[]{.36,.30,.18,0}:new double[]{.499,.485}) {
   for(double dx:new double[]{0,.23,-.23})for(double dz:new double[]{0,.23,-.23}){
    aim(target.add(dx,dy,dz));
    var eye=p.getEyePosition();
    var look=Vec3.directionFromRotation(p.getXRot(),p.getYRot());
    var out=w.clip(new ClipContext(eye,eye.add(look.scale(5)),ClipContext.Block.OUTLINE,get?ClipContext.Fluid.SOURCE_ONLY:ClipContext.Fluid.NONE,p));
    say("NATIVE_BUCKET_RAY expected="+(get?a:a.below())+" actual="+out.getBlockPos()+" type="+out.getType()+" face="+out.getDirection()+" eye="+eye+" rot="+p.getYRot()+","+p.getXRot()+" nativeView="+p.getViewVector(1));
    if(out.getType()==HitResult.Type.BLOCK&&out.getBlockPos().equals(get?a:a.below())&&(get||out.getDirection()==Direction.UP)){found=true;break sample;}
   }
   if(found)break;
  }
  ck(found,"none of finite actual bucket rays reaches exact target "+a+" from "+p.position());
  int full=count(Items.WATER_BUCKET);
  ck(p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND).consumesAction(),"native bucket action");
  ck(count(Items.WATER_BUCKET)==full+(get?1:-1)&&source(a)!=get,"actual bucket exchange and source state");
  say("NATIVE_BUCKET "+(get?"pickup ":"pour ")+a+" waterBuckets="+count(Items.WATER_BUCKET));
 }
 void sow(BlockPos a){
  ck(w.getBlockState(a.below()).is(Blocks.DIRT)&&w.getBlockState(a).isAir(),"actual bare plot");
  select(Items.WOODEN_HOE);ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,rayTo(a.below(),Direction.UP)).consumesAction(),"native hoe");
  ck(w.getBlockState(a.below()).is(Blocks.FARMLAND),"actual tilled soil");
  select(Items.WHEAT_SEEDS);int n=count(Items.WHEAT_SEEDS);
  ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,rayTo(a.below(),Direction.UP)).consumesAction(),"native sow");
  ck(ageOf(a)==0&&count(Items.WHEAT_SEEDS)==n-1,"one seed consumed real age0");say("NATIVE_SOWN "+a);
 }
 String digest(){try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest((p.getInventory().save(new net.minecraft.nbt.ListTag()).toString()+"|"+barrel().saveWithFullMetadata().getList("Items",10).toString()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception x){throw new IllegalStateException(x);}}
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase==0)return;try{
  p.doTick();drain();t++;ck(++age<14000&&p.isAlive()&&w.getForcedChunks().isEmpty(),"bounded native actor");
  if(age%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
  switch(phase){
  case 1:if(t<100)return;if(!findRoot()){ck(t<900,"bounded fixed natural farm");return;}
   if(mode.equals("cold")){
    ck(origin.equals(b(136,66,1368))&&rotation==Rotation.CLOCKWISE_180,"same true natural farm");
    ck(source(at(11,1,3))&&source(at(12,1,3))&&source(at(13,1,3))&&source(at(4,1,9))&&source(at(12,1,9))&&barrel().isEmpty(),"cold preserved all three well sources, both irrigations and original empty barrel");
    ck(count(Items.BUCKET)==1&&count(Items.WATER_BUCKET)==0&&count(Items.WOODEN_HOE)==1&&count(Items.WHEAT_SEEDS)>=4,"same earned tool, bucket and seeds");
    ck(w.getBlockState(west().below()).is(Blocks.FARMLAND)&&w.getBlockState(east().below()).is(Blocks.FARMLAND)&&w.getBlockState(west().below()).getValue(FarmBlock.MOISTURE)==7&&w.getBlockState(east().below()).getValue(FarmBlock.MOISTURE)==7,"both original repaired field plots remain naturally hydrated");
    if(!Boolean.getBoolean("farm66.harvested"))ck(ageOf(west())>=0&&ageOf(east())>=0,"both originally sowed plants remain");
    else ck((ageOf(west())>=0||ageOf(east())>=0)&&count(Items.WHEAT)>=1,"actual harvested wheat retained and other planted crop remains");
    ck(digest().equals(System.getProperty("farm66.warmDigest","")),"exact cold inventory and no original barrel refill");
    say("COLD_PASS digest="+digest()+" westAge="+ageOf(west())+" eastAge="+ageOf(east())+" moisture=7/7 well=3 basins=2 harvestVerified="+Boolean.getBoolean("farm66.harvested")+" same actor="+p.position()+" hp="+p.getHealth()+" air="+p.getAirSupply());finish();return;
   }
   ck(origin.equals(b(136,66,1368))&&rotation==Rotation.CLOCKWISE_180&&barrel().isEmpty(),"exact original natural farm and consumed supply");
   ck(source(at(11,1,3))&&source(at(12,1,3))&&source(at(13,1,3))&&!source(at(4,1,9))&&!source(at(12,1,9)),"original no water mutation");
   ck(w.getGameRules().getBoolean(GameRules.RULE_WATER_SOURCE_CONVERSION)&&w.getGameRules().getInt(GameRules.RULE_RANDOMTICKING)==3&&w.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT),"ordinary default flow and random ticks");
   // Already standing on the native rim, no reroll or movement reset. Move toward centre of same rim, then try authentic rays.
   ck(w.getBlockState(at(6,1,9)).is(Blocks.DIRT)&&w.getBlockState(at(5,1,9)).is(Blocks.DIRT)&&w.getBlockState(at(6,2,9)).isAir()&&w.getBlockState(at(5,2,9)).isAir(),"real adjacent basin rim path");route(5,6,2,9,5,2,9);break;
  case 2:if(t>=20)route(3,8,2,16,8,2,15,7,2,15,7,2,16,6,2,16,5,2,16,4,2,16);break;
  case 3:if(walk()){obtain();route(4,5,2,16,6,2,16,7,2,16,8,2,16,8,2,15,8,2,14,8,2,13,8,2,12,8,2,11,8,2,10,8,2,9,8,2,8,8,2,7,8,2,6,8,2,5,8,2,4,8,2,3,8,2,2,9,2,2,10,2,1,11,2,1,12,2,1,12,2,2);}break;
  case 4:if(walk()){bucket(at(12,1,3),true);route(5,12,2,1,11,2,1,10,2,1,9,2,1,8,2,1,8,2,2,8,2,3,8,2,4,8,2,5,8,2,6,8,2,7,8,2,8,8,2,9,7,2,9);}break;
  case 5:if(walk()){bucket(at(4,1,9),false);ck(source(at(12,1,3)),"original center naturally refilled first");route(6,6,2,9,7,2,9,8,2,9,8,2,8,8,2,7,8,2,6,8,2,5,8,2,4,8,2,3,8,2,2,8,2,1,9,2,1,10,2,1,11,2,1,12,2,1,12,2,2);}break;
  case 6:if(walk()){bucket(at(12,1,3),true);route(7,12,2,1,11,2,1,10,2,1,9,2,1,8,2,1,8,2,2,8,2,3,8,2,4,8,2,5,8,2,6,8,2,7,8,2,8,8,2,9,9,2,9,10,2,9,11,2,9);}break;
  case 7:if(walk()){bucket(at(12,1,9),false);route(8,10,2,9,9,2,9,9,2,10);}break;
  case 8:if(walk()){sow(east());route(9,8,2,10,7,2,10);}break;
  case 9:if(walk()){sow(west());route(10,8,2,10);}break;
  case 10:if(walk()){ck(source(at(12,1,3))&&count(Items.BUCKET)==1,"second native refill and original bucket returned");say("NATIVE_READY digest="+digest()+" both seeds actually planted");next(11);}break;
  case 11:
   if(t%100==0){maxWest=Math.max(maxWest,ageOf(west()));maxEast=Math.max(maxEast,ageOf(east()));say("NATIVE_RANDOM_TICKS elapsed="+t+" west="+ageOf(west())+" east="+ageOf(east())+" moisture="+w.getBlockState(west().below()).getValue(FarmBlock.MOISTURE)+"/"+w.getBlockState(east().below()).getValue(FarmBlock.MOISTURE));}
   if(ageOf(west())==7||ageOf(east())==7){ck(w.getBlockState(west().below()).getValue(FarmBlock.MOISTURE)==7&&w.getBlockState(east().below()).getValue(FarmBlock.MOISTURE)==7,"both actual natural hydration");BlockPos a=ageOf(west())==7?west():east();wheatBefore=count(Items.WHEAT);say("NATIVE_MATURE "+a+" elapsed="+t);p.gameMode.handleBlockBreakAction(a,ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,Direction.UP,w.getMaxBuildHeight(),1);ck(w.getBlockState(a).isAir(),"native mature crop broken");harvestedPos=a;next(12);}
   else if(t>=10000){say("HOLD native growth bounded digest="+digest()+" westMax="+maxWest+" eastMax="+maxEast+" no manufactured mature harvest");finish();}break;
  case 12:{if(count(Items.WHEAT)<=wheatBefore){ck(t<80,"bounded actual wheat pickup");Vec3 harvestTarget=Vec3.atBottomCenterOf(harvestedPos).add(0,-.0625,0);moveToward(harvestTarget,true);for(var drop:w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(.2,.05,.2)))if(drop.getItem().is(Items.WHEAT)||drop.getItem().is(Items.WHEAT_SEEDS))drop.playerTouch(p);break;}say("WARM_PASS digest="+digest()+" native moves="+moves+" actual harvest wheat="+count(Items.WHEAT)+" hp="+p.getHealth()+" maxGrowth="+maxWest+"/"+maxEast);finish();break;}
  }
 }catch(Throwable x){hold(x);}}
 void hold(Throwable x){say("HOLD phase="+phase+" age="+age+" "+x);finish();}
 void finish(){phase=0;if(p!=null){if(p.containerMenu!=p.inventoryMenu)p.closeContainer();w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}say("STOP_NOW");}
}
