package privateqa.nighttool;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.chat.*;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import dev.riftstrata.world.longnight.NightImplements;
@Mod("nighttoolqa") public class NightToolQA {
 static ServerLevel w;static BlockPos base,camp,door,candle,candle2,aim;static Actor a,b;static Item copper,key,flute;static long start;static int checks,phase;static boolean active;
 static class Actor extends ServerPlayer{final List<String> messages=new ArrayList<>();Actor(String name){super(w.getServer(),w,new GameProfile(UUID.randomUUID(),name));connection=new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),this){@Override public void send(Packet<?> p){}@Override public void send(Packet<?> p,PacketSendListener s){}};gameMode.changeGameModeForPlayer(GameType.SURVIVAL);ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class,this,0,"f_8921_");} @Override public void displayClientMessage(Component c,boolean overlay){if(messages!=null)messages.add(c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t?t.getKey():c.getString());}@Override public boolean isInvulnerableTo(DamageSource s){return false;}}
 public NightToolQA(){MinecraftForge.EVENT_BUS.register(this);}
 static void ck(boolean v,String s){if(!v)throw new AssertionError(s);System.out.println("NIGHTTOOL_ASSERT "+(++checks)+" "+s);}
 static Item item(String id){return ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata",id));}
 static void pos(Actor p,BlockPos at){p.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);}
 static void equip(Actor p,Item i,int n){p.getInventory().setItem(0,new ItemStack(i,n));p.getInventory().selected=0;}
 static void block(Actor p,BlockPos at){p.messages.clear();var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(at),Direction.UP,at,false));System.out.println("NIGHTTOOL_BLOCK "+p.getScoreboardName()+" "+p.getMainHandItem()+" "+result+" "+p.messages);}
 static void air(Actor p){p.messages.clear();var result=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);System.out.println("NIGHTTOOL_AIR "+p.getScoreboardName()+" "+p.getMainHandItem()+" "+result+" "+p.messages);}
 static boolean msg(Actor p,String s){return p.messages.contains("riftstrata.nighttool."+s);}
 static void setup(){
  for(int x=0;x<16;x++)for(int z=0;z<16;z++){w.setBlockAndUpdate(base.offset(x,-1,z),Blocks.STONE.defaultBlockState());for(int y=0;y<4;y++)w.setBlockAndUpdate(base.offset(x,y,z),Blocks.AIR.defaultBlockState());}
  camp=base.offset(3,0,3);door=base.offset(10,0,3);candle=base.offset(7,0,7);candle2=base.offset(9,0,7);aim=base.offset(7,0,12);
  w.setBlockAndUpdate(camp,Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT,false));
  w.setBlockAndUpdate(door,Blocks.IRON_DOOR.defaultBlockState());w.setBlockAndUpdate(door.above(),Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
  w.setBlockAndUpdate(candle,Blocks.CANDLE.defaultBlockState());w.setBlockAndUpdate(candle2,Blocks.CANDLE.defaultBlockState());
  copper=item("dead_copper");key=item("grave_key");flute=item("home_bone_flute");
  a=new Actor("NightA");b=new Actor("NightB");pos(a,camp.east());pos(b,camp.north());
  equip(a,copper,4);equip(b,copper,4);
  block(a,camp);ck(msg(a,"cold_fire")&&a.getMainHandItem().getCount()==4,"cold native campfire denies copper without cost");
  w.setBlockAndUpdate(camp,w.getBlockState(camp).setValue(CampfireBlock.LIT,true));
  block(a,camp);ck(msg(a,"no_death")&&a.getMainHandItem().getCount()==4,"missing death denies without cost");
  a.setLastDeathLocation(Optional.of(GlobalPos.of(Level.NETHER,base)));block(a,camp);ck(msg(a,"wrong_world")&&a.getMainHandItem().getCount()==4,"other dimension death denies without cost");
  a.setLastDeathLocation(Optional.of(GlobalPos.of(Level.OVERWORLD,base.east(12))));b.setLastDeathLocation(Optional.of(GlobalPos.of(Level.OVERWORLD,base.south(12))));
  block(a,camp);ck(msg(a,"death_hint")&&a.getMainHandItem().getCount()==3&&a.getCooldowns().isOnCooldown(copper),"same dimension consumes exactly one and starts cooldown");
  block(a,camp);ck(a.getMainHandItem().getCount()==3&&!msg(a,"death_hint"),"repeat click during cooldown cannot consume twice");
  block(b,camp);ck(msg(b,"death_hint")&&b.getMainHandItem().getCount()==3&&b.getCooldowns().isOnCooldown(copper),"independent second actor can spend once");
  pos(a,door.east());equip(a,key,1);block(a,door);ck(msg(a,"door_plain")&&a.getMainHandItem().getCount()==1&&!w.getBlockState(door).getValue(DoorBlock.OPEN),"ordinary iron door declines and key preserved");
  pos(a,aim);a.setShiftKeyDown(true);a.setXRot(-80);equip(a,Items.SOUL_LANTERN,1);air(a);ck(msg(a,"no_spirit")&&a.getCooldowns().isOnCooldown(Items.SOUL_LANTERN),"empty air lantern reports no spirits");
  pos(b,aim);b.setShiftKeyDown(true);b.setXRot(-80);equip(b,Items.SOUL_LANTERN,1);
  List<Vex> v=new ArrayList<>();for(int i=0;i<7;i++){Vex x=EntityType.VEX.create(w);x.moveTo(aim.getX()+.5+i*.15,aim.getY()+1,aim.getZ()+.5,0,0);x.setNoAi(true);x.setNoGravity(true);w.addFreshEntity(x);v.add(x);}
  air(b);ck(msg(b,"revealed")&&v.stream().filter(x->x.hasEffect(MobEffects.GLOWING)).count()==6,"second actor independently reveals capped six actual spirits");
  for(var x:v)x.discard();
  a.setShiftKeyDown(false);pos(a,candle.east());equip(a,Items.FLINT_AND_STEEL,1);block(a,candle);ck(w.getBlockState(candle).getValue(AbstractCandleBlock.LIT)&&NightImplements.hasNormalWardNearby(w,candle),"native flint use really lights candle and starts ward");
  pos(b,candle2.east());equip(b,Items.FLINT_AND_STEEL,1);b.setShiftKeyDown(false);block(b,candle2);ck(w.getBlockState(candle2).getValue(AbstractCandleBlock.LIT),"second native candle lights as ordinary block");
  w.setBlockAndUpdate(candle,w.getBlockState(candle).setValue(AbstractCandleBlock.LIT,false));
  ck(!NightImplements.hasNormalWardNearby(w,candle),"extinguished candle immediately removes effective ward; nearby relight not new ward");
  pos(a,candle.east());block(a,candle);ck(w.getBlockState(candle).getValue(AbstractCandleBlock.LIT),"native relight succeeds as ordinary candle");start=w.getGameTime();phase=1;active=true;
 }
 @SubscribeEvent public void reg(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("nighttoolqa").requires(s->s.hasPermission(4)).executes(c->{try{w=c.getSource().getLevel();base=BlockPos.containing(c.getSource().getPosition());ck(w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"),"isolated world");setup();}catch(Throwable t){System.out.println("NIGHTTOOL_FAIL start");t.printStackTrace();}return 1;}));}
 @SubscribeEvent public void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{a.doTick();b.doTick();long age=w.getGameTime()-start;if(phase==1&&age>=101){ck(!NightImplements.hasNormalWardNearby(w,candle),"100 actual ticks expire first ward despite relight");pos(a,camp.east());equip(a,copper,3);block(a,camp);ck(msg(a,"death_hint")&&a.getMainHandItem().getCount()==2,"actual cooldown ticks permit one new copper use");pos(a,aim);equip(a,Items.CLOCK,1);a.setShiftKeyDown(true);a.setXRot(-80);air(a);ck((msg(a,"quiet_clock")||msg(a,"omen"))&&a.getCooldowns().isOnCooldown(Items.CLOCK),"native clock verifies real current world and sets cooldown");pos(a,aim);equip(a,flute,1);air(a);ck((msg(a,"rally_none")||msg(a,"rally_unsafe"))&&a.getMainHandItem().getCount()==1,"native flute without village declines without consuming");phase=2;}if(phase==2&&age>=301){pos(a,candle.east());equip(a,Items.FLINT_AND_STEEL,1);a.setShiftKeyDown(false);w.setBlockAndUpdate(candle,w.getBlockState(candle).setValue(AbstractCandleBlock.LIT,false));block(a,candle);ck(NightImplements.hasNormalWardNearby(w,candle),"300-tick local ward cooldown allows real later relighting");active=false;System.out.println("NIGHTTOOL_PASS total="+checks);}}catch(Throwable t){active=false;System.out.println("NIGHTTOOL_FAIL phase="+phase);t.printStackTrace();}}
}
