package privateqa.wings19;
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
@Mod("wings19qa")
public final class WingsProbe {
 static BlockPos b(int x,int y,int z){return new BlockPos(x,y,z);}
 static final BlockPos ROOT=b(-3504,97,-2400), FORGE_BARREL=b(-3495,108,-2395), COURT_BARREL=b(-3524,108,-2381);
 static final BlockPos ANCHOR=b(-3505,108,-2397);
 static final UUID UID=UUID.fromString("19001900-0000-4000-8000-000000001936");
 static final String WORKS="riftstrata:chests/ancient/works", TOMB="riftstrata:chests/ancient/tomb";
 static final long WORKS_SEED=1090361830117992905L, TOMB_SEED=-2597095493395530724L;
 static final List<BlockPos> FORGE=List.of(b(-3505,108,-2397),b(-3504,108,-2397),b(-3503,108,-2397),b(-3502,108,-2397),b(-3501,108,-2397),b(-3500,108,-2397),b(-3499,108,-2397),b(-3498,108,-2397),b(-3497,108,-2397),b(-3496,108,-2397));
 static final List<BlockPos> FORGELOOT=List.of(b(-3496,108,-2397),b(-3495,108,-2397),b(-3495,108,-2396));
 static final List<BlockPos> ROOTTOCOURT=List.of(b(-3505,108,-2397),b(-3506,108,-2397),b(-3507,108,-2397),b(-3508,108,-2397),b(-3509,108,-2397),b(-3510,108,-2397),b(-3511,108,-2397),b(-3512,108,-2397),b(-3513,108,-2397),b(-3514,108,-2397),b(-3514,108,-2396),b(-3514,108,-2395),b(-3514,108,-2394),b(-3514,108,-2393),b(-3514,108,-2392),b(-3514,108,-2391),b(-3514,108,-2390),b(-3514,108,-2389),b(-3514,108,-2388),b(-3514,108,-2387),b(-3514,108,-2386),b(-3514,108,-2385),b(-3514,108,-2384),b(-3514,108,-2383),b(-3514,108,-2382),b(-3514,108,-2381),b(-3514,108,-2380),b(-3515,108,-2380),b(-3515,108,-2379),b(-3516,107,-2379),b(-3517,107,-2379),b(-3518,108,-2379),b(-3519,108,-2379),b(-3520,108,-2379));
 static final List<BlockPos> COURT=List.of(b(-3520,108,-2379),b(-3521,108,-2379),b(-3522,108,-2379),b(-3523,108,-2379),b(-3524,108,-2379),b(-3525,108,-2379),b(-3526,108,-2379),b(-3526,108,-2380),b(-3526,108,-2381),b(-3525,108,-2381));

