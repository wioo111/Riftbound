package privateqa.smithsupp;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("smithsuppqa") public class SmithExtras {
 static ServerLevel w;static BlockPos b;static int checks,phase;static long start;static P cool,shooter;static Zombie attacker,target;static AbstractArrow arrow;static boolean markedBow;
 static class P extends FakePlayer { P(String name){super(w,new GameProfile(UUID.randomUUID(),name));gameMode.changeGameModeForPlayer(GameType.SURVIVAL);net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(net.minecraft.server.level.ServerPlayer.class,this,0,"f_8921_");}
 @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource s){return false;}
 void release(int n){useItemRemaining-=n;releaseUsingItem();} }
 public SmithExtras(){MinecraftForge.EVENT_BUS.register(this);}
 static void check(boolean x,String s){if(!x)throw new AssertionError(s);System.out.println("SMITHEXTRAS_ASSERT "+(++checks)+" "+s);}
 static ItemStack gear(Item i,int mark){var st=new ItemStack(i);if(mark>0)st.getOrCreateTag().putInt("RiftstrataSmithing",mark);return st;}
 static P player(String n,EquipmentSlot slot,Item item,int mark){P p=new P(n);p.moveTo(b.getX()+.5,b.getY(),b.getZ()+.5,0,0);p.setOnGround(true);if(item!=null)p.setItemSlot(slot,gear(item,mark));return p;}
 static Zombie zombie(BlockPos p){Zombie x=EntityType.ZOMBIE.create(w);x.setNoAi(true);x.setNoGravity(true);x.setSilent(true);x.setBaby(false);x.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);w.addFreshEntity(x);return x;}
 static boolean rimeHit(P p){p.setHealth(p.getMaxHealth());p.invulnerableTime=0;attacker.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);float hp=p.getHealth();boolean hit=attacker.doHurtTarget(p);if(!hit||p.getHealth()>=hp)throw new AssertionError("real damage not applied: "+hit+" "+p.getHealth());return attacker.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);}
 static void attempt(String name,Runnable task){try{task.run();}catch(Throwable t){System.out.println("SMITHEXTRAS_FAIL_SUBTEST "+name);t.printStackTrace();}}
 static void rime(){attacker=zombie(b.south(1));int n=128,hits=0,plain=0;for(int i=0;i<n;i++){P p=player("Rime"+i,EquipmentSlot.CHEST,Items.DIAMOND_CHESTPLATE,76);if(rimeHit(p)){hits++;if(cool==null)cool=p;}}for(int i=0;i<32;i++){P p=player("Plain"+i,EquipmentSlot.CHEST,Items.DIAMOND_CHESTPLATE,0);if(rimeHit(p))plain++;}check(hits>=15&&hits<=50&&plain==0,"native zombie melee trials marked "+hits+"/"+n+", unmarked "+plain+"/32; compatible with 25% proc");check(cool!=null&&cool.getPersistentData().getLong("RiftstrataForgedCooldown_rime")==w.getGameTime()+160,"proc establishes 160-tick cooldown");int repeats=0;for(int i=0;i<32;i++)if(rimeHit(cool))repeats++;check(repeats==0,"32 native damaging hits with invulnerability reset during cooldown did not proc");start=w.getGameTime();}
 static void mine(){P a=player("MinePlain",EquipmentSlot.MAINHAND,Items.DIAMOND_PICKAXE,0);P c=player("MineMark",EquipmentSlot.MAINHAND,Items.DIAMOND_PICKAXE,77);for(var block:List.of(Blocks.PACKED_ICE,Blocks.SNOW,Blocks.BLUE_ICE,Blocks.STONE)){var state=block.defaultBlockState();w.setBlockAndUpdate(b.south(4),state);float base=a.getDigSpeed(state,b.south(4)),marked=c.getDigSpeed(state,b.south(4));float expected=block==Blocks.STONE?1:1.5f;check(base>0&&Math.abs(marked-base*expected)<.001,"native mining speed "+block+" "+base+" -> "+marked);}}
 static void fall(){P a=player("FallPlain",EquipmentSlot.FEET,Items.DIAMOND_BOOTS,0),c=player("FallMark",EquipmentSlot.FEET,Items.DIAMOND_BOOTS,79);a.causeFallDamage(15,1,a.damageSources().fall());c.causeFallDamage(15,1,c.damageSources().fall());float normal=20-a.getHealth(),marked=20-c.getHealth();check(normal==12&&marked==9,"native causeFallDamage 15-block HP lost plain="+normal+" marked="+marked);}
 static double knock(int mark,float health){P a=player("Knock"+mark+"_"+health,EquipmentSlot.LEGS,Items.DIAMOND_LEGGINGS,mark);a.setHealth(health);a.setDeltaMovement(Vec3.ZERO);a.knockback(1,1,0);return a.getDeltaMovement().horizontalDistance();}
 static void knock(){double normal=knock(0,7),low=knock(81,7),at=knock(81,8),above=knock(81,9);check(Math.abs(normal-1)<.001&&Math.abs(low-.65)<.001&&Math.abs(at-1)<.001&&Math.abs(above-1)<.001,"native knockback velocity plain="+normal+" low="+low+" at40%="+at+" above="+above);}
 static void freeze(){var loc=b.east(3);w.setBlockAndUpdate(loc,Blocks.POWDER_SNOW.defaultBlockState());w.setBlockAndUpdate(loc.above(),Blocks.POWDER_SNOW.defaultBlockState());w.setBlockAndUpdate(loc.below(),Blocks.GLASS.defaultBlockState());P a=player("FreezePlain",EquipmentSlot.HEAD,Items.DIAMOND_HELMET,0),c=player("FreezeMark",EquipmentSlot.HEAD,Items.DIAMOND_HELMET,80);for(P p:List.of(a,c)){p.moveTo(loc.getX()+.5,loc.getY(),loc.getZ()+.5,0,0);p.setNoGravity(true);p.setTicksFrozen(p.getTicksRequiredToFreeze());p.tickCount=40;p.setIsInPowderSnow(true);p.aiStep();}check(a.getHealth()<20&&c.getHealth()==20,"powder snow native aiStep freeze hp plain="+a.getHealth()+" marked="+c.getHealth()+" block="+w.getBlockState(loc).getBlock());}
 static void bow(boolean marked){w.setBlockAndUpdate(b.south(4),Blocks.AIR.defaultBlockState());if(target!=null)target.discard();if(arrow!=null)arrow.discard();shooter=player("Bow"+marked,EquipmentSlot.MAINHAND,Items.BOW,marked?78:0);shooter.setYRot(0);shooter.setXRot(0);target=zombie(b.south(4));shooter.getInventory().setItem(9,new ItemStack(Items.ARROW,1));var st=shooter.getMainHandItem();shooter.gameMode.useItem(shooter,w,st,InteractionHand.MAIN_HAND);shooter.release(20);var hits=w.getEntitiesOfClass(AbstractArrow.class,new AABB(b).inflate(10),a->a.getOwner()==shooter);check(hits.size()==1,"native fully drawn bow spawns arrow "+marked);arrow=hits.get(0);check(arrow.getPersistentData().getInt("RiftstrataForgedProjectile")== (marked?78:0),"native bow release mark "+marked);arrow.setDeltaMovement(new Vec3(0,0,2));arrow.setCritArrow(false);arrow.setBaseDamage(2);markedBow=marked;start=w.getGameTime();phase=2;}
 @SubscribeEvent public void register(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("smithextras").requires(s->s.hasPermission(4)).executes(cmd->{try{w=cmd.getSource().getLevel();b=BlockPos.containing(cmd.getSource().getPosition());check(w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"),"isolated world");for(int x=-1;x<10;x++)for(int z=-1;z<10;z++){w.setBlockAndUpdate(b.offset(x,-1,z),Blocks.GLASS.defaultBlockState());for(int y=0;y<4;y++)w.setBlockAndUpdate(b.offset(x,y,z),Blocks.AIR.defaultBlockState());}attempt("mining",SmithExtras::mine);attempt("fall",SmithExtras::fall);attempt("knockback",SmithExtras::knock);attempt("freeze",SmithExtras::freeze);try{rime();phase=1;}catch(Throwable t){System.out.println("SMITHEXTRAS_FAIL_SUBTEST rime");t.printStackTrace();if(attacker!=null)attacker.discard();bow(false);}}catch(Throwable t){phase=0;System.out.println("SMITHEXTRAS_FAIL start");t.printStackTrace();}return 1;}));}
 @SubscribeEvent public void tick(TickEvent.LevelTickEvent e){if(phase==0||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{long age=w.getGameTime()-start;if(phase==1&&age>=161){boolean hit=false;for(int i=0;i<64&&!hit;i++)hit=rimeHit(cool);check(hit,"native melee proc available again after 161 real server ticks");attacker.discard();bow(false);}else if(phase==2&&age>=12){check(target.getHealth()<20,"native arrow hit target "+markedBow+" health="+target.getHealth());check(target.hasEffect(MobEffects.GLOWING)==markedBow,"native bow glowing "+markedBow);if(!markedBow)bow(true);else{check(target.getEffect(MobEffects.GLOWING).getDuration()>=85,"glowing lasts about 100 ticks");phase=0;System.out.println("SMITHEXTRAS_PASS total="+checks);}}}catch(Throwable t){phase=0;System.out.println("SMITHEXTRAS_FAIL tick");t.printStackTrace();}}
}
