package dev.riftstrata.world.wayfinding;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** QA sidecar: vanilla movement and entity interaction followed by the actual map issuance API. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class CrystalNativeQA {
 static final boolean ON=Boolean.getBoolean("qa.crystal.native"), B=Boolean.getBoolean("qa.crystal.candidate");
 static final ResourceLocation ID=new ResourceLocation("riftstrata","crystal_cavern");
 static final long SEED=Long.getLong("qa.crystal.seed",12001);
 static final boolean REVERSE=Boolean.getBoolean("qa.crystal.reverse");
 static final int DELAY=Integer.getInteger("qa.crystal.delay",0);
 static final double STEP=Double.parseDouble(System.getProperty("qa.crystal.step",".19"));
 static final BlockPos ANCHOR=SEED==2029 ? new BlockPos(148,-32,135) : new BlockPos(-92,-28,247);
 static final double Y=ANCHOR.getY(), Z=ANCHOR.getZ()+1.5;
 static final double OUT=ANCHOR.getX()-2.5, IN=ANCHOR.getX()+2.5;
 static final double START=REVERSE ? IN : OUT, END=REVERSE ? OUT : IN;

 static ServerPlayer player;static EmbeddedChannel wire;static Villager merchant;static int phase,age,steps,armTick=-1,observedTick=-1;
 static boolean terminal;
 static net.minecraft.world.level.block.state.BlockState watchedHead;
 static final BlockPos HEAD=ANCHOR.above();
 static void require(boolean b,String m){if(!b)throw new IllegalStateException(m);}
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
  if(!ON||terminal||e.phase!=TickEvent.Phase.END)return;
  var level=e.getServer().overworld();
  try{
   require((SEED==12001||SEED==2029)&&level.getSeed()==SEED&&STEP>=.18&&STEP<=.45&&DELAY>=0&&DELAY<5,"wrong seed/options");
   if(player==null){
    if(level.getChunkSource().getChunkNow(ANCHOR.getX()>>4,ANCHOR.getZ()>>4)==null)return;
    var gp=new GameProfile(UUID.fromString("a8013da1-410b-4a90-a713-f0fd2c697fa4"),"CrystalNativeQA");
    player=new ServerPlayer(level.getServer(),level,gp);
    var socket=new Connection(PacketFlow.SERVERBOUND){
     @Override public void send(Packet<?> p){}
     @Override public void send(Packet<?> p,PacketSendListener s){}
    };
    wire=new EmbeddedChannel(socket);
    player.connection=new ServerGamePacketListenerImpl(level.getServer(),socket,player);
    player.setGameMode(GameType.SURVIVAL);
    player.moveTo(START,Y,Z,-90,0);
    level.addNewPlayer(player);
    return;
   }
   player.doTick();
   if(++age>100)throw new IllegalStateException("actor timeout");
   var known=Wayfinding.resolve(level,player.blockPosition(),ID);
   if(phase==0 && age>=3+DELAY) {
    require(known.status()!=Wayfinding.Status.ENTRANCE,"scaffold/implicit map became available");
    merchant=EntityType.VILLAGER.create(level);
    require(merchant!=null,"villager constructor");
    merchant.setVillagerData(merchant.getVillagerData().setProfession(VillagerProfession.CARTOGRAPHER).setLevel(3));
    merchant.moveTo(START,Y,Z+.2,0,0);
    // The actual player entity-interaction path posts the original Forge event.
    player.setShiftKeyDown(true);
    var result=player.interactOn(merchant,InteractionHand.MAIN_HAND);
    if(!B)player.closeContainer();
    player.setShiftKeyDown(false);
    if(B)require(result.consumesAction(),"free clue did not consume explicit interaction");
    armTick=age;phase=1;
    System.out.println("QA_CRYSTAL_ASK expected="+B+" result="+result+" exactSpawn="+player.position());
   } else if(phase==1) {
    // Negative witness despite true nearby layout: jump through the strip while stopped.
    if(age==armTick+7)player.moveTo(REVERSE? OUT+.7 : IN-.9,Y,Z,-90,0);
    if(age==armTick+17) {
     require(known.status()!=Wayfinding.Status.ENTRANCE,"coordinate jump/idle incorrectly charted");
     player.moveTo(START,Y,Z,-90,0);
    }
    if(age==armTick+25)phase=2;
   } else if(phase==2) {
    if(known.status()==Wayfinding.Status.ENTRANCE && observedTick<0) {
     require(B&&known.position().equals(ANCHOR),"anchored unexpected position "+known);
     observedTick=age;
    }
    if(REVERSE ? player.getX()>END : player.getX()<END) {
     var before=player.position();
     player.move(MoverType.SELF,new Vec3(REVERSE?-STEP:STEP,0,0));
     steps++;
     require(Math.abs(player.getX()-before.x)>STEP*.70 && !player.horizontalCollision,"narrow native route blocked "+player.position());
    } else { phase=3; }
   } else if(phase==3 && age>armTick+40){
    var map=VillageWayfinding.newExplorationMap(level,player.blockPosition(),ID);
    require(map.isPresent()==B,"existing vanilla-map issuance mismatch");
    if(B) {
     var tag=map.orElseThrow().getTagElement(VillageWayfinding.MAP_TAG);
     require(tag!=null&&tag.getLong("anchor")==ANCHOR.asLong()&&ID.toString().equals(tag.getString("target")),"wrong map NBT");
     require(observedTick>armTick+25&&observedTick-armTick<56,"observation missed the moving visit "+observedTick);
     var other=level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
     require(other!=null&&"wrong_dimension".equals(Wayfinding.resolve(other,ANCHOR,ID).evidence()),"cross-dimension map witness");
     watchedHead=level.getBlockState(HEAD);
     require(watchedHead.is(net.minecraft.world.level.block.Blocks.CAVE_AIR),"actual roof cell");
     // Aux control only after sighting and minting: block the other lane, then restore exact bytes.
     level.setBlock(HEAD,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2);
     phase=4;
    } else pass();
   } else if(phase==4){
    require(Wayfinding.isInvalidated(level,ID,ANCHOR)&&!Wayfinding.isDemolished(level,ID,ANCHOR),"blocked is not demolition");
    level.setBlock(HEAD,watchedHead,2);
    phase=5;
   } else if(phase==5){
    require(!Wayfinding.isInvalidated(level,ID,ANCHOR),"reopening did not restore valid entry");
    pass();
   }
  } catch(RuntimeException ex) { if(watchedHead!=null)level.setBlock(HEAD,watchedHead,2);finish();System.out.println("QA_CRYSTAL_HOLD "+ex); }
 }
 static void pass(){finish();System.out.println("QA_CRYSTAL_PASS arm="+B+" realWalkSteps="+steps+" asked="+armTick+" witnessedTick="+observedTick+" map="+B+" reverse="+REVERSE+" step="+STEP+" jump=refused blockage="+(B?"checked_reversible":"n/a"));}
 static void finish(){terminal=true;if(merchant!=null)merchant.discard();if(player!=null)player.discard();if(wire!=null)wire.finishAndReleaseAll();}
}
