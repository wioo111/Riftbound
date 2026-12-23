package privateqa.wildrest;
import java.util.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.world.wildweapons.WildWeapons;
import dev.riftstrata.world.wildlife.SilentMiner;
import dev.riftstrata.world.stealth.SoundMemory;

@Mod("wildrestqa") public class WildRest {
 static ServerLevel w;static ServerPlayer p;static EmbeddedChannel wire;static Vec3 at;static int checks,phase,failures;static boolean active;static long start;static Mob corrosionTarget;static SilentMiner miner;static AbstractArrow ring;
 public WildRest(){MinecraftForge.EVENT_BUS.register(this);}
 static void ck(boolean v,String m){if(!v)throw new AssertionError(m);System.out.println("WILDREST_ASSERT "+(++checks)+" "+m);}
 static void point(){p.moveTo(at.x,at.y,at.z,0,0);p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);}
 static Mob mob(EntityType<?> type,double dx,double dz,boolean ai){var m=(Mob)type.create(w);m.setNoAi(!ai);m.setNoGravity(true);m.setSilent(true);if(m instanceof Zombie z)z.setBaby(false);m.getAttribute(Attributes.ARMOR).setBaseValue(0);for(EquipmentSlot slot:EquipmentSlot.values())m.setItemSlot(slot,ItemStack.EMPTY);m.moveTo(at.x+dx,at.y,at.z+dz,0,0);w.addFreshEntity(m);return m;}
 static EntityType<?> type(String name){return net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",name));}
 static void clear(){for(var m:w.getEntitiesOfClass(Mob.class,new AABB(at,at).inflate(20)))m.discard();for(var a:w.getEntitiesOfClass(Projectile.class,new AABB(at,at).inflate(20)))a.discard();p.getInventory().clearContent();point();}
 static float melee(Item item,boolean back,boolean low,EntityType<?> typ){var t=mob(typ,0,2,false);t.setYRot(back?0:180);t.setYHeadRot(t.getYRot());p.setHealth(low?5:20);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item));for(int i=0;i<45;i++)p.doTick();point();p.setHealth(low?5:20);float hp=t.getHealth(),strength=p.getAttackStrengthScale(.5f);p.attack(t);float dmg=hp-t.getHealth();System.out.println("WILDREST_MELEE item="+item+" low="+low+" back="+back+" damage="+dmg+" strength="+strength+" push="+t.getDeltaMovement());ck(strength>.99&&dmg>0,"native melee full attack "+item);t.discard();return dmg;}
 static void meleeTests(){
  clear();float shovel=melee(Items.IRON_SHOVEL,false,false,EntityType.ZOMBIE),grave=melee(WildWeapons.GRAVEDIGGER.get(),false,false,EntityType.ZOMBIE);
  ck(grave>shovel+.5&&grave<=shovel+2.01,"gravedigger bounded undead damage "+shovel+"→"+grave);
  float front=melee(WildWeapons.NAMELESS.get(),false,false,EntityType.ZOMBIE),back=melee(WildWeapons.NAMELESS.get(),true,false,EntityType.ZOMBIE);
  ck(back>front+.5&&back<=front+2.01,"nameless rear advantage only "+front+"→"+back);
  float high=melee(WildWeapons.ASH_OATH.get(),false,false,EntityType.ZOMBIE),low=melee(WildWeapons.ASH_OATH.get(),false,true,EntityType.ZOMBIE);
  ck(low>high+.5&&low<=high+2.01,"ash oath real low health bounded boost "+high+"→"+low);
  clear();var primary=mob(EntityType.ZOMBIE,0,2,false);var side=mob(EntityType.ZOMBIE,1.2,2.6,false);
  p.setHealth(20);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(WildWeapons.FUNERAL_BELL.get()));for(int i=0;i<45;i++)p.doTick();point();
  p.attack(primary);ck(side.getDeltaMovement().horizontalDistance()>.1&&side.getHealth()==side.getMaxHealth()&&p.getCooldowns().isOnCooldown(WildWeapons.FUNERAL_BELL.get()),"funeral bell real full primary attack shocks neighbor without splash damage");
  clear();
 }
 static AbstractArrow bow(Item bow,Item ammo,boolean inf,boolean power){
  p.getInventory().clearContent();point();var stack=new ItemStack(bow);if(inf)stack.enchant(Enchantments.INFINITY_ARROWS,1);if(power)stack.enchant(Enchantments.POWER_ARROWS,2);
  p.setItemInHand(InteractionHand.MAIN_HAND,stack);p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(ammo,2));
  ck(p.gameMode.useItem(p,w,stack,InteractionHand.MAIN_HAND).consumesAction(),"original bow starts draw "+bow+" / "+ammo);
  var before=new HashSet<>(w.getEntitiesOfClass(AbstractArrow.class,new AABB(at,at).inflate(15)));
  stack.releaseUsing(w,p,stack.getUseDuration()-20);p.stopUsingItem();
  var shots=new ArrayList<>(w.getEntitiesOfClass(AbstractArrow.class,new AABB(at,at).inflate(15)));shots.removeAll(before);
  ck(shots.size()==1&&stack.getDamageValue()==1,"native bow spawns one arrow and consumes durability");
  ck(p.getOffhandItem().getCount()==(inf&&ammo==Items.ARROW?2:1),"native Infinity ammunition policy "+ammo);return shots.get(0);
 }
 static float arrowHit(AbstractArrow a,Mob m,double height){float hp=m.getHealth();a.setPos(at.x,at.y+height,at.z+1);a.setDeltaMovement(new Vec3(0,0,3));a.setCritArrow(false);a.tick();float damage=hp-m.getHealth();System.out.println("WILDREST_ARROW damage="+damage+" base="+a.getBaseDamage()+" height="+height+" tags="+a.getPersistentData());ck(damage>0,"real original projectile collision causes damage");a.discard();return damage;}
 static void bows(){
  clear();var low=mob(EntityType.ZOMBIE,0,3,false);arrowHit(bow(WildWeapons.PALE_HUNTER.get(),Items.ARROW,false,false),low,.45);ck(!low.hasEffect(MobEffects.GLOWING),"pale actual lower body no mark");low.discard();
  var high=mob(EntityType.ZOMBIE,0,3,false);arrowHit(bow(WildWeapons.PALE_HUNTER.get(),Items.ARROW,false,true),high,1.6);ck(high.hasEffect(MobEffects.GLOWING),"pale true upper-body physical impact applies glow");high.discard();
  var ordinary=mob(EntityType.VEX,0,3,false);float vanilla=arrowHit(bow(Items.BOW,Items.ARROW,true,false),ordinary,.4);ordinary.discard();
  var spectral=mob(EntityType.VEX,0,3,false);float silver=arrowHit(bow(Items.BOW,WildWeapons.SILVERLIGHT.get(),true,false),spectral,.4);spectral.discard();ck(silver>vanilla+.5&&silver<=vanilla+3.01,"silverlight actual spectral bonus capped "+vanilla+"→"+silver);
  var plain=mob(EntityType.ZOMBIE,0,3,false);plain.getAttribute(Attributes.ARMOR).setBaseValue(12);float norm=arrowHit(bow(Items.BOW,Items.ARROW,false,false),plain,1);plain.discard();
  var plate=mob(EntityType.ZOMBIE,0,3,false);plate.getAttribute(Attributes.ARMOR).setBaseValue(12);float pierce=arrowHit(bow(Items.BOW,WildWeapons.ARMOR_PIERCING.get(),false,false),plate,1);plate.discard();ck(pierce>norm+.1&&pierce<norm+4,"armor-piercing native armor mitigation partial only "+norm+"→"+pierce);
  clear();
 }
 static void shieldsAndPierce(){
  clear();
  var q=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"WildShield"));Connection c=new Connection(PacketFlow.SERVERBOUND){@Override public void send(Packet<?> x){}@Override public void send(Packet<?> x,PacketSendListener y){}};new EmbeddedChannel(c);q.connection=new ServerGamePacketListenerImpl(w.getServer(),c,q);
  q.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);q.setNoGravity(true);q.moveTo(at.x,at.y,at.z+3,180,0);w.addNewPlayer(q);net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class,q,0,"f_8921_");
  var shield=new ItemStack(Items.SHIELD);q.setItemInHand(InteractionHand.OFF_HAND,shield);q.startUsingItem(InteractionHand.OFF_HAND);for(int i=0;i<8;i++)q.doTick();
  ck(q.isBlocking(),"native server player active vanilla shield");
  var arrow=bow(Items.BOW,WildWeapons.ARMOR_PIERCING.get(),false,false);arrow.setPos(at.x,at.y+1,at.z+1);arrow.setDeltaMovement(new Vec3(0,0,3));arrow.setCritArrow(false);float hp=q.getHealth();arrow.tick();ck(q.getHealth()==hp&&shield.getDamageValue()>0,"special piercing ammunition does not bypass ordinary vanilla shield");arrow.discard();q.discard();
  clear();var cb=new ItemStack(Items.CROSSBOW);cb.enchant(Enchantments.PIERCING,1);p.setItemInHand(InteractionHand.MAIN_HAND,cb);p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(WildWeapons.ARMOR_PIERCING.get(),2));
  p.gameMode.useItem(p,w,cb,InteractionHand.MAIN_HAND);cb.releaseUsing(w,p,cb.getUseDuration()-CrossbowItem.getChargeDuration(cb)-1);p.stopUsingItem();
  ck(CrossbowItem.isCharged(cb)&&p.getOffhandItem().getCount()==1,"normal crossbow true charge consumes special ammo once");
  p.gameMode.useItem(p,w,cb,InteractionHand.MAIN_HAND);var shots=w.getEntitiesOfClass(AbstractArrow.class,new AABB(at,at).inflate(12));ck(shots.size()==1&&shots.get(0).getPierceLevel()==1,"native piercing enchant coexists with special arrow");
  var t1=mob(EntityType.ZOMBIE,0,3,false);var t2=mob(EntityType.ZOMBIE,0,5,false);t1.getAttribute(Attributes.ARMOR).setBaseValue(12);t2.getAttribute(Attributes.ARMOR).setBaseValue(12);
  var shot=shots.get(0);shot.setPos(at.x,at.y+1,at.z+1);shot.setDeltaMovement(new Vec3(0,0,7));shot.setCritArrow(false);shot.tick();
  ck(t1.getHealth()<t1.getMaxHealth()&&t2.getHealth()<t2.getMaxHealth(),"native piercing enchanted special arrow physically damages two distinct armored targets");
  clear();var legacy=bow(Items.BOW,Items.ARROW,false,false);legacy.getPersistentData().putBoolean("riftstrata:nightwatch_shot",true);var t=mob(EntityType.ZOMBIE,0,3,false);float legacyD=arrowHit(legacy,t,1);t.discard();var mundane=mob(EntityType.ZOMBIE,0,3,false);float mundaneD=arrowHit(bow(Items.BOW,Items.ARROW,false,false),mundane,1);mundane.discard();
  ck(Math.abs(legacyD-mundaneD)<.01,"old boolean-only nightwatch arrow no new repeat bonus");clear();
 }
 static Projectile bottle(Item item){point();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item,2));var before=new HashSet<>(w.getEntitiesOfClass(Projectile.class,new AABB(at,at).inflate(15)));var use=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);var all=new ArrayList<>(w.getEntitiesOfClass(Projectile.class,new AABB(at,at).inflate(15)));all.removeAll(before);ck(use.consumesAction()&&all.size()==1&&p.getMainHandItem().getCount()==1,"native bottle action consumes one "+item);return all.get(0);}
 static void bottles(){
  clear();Mob spirit=mob(EntityType.VEX,0,3,false);var shot=bottle(WildWeapons.HOLY_SALT.get());shot.setPos(at.x,at.y+.4,at.z+1);shot.setDeltaMovement(new Vec3(0,0,3));shot.tick();ck(shot.isRemoved()&&spirit.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&spirit.getDeltaMovement().lengthSqr()>.01,"holy salt actual impact reveals/repels/slows eligible spirit");spirit.discard();
  corrosionTarget=mob(EntityType.ZOMBIE,0,3,false);corrosionTarget.getAttribute(Attributes.ARMOR).setBaseValue(10);var acid=bottle(WildWeapons.CORROSION.get());acid.setPos(at.x,at.y+1,at.z+1);acid.setDeltaMovement(new Vec3(0,0,3));acid.tick();ck(corrosionTarget.hasEffect(WildWeapons.ARMOR_CORROSION.get())&&corrosionTarget.getArmorValue()==8,"actual corrosion native armor 10→8");for(int i=0;i<102;i++)corrosionTarget.tick();ck(!corrosionTarget.hasEffect(WildWeapons.ARMOR_CORROSION.get())&&corrosionTarget.getArmorValue()==10,"native mob ticks expire corrosion and restore armor");corrosionTarget.discard();clear();
 }
 static void ringStart(){
  clear();miner=(SilentMiner)mob(type("silent_miner"),9,4,true);ring=bow(Items.BOW,WildWeapons.RINGING.get(),false,false);ring.setNoGravity(true);ring.setPos(at.x+11,at.y+4,at.z);ring.setDeltaMovement(Vec3.ZERO);
  BlockPos hit=BlockPos.containing(at).offset(0,1,4);w.setBlockAndUpdate(hit,Blocks.STONE.defaultBlockState());start=w.getGameTime();phase=1;active=true;
 }
 static SoundMemory.Cue cue() throws Exception {var f=SilentMiner.class.getDeclaredField("memory");f.setAccessible(true);return ((SoundMemory)f.get(miner)).current(w.getGameTime());}
 static void sub(String name,Runnable run){try{run.run();}catch(Throwable t){failures++;System.out.println("WILDREST_SUBFAIL "+name);t.printStackTrace();}}
 @SubscribeEvent public void cmd(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("wildrestqa").requires(c->c.hasPermission(4)).executes(c->{try{w=c.getSource().getLevel();ck(w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"),"isolated world");BlockPos b=BlockPos.containing(c.getSource().getPosition().add(0,2,0));at=new Vec3(b.getX()+.5,b.getY(),b.getZ()+.5);for(int x=-3;x<=13;x++)for(int z=-3;z<=10;z++){w.setBlockAndUpdate(b.offset(x,-1,z),Blocks.STONE.defaultBlockState());for(int y=0;y<6;y++)w.setBlockAndUpdate(b.offset(x,y,z),Blocks.AIR.defaultBlockState());}
 p=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"WildRest"));Connection conn=new Connection(PacketFlow.SERVERBOUND){@Override public void send(Packet<?> x){}@Override public void send(Packet<?> x,PacketSendListener y){}};wire=new EmbeddedChannel(conn);p.connection=new ServerGamePacketListenerImpl(w.getServer(),conn,p);p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);p.setNoGravity(true);point();w.addNewPlayer(p);
 sub("melee",WildRest::meleeTests);sub("bows",WildRest::bows);sub("shield-piercing-legacy",WildRest::shieldsAndPierce);sub("bottles",WildRest::bottles);sub("ring",WildRest::ringStart);if(!active)done();
 }catch(Throwable t){failures++;t.printStackTrace();done();}return 1;}));}
 @SubscribeEvent public void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{long age=w.getGameTime()-start;
 if(phase==1&&age>=3){ring.setPos(at.x,at.y+1.4,at.z+1);ring.setDeltaMovement(new Vec3(0,0,4));ring.tick();var save=ring.saveWithoutId(new net.minecraft.nbt.CompoundTag());var heard=cue();System.out.println("WILDREST_RING tag="+save+" cue="+heard);ck(save.getBoolean("Rang"),"native ringing arrow first real impact records ring once");ck(heard!=null&&heard.category()==SoundMemory.Category.IMPACT&&heard.origin().distanceToSqr(new Vec3(at.x,at.y+1.4,at.z+4))<2&&miner.getTarget()==null,"actual native opted-in miner hears impact location, not emitter target");phase=2;start=w.getGameTime();return;}
 if(phase==2&&age>=10){p.moveTo(ring.getX(),ring.getY(),ring.getZ(),0,0);int n=p.getOffhandItem().getCount();ring.playerTouch(p);int total=0;for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(WildWeapons.RINGING.get()))total+=p.getInventory().getItem(i).getCount();ck(ring.isRemoved()&&total==n+1,"actual arrow entity pickup returns correct ringing ammunition once");active=false;done();}
 }catch(Throwable t){failures++;t.printStackTrace();active=false;done();}}
 static void done(){System.out.println((failures==0?"WILDREST_PASS":"WILDREST_HOLD")+" total="+checks+" failures="+failures);active=false;}
}
