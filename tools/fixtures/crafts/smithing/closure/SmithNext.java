package privateqa.smithnext;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.*;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

@Mod("smithnextqa") public class SmithNext {
 static ServerLevel w;static BlockPos b;static int checks,phase;static boolean started;static long start;static P actor;static Zombie witness;static ItemStack sword;static int attacks;static int snowCases;static int splashCount;static float splashAmount;
 static class P extends FakePlayer {P(String name){super(w,new GameProfile(UUID.randomUUID(),name));gameMode.changeGameModeForPlayer(GameType.SURVIVAL);ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class,this,0,"f_8921_");} @Override public boolean isInvulnerableTo(DamageSource s){return false;} Vec3 stuck(){return stuckSpeedMultiplier;} }
 static class Mortal extends ServerPlayer {Mortal(){super(w.getServer(),w,new GameProfile(UUID.randomUUID(),"MortalChainQA"));connection=new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),this){@Override public void send(Packet<?> p){}@Override public void send(Packet<?> p,PacketSendListener s){}};gameMode.changeGameModeForPlayer(GameType.SURVIVAL);ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class,this,0,"f_8921_");}@Override public boolean isInvulnerableTo(DamageSource s){return false;}}
 public SmithNext(){MinecraftForge.EVENT_BUS.register(this);}
 static void check(boolean b,String name){if(!b)throw new AssertionError(name);System.out.println("SMITHNEXT_ASSERT "+(++checks)+" "+name);}
 static ItemStack gear(Item i,int mark){ItemStack s=new ItemStack(i);if(mark>0)s.getOrCreateTag().putInt("RiftstrataSmithing",mark);return s;}
 static P player(String id,int helm){P p=new P(id);p.moveTo(b.getX()+1.5,b.getY(),b.getZ()+2.5,0,0);p.setOnGround(true);p.setNoGravity(true);if(helm>=0)p.setItemSlot(EquipmentSlot.HEAD,gear(Items.DIAMOND_HELMET,helm));return p;}
 static Zombie zombie(BlockPos at){Zombie z=EntityType.ZOMBIE.create(w);z.setNoAi(true);z.setNoGravity(true);z.setSilent(true);z.setBaby(false);z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);z.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);w.addFreshEntity(z);return z;}
 static Map<?,?> chainMap(){try{var f=Class.forName("dev.riftstrata.crafts.smithing.SmithEffects").getDeclaredField("CHAINS");f.setAccessible(true);return (Map<?,?>)f.get(null);}catch(Exception e){throw new RuntimeException(e);}}
 static void floor(BlockPos a,boolean powder){for(int i=0;i<9;i++)for(int j=0;j<9;j++){w.setBlockAndUpdate(a.offset(i,-1,j),Blocks.GLASS.defaultBlockState());w.setBlockAndUpdate(a.offset(i,0,j),powder?Blocks.POWDER_SNOW.defaultBlockState():Blocks.AIR.defaultBlockState());w.setBlockAndUpdate(a.offset(i,1,j),Blocks.AIR.defaultBlockState());}}
 static double snowTest(int mark,boolean rain){P p=player("Snow"+mark+rain,mark);w.setWeatherParameters(rain?0:6000,rain?6000:0,rain,false);w.setRainLevel(rain?1:0);var pos=p.blockPosition();check(w.getBiome(pos).value().getPrecipitationAt(pos)==Biome.Precipitation.SNOW&&w.canSeeSky(pos)&&w.getBlockState(pos).is(Blocks.POWDER_SNOW)&&w.isRaining()==rain,"actual powder/snow biome/sky/weather conditions mark="+mark+" rain="+rain);p.move(MoverType.SELF,new Vec3(0,0,.025));var before=p.stuck();p.setDeltaMovement(Vec3.ZERO);p.doTick();var after=p.stuck();double x=p.getX();p.move(MoverType.SELF,new Vec3(.5,0,0));double moved=p.getX()-x;System.out.println("SMITHNEXT_SNOW mark="+mark+" rain="+rain+" nativeStuck="+before+" postNativePlayerTick="+after+" delta="+moved+" pos="+p.position());check(before.lengthSqr()>0,"native powder collision set movement modifier");return moved;}
 static void snow(){floor(b,true);double plain=snowTest(0,true),mark=snowTest(80,true),dry=snowTest(80,false);check(plain<.49&&mark>.499&&Math.abs(dry-plain)<.01,"actual movement plain="+plain+" marked snowy="+mark+" marked dry="+dry);}
 static float hit(ServerPlayer p){if(witness!=null)witness.discard(); witness=zombie(b.offset(5,0,4)); witness.setDeltaMovement(Vec3.ZERO); splashCount=0;splashAmount=0;var z=zombie(b.offset(3,0,3));p.moveTo(b.getX()+1.5,b.getY(),b.getZ()+2.5,0,0);p.setOnGround(true);float strength=p.getAttackStrengthScale(.5f);float hp=z.getHealth();p.attack(z);float damage=hp-z.getHealth();System.out.println("SMITHNEXT_HIT strength="+strength+" dmg="+damage+" witness="+witness.getHealth()+" chain="+chainMap().containsKey(p));check(strength>=.999&&damage>0,"real fully recovered attack");z.discard();System.out.println("SMITHNEXT_SPLASH events="+splashCount+" amount="+splashAmount+" witnessHP="+witness.getHealth());return splashAmount;}
 static void setupAttack(){floor(b,false);actor=player("SwapChain",-1);sword=gear(Items.NETHERITE_SWORD,87);actor.getInventory().setItem(0,sword);actor.getInventory().setItem(1,new ItemStack(Items.NETHERITE_SWORD));actor.getInventory().selected=0;actor.doTick();witness=zombie(b.offset(5,0,3));start=w.getGameTime();phase=1;started=true;}
 static Mortal mortal; static void deathTest(){mortal=new Mortal();mortal.moveTo(b.getX()+1.5,b.getY(),b.getZ()+2.5,0,0);mortal.setNoGravity(true);mortal.setItemInHand(InteractionHand.MAIN_HAND,gear(Items.NETHERITE_SWORD,87));start=w.getGameTime();phase=2;}
 @SubscribeEvent public void damage(net.minecraftforge.event.entity.living.LivingDamageEvent e){ if(e.getEntity()==witness&&e.getSource().is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)){splashCount++;splashAmount+=e.getAmount();}}
 @SubscribeEvent public void commands(RegisterCommandsEvent ev){ev.getDispatcher().register(Commands.literal("smithnext").requires(s->s.hasPermission(4)).executes(cmd->{try{w=cmd.getSource().getLevel();b=BlockPos.containing(cmd.getSource().getPosition());check(w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"),"isolated disposable world");try{snow();}catch(Throwable t){System.out.println("SMITHNEXT_FAIL snow");t.printStackTrace();}setupAttack();}catch(Throwable t){System.out.println("SMITHNEXT_FAIL start");t.printStackTrace();}return 1;}));}
 @SubscribeEvent public void tick(TickEvent.LevelTickEvent ev){if(!started||ev.phase!=TickEvent.Phase.END||ev.level!=w)return;try{long age=w.getGameTime()-start;if(phase==1){actor.doTick();if(age==16||age==32){check(hit(actor)==0,"first two native sword attacks no splash");if(age==32)check(chainMap().containsKey(actor),"two attacks store chain");}if(age==33){actor.getInventory().selected=1;actor.doTick();check(!chainMap().containsKey(actor),"native equipment tick clears chain when removed");actor.getInventory().selected=0;}if(age==48||age==64){check(hit(actor)==0,"re-equip same sword requires fresh two attacks");}if(age==80){check(Math.abs(hit(actor)-2)<.001,"third fresh hit after re-equip splashes exactly two");deathTest();}}else if(phase==2){mortal.doTick();if(age==16||age==32){hit(mortal);if(age==32){check(chainMap().containsKey(mortal),"real ServerPlayer has active chain before native death");boolean lethal=mortal.hurt(mortal.damageSources().genericKill(),1000f);check(lethal&&mortal.getHealth()==0,"real ServerPlayer native lethal damage, not posted event");check(!chainMap().containsKey(mortal),"native death clears existing chain state");started=false;phase=0;witness.discard();System.out.println("SMITHNEXT_PASS checks="+checks);}}}}catch(Throwable t){started=false;System.out.println("SMITHNEXT_FAIL tick phase="+phase);t.printStackTrace();}}
}
