package privateqa.naturalmap;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.world.wayfinding.*;
import java.util.*;
@Mod("naturalmapqa")
public final class NaturalMap {
 final BlockPos first=new BlockPos(1321,64,-1878);
 final ResourceLocation target=new ResourceLocation("riftstrata","corruption_ravine");
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;BlockPos secondProbe,second,desk;int phase,ticks;ItemStack old;
 ServerPlayer recipient;EmbeddedChannel recipientWire;net.minecraft.world.entity.item.ItemEntity gift;ItemStack expectedGift;int coldOldId,coldNewId;
 public NaturalMap(){MinecraftForge.EVENT_BUS.register(this);}
 void check(boolean o,String s){if(!o)throw new AssertionError(s);System.out.println("NAT288_PASS "+s);}
 @SubscribeEvent public void commands(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("nat288seek").requires(c->c.hasPermission(4)).executes(c->seek(c.getSource().getLevel())));
  e.getDispatcher().register(Commands.literal("nat288cold").requires(c->c.hasPermission(4)).then(Commands.argument("oldid",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).then(Commands.argument("newid",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).executes(c->cold(c.getSource().getLevel(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"oldid"),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"newid"))))));
  e.getDispatcher().register(Commands.literal("nat288map").requires(c->c.hasPermission(4)).then(Commands.argument("second",BlockPosArgument.blockPos()).executes(c->begin(c.getSource().getLevel(),BlockPosArgument.getBlockPos(c,"second")))));
 }
 int cold(ServerLevel l,int oldId,int newId){
  w=l;var cache=Wayfinding.rechartedMap(w,oldId);
  check(cache.is(Items.FILLED_MAP)&&MapItem.getMapId(cache)==newId&&MapItem.getSavedData(cache,w)!=null,"I19 cold native saved replacement exact id");
  second=BlockPos.of(cache.getTagElement(VillageWayfinding.MAP_TAG).getLong("anchor"));
  check(!Wayfinding.isInvalidated(w,target,second)&&Wayfinding.otherEntrance(w,first,target,first,0).orElseThrow().position().equals(second),"I19 cold alternative original production directory");
  check(Wayfinding.isDemolished(w,target,first),"I19 cold original durable demolition");
  old=new ItemStack(Items.FILLED_MAP);old.getOrCreateTag().putInt("map",oldId);var proof=old.getOrCreateTagElement(VillageWayfinding.MAP_TAG);
  proof.putString("target",target.toString());proof.putString("dimension",w.dimension().location().toString());proof.putLong("anchor",first.asLong());
  check(MapItem.getSavedData(old,w)!=null,"I19 cold original saved actual map data; item reconstructed from warm exact id/anchor");
  p=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.fromString("1fbe64d2-a544-4800-a361-8851953171cc"),"NaturalMap288"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();w.getServer().getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);
  boolean defer=false;
  try {
   desk=first.offset(1,0,0);p.teleportTo(w,desk.getX()+.5,desk.getY()+1,desk.getZ()+.5,0,0);
   var menu=new CartographyTableMenu(17,p.getInventory(),ContainerLevelAccess.create(w,desk));
   menu.getSlot(0).set(old.copy());menu.getSlot(1).set(new ItemStack(Items.COMPASS));
   var got=menu.getSlot(2).safeTake(64,64,p);
   check(ItemStack.isSameItemSameTags(cache,got)&&!menu.getSlot(0).hasItem()&&!menu.getSlot(1).hasItem(),"I19 cold native second copy exact earlier replacement and one cost");
   var capped=MapItem.create(w,second.getX(),second.getZ(),(byte)4,true,true);capped.getOrCreateTag().put(VillageWayfinding.MAP_TAG,cache.getTagElement(VillageWayfinding.MAP_TAG).copy());
   net.minecraft.world.level.saveddata.maps.MapItemSavedData.addTargetDecoration(capped,second,"+",net.minecraft.world.level.saveddata.maps.MapDecoration.Type.TARGET_X);
   menu.getSlot(0).set(capped);menu.getSlot(1).set(new ItemStack(Items.PAPER));
   check(menu.getSlot(2).getItem().isEmpty()&&menu.getSlot(0).hasItem()&&menu.getSlot(1).hasItem(),"I17 native max scale refuses without consumption");
   p.getInventory().setItem(0,old.copy());p.getInventory().setItem(1,got.copy());
   menu.getSlot(0).set(got.copy());menu.getSlot(1).set(new ItemStack(Items.MAP));
   var copies=menu.getSlot(2).safeTake(64,64,p);
   check(copies.getCount()==2&&ItemStack.isSameItemSameTags(got,copies),"I16 native copies same actual second route");
   expectedGift=copies.copyWithCount(1);p.getInventory().setItem(2,expectedGift.copy());
   gift=p.drop(p.getInventory().removeItem(2,1),false,false);check(gift!=null,"I16 actual original player dropped physical copied map");
   recipient=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.fromString("1fbe64d2-a544-4800-a361-8851953171cd"),"MapRecipient288"));var r=new Connection(PacketFlow.SERVERBOUND);recipientWire=new EmbeddedChannel(r);r.setProtocol(ConnectionProtocol.PLAY);recipientWire.runPendingTasks();w.getServer().getPlayerList().placeNewPlayer(r,recipient);recipient.setGameMode(GameType.SURVIVAL);
   recipient.teleportTo(w,gift.getX(),gift.getY(),gift.getZ(),0,0);recipient.setNoGravity(true);p.teleportTo(w,desk.getX()+5.5,desk.getY()+2,desk.getZ()+.5,0,0);p.setNoGravity(true);
   coldOldId=oldId;coldNewId=newId;phase=4;ticks=0;defer=true;return 1;
  } finally {if(!defer)finish();}
 }
 int seek(ServerLevel level){
  var reg=level.registryAccess();var generator=(NoiseBasedChunkGenerator)level.getChunkSource().getGenerator();
  var random=level.getChunkSource().randomState();var state=level.getChunkSource().getGeneratorState();
  var id=new ResourceLocation("riftstrata","corruption_rift");
  var structure=reg.registryOrThrow(Registries.STRUCTURE).get(id);
  var set=reg.registryOrThrow(Registries.STRUCTURE_SET).get(id);
  var placement=(RandomSpreadStructurePlacement)set.placement();
  int ax=Math.floorDiv(first.getX()>>4,placement.spacing()),az=Math.floorDiv(first.getZ()>>4,placement.spacing());
  ArrayList<ChunkPos> candidates=new ArrayList<>();
  for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){
   var c=placement.getPotentialStructureChunk(level.getSeed(),(ax+dx)*placement.spacing(),(az+dz)*placement.spacing());
   if(c.getMinBlockX()==(first.getX()>>4<<4)&&c.getMinBlockZ()==(first.getZ()>>4<<4))continue;
   var q=new BlockPos(c.getMinBlockX(),64,c.getMinBlockZ());
   long ds=(long)(q.getX()-first.getX())*(q.getX()-first.getX())+(long)(q.getZ()-first.getZ())*(q.getZ()-first.getZ());
   if(ds>128L*128&&ds<2700L*2700&&placement.isStructureChunk(state,c.x,c.z))candidates.add(c);
  }
  candidates.sort(java.util.Comparator.comparingLong(c->(long)(c.getMinBlockX()-first.getX())*(c.getMinBlockX()-first.getX())+(long)(c.getMinBlockZ()-first.getZ())*(c.getMinBlockZ()-first.getZ())));
  int count=0;
  for(var c:candidates){
   count++;
   var result=structure.generate(reg,generator,generator.getBiomeSource(),random,level.getStructureManager(),level.getSeed(),c,0,level,b->structure.biomes().contains(b));
   if(!result.isValid())continue;
   var box=result.getBoundingBox();System.out.println("NAT288_CANDIDATE x="+c.getMinBlockX()+" z="+c.getMinBlockZ()+" centerX="+box.getCenter().getX()+" centerZ="+box.getCenter().getZ()+" bbox="+box+" checked="+count);return 1;
  }
  System.out.println("NAT288_NO_CANDIDATE checked="+count);return 0;
 }
 int begin(ServerLevel l,BlockPos q){
  if(l.getSeed()!=2029||!l.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toString().contains("CloseNaturalMapSynthetic"))throw new IllegalStateException("isolated seed2029 fixture only");
  w=l;secondProbe=q;phase=1;ticks=0;
  var result=Wayfinding.resolve(w,first,target);
  check(result.status()==Wayfinding.Status.ENTRANCE&&first.equals(result.position())&&!Wayfinding.isDemolished(w,target,first),"original R16 entrance production witness");
  old=VillageWayfinding.issueObserved(w,target,result).orElseThrow();
  check(MapItem.getSavedData(old,w)!=null,"original real map by production issuance");
  p=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.fromString("1fbe64d2-a544-4800-a361-8851953171cc"),"NaturalMap288"));
  var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();w.getServer().getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);
  p.teleportTo(w,q.getX()+.5,q.getY(),q.getZ()+.5,0,0);
  Wayfinding.follow(p,target);
  return 1;
 }
 @SubscribeEvent public void tick(TickEvent.ServerTickEvent e){
  if(phase==0||e.phase!=TickEvent.Phase.END)return;
  try{
   p.doTick();wire.runPendingTasks();Object message;while((message=wire.readOutbound())!=null)ReferenceCountUtil.release(message);
   if(++ticks>1000)throw new AssertionError("bounded witness timeout");
   if(phase==4){
    recipient.doTick();recipientWire.runPendingTasks();while((message=recipientWire.readOutbound())!=null)ReferenceCountUtil.release(message);
    if(!gift.isRemoved()&&!gift.hasPickUpDelay())gift.playerTouch(recipient);
    if(recipient.getInventory().items.stream().noneMatch(i->ItemStack.isSameItemSameTags(i,expectedGift)))return;
    check(MapItem.getSavedData(expectedGift,w)!=null&&MapItem.getMapId(expectedGift)==coldNewId,"I16 actual separate recipient native item pickup preserves map anchor and id");
    System.out.println("NAT288_COLD_PASS old="+coldOldId+" replacement="+coldNewId+" second="+second+" maxscale=true crossPlayerPickup=true");finish();return;
   }
   if(phase==1){
    var res=Wayfinding.resolve(w,secondProbe,target);
    if(res.status()!=Wayfinding.Status.ENTRANCE||res.position()==null||res.position().equals(first))return;
    second=res.position();
    check(res.evidence().startsWith("verified_")&&second.distSqr(secondProbe)<48*48,"second actual production follow witness "+res);
    check(w.getBlockState(second.below()).is(Blocks.LADDER)&&w.getBlockState(second).isAir()&&w.getBlockState(second.above()).isAir(),"second genuine ladder and clearance");
    p.teleportTo(w,first.getX()+1.5,first.getY()-1,first.getZ()+.5,0,0);
    phase=2;return;
   }
   if(phase==2){
    if(!w.isPositionEntityTicking(first))return;
    check(w.getBlockState(first.below()).is(Blocks.LADDER),"first natural ladder before player demolition");
    check(p.gameMode.destroyBlock(first.below()),"native survival demolition actual first ladder");phase=3;return;
   }
   if(phase==3){
    if(!Wayfinding.isDemolished(w,target,first))return;
    check(!Wayfinding.isInvalidated(w,target,second),"second natural entry still validated");
    var other=Wayfinding.otherEntrance(w,first,target,first,0).orElseThrow();
    check(other.position().equals(second),"production alternate is exact real second entrance");
    desk=first.offset(1,0,0);w.setBlockAndUpdate(desk,Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
    var menu=new CartographyTableMenu(7,p.getInventory(),ContainerLevelAccess.create(w,desk));
    var oldId=MapItem.getMapId(old);var copy=old.copy();
    menu.getSlot(0).set(copy);menu.getSlot(1).set(new ItemStack(Items.COMPASS));
    check(menu.getSlot(2).hasItem(),"native cartography output after real demolition");
    var got=menu.getSlot(2).safeTake(64,64,p);
    var mark=got.getTagElement(VillageWayfinding.MAP_TAG);
    check(got.is(Items.FILLED_MAP)&&mark!=null&&mark.getLong("anchor")==second.asLong()&&MapItem.getSavedData(got,w)!=null,"native replacement actual map anchored second");
    check(!MapItem.getMapId(got).equals(oldId)&&!menu.getSlot(0).hasItem()&&!menu.getSlot(1).hasItem(),"one native map and compass paid");
    check(old.getTagElement(VillageWayfinding.MAP_TAG).getLong("anchor")==first.asLong(),"original unchanged");
    System.out.println("NAT288_REAL_PASS old="+oldId+" new="+MapItem.getMapId(got)+" first="+first+" second="+second+" actualProof="+resText(other));
    finish();
   }
  }catch(Throwable x){x.printStackTrace();System.out.println("NAT288_FAIL "+x);finish();}
 }
 String resText(Wayfinding.Result other){return other.evidence();}
 void finish(){phase=0;if(recipient!=null){w.getServer().getPlayerList().remove(recipient);recipient=null;}if(recipientWire!=null){recipientWire.finishAndReleaseAll();recipientWire=null;}if(p!=null){w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}}
}
