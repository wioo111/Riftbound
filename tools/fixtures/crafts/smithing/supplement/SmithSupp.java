package privateqa.smithsupp;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("smithsuppqa")
public class SmithSupp {
 static int checks=0;
 static ServerLevel w;
 static BlockPos base;
 static long start;
 static int phase=0;
 static boolean started=false;
 static class TestPlayer extends FakePlayer {
  TestPlayer(String name){super(w,new GameProfile(UUID.randomUUID(),name));gameMode.changeGameModeForPlayer(GameType.SURVIVAL);}
  void release(int duration){useItemRemaining-=duration;releaseUsingItem();}
  @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource s){return false;}
 }
 static TestPlayer shooter,markedDiver,plainDiver,respDiver;
 static Zombie z1,z2;
 static AbstractArrow projectile;
 static List<Float> observed=new ArrayList<>();
 static List<UUID> victims=new ArrayList<>();
 static int[] counters=new int[3],maxGap=new int[3],gaps=new int[3],previousAir=new int[3];
 static final String SHOT="RiftstrataForgedProjectile";
 public SmithSupp(){MinecraftForge.EVENT_BUS.register(this);}
 static void check(boolean b,String name){if(!b)throw new AssertionError(name);System.out.println("SMITHSUPP_ASSERT "+(++checks)+" "+name);}
 static ItemStack gear(Item item,int mark){var s=new ItemStack(item);if(mark>0)s.getOrCreateTag().putInt("RiftstrataSmithing",mark);return s;}
 static Zombie zombie(BlockPos p,boolean armor){var z=EntityType.ZOMBIE.create(w);z.setNoAi(true);z.setSilent(true);z.setNoGravity(true);z.setBaby(false);if(!armor)z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0.0);z.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);if(armor)z.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));w.addFreshEntity(z);return z;}
 static void fill(BlockPos p,int dx,int dy,int dz,boolean water){for(int x=-1;x<=dx;x++)for(int y=-1;y<=dy;y++)for(int z=-1;z<=dz;z++){
  boolean wall=x==-1||x==dx||y==-1||y==dy||z==-1||z==dz;
  w.setBlockAndUpdate(p.offset(x,y,z),wall?Blocks.GLASS.defaultBlockState():(water?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState()));
 }}
 static void resetCohort(){if(z1!=null)z1.discard();if(z2!=null)z2.discard();if(projectile!=null)projectile.discard();observed.clear();victims.clear();shooter.getInventory().clearContent();}
 static void crossbow(boolean marked,boolean firstArmored){
  resetCohort();var b=base.offset(2,0,2);
  shooter.moveTo(b.getX()+.5,b.getY(),b.getZ()+.5,0,0);shooter.setYRot(0);shooter.setXRot(0);shooter.setOnGround(true);
  z1=zombie(b.south(3),firstArmored); z2=zombie(b.south(5),true);
  var stack=gear(Items.CROSSBOW,marked?84:0);stack.enchant(Enchantments.PIERCING,1);
  shooter.setItemInHand(InteractionHand.MAIN_HAND,stack);shooter.getInventory().setItem(9,new ItemStack(Items.ARROW,3));
  shooter.gameMode.useItem(shooter,w,stack,InteractionHand.MAIN_HAND);
  shooter.release(25);
  check(CrossbowItem.isCharged(stack),"native crossbow loading "+marked+" armFirst="+firstArmored);
  shooter.gameMode.useItem(shooter,w,stack,InteractionHand.MAIN_HAND);
  var arrows=w.getEntitiesOfClass(AbstractArrow.class,new AABB(b).inflate(12),a->a.getOwner()==shooter);
  check(arrows.size()==1,"actual crossbow projectile spawned");projectile=arrows.get(0);
  check(projectile.getPersistentData().getInt(SHOT)==(marked?84:0),"crossbow native projectile mark="+(marked?84:0));
  // Make trajectory deterministic without manufacturing collision; normal entity ticks and hit logic will run.
  projectile.setDeltaMovement(new Vec3(0,0,2));projectile.setBaseDamage(2);projectile.setCritArrow(false);
  start=w.getGameTime();
 }
 static void volley(){
  resetCohort();var b=base.offset(2,0,2);
  shooter.moveTo(b.getX()+.5,b.getY(),b.getZ()+.5,0,0);shooter.setYRot(0);shooter.setXRot(0);
  var stack=gear(Items.CROSSBOW,84);stack.enchant(Enchantments.MULTISHOT,1);
  shooter.setItemInHand(InteractionHand.MAIN_HAND,stack);shooter.getInventory().setItem(9,new ItemStack(Items.ARROW,3));
  shooter.gameMode.useItem(shooter,w,stack,InteractionHand.MAIN_HAND);shooter.release(25);
  check(CrossbowItem.isCharged(stack),"native multishot load");
  shooter.gameMode.useItem(shooter,w,stack,InteractionHand.MAIN_HAND);
  var arrows=w.getEntitiesOfClass(AbstractArrow.class,new AABB(b).inflate(12),a->a.getOwner()==shooter);
  check(arrows.size()==3,"native multishot three projectiles");
  var flagged=arrows.stream().filter(a->a.getPersistentData().getInt(SHOT)==84).toList();
  check(flagged.size()==1&&Math.abs(flagged.get(0).getDeltaMovement().x)<.25,"only actual central projectile bears mark; side arrows untouched");
  arrows.forEach(Entity::discard);
 }
 static void trident(boolean marked){
  resetCohort();var b=base.offset(35,0,2);
  shooter.moveTo(b.getX()+.5,b.getY(),b.getZ()+.5,0,0);shooter.setYRot(0);shooter.setXRot(0);shooter.setOnGround(false);shooter.baseTick();
  z1=zombie(b.south(4),false);
  var stack=gear(Items.TRIDENT,marked?85:0);stack.enchant(Enchantments.LOYALTY,3);
  shooter.setItemInHand(InteractionHand.MAIN_HAND,stack);
  shooter.gameMode.useItem(shooter,w,stack,InteractionHand.MAIN_HAND);
  shooter.release(20);
  var arrows=w.getEntitiesOfClass(ThrownTrident.class,new AABB(b).inflate(12),a->a.getOwner()==shooter);
  check(arrows.size()==1,"actual trident release");
  projectile=arrows.get(0);
  check(projectile.getPersistentData().getInt(SHOT)==(marked?85:0),"actual trident mark "+(marked?85:0));
  check(shooter.getInventory().countItem(Items.TRIDENT)==0,"normal inventory loses thrown trident");
  projectile.setDeltaMovement(new Vec3(0,0,2));start=w.getGameTime();
 }
 static List<Float> control;
 
 @SubscribeEvent(priority=EventPriority.LOWEST) public void right(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem e){
  if(e.getEntity()==shooter)System.out.println("SMITHSUPP_RIGHT time="+e.getLevel().getGameTime()+" canceled="+e.isCanceled()+" stack="+e.getItemStack().getTag()+" charged="+CrossbowItem.isCharged(e.getItemStack()));
 }
 @SubscribeEvent(priority=EventPriority.LOWEST) public void join(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
  if(e.getEntity() instanceof AbstractArrow a&&a.getOwner()==shooter)System.out.println("SMITHSUPP_JOIN tick="+e.getLevel().getGameTime()+" loaded="+e.loadedFromDisk()+" crossbow="+a.shotFromCrossbow()+" data="+a.getPersistentData());
 }
 @SubscribeEvent public void commands(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("smithsuppqa").requires(s->s.hasPermission(4)).executes(c->{
   try{
    w=c.getSource().getLevel();base=BlockPos.containing(c.getSource().getPosition());
    var name=w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString();check(name.contains("Synthetic"),"isolated world");
    shooter=new TestPlayer("SmithShooter");MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::hit);
    fill(base,8,4,10,false);fill(base.offset(32,0,0),8,4,10,true);
    crossbow(false,true);started=true;phase=1;
   }catch(Throwable t){System.out.println("SMITHSUPP_FAIL start");t.printStackTrace();}
   return 1;}));
  e.getDispatcher().register(Commands.literal("smithsuppbreath").requires(x->x.hasPermission(4)).executes(c->{
    try{
      w=c.getSource().getLevel();base=BlockPos.containing(c.getSource().getPosition());
      var name=w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString();check(name.contains("Synthetic"),"isolated world");
      fill(base,8,4,10,false);fill(base.offset(32,0,0),8,4,10,true);beginBreath();started=true;
    }catch(Throwable t){System.out.println("SMITHSUPP_FAIL breath start");t.printStackTrace();}
    return 1;
  }));
 }

 // Registered dynamically by command's mod instance already; after all production event handlers?
 public void hit(LivingHurtEvent e){
  if(!started||e.getSource().getEntity()!=shooter||e.getSource().getDirectEntity()!=projectile)return;
  if(e.getEntity()==z1||e.getEntity()==z2){observed.add(e.getAmount());victims.add(e.getEntity().getUUID());
   System.out.println("SMITHSUPP_HIT phase="+phase+" amount="+e.getAmount()+" armor="+e.getEntity().getArmorValue()+" water="+e.getEntity().isInWaterOrBubble()+" projectileWater="+projectile.isInWaterOrBubble());
  }
 }
 static void diver(TestPlayer p,boolean marked,boolean respiration,BlockPos loc){
  p.moveTo(loc.getX()+.5,loc.getY(),loc.getZ()+.5,0,0);p.setAirSupply(300);
  if(marked)p.setItemSlot(EquipmentSlot.CHEST,gear(Items.DIAMOND_CHESTPLATE,86));
  if(respiration){var h=new ItemStack(Items.DIAMOND_HELMET);h.enchant(Enchantments.RESPIRATION,3);p.setItemSlot(EquipmentSlot.HEAD,h);}
 }
 static void beginBreath(){
  markedDiver=new TestPlayer("MarkedDiver");plainDiver=new TestPlayer("PlainDiver");respDiver=new TestPlayer("RespDiver");
  var loc=base.offset(35,0,4);diver(markedDiver,true,false,loc);diver(plainDiver,false,false,loc);diver(respDiver,true,true,loc);
  TestPlayer[] p={plainDiver,markedDiver,respDiver};
  for(var a:p){a.baseTick();check(a.isEyeInFluid(net.minecraft.tags.FluidTags.WATER),"actual underwater eye position");a.setAirSupply(300);}
  Arrays.fill(previousAir,300);start=w.getGameTime();phase=6;
 }
 static void advanceBreathe(int ticks){
  TestPlayer[] p={plainDiver,markedDiver,respDiver};
  for(int i=0;i<3;i++){var a=p[i];a.baseTick();int cur=a.getAirSupply();if(cur<previousAir[i]){counters[i]++;maxGap[i]=Math.max(maxGap[i],gaps[i]+1);gaps[i]=0;}else gaps[i]++;previousAir[i]=cur;}
  if(ticks%20==0)System.out.println("SMITHSUPP_AIR tick="+ticks+" air="+Arrays.toString(previousAir)+" maxGap="+Arrays.toString(maxGap));
 }
 @SubscribeEvent public void tick(TickEvent.LevelTickEvent e){
  if(!started||e.phase!=TickEvent.Phase.END||e.level!=w)return;
  try{
   long age=w.getGameTime()-start;
   if(phase>=1&&phase<=3&&age>=12){
    check(observed.size()==2&&victims.get(0).equals(z1.getUUID())&&victims.get(1).equals(z2.getUUID()),"piercing chain impacts correct order phase "+phase+" "+observed);
    if(phase==1){control=List.copyOf(observed);crossbow(true,true);phase=2;}
    else if(phase==2){check(Math.abs(observed.get(0)-control.get(0)*1.2f)<.001&&Math.abs(observed.get(1)-control.get(1))<.001,"actual armored-first +20% only once, "+observed+" control "+control);crossbow(true,false);phase=3;}
    else{check(z1.getArmorValue()==0&&Math.abs(observed.get(0)-control.get(0))<.001&&Math.abs(observed.get(1)-control.get(1))<.001,"zero-armor first consumes bonus, second untouched: "+observed);volley();trident(false);phase=4;}
   }else if((phase==4||phase==5)&&age>=1){
    if(projectile!=null&&!projectile.isRemoved()&&age>5){
      double eyeDistance=projectile.position().distanceTo(shooter.getEyePosition());
      if(age%10==0)System.out.println("SMITHSUPP_RETURN age="+age+" eyeDist="+eyeDistance+" pos="+projectile.position()+" velocity="+projectile.getDeltaMovement()+" owner="+(projectile.getOwner()==shooter));
      if(eyeDistance<.9||projectile.getBoundingBox().intersects(shooter.getBoundingBox()))projectile.playerTouch(shooter);
    }
    if(projectile.isRemoved()||age>100){
     check(observed.size()==1,"actual trident struck target phase="+phase+" hits="+observed);
     check(projectile.isRemoved()&&shooter.getInventory().countItem(Items.TRIDENT)==1,"Loyalty real flight returned, native collision pickup restored one trident");
     var kept=shooter.getInventory().items.stream().filter(s->s.is(Items.TRIDENT)).findFirst().orElseThrow();
     check(kept.getDamageValue()==1&&net.minecraft.world.item.enchantment.EnchantmentHelper.getLoyalty(kept)==3&&kept.getOrCreateTag().getInt("RiftstrataSmithing")== (phase==5?85:0),"returned exact mark, durability, Loyalty");
     if(phase==4){control=List.copyOf(observed);trident(true);phase=5;}
     else {check(Math.abs(observed.get(0)-control.get(0)-2f)<.001,"actual wet hit +2 damage over control");resetCohort();beginBreath();}
    }
   }else if(phase==6&&age>0&&age<=240){
    advanceBreathe((int)age);
    if(age==240){
      check(previousAir[0]>=55&&previousAir[0]<=65,"control consumes one air per tick");
      check(previousAir[1]>=175&&previousAir[1]<=185,"marked chest consumes about half, actual curve");
      check(maxGap[2]<=8&&gaps[2]<=8&&counters[2]>0,"Respiration plus mark never exceeds 8 ticks without spend: "+maxGap[2]);
      markedDiver.moveTo(base.getX()+2.5,base.getY(),base.getZ()+2.5,0,0);markedDiver.baseTick();check(!markedDiver.isEyeInFluid(net.minecraft.tags.FluidTags.WATER),"surface reset geometry");
      markedDiver.moveTo(base.getX()+35.5,base.getY(),base.getZ()+4.5,0,0);start=w.getGameTime();phase=7;
    }
   }else if(phase==7&&age>=1){
    int old=markedDiver.getAirSupply();markedDiver.baseTick();check(markedDiver.getAirSupply()==old,"first underwater tick after resurfacing saves air again");started=false;phase=0;System.out.println("SMITHSUPP_PASS total="+checks);
   }
  }catch(Throwable t){started=false;System.out.println("SMITHSUPP_FAIL phase="+phase+" age="+(w.getGameTime()-start)+" passed="+checks);t.printStackTrace();}
 }
}
