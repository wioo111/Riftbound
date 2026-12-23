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

 static boolean corrected;
 static long openTick;
 static String token, first;
 static BlockPos alternate;
 static String key(Component c){
   return c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc?tc.getKey():"";
 }
 static void click(Actor p, BlockPos bed, InteractionHand hand){
   var res=p.gameMode.useItemOn(p,w,p.getItemInHand(hand),hand,new BlockHitResult(Vec3.atCenterOf(bed),Direction.UP,bed,false));
   System.out.println("ROOSTERQA_CLICK "+w.getGameTime()+" "+hand+" result="+res+" spawn="+p.getRespawnPosition()+" sleeping="+p.isSleeping()
     +" chatKeys="+p.msgs.stream().map(RoosterQA::key).toList());
 }
 static String lastChoice(Actor p){
   for(int i=p.msgs.size()-1;i>=0;i--){
     var ev=p.msgs.get(i).getStyle().getClickEvent();
     if(ev!=null&&ev.getValue().startsWith("/riftstrata_rooster ")&&!ev.getValue().endsWith(" -1"))return ev.getValue();
   }
   return null;
 }
 static long menus(Actor p){return p.msgs.stream().filter(c->key(c).equals("riftstrata.rooster.choose")).count();}
 static void core() {
   corrected=Boolean.getBoolean("riftstrata.rooster276.fixed");
   for(int x=0;x<16;x++)for(int z=0;z<16;z++){
     w.setBlockAndUpdate(base.offset(x,-1,z),Blocks.STONE.defaultBlockState());
     for(int y=0;y<3;y++)w.setBlockAndUpdate(base.offset(x,y,z),Blocks.AIR.defaultBlockState());
   }
   source=base.offset(3,0,3);target=base.offset(9,0,3);dest2=base.offset(10,0,10);alternate=base.offset(5,0,4);
   buildBed(source,(BedBlock)Blocks.WHITE_BED);buildBed(target,(BedBlock)Blocks.BLUE_BED);buildBed(dest2,(BedBlock)Blocks.RED_BED);buildBed(alternate,(BedBlock)Blocks.YELLOW_BED);
   head=ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata","rooster_head"));
   a=new Actor("RoosterDuplicate");b=new Actor("RoosterExpiry");
   sleep(a,dest2);sleep(a,target);sleep(b,target);
   var spawn=a.getRespawnPosition();
   position(a,source);a.setShiftKeyDown(true);a.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(head,4));a.msgs.clear();
   click(a,source,InteractionHand.MAIN_HAND);first=lastChoice(a);int before=count(a);
   click(a,source,InteractionHand.MAIN_HAND);token=lastChoice(a);
   check(first!=null&&token!=null&&count(a)==before&&Objects.equals(a.getRespawnPosition(),spawn)&&!a.isSleeping(),"same tick no debit, no vanilla spawn/sleep");
   check(corrected?first.equals(token)&&menus(a)==1:!first.equals(token)&&menus(a)==2,"observable base duplication/patch idempotence");
   if(!corrected){noUse(a,first,"first row from duplicated old prompt rejected");check(a.msgs.stream().anyMatch(c->key(c).equals("riftstrata.rooster.stale")),"old first link stale");}
   cmd(a,first.equals(token)?first:token);check(count(a)==before-1&&near(a,target),"valid menu consumes once and lands");
   noUse(a,token,"success repeated command is refused");

   position(b,source);b.setShiftKeyDown(true); b.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
   b.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(head,4));b.msgs.clear();
   var oldSpawn=b.getRespawnPosition();
   click(b,source,InteractionHand.MAIN_HAND);check(menus(b)==0&&Objects.equals(oldSpawn,b.getRespawnPosition())&&!b.isSleeping(),"crouched empty-main preceding rooster-offhand has no vanilla respawn/sleep");
   click(b,source,InteractionHand.OFF_HAND);String off=lastChoice(b);check(off!=null&&menus(b)==1,"actual offhand opens");
   String cancel=off.substring(0,off.lastIndexOf(' '))+" -1";int bc=count(b);cmd(b,cancel);
   check(count(b)==bc&&near(b,source),"cancel no travel/debit");
   click(b,source,InteractionHand.OFF_HAND);var reopened=lastChoice(b);check(reopened!=null&&!reopened.equals(off),"cancel allows distinct reopened menu");
   position(b,alternate);b.msgs.clear();click(b,alternate,InteractionHand.OFF_HAND);
   var newOrigin=lastChoice(b);check(newOrigin!=null&&!newOrigin.equals(reopened),"different origin deliberately replaces menu");
   noUse(b,reopened,"old origin rejected");
   openTick=w.getGameTime();active=true;
   timeoutToken=newOrigin;
 }
 @SubscribeEvent public void register(RegisterCommandsEvent e){
   e.getDispatcher().register(Commands.literal("roosterqa").requires(s->s.hasPermission(4)).executes(c->{
    try{w=c.getSource().getLevel();base=BlockPos.containing(c.getSource().getPosition());core();}
    catch(Throwable t){active=false;System.out.println("ROOSTERQA_FAIL "+t);t.printStackTrace();}return 1;
   }));
 }
 @SubscribeEvent public void nativeTicks(TickEvent.LevelTickEvent e){
   if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
   try{
    b.doTick();
    long age=w.getGameTime()-openTick;
    if(age==210){
      b.msgs.clear();click(b,alternate,InteractionHand.OFF_HAND);
      if(corrected)check(menus(b)==0,"repeat does not extend original expiry");
      else check(menus(b)==1,"baseline sends a new prompt before expiry");
    }
    if(age<225)return;
    if(corrected)noUse(b,timeoutToken,"first token expires even after repeat attempt");
    b.msgs.clear();click(b,alternate,InteractionHand.OFF_HAND);
    var expired=lastChoice(b);check(expired!=null&&!expired.equals(timeoutToken),"deliberate open after timeout");
    b.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);b.setShiftKeyDown(false);
    position(b,alternate);b.msgs.clear();w.setDayTime(14000);w.updateSkyBrightness();
    click(b,alternate,InteractionHand.MAIN_HAND);
    check(b.isSleeping()&&Objects.equals(b.getRespawnPosition(),alternate),"plain non-sneak vanilla bed still sets spawn and sleeps");
    b.stopSleepInBed(true,true);active=false;System.out.println("ROOSTERQA_PASS total="+checks+" fixed="+corrected);
   }catch(Throwable t){active=false;System.out.println("ROOSTERQA_FAIL "+t);t.printStackTrace();}
 }
}
