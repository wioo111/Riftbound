package privateqa.wild275;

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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("riftwild275qa")
public final class Wild275Observer {
 static final int[][] ROUTE={{6,7,18},{7,7,18},{8,7,18},{9,7,18},{10,7,18},{11,7,18},{12,7,18},{13,7,18},{14,7,18},{15,7,18},{16,7,18},{17,7,18},{18,7,18},{19,7,18},{20,7,18},{21,7,18},{22,7,18},{23,7,18},{24,7,18},{24,7,17},{24,7,16},{24,7,15},{24,7,14},{24,7,13},{24,7,12},{24,7,11},{24,6,10},{24,5,9},{24,4,8},{24,3,7},{24,2,6},{24,1,5},{23,1,5},{22,1,5},{21,1,5},{21,1,4},{21,1,5},{22,1,5},{23,1,5},{24,1,5},{24,2,6},{24,3,7},{24,4,8},{24,5,9},{24,6,10},{24,7,11},{24,7,12},{24,7,13},{24,7,14},{24,7,15},{24,7,16},{24,7,17},{24,7,18},{25,7,18},{26,7,18},{27,7,18},{28,7,18},{29,7,18},{30,7,18},{31,7,18},{32,7,18},{33,7,18},{34,7,18},{34,7,17},{34,7,16},{34,7,15},{34,7,14},{34,7,13},{34,7,12},{34,7,11},{34,7,12},{34,7,13},{34,7,14},{34,7,15},{34,7,16},{34,7,17},{34,7,18},{33,7,18},{32,7,18},{31,7,18},{30,7,18},{29,7,18},{28,7,18},{27,7,18},{26,7,18},{25,7,18},{24,7,18},{23,7,18},{22,7,18},{21,7,18},{20,7,18},{19,7,18},{18,7,18},{17,7,18},{16,7,18},{15,7,18},{14,7,18},{13,7,18},{12,7,18},{11,7,18},{10,7,18},{9,7,18},{8,7,18},{7,7,18},{6,7,18},{7,7,18},{8,7,18},{9,7,18},{10,7,18},{11,7,18},{12,7,18},{13,7,18},{14,7,18},{15,7,18},{16,7,18},{17,7,18},{18,7,18},{19,7,18},{20,7,18},{21,7,18},{22,7,18},{23,7,18},{24,7,18},{25,7,18},{26,7,18},{27,7,18},{28,7,18},{29,7,18},{30,7,18},{31,7,18},{32,7,18},{33,7,18},{34,7,18},{34,7,19},{34,7,20},{34,7,21},{34,7,22},{34,7,23},{34,7,24},{34,7,25},{34,7,26},{34,7,27},{34,7,28},{34,7,29},{33,7,29},{32,7,29},{31,7,29},{30,7,29},{29,7,29},{28,7,29},{28,7,28},{28,7,27},{28,7,26},{28,7,25},{28,7,24},{28,7,23},{28,7,22},{28,7,21},{28,7,20},{28,7,19},{28,7,18},{27,7,18},{26,7,18},{25,7,18},{24,7,18},{23,7,18},{22,7,18},{21,7,18},{20,7,18},{19,7,18},{18,7,18},{17,7,18},{16,7,18},{15,7,18},{14,7,18},{13,7,18},{12,7,18},{11,7,18},{10,7,18},{9,7,18},{8,7,18},{7,7,18},{6,7,18}};
 static final int[] LOOT_AT={35,69};
 static final BlockPos[] BARRELS={new BlockPos(21,1,3),new BlockPos(32,8,9)};
 static final String[] LOOT_NAMES={"mine","wagon"};
 static final int WALL_AT=147;
 net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece piece;net.minecraft.world.level.ChunkPos startChunk; int sneakTicks,attackCount,breakIndex,breakStart; boolean wallDone; BlockPos entrance,treeObstruction; int treeBreakStart,treesCleared;
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;boolean active,preflight;int tick,index,looted,stuck;double walked;int stairPoints;float startHp;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 BlockPos point(int[] a){return local(a[0],a[1],a[2]);}
 BlockPos local(int x,int y,int z){return net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(new BlockPos(x,y,z),net.minecraft.world.level.block.Mirror.NONE,piece.getRotation(),BlockPos.ZERO).offset(piece.getPosition());}
 boolean isAtLocal(BlockPos p,int x,int y,int z){return p.equals(local(x,y,z));}
 void locate(){
  var cache=w.getChunkSource(); var gen=cache.getGenerator(); var rand=cache.randomState();
  var set=w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET).get(new ResourceLocation("riftstrata","wild_badlands_settlement"));
  var spread=(net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement)set.placement();
  int candidates=0,biomeCandidates=0,valid=0; int maxRadius=8;
  for(int radius=0;radius<=maxRadius;radius++)for(int a=-radius;a<=radius;a++)for(int b=-radius;b<=radius;b++){
   if(Math.max(Math.abs(a),Math.abs(b))!=radius)continue;
   var c=spread.getPotentialStructureChunk(w.getSeed(),a*48,b*48); candidates++;
   int x=c.getMinBlockX()+8,z=c.getMinBlockZ()+8; boolean viable=false;
   for(int y:new int[]{64,80,100,120}){var key=gen.getBiomeSource().getNoiseBiome(x>>2,y>>2,z>>2,rand.sampler()).unwrapKey().map(k->k.location().getPath()).orElse("");if(key.equals("badlands")||key.equals("wooded_badlands")){viable=true;break;}}
   if(!viable)continue; biomeCandidates++;
   var ch=w.getChunk(c.x,c.z,net.minecraft.world.level.chunk.ChunkStatus.STRUCTURE_STARTS);
   for(var e:ch.getAllStarts().entrySet()){var key=w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(e.getKey());var ss=e.getValue();if(key==null||!key.getPath().equals("wild_badlands_settlement")||!ss.isValid())continue;
    valid++;out("SETTLEMENT_GRID_NATIVE_START seed="+w.getSeed()+" chunk="+c+" bbox="+ss.getBoundingBox());
    if(piece==null&&ss.getPieces().size()==1&&ss.getPieces().get(0) instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pp){piece=pp;startChunk=c;}
   }
  }
  out("SETTLEMENT_GRID_SURVEY seed="+w.getSeed()+" candidateCells="+candidates+" sampledClimateCandidates="+biomeCandidates+" realStarts="+valid+" radius="+maxRadius+" spacing=48 lowerBoundOnly=true");
 }
 
 void start(ServerStartedEvent e){
  var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");
  w=server.overworld();if(w.getSeed()!=-50119)throw new IllegalStateException("cold actual seed required");startChunk=new net.minecraft.world.level.ChunkPos(-22,100);var start=w.getChunk(startChunk.x,startChunk.z,net.minecraft.world.level.chunk.ChunkStatus.STRUCTURE_STARTS).getAllStarts().entrySet().stream().filter(x->String.valueOf(w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(x.getKey())).equals("riftstrata:wild_badlands_settlement")&&x.getValue().isValid()).findFirst().orElseThrow().getValue();piece=(net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece)start.getPieces().get(0);p=new ServerPlayer(server,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"MineWagonObserver"));
  Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);
  entrance=point(ROUTE[0]);index=148;looted=2;startHp=p.getHealth();active=true;
  if(p.getHealth()>10.1||p.getHealth()<9.5||p.blockPosition().distManhattan(local(30,7,29))>2)throw new IllegalStateException("cold player identity/state mismatch "+p.position()+" HP="+p.getHealth());
  w.getChunkSource().move(p);out("SETTLEMENT_COLD_RESUME player="+p.getUUID()+" pos="+p.position()+" hp="+p.getHealth()+" food="+p.getFoodData().getFoodLevel()+" inventory="+p.getInventory().items.stream().filter(a->!a.isEmpty()).toList()+" noTeleportNoHealthNoGearReset=true index="+index);
 }
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 void finish(String reason){out("MINE_WAGON_NATIVE_END reason="+reason+" rewards="+looted+" hp="+p.getHealth()+" startHP="+startHp+" pos="+p.blockPosition()+" index="+index+" walked="+walked+" stairPoints="+stairPoints+" sneakTicks="+sneakTicks+" attackCount="+attackCount+" treesCleared="+treesCleared+" wallDone="+wallDone+" origin="+entrance+" seed="+w.getSeed()+" transform="+piece.getPosition()+" rotation="+piece.getRotation());active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
 void inspectNative(){
  out("MINE_WAGON_NATIVE_STRUCTURE "+w.getChunk(startChunk.x,startChunk.z).getAllStarts().entrySet().stream().map(v->v.getValue().isValid()+" "+v.getValue().getBoundingBox()).toList());
  for(int z=6;z<=12;z++){
    int y=switch(z){case 11,12->6;default->z-5;};
    BlockPos q=local(24,y,z);out("MINE_NATIVE_TREAD "+q+" "+w.getBlockState(q)+" clearance="+w.getBlockState(q.above())+"/"+w.getBlockState(q.above(2)));
  }
  for(BlockPos wheel:new BlockPos[]{local(33,7,11),local(30,7,11),local(33,7,7),local(30,7,7),local(32,7,9)}){
    int contiguous=0,holes=0;boolean gap=false;List<String> cells=new ArrayList<>();
    for(int y=wheel.getY()-1;y>=wheel.getY()-7;y--){BlockPos q=new BlockPos(wheel.getX(),y,wheel.getZ());var st=w.getBlockState(q);boolean solid=st.isFaceSturdy(w,q,Direction.UP);cells.add(y+":"+st.getBlock()+":"+solid);if(!solid){holes++;gap=true;}else if(!gap)contiguous++;}
    out("WAGON_NATIVE_SUPPORT wheelOrBed="+wheel+" block="+w.getBlockState(wheel)+" contiguousGroundBelow="+contiguous+" holesAboveNativeBase="+holes+" cells="+cells);
  }
  for(int[] v:new int[][]{{8,13,8},{26,7,14},{21,1,3},{7,1,30},{15,2,30},{30,7,28},{5,7,11},{32,8,9},{25,7,28}}){BlockPos q=point(v);var b=w.getBlockEntity(q);out("SETTLEMENT_NATIVE_ALL_LOOT pos="+q+" table="+(b==null?"":b.saveWithoutMetadata().getString("LootTable")));}
  for(int[] v:new int[][]{{7,7,7},{6,7,6},{28,1,2},{28,7,2},{9,1,28},{9,6,28},{17,2,28},{17,6,28},{34,7,22},{36,7,30}}){BlockPos q=point(v);out("SETTLEMENT_NATIVE_LADDER_ENTRANCE local="+Arrays.toString(v)+" world="+q+" state="+w.getBlockState(q));}
  for(int i=0;i<BARRELS.length;i++){
   var b=w.getBlockEntity(point(new int[]{BARRELS[i].getX(),BARRELS[i].getY(),BARRELS[i].getZ()}));out("MINE_WAGON_NATIVE_UNOPENED "+LOOT_NAMES[i]+" pos="+local(BARRELS[i].getX(),BARRELS[i].getY(),BARRELS[i].getZ())+" loot="+(b==null?"":b.saveWithoutMetadata().getString("LootTable")));
  }
 }
 boolean take(int i){
  BlockPos at=local(BARRELS[i].getX(),BARRELS[i].getY(),BARRELS[i].getZ());var be=w.getBlockEntity(at);String table=be==null?"":be.saveWithoutMetadata().getString("LootTable");
  Vec3 end=Vec3.atCenterOf(at);
  double reach=p.getEyePosition().distanceTo(end);
  var ray=w.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),end,net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
  out("MINE_WAGON_NATIVE_REACH name="+LOOT_NAMES[i]+" eye="+p.getEyePosition()+" distance="+reach+" ray="+ray.getType()+" hit="+ray.getBlockPos()+" expected="+at);
  if(reach>4.5||ray.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK||!ray.getBlockPos().equals(at)||!table.equals("riftstrata:chests/wild_badlands/"+LOOT_NAMES[i]))return false;
  var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,ray);
  if(p.containerMenu==p.inventoryMenu)return false;
  var ids=new ArrayList<String>();for(int k=0;k<p.containerMenu.slots.size()-36;k++){var item=p.containerMenu.slots.get(k).getItem().copy();if(!item.isEmpty()){ids.add(item.toString());p.containerMenu.quickMoveStack(p,k);}}
  p.closeContainer();out("MINE_WAGON_NATIVE_LOOT name="+LOOT_NAMES[i]+" table="+table+" useResult="+result+" taken="+ids+" inventory="+p.getInventory().items.stream().filter(x->!x.isEmpty()).toList());
  return !ids.isEmpty();
 }
 void tick(TickEvent.LevelTickEvent e){
 if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
 try{
  tick++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();
  if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
  if(tick<100||!w.isPositionEntityTicking(p.blockPosition()))return;
  if(!preflight){preflight=true;inspectNative();if(!w.getBlockState(local(29,7,29)).isAir()||!w.getBlockState(local(29,8,29)).is(Blocks.CUT_RED_SANDSTONE)){finish("cold wall state mismatch");return;}breakIndex=1;out("SETTLEMENT_COLD_WALL priorLowerAir=true upperIntact=true");}
  if(!p.isAlive()){finish("death");return;}
  if(p.isUsingItem()&&p.getUseItem().is(Items.SHIELD)&&p.getAttackStrengthScale(0)>.94f)p.releaseUsingItem();if(p.isUsingItem()){if(breakStart>0){p.gameMode.handleBlockBreakAction(local(29,7+breakIndex,29),ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,Direction.UP,w.getMaxBuildHeight(),2);breakStart=0;}return;}
  if(p.getHealth()<12&&p.getFoodData().needsFood()){
    int num=-1;for(int j=0;j<9;j++)if(p.getInventory().items.get(j).is(Items.BREAD)){num=j;break;}
    if(num>=0){if(breakStart>0){p.gameMode.handleBlockBreakAction(local(29,7+breakIndex,29),ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,Direction.UP,w.getMaxBuildHeight(),2);breakStart=0;}p.getInventory().selected=num;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);out("MINE_WAGON_NATIVE_FOOD hp="+p.getHealth());return;}
  }
  if(index>=ROUTE.length){finish(looted==2&&wallDone?"coldWallEscapeAndReturn":"incomplete");return;}
  boolean stealth=index>=105&&index<=WALL_AT;p.setShiftKeyDown(stealth);if(stealth&&p.isShiftKeyDown())sneakTicks++;
  if(!stealth){var targets=w.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(3.2),m->m.isAlive()&&m.getTarget()==p&&p.hasLineOfSight(m)&&p.distanceTo(m)<=2.8);if(!targets.isEmpty()&&p.getInventory().items.get(0).is(Items.IRON_SWORD)){if(breakStart>0){p.gameMode.handleBlockBreakAction(local(29,7+breakIndex,29),ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,Direction.UP,w.getMaxBuildHeight(),2);breakStart=0;out("SETTLEMENT_COLD_ABORT_MINING_FOR_COMBAT");}p.getInventory().selected=0;Mob m=targets.get(0);if(p.getAttackStrengthScale(0)>.94f){float hp=m.getHealth();p.attack(m);if(m.getHealth()<hp)attackCount++;out("SETTLEMENT_NATIVE_ASSAULT target="+ForgeRegistries.ENTITY_TYPES.getKey(m.getType())+" HP="+hp+"->"+m.getHealth());}else{p.startUsingItem(InteractionHand.OFF_HAND);}if(p.getAttackStrengthScale(0)>.90f&&p.isUsingItem())p.releaseUsingItem();return;}else if(p.isUsingItem()&&p.getUseItem().is(Items.SHIELD))p.releaseUsingItem();}
  if(index==WALL_AT+1&&!wallDone){
   BlockPos at=local(29,7+breakIndex,29);if(w.getBlockState(at).isAir()){breakStart=0;if(++breakIndex>=2){wallDone=true;out("SETTLEMENT_NATIVE_WALL_ESCAPE bothBlocksAir=true sneakTicks="+sneakTicks);}return;}
   if(p.getEyePosition().distanceTo(Vec3.atCenterOf(at))>4.5){finish("wallOutOfReach");return;}
   int pick=-1;for(int j=0;j<9;j++)if(p.getInventory().items.get(j).is(Items.IRON_PICKAXE)){pick=j;break;}if(pick<0){finish("missingPick");return;}p.getInventory().selected=pick;
   if(breakStart==0){breakStart=tick;out("SETTLEMENT_NATIVE_WALL_BREAK start block="+at+" state="+w.getBlockState(at)+" tool="+p.getMainHandItem());p.gameMode.handleBlockBreakAction(at,ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,Direction.UP,w.getMaxBuildHeight(),0);}
   if(tick-breakStart==35)p.gameMode.handleBlockBreakAction(at,ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,Direction.UP,w.getMaxBuildHeight(),1);
   if(w.getBlockState(at).isAir()){breakStart=0;if(++breakIndex>=2){wallDone=true;out("SETTLEMENT_NATIVE_WALL_ESCAPE bothBlocksAir=true sneakTicks="+sneakTicks);}}
   else if(tick-breakStart>90){finish("actualWallBreakFailed "+at);return;}return;
  }
  BlockPos next=point(ROUTE[index]);Vec3 target=Vec3.atBottomCenterOf(next);Vec3 delta=target.subtract(p.position());
  int[] l=ROUTE[index];boolean stair=l[0]==24&&l[2]>=6&&l[2]<=12;
  // Real naturally generated foliage can grow across the authored street after its structure step. Ordinary survival clears only blocking tree blocks, never the road or any wall except the explicit marked escape test.
  if(treeObstruction!=null&&w.getBlockState(treeObstruction).isAir()){out("SETTLEMENT_NATIVE_TREE_CLEARED pos="+treeObstruction+" actualAir=true");treesCleared++;treeObstruction=null;treeBreakStart=0;}
  if(treeObstruction==null&&delta.horizontalDistance()<1.4&&Math.abs(delta.y)<.2){for(BlockPos q:List.of(next,next.above())){var st=w.getBlockState(q);if(st.is(net.minecraft.tags.BlockTags.LOGS)||st.is(net.minecraft.tags.BlockTags.LEAVES)){treeObstruction=q;break;}}}
  if(treeObstruction!=null){int axe=-1;for(int j=0;j<9;j++)if(p.getInventory().items.get(j).is(Items.IRON_AXE)){axe=j;break;}if(axe<0){finish("missingAxe");return;}p.getInventory().selected=axe;
   if(treeBreakStart==0){treeBreakStart=tick;p.gameMode.handleBlockBreakAction(treeObstruction,ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,Direction.UP,w.getMaxBuildHeight(),0);out("SETTLEMENT_NATIVE_TREE_BREAK pos="+treeObstruction+" state="+w.getBlockState(treeObstruction));}
   if(tick-treeBreakStart==45)p.gameMode.handleBlockBreakAction(treeObstruction,ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,Direction.UP,w.getMaxBuildHeight(),1);
   if(tick-treeBreakStart>90){finish("naturalTreeBlockTimeout "+treeObstruction);return;}return;
  }
  if(delta.horizontalDistance()<.075&&Math.abs(delta.y)<(stair?.56:.16)){
    if(stair){stairPoints++;out("MINE_NATIVE_STAIR_REACHED index="+index+" target="+target+" actual="+p.position()+" grounded="+p.onGround());}
    if(looted<LOOT_AT.length&&LOOT_AT[looted]==index){if(!take(looted)){finish("lootUnavailable "+LOOT_NAMES[looted]);return;}looted++;}
    index++;return;
  }
  // Only horizontal input plus a small downward gravity step. The original
  // Minecraft collision/step-up routine performs all staircase ascent.
  Vec3 before=p.position();p.move(MoverType.SELF,new Vec3(0,-.08,0));
  delta=target.subtract(p.position());Vec3 flat=new Vec3(delta.x,0,delta.z);
  if(flat.length()>.001)p.move(MoverType.SELF,flat.normalize().scale(Math.min(stealth?.065:.13,flat.length())));
  double moved=p.position().distanceTo(before);walked+=moved;
  if(tick%60==0)out("MINE_WAGON_NATIVE_STEP index="+index+" pos="+p.position()+" target="+target+" grounded="+p.onGround()+" horizCollision="+p.horizontalCollision+" hp="+p.getHealth());
  if(moved<.003){if(++stuck>80){finish("collisionAt "+next+" actual="+p.position()+" feet="+w.getBlockState(p.blockPosition())+" below="+w.getBlockState(p.blockPosition().below()));return;}}else stuck=0;
 }catch(Throwable t){t.printStackTrace();finish("exception "+t);}
 }
}
