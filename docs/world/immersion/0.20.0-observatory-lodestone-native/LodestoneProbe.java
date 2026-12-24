package privateqa.lodestone96;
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

@Mod("lodestone96qa")
public final class LodestoneProbe {
 static final int CX=129,CZ=-169;
 static final UUID UID=UUID.fromString("96009600-0000-4000-8000-000000000096");
 final String mode=System.getProperty("lodestone96.mode","");
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;
 BlockPos origin;Rotation rotation;int phase,age,t,wi,moves,nativeUpTicks,ladderTicks,stepStall;
 double highest,lowerY;List<BlockPos> path=List.of();
 static BlockPos b(int x,int y,int z){return new BlockPos(x,y,z);}
 BlockPos at(int x,int y,int z){return origin.offset(StructureTemplate.transform(b(x,y,z),Mirror.NONE,rotation,BlockPos.ZERO));}
 Vec3 point(int x,int y,int z){return Vec3.atBottomCenterOf(at(x,y,z));}
 static void ck(boolean yes,String s){if(!yes)throw new IllegalStateException(s);}
 static void say(String s){System.out.println("NATIVE_LODESTONE96 "+s);}
 public LodestoneProbe(){if(Boolean.getBoolean("lodestone96.native")){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 void start(ServerStartedEvent e){try{
  ck(Set.of("warm","cold").contains(mode),"explicit scope");var s=e.getServer();
  ck(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Observatory96Synthetic"),"private copy");
  w=s.getLevel(net.minecraft.resources.ResourceKey.create(Registries.DIMENSION,new ResourceLocation("riftstrata","far_rift")));ck(w!=null&&w.getSeed()==12001L&&w.getForcedChunks().isEmpty(),"seed and no forced");
  p=new ServerPlayer(s,w,new GameProfile(UID,"Observatory96QA"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
  s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
  if(mode.equals("warm")){
   ck(p.getInventory().isEmpty(),"empty new actor");p.setGameMode(GameType.SURVIVAL);
   p.teleportTo(w,2079.5,83,-2694.5,0,0);w.getChunkSource().move(p);
   p.getInventory().setItem(0,new ItemStack(Items.IRON_SWORD));p.getInventory().setItem(1,new ItemStack(Items.BREAD,16));
   say("CONTROLLED_ADMISSION one native entrance initial placement, ordinary sword and bread only, compass earned");
  }else ck(p.level()==w&&p.position().distanceTo(new Vec3(2079.5,83,-2694.5))<.25&&p.getHealth()==20,"cold same saved survivor");
  phase=1;
 }catch(Throwable x){hold(x);}}
 void drain(){wire.runPendingTasks();Object q;while((q=wire.readOutbound())!=null)try{
  if(q instanceof ClientboundPlayerPositionPacket p1)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p1.getId()));
  else if(q instanceof ClientboundKeepAlivePacket ping)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(ping.getId()));
 }finally{ReferenceCountUtil.release(q);}}
 void next(int i){phase=i;t=0;wi=0;stepStall=0;}
 void route(int i,int... xyz){var list=new ArrayList<BlockPos>();for(int k=0;k<xyz.length;k+=3)list.add(b(xyz[k],xyz[k+1],xyz[k+2]));path=list;next(i);}
 boolean findRoot(){var ch=w.getChunkSource().getChunkNow(CX,CZ);if(ch==null)return false;
  var id=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata","far_rift/sites/starlit_observatory"));
  var root=ch.getStartForStructure(id);if(root==null||!root.isValid())return false;
  ck(root.getPieces().size()==1&&root.getPieces().get(0) instanceof PoolElementStructurePiece,"native single station root");var piece=(PoolElementStructurePiece)root.getPieces().get(0);
  origin=piece.getPosition();rotation=piece.getRotation();
  ck(origin.equals(b(2072,82,-2696))&&rotation==Rotation.COUNTERCLOCKWISE_90,"exact original natural root");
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
 RandomizableContainerBlockEntity barrel(){var pos=b(2084,83,-2700);ck(w.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity,"native barrel");return (RandomizableContainerBlockEntity)w.getBlockEntity(pos);}
 int count(Item it){int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(it))n+=p.getInventory().getItem(i).getCount();return n;}
 static final BlockPos MAGNET=b(2078,83,-2705),BARREL=b(2084,83,-2700);
 final ArrayList<BlockPos> forward=new ArrayList<>();
 void obtain(){
  var original=barrel().saveWithoutMetadata();
  ck(original.getString("LootTable").equals("riftstrata:chests/wilderness/star_compact")&&original.getLong("LootTableSeed")==-3664967654727286563L,"literal unrolled original natural barrel");
  ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,rayTo(BARREL,null)).consumesAction()&&p.containerMenu!=p.inventoryMenu,"actual barrel open");
  for(int i=0;i<27;i++)if(!p.containerMenu.getSlot(i).getItem().isEmpty())ck(!p.containerMenu.quickMoveStack(p,i).isEmpty(),"real original inventory transfer");
  p.closeContainer();ck(count(Items.COMPASS)==1&&count(Items.SPYGLASS)==1&&barrel().isEmpty(),"actual native compass and spyglass acquired");say("NATIVE_ORIGINAL_COMPASS count1 spyglass1 barrelEmpty=true");
 }
 ItemStack compass(){for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(Items.COMPASS))return p.getInventory().getItem(i);throw new IllegalStateException("missing real original compass");}
 void checkLink(){
  var stack=compass();var n=stack.getTag();ck(n!=null&&CompassItem.isLodestoneCompass(stack),"vanilla recognizes linked compass");
  var tag=n.getCompound("LodestonePos");
  ck(tag.getInt("X")==MAGNET.getX()&&tag.getInt("Y")==MAGNET.getY()&&tag.getInt("Z")==MAGNET.getZ()&&n.getString("LodestoneDimension").equals("riftstrata:far_rift")&&n.getBoolean("LodestoneTracked"),"exact original vanilla target/dimension/tracking");
  ck(w.hasChunkAt(MAGNET)&&w.getBlockState(MAGNET).is(Blocks.LODESTONE),"actual target still present");say("NATIVE_VANILLA_LINK "+n);
 }
 String digest(){try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest((p.getInventory().save(new net.minecraft.nbt.ListTag()).toString()+"|"+barrel().saveWithFullMetadata().getList("Items",10).toString()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception x){throw new IllegalStateException(x);}}
 void routeRemember(int q,int... xyz){route(q,xyz);forward.addAll(path);}
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase==0)return;try{
  p.doTick();drain();t++;ck(++age<2400&&p.isAlive()&&w.getForcedChunks().isEmpty(),"bounded native survivor");
  if(age%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
  switch(phase){
  case 1: if(t<100)return;if(!findRoot()){ck(t<800,"actual root not resident within bounded natural tickets");return;}
   if(mode.equals("cold")){ck(barrel().isEmpty(),"original barrel remains empty");checkLink();ck(digest().equals(System.getProperty("lodestone96.warmDigest","")),"exact cold inventory and linked compass");say("COLD_PASS digest="+digest()+" same actual actor and original lodestone");finish();return;}
   ck(w.getBlockState(MAGNET).is(Blocks.LODESTONE),"true original lodestone");
   routeRemember(2,2079,83,-2695,2079,83,-2696,2079,83,-2697,2079,83,-2698,2079,83,-2699,2079,83,-2700,2080,83,-2700,2081,83,-2700,2082,83,-2700,2083,83,-2700);break;
  case 2:if(walk()){obtain();routeRemember(3,2083,83,-2701,2083,83,-2702,2083,83,-2703,2083,83,-2704,2083,83,-2705,2082,83,-2705,2081,83,-2705,2080,83,-2705,2079,83,-2705);}break;
  case 3:if(walk()){
   select(Items.COMPASS);ck(!CompassItem.isLodestoneCompass(compass()),"original compass previously unlinked");
   ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,rayTo(MAGNET,null)).consumesAction(),"actual vanilla compass bind on existing lodestone");checkLink();
   routeRemember(4,2079,83,-2706,2080,83,-2706,2081,83,-2706,2082,83,-2706,2083,83,-2706,2084,83,-2706,2084,83,-2707,2085,83,-2707,2085,83,-2708);
  }break;
  case 4:if(walk()){ck(p.position().distanceTo(new Vec3(2085.5,83,-2707.5))<.25,"actual opposite natural exterior landing");checkLink();say("NATIVE_OPPOSITE_OUTSIDE "+p.position());Collections.reverse(forward);path=List.copyOf(forward);next(5);}break;
  case 5:if(walk()){ck(p.position().distanceTo(new Vec3(2079.5,83,-2694.5))<.25&&p.getHealth()==20&&barrel().isEmpty(),"actual full return and original barrel empty");checkLink();say("WARM_PASS digest="+digest()+" native moves="+moves+" hp="+p.getHealth()+" air="+p.getAirSupply());finish();}break;
  }
 }catch(Throwable x){hold(x);}}
 void hold(Throwable x){say("HOLD phase="+phase+" age="+age+" "+x);finish();}
 void finish(){phase=0;if(p!=null){if(p.containerMenu!=p.inventoryMenu)p.closeContainer();w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}say("STOP_NOW");}
}