 final String mode=System.getProperty("wings19.mode","");
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int phase,t,age,wi,moves,changed;List<BlockPos> path=List.of();
 static void ck(boolean ok,String s){if(!ok)throw new IllegalStateException(s);}
 static void say(String s){System.out.println("NATIVE_WINGS19 "+s);}
 public WingsProbe(){if(Boolean.getBoolean("wings19.native")){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 void start(ServerStartedEvent e){try{
  ck(Set.of("warm","cold").contains(mode),"explicit mode");var s=e.getServer();
  ck(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Wings19Synthetic"),"disposable copy only");
  w=s.overworld();ck(w.getSeed()==12001L&&w.getForcedChunks().isEmpty(),"true seed no forced");
  p=new ServerPlayer(s,w,new GameProfile(UID,"Wings19QA"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
  s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);p.setGameMode(GameType.SURVIVAL);
  if(mode.equals("warm")){ck(p.getInventory().isEmpty(),"no gifted items");p.teleportTo(w,ANCHOR.getX()+.5,ANCHOR.getY(),ANCHOR.getZ()+.5,0,0);w.getChunkSource().move(p);say("ONE_CONTROLLED_ADMISSION true root threshold "+ANCHOR);}
  phase=1;
 }catch(Throwable e1){hold(e1);}}
 void drain(){wire.runPendingTasks();Object q;while((q=wire.readOutbound())!=null)try{
  if(q instanceof ClientboundPlayerPositionPacket pos)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
  else if(q instanceof ClientboundKeepAlivePacket ping)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(ping.getId()));
 }finally{ReferenceCountUtil.release(q);}}
 void crouch(boolean yes){p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,yes?ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY:ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));ck(p.isShiftKeyDown()==yes,"native crouch");}
 void next(int i){phase=i;t=0;wi=0;}
 void go(int i,List<BlockPos> v){path=v;next(i);}
 static List<BlockPos> reverse(List<BlockPos> v){var r=new ArrayList<>(v);Collections.reverse(r);return r;}
 boolean walk(){if(wi==path.size())return true;BlockPos pos=path.get(wi);ck(w.hasChunkAt(pos)&&w.isPositionEntityTicking(pos),"actual loaded "+pos);
  ck(w.getBlockState(pos).isAir()&&w.getBlockState(pos.above()).isAir()&&w.getBlockState(pos.below()).isFaceSturdy(w,pos.below(),Direction.UP),"actual original dry stand "+pos);
  Vec3 target=Vec3.atBottomCenterOf(pos),old=p.position(),delta=target.subtract(old),flat=delta.multiply(1,0,1);
  if(flat.lengthSqr()<.012&&Math.abs(delta.y)<.10){if(!p.isShiftKeyDown())crouch(true);say("NATIVE_STAND phase="+phase+" index="+wi+" "+pos+" hp="+p.getHealth());wi++;return wi==path.size();}
  boolean descend=delta.y<-.05;if(descend&&p.isShiftKeyDown())crouch(false);double dy=delta.y>.05?Math.min(.40,delta.y+.02):descend&&flat.lengthSqr()<.014?Math.max(-.28,delta.y):0;
  var dest=old.add(flat.lengthSqr()<.012?Vec3.ZERO:flat.normalize().scale(Math.min(.16,flat.length()))).add(0,dy,0);
  if(!w.noCollision(p,p.getBoundingBox().move(dest.subtract(old)))){if(dy<=0)return false;dest=old.add(0,dy,0);ck(w.noCollision(p,p.getBoundingBox().move(dest.subtract(old))),"natural step collision "+pos);}
  p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(dest.x,dest.y,dest.z,dy==0&&!descend));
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
 RandomizableContainerBlockEntity barrel(BlockPos a){var be=w.getBlockEntity(a);ck(w.getBlockState(a).is(Blocks.BARREL)&&be instanceof RandomizableContainerBlockEntity,"actual natural barrel "+a);return (RandomizableContainerBlockEntity)be;}
 void verifyUnopened(BlockPos a,String table,long seed){var d=barrel(a).saveWithFullMetadata();ck(d.getString("LootTable").equals(table)&&d.getLong("LootTableSeed")==seed&&!d.contains("Items"),"unopened original "+a);}
 void take(BlockPos a){crouch(false);empty();click(a);ck(p.containerMenu!=p.inventoryMenu&&p.containerMenu.slots.size()>=27,"actual barrel menu");int idx=-1;
  for(int i=0;i<27;i++)if(!p.containerMenu.getSlot(i).getItem().isEmpty()){idx=i;break;}
  ck(idx>=0,"original loot");var item=p.containerMenu.getSlot(idx).getItem().copy();ck(!p.containerMenu.quickMoveStack(p,idx).isEmpty()&&p.containerMenu.getSlot(idx).getItem().isEmpty(),"ordinary loot pickup");
  p.closeContainer();ck(!barrel(a).saveWithFullMetadata().contains("LootTable"),"consumed original loot seed");say("NATIVE_PICKUP barrel="+a+" item="+item);crouch(true);
 }
 String hash(String text){try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception x){throw new IllegalStateException(x);}}
 String digest(){return hash(barrel(FORGE_BARREL).saveWithFullMetadata().getList("Items",10).toString()+"|"+barrel(COURT_BARREL).saveWithFullMetadata().getList("Items",10).toString()+"|"+p.getInventory().save(new net.minecraft.nbt.ListTag()).toString());}
 void roots(){var ch=w.getChunkSource().getChunkNow(ROOT.getX()>>4,ROOT.getZ()>>4);var reg=w.registryAccess().registryOrThrow(Registries.STRUCTURE);var type=reg.get(new ResourceLocation("riftstrata","ancient_waystation"));
  ck(ch!=null&&ch.getStartForStructure(type)!=null&&ch.getStartForStructure(type).isValid(),"original natural root");
  var pieces=ch.getStartForStructure(type).getPieces();
  ck(pieces.stream().anyMatch(a->a.getBoundingBox().isInside(FORGE_BARREL))&&pieces.stream().anyMatch(a->a.getBoundingBox().isInside(COURT_BARREL)),"both original native wing boxes");
 }
 boolean lamp(int x){return w.getBlockState(b(x,108,-2399)).is(Blocks.REDSTONE_LAMP)&&w.getBlockState(b(x,108,-2399)).getValue(BlockStateProperties.LIT);}
 void toggle(int x){ck(!lamp(x),"original off lamp");crouch(false);empty();click(b(x,108,-2398));crouch(true);say("NATIVE_LEVER "+x);}
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase==0)return;try{
  p.doTick();drain();t++;ck(++age<3600&&p.isAlive()&&w.getForcedChunks().isEmpty(),"bounded native actor");
  if(age%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
  if(!w.isPositionEntityTicking(FORGE_BARREL)||!w.isPositionEntityTicking(COURT_BARREL))return;
  switch(phase){
   case 1:if(t<80)return;roots();if(mode.equals("cold")){ck(p.position().distanceTo(Vec3.atBottomCenterOf(ANCHOR))<.2,"same cold actor return");ck(lamp(-3496)&&lamp(-3498)&&lamp(-3500),"three original lamps stay on");ck(!barrel(FORGE_BARREL).saveWithFullMetadata().contains("LootTable")&&!barrel(COURT_BARREL).saveWithFullMetadata().contains("LootTable"),"opened original loot persists no refill");ck(digest().equals(System.getProperty("wings19.warmDigest","")),"exact cold retained original containers and inventory hash");say("COLD_PASS original lamps and loot unpack persistence digest="+digest());finish();return;}
    verifyUnopened(FORGE_BARREL,WORKS,WORKS_SEED);verifyUnopened(COURT_BARREL,TOMB,TOMB_SEED);crouch(true);go(2,FORGE);break;
   case 2:if(walk()){toggle(-3496);next(3);}break;
   case 3:if(t>=10){ck(lamp(-3496),"first actual powered lamp");go(4,List.of(b(-3497,108,-2397),b(-3498,108,-2397)));}break;
   case 4:if(walk()){toggle(-3498);next(5);}break;
   case 5:if(t>=10){ck(lamp(-3498),"second actual lamp");go(6,List.of(b(-3499,108,-2397),b(-3500,108,-2397)));}break;
   case 6:if(walk()){toggle(-3500);next(7);}break;
   case 7:if(t>=10){ck(lamp(-3500),"third actual lamp");say("NATIVE_THREE_LAMPS all live");go(8,List.of(b(-3499,108,-2397),b(-3498,108,-2397),b(-3497,108,-2397),b(-3496,108,-2397)));}break;
   case 8:if(walk())go(9,FORGELOOT);break;
   case 9:if(walk()){take(FORGE_BARREL);go(10,reverse(FORGELOOT));}break;
   case 10:if(walk())go(11,reverse(FORGE));break;
   case 11:if(walk())go(12,ROOTTOCOURT);break;
   case 12:if(walk())go(13,COURT);break;
   case 13:if(walk()){take(COURT_BARREL);go(14,reverse(COURT));}break;
   case 14:if(walk())go(15,reverse(ROOTTOCOURT));break;
   case 15:if(walk()){ck(p.position().distanceTo(Vec3.atBottomCenterOf(ANCHOR))<.2,"actual full return");ck(lamp(-3496)&&lamp(-3498)&&lamp(-3500),"all retained");say("WARM_PASS digest="+digest()+" two actual natural wings moves="+moves+" hp="+p.getHealth()+" pos="+p.position());finish();}break;
  }
 }catch(Throwable x){hold(x);}}
 void hold(Throwable x){say("HOLD phase="+phase+" tick="+age+" "+x);finish();}
 void finish(){phase=0;if(p!=null){if(p.containerMenu!=p.inventoryMenu)p.closeContainer();w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}say("STOP_NOW");}
}
