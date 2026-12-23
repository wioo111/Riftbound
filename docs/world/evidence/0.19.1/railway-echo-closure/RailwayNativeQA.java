package dev.riftstrata.world.echoes;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="riftstrata")
public final class RailwayNativeQA {
 static final BlockPos GAP=new BlockPos(11,90,3063), TORCH=GAP.north(), LAMP=TORCH.above();
 static final boolean ENABLE=Boolean.getBoolean("qa.rail.native");
 static ServerPlayer player; static EmbeddedChannel wire; static int age, chimes, darkBefore, positiveBefore, placements;
 static boolean darkControl, terminal, darkVerified;
 static boolean lit(ServerLevel l){var s=l.getBlockState(LAMP);return s.is(Blocks.REDSTONE_LAMP)&&s.getValue(BlockStateProperties.LIT);}
 static boolean powered(ServerLevel l){var s=l.getBlockState(GAP);return s.is(Blocks.POWERED_RAIL)&&s.getValue(BlockStateProperties.POWERED);}
 static void require(boolean x,String why){if(!x)throw new IllegalStateException(why);}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void onPlace(BlockEvent.EntityPlaceEvent e){
  if(!ENABLE||terminal||player==null||e.getEntity()!=player||!e.getPos().equals(GAP)&&!e.getPos().equals(TORCH))return;
  placements++;
  if(darkControl&&e.getPos().equals(TORCH)&&e.getLevel() instanceof ServerLevel l){
   var server=l.getServer();
   // Fault injection isolated to the lamp state, before production confirmation but after actual placement.
   server.tell(new TickTask(server.getTickCount(),()->{
    var s=l.getBlockState(LAMP);
    if(lit(l)&&powered(l)){
     l.setBlock(LAMP,s.setValue(BlockStateProperties.LIT,false),2);
     darkVerified=!lit(l)&&powered(l);
    }
    System.out.println("QA_RAIL_DARK_CONTROL lit="+lit(l)+" powered="+powered(l)+" injected="+darkVerified);
   }));
  }
 }
 @SubscribeEvent public static void sound(PlayLevelSoundEvent.AtPosition e){
  if(ENABLE&&!terminal&&e.getSound()!=null&&e.getSound().value()==SoundEvents.AMETHYST_BLOCK_CHIME
      &&e.getPosition().distanceToSqr(Vec3.atCenterOf(GAP))<1.0) {
    chimes++;
    System.out.println("QA_RAIL_OBSERVED_CHIME #"+chimes);
  }
 }
 static void placement(ServerLevel l,BlockPos dest,ItemStack stack,boolean consume){
  player.setItemInHand(InteractionHand.MAIN_HAND,stack);
  var floor=dest.below();
  var hit=new BlockHitResult(Vec3.atBottomCenterOf(dest),Direction.UP,floor,false);
  var result=player.gameMode.useItemOn(player,l,stack,InteractionHand.MAIN_HAND,hit);
  if(consume) require(result.consumesAction()&&stack.isEmpty(),"actual survival placement "+dest+" "+result);
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(!ENABLE||terminal||e.phase!=TickEvent.Phase.END)return;
  var l=e.getServer().overworld();
  try{
   require(l.getSeed()==12001,"wrong seed");
   if(player==null){
    if(l.getChunkSource().getChunkNow(0,191)==null||l.getChunkSource().getChunkNow(1,191)==null)return;
    require(l.getBlockState(GAP).isAir()&&l.getBlockState(TORCH).isAir()&&l.getBlockState(LAMP).is(Blocks.REDSTONE_LAMP)&&!lit(l),"historical natural starting geometry missing");
    var profile=new GameProfile(UUID.fromString("c1bb63c9-42eb-45cc-8a3e-41670aaeea77"),"RailwayNativeQA");
    player=new ServerPlayer(l.getServer(),l,profile);
    var connection=new Connection(PacketFlow.SERVERBOUND){
     @Override public void send(Packet<?> p){}
     @Override public void send(Packet<?> p,PacketSendListener s){}
    };
    wire=new EmbeddedChannel(connection);
    player.connection=new ServerGamePacketListenerImpl(l.getServer(),connection,player);
    player.setGameMode(GameType.SURVIVAL);
    player.moveTo(11.5,90,3064.5,0,0);
    l.addNewPlayer(player);
    return;
   }
   switch(++age){
    case 8: placement(l,GAP,new ItemStack(Items.POWERED_RAIL),true);break;
    case 12:
     require(chimes==0&&!lit(l)&&!powered(l),"one item or no repair confirmed");
     darkControl=true;darkBefore=chimes;
     placement(l,TORCH,new ItemStack(Items.REDSTONE_TORCH),true);break;
    case 18:
     require(darkVerified,"dark positive-control task ran out of order or lamp never received power");
     int dark=chimes-darkBefore;
     System.out.println("QA_RAIL_DARK_COUNT "+dark);
     require(dark==(Boolean.getBoolean("qa.rail.candidate")?0:1),"dark(A1/B0) "+dark);
     darkControl=false;
     // Remove both to prepare a real second repair. No production suppression flag.
     l.removeBlock(GAP,false);
     l.removeBlock(TORCH,false);
     break;
    case 28:
     require(!lit(l)&&l.getBlockState(GAP).isAir()&&l.getBlockState(TORCH).isAir(),"repair reset");
     positiveBefore=chimes;
     placement(l,TORCH,new ItemStack(Items.REDSTONE_TORCH),true);break;
    case 35:
     require(chimes==positiveBefore&&lit(l),"torch-only must light authentic circuit without confirmation");
     placement(l,GAP,new ItemStack(Items.POWERED_RAIL),true);break;
    case 42:
     require(chimes==positiveBefore+1&&powered(l)&&lit(l),"true repair");
     placement(l,GAP,new ItemStack(Items.POWERED_RAIL),false);break;
    case 51:
     require(chimes==positiveBefore+1&&powered(l)&&lit(l)&&placements==4,"repeat without actual repair: placements="+placements+" chimes="+chimes);
     finish(); System.out.println("QA_RAIL_PASS lit=true powered=true survivalPlacement=4 repeat=0");break;
   }
  }catch(RuntimeException ex){finish();System.out.println("QA_RAIL_HOLD "+ex);}
 }
 static void finish(){terminal=true;if(player!=null)player.discard();if(wire!=null)wire.finishAndReleaseAll();}
}
