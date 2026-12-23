package privateqa.rooster;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.*;
import net.minecraft.network.chat.*;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
@Mod("roosterqa") public class RoosterQA {
 static ServerLevel w; static BlockPos base,source,target,dest2; static int checks,phase;static long start;static Actor a,b;static Item head;static String timeoutToken;static boolean active;
 static class Actor extends ServerPlayer {final List<Component> msgs=new ArrayList<>();Actor(String name){super(w.getServer(),w,new GameProfile(UUID.randomUUID(),name));connection=new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),this){@Override public void send(Packet<?> p){}@Override public void send(Packet<?> p,PacketSendListener s){}};gameMode.changeGameModeForPlayer(GameType.SURVIVAL);ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class,this,0,"f_8921_");} @Override public void sendSystemMessage(Component c){if(msgs!=null)msgs.add(c);}@Override public boolean isInvulnerableTo(DamageSource s){return false;} }
 public RoosterQA(){MinecraftForge.EVENT_BUS.register(this);}
 static void check(boolean b,String name){if(!b)throw new AssertionError(name);System.out.println("ROOSTERQA_ASSERT "+(++checks)+" "+name);}
 static void buildBed(BlockPos headPos,BedBlock bed){var f=headPos.south();w.setBlock(headPos,bed.defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH).setValue(BedBlock.PART,BedPart.HEAD),2);w.setBlock(f,bed.defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH).setValue(BedBlock.PART,BedPart.FOOT),3);check(w.getBlockState(headPos).is(bed)&&w.getBlockState(f).is(bed),"two native bed blocks "+headPos);}
 static void position(Actor p,BlockPos h){p.moveTo(h.getX()+1.5,h.getY(),h.getZ()+.5,90,0);p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);}
 static void sleep(Actor p,BlockPos h){position(p,h);w.setDayTime(14000);w.updateSkyBrightness();p.setShiftKeyDown(false);var r=p.startSleepInBed(h);System.out.println("ROOSTERQA_SLEEP "+r+" day="+w.isDay()+" sky="+w.getSkyDarken());check(r.right().isPresent()&&p.isSleeping(),"native startSleepInBed "+p.getScoreboardName()+" bed="+h);p.doTick();var l=p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).getList("riftstrataSleepBeds",Tag.TAG_COMPOUND);check(l.stream().map(x->(CompoundTag)x).anyMatch(x->x.getLong("pos")==h.asLong()),"actual Player.doTick records bed "+h);p.stopSleepInBed(true,true);p.doTick();}
 static String open(Actor p,InteractionHand hand){position(p,source);p.setShiftKeyDown(true);p.msgs.clear();var stack=p.getItemInHand(hand);var result=p.gameMode.useItemOn(p,w,stack,hand,new BlockHitResult(Vec3.atCenterOf(source),Direction.UP,source,false));String cmd=null;for(var c:p.msgs){var ev=c.getStyle().getClickEvent();if(ev!=null&&ev.getValue().startsWith("/riftstrata_rooster ")&&!ev.getValue().endsWith(" -1")){cmd=ev.getValue();break;}}System.out.println("ROOSTERQA_OPEN actor="+p.getScoreboardName()+" hand="+hand+" result="+result+" cmd="+cmd+" msgs="+p.msgs.stream().map(Component::getString).toList());return cmd;}
 static int count(Actor p){return p.getInventory().countItem(head)+p.getOffhandItem().getCount()*(p.getOffhandItem().is(head)?1:0);}
 static void cmd(Actor p,String token){p.msgs.clear();w.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(),token.substring(1));System.out.println("ROOSTERQA_CMD actor="+p.getScoreboardName()+" "+token+" pos="+p.position()+" msgs="+p.msgs.stream().map(Component::getString).toList());}
 static boolean near(Actor p,BlockPos h){return p.distanceToSqr(h.getX()+.5,h.getY(),h.getZ()+.5)<12;}
 static void noUse(Actor p,String cmd,String reason){int before=count(p);Vec3 pos=p.position();cmd(p,cmd);check(count(p)==before&&p.position().distanceToSqr(pos)<.01,reason+" no teleport or consume");}
 static void setup(){for(int x=0;x<16;x++)for(int z=0;z<16;z++){w.setBlockAndUpdate(base.offset(x,-1,z),Blocks.STONE.defaultBlockState());for(int y=0;y<3;y++)w.setBlockAndUpdate(base.offset(x,y,z),Blocks.AIR.defaultBlockState());}source=base.offset(3,0,3);target=base.offset(10,0,3);dest2=base.offset(10,0,10);buildBed(source,(BedBlock)Blocks.RED_BED);buildBed(target,(BedBlock)Blocks.BLUE_BED);buildBed(dest2,(BedBlock)Blocks.WHITE_BED);head=ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata","rooster_head"));check(head!=null,"real rooster registered");a=new Actor("RoosterA");b=new Actor("RoosterB");sleep(a,target);sleep(b,dest2);a.getInventory().setItem(0,new ItemStack(head,8));b.getInventory().setItem(0,new ItemStack(head,8));a.getInventory().selected=0;b.getInventory().selected=0;String ta=open(a,InteractionHand.MAIN_HAND),tb=open(b,InteractionHand.MAIN_HAND);check(ta!=null&&tb!=null&&!ta.equals(tb),"two distinct actor-specific menu tokens");noUse(b,ta,"different actor cannot consume foreign menu");int bc=count(b);cmd(b,tb);check(count(b)==bc-1&&near(b,dest2),"second actor own menu teleports to own bed exactly once");noUse(b,tb,"duplicate successful token");check(a.getInventory().getSelected().getCount()==8,"other player's stack untouched");
 String swap=open(a,InteractionHand.MAIN_HAND);check(swap!=null,"menu open for slot swap");a.getInventory().setItem(1,new ItemStack(head,8));a.getInventory().selected=1;noUse(a,swap,"main hand slot changed");a.getInventory().selected=0;a.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(head,4));String off=open(a,InteractionHand.OFF_HAND);check(off!=null,"offhand menu open");a.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(head,4));noUse(a,off,"offhand replacement same item new identity");a.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
 String destroyed=open(a,InteractionHand.MAIN_HAND);check(destroyed!=null,"target break menu opened");w.destroyBlock(target,false);noUse(a,destroyed,"actual target bed destroyed after menu");buildBed(target,(BedBlock)Blocks.BLUE_BED);
 timeoutToken=open(a,InteractionHand.MAIN_HAND);check(timeoutToken!=null,"menu open before timeout");start=w.getGameTime();phase=1;active=true;
 }
 @SubscribeEvent public void register(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("roosterqa").requires(s->s.hasPermission(4)).executes(ctx->{try{w=ctx.getSource().getLevel();base=BlockPos.containing(ctx.getSource().getPosition());check(w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"),"isolated disposable world");setup();}catch(Throwable ex){System.out.println("ROOSTERQA_FAIL start");ex.printStackTrace();}return 1;}));}
 @SubscribeEvent public void tick(TickEvent.LevelTickEvent event){if(!active||event.phase!=TickEvent.Phase.END||event.level!=w)return;try{long age=w.getGameTime()-start;a.doTick();b.doTick();if(phase==1&&age>=221){noUse(a,timeoutToken,"actual 221 tick menu expiry");String activeToken=open(a,InteractionHand.MAIN_HAND);check(activeToken!=null,"fresh menu after timeout");Zombie z=EntityType.ZOMBIE.create(w);z.setNoAi(true);z.setNoGravity(true);z.moveTo(a.getX()+.3,a.getY(),a.getZ(),0,0);w.addFreshEntity(z);float hp=a.getHealth();boolean hit=z.doHurtTarget(a);check(hit&&a.getHealth()<hp,"native zombie melee damages actor");noUse(a,activeToken,"combat starts after menu, before choose");check(open(a,InteractionHand.MAIN_HAND)==null,"combat window blocks fresh menu");z.discard();start=w.getGameTime();phase=2;}else if(phase==2&&age>=181){String token=open(a,InteractionHand.MAIN_HAND);check(token!=null,"native combat lock expires after 181 ticks");int before=count(a);cmd(a,token);check(count(a)==before-1&&near(a,target),"own valid bed actual teleport, consumes once");noUse(a,token,"repeat token after success");check(open(a,InteractionHand.MAIN_HAND)==null,"success cooldown blocks immediate fresh menu");active=false;System.out.println("ROOSTERQA_PASS total="+checks);}}catch(Throwable t){active=false;System.out.println("ROOSTERQA_FAIL phase="+phase);t.printStackTrace();}}
}
