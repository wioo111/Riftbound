package privateqa.moon15blast;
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

@Mod("moon15blastqa")
public final class BlastProbe {
 static final int CX=129,CZ=-169;
 static final UUID UID=UUID.fromString("15151500-0000-4000-8000-000000000015");
 final String mode=System.getProperty("moon15blast.mode","");
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;
 BlockPos origin;Rotation rotation;int phase,age,t,wi,moves,nativeUpTicks,ladderTicks,stepStall;
 double highest,lowerY;List<BlockPos> path=List.of();
 static BlockPos b(int x,int y,int z){return new BlockPos(x,y,z);}
 BlockPos at(int x,int y,int z){return origin.offset(StructureTemplate.transform(b(x,y,z),Mirror.NONE,rotation,BlockPos.ZERO));}
 Vec3 point(int x,int y,int z){return Vec3.atBottomCenterOf(at(x,y,z));}
 static void ck(boolean yes,String s){if(!yes)throw new IllegalStateException(s);}
 static void say(String s){System.out.println("NATIVE_MOON15BLAST "+s);}
 public BlastProbe(){if(Boolean.getBoolean("moon15blast.native")){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);MinecraftForge.EVENT_BUS.addListener(this::detonate);}}
 void start(ServerStartedEvent e){try{
  ck(mode.equals("warm"),"explicit scope");var s=e.getServer();
  ck(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Moon15BlastSynthetic"),"private clone only");
  w=s.getLevel(Level.END);ck(w!=null&&w.getSeed()==2029L&&w.getForcedChunks().isEmpty(),"actual End no forced");
  p=new ServerPlayer(s,w,new GameProfile(UID,"Moon15Stock"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
  s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
  ck(p.level()==w&&!p.isCreative()&&!p.isSpectator()&&p.isAlive()&&p.position().distanceTo(new Vec3(22.234774186508,106,20.419890615676472))<.01,"cold exact earlier actor no reposition");
  ck(count(item("luminite_shard"))==1&&count(item("lunar_ward"))==1,"original earned reward remains");
  say("EXACT_SAVED_ACTOR "+p.position()+" hp="+p.getHealth()+" original reward retained");
  phase=1;
 }catch(Throwable x){hold(x);}}
 void drain(){wire.runPendingTasks();Object q;while((q=wire.readOutbound())!=null)try{
  if(q instanceof ClientboundPlayerPositionPacket p1)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p1.getId()));
  else if(q instanceof ClientboundKeepAlivePacket ping)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(ping.getId()));
 }finally{ReferenceCountUtil.release(q);}}
 void next(int i){phase=i;t=0;wi=0;stepStall=0;}
 void route(int i,int... xyz){var list=new ArrayList<BlockPos>();for(int k=0;k<xyz.length;k+=3)list.add(b(xyz[k],xyz[k+1],xyz[k+2]));path=list;next(i);}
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
 static final BlockPos ALTAR=b(18,105,18),TNT=b(18,106,22);
 dev.riftstrata.moon.MoonLord boss;
 boolean exploded,coreIncluded,ownedBlast;int detonateCount,openAt,brokenAt,eyeMask;float rootBefore;float[] before;
 UUID actualTnt;
 int count(Item it){int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++){ItemStack stack=p.getInventory().getItem(i);if(stack.is(it))n+=stack.getCount();}return n;}
 Item item(String key){return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata",key));}
 void give(Item item){for(int i=0;i<9;i++)if(p.getInventory().getItem(i).isEmpty()){p.getInventory().setItem(i,new ItemStack(item));return;}throw new IllegalStateException("no empty hotbar slot");}
 float[] organHealth(){var n=boss.saveWithoutId(new net.minecraft.nbt.CompoundTag());return new float[]{n.getFloat("OrganHp0"),n.getFloat("OrganHp1"),n.getFloat("OrganHp2")};}
 void detonate(net.minecraftforge.event.level.ExplosionEvent.Detonate e){
  if(phase<=0||boss==null||e.getLevel()!=w)return;
  var src=e.getExplosion().getDirectSourceEntity();
  if(!(src instanceof net.minecraft.world.entity.item.PrimedTnt t)||actualTnt==null||!actualTnt.equals(t.getUUID()))return;
  ownedBlast=t.getOwner()==p;
  exploded=true;detonateCount++;rootBefore=boss.getHealth();openAt=boss.opened();brokenAt=boss.broken();before=organHealth();
  for(int i=0;i<4;i++)for(var candidate:e.getAffectedEntities())if(candidate==boss.getParts()[i])eyeMask|=1<<i;
  coreIncluded=(eyeMask&8)!=0;
  say("ACTUAL_DETONATE tnt="+actualTnt+" position="+e.getExplosion().getPosition()+" parts="+eyeMask+" opened="+openAt+" broken="+brokenAt+" root="+rootBefore+" eyes="+Arrays.toString(before)+" affected="+e.getAffectedEntities().size());
 }
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase<=0)return;try{
  p.doTick();drain();t++;ck(++age<1000&&p.isAlive()&&w.getForcedChunks().isEmpty(),"bounded same actor");
  if(age%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
  switch(phase){
   case 1:if(t<80)return;
    ck(w.hasChunkAt(ALTAR)&&w.getBlockState(ALTAR).is(Blocks.OBSIDIAN)&&w.getBlockState(TNT.below()).is(Blocks.END_STONE)&&w.getBlockState(TNT).isAir(),"actual old controlled arena untouched");
    for(var dir:Direction.Plane.HORIZONTAL)ck(w.getBlockState(ALTAR.relative(dir)).is(Blocks.PURPUR_BLOCK),"actual original ritual arms");
    ck(w.getEntitiesOfClass(dev.riftstrata.moon.MoonLord.class,p.getBoundingBox().inflate(40),x->x.isAlive()).isEmpty(),"old Lord absent");
    give(item("celestial_sigil"));give(Items.TNT);ck(p.getInventory().getItem(10).isEmpty(),"free ordinary inventory");p.getInventory().setItem(10,new ItemStack(Items.FLINT_AND_STEEL));p.inventoryMenu.clicked(10,0,net.minecraft.world.inventory.ClickType.SWAP,p);ck(p.getInventory().getItem(0).is(Items.FLINT_AND_STEEL)&&p.getInventory().getItem(10).is(item("lunar_ward")),"ordinary hotbar swap preserves original Ward");say("CONTROLLED_ITEMS one sigil one vanilla TNT one flint steel, exact original armor/reward unmodified");
    route(2,21,106,20,20,106,20,19,106,20,18,106,20,18,106,19,18,106,18);break;
   case 2:if(walk()){
    ck(p.onGround(),"actual ritual feet");p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(0,0,true));select(item("celestial_sigil"));
    ck(p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND).consumesAction()&&count(item("celestial_sigil"))==0,"actual original altar summon consumes once");
    var list=w.getEntitiesOfClass(dev.riftstrata.moon.MoonLord.class,p.getBoundingBox().inflate(16),x->x.isAlive());ck(list.size()==1,"one actual Moon");
    boss=list.get(0);ck(boss.getHealth()==170&&boss.broken()==0&&boss.getParts()[3].position().distanceTo(Vec3.atCenterOf(TNT))<3.5,"native locked core and authentic near blast geometry");
    say("NATIVE_RITUAL new boss="+boss.getUUID()+" position="+boss.position()+" core="+boss.getParts()[3].position());
    route(3,18,106,19,18,106,20); }break;
   case 3:if(walk()){
    select(Items.TNT);ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,rayTo(TNT.below(),Direction.UP)).consumesAction()&&w.getBlockState(TNT).is(Blocks.TNT)&&count(Items.TNT)==0,"actual normal placed one TNT");
    select(Items.FLINT_AND_STEEL);ck(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,rayTo(TNT,null)).consumesAction()&&w.getBlockState(TNT).isAir(),"actual native ignition");
    var list=w.getEntitiesOfClass(net.minecraft.world.entity.item.PrimedTnt.class,new AABB(TNT).inflate(3),q->q.getOwner()==p);ck(list.size()==1,"actual owned primed TNT");actualTnt=list.get(0).getUUID();
    say("NATIVE_PRIMED owner="+p.getUUID()+" tnt="+actualTnt+" fuse="+list.get(0).getFuse());
    route(4,18,106,19,18,106,18,18,106,17,18,106,16,18,106,15,18,106,14,18,106,13,18,106,12,18,106,11,18,106,10); }break;
   case 4:walk();if(exploded){
    ck(ownedBlast&&detonateCount==1&&rootBefore==170&&brokenAt!=7&&boss.isAlive()&&boss.getHealth()==170,"actual blast cannot bypass locked core");
    ck(coreIncluded,"actual explosion event did not cover locked core part; geometry sample HOLD");
    var after=organHealth();int changed=0;for(int i=0;i<3;i++)if(after[i]<before[i])changed++;
    ck(changed<=1,"same explosion cannot spend multiple open organ hits");
    ck(count(item("luminite_shard"))==1&&count(item("lunar_ward"))==1&&w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,boss.getBoundingBox().inflate(18),q->q.getItem().is(item("luminite_shard"))).isEmpty(),"no unearned terminal reward");
    say("WARM_PASS actual_det=1 locked_core=170 organ_changes="+changed+" after="+Arrays.toString(after)+" hp="+p.getHealth()+" moves="+moves+" eyeMask="+eyeMask);finish();
   }else ck(t<180,"bounded actual blast");break;
  }
 }catch(Throwable x){hold(x);}}
 void hold(Throwable x){say(" HOLD phase="+phase+" age="+age+" "+x);finish();}
 void finish(){phase=0;if(p!=null){if(p.containerMenu!=p.inventoryMenu)p.closeContainer();w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}say("STOP_NOW");}
}
