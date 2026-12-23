package privateqa.wild258;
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
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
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

@Mod("wild258qa") public final class Wild258QA {
 static ServerLevel w; static ServerPlayer p; static EmbeddedChannel wire; static Vec3 at;
 static boolean active; static int phase,checks; static long start; static List<AbstractArrow> volleyA,volleyB,volleyC;
 static boolean fixed=Boolean.getBoolean("qa.volley.fixed");
 static float baseline;
 public Wild258QA(){MinecraftForge.EVENT_BUS.register(this);}
 static void ck(boolean x,String m){if(!x)throw new AssertionError(m);System.out.println("WILD258_ASSERT "+(++checks)+" "+m);}
 static Zombie target(){Zombie z=EntityType.ZOMBIE.create(w);z.setNoAi(true);z.setNoGravity(true);z.setSilent(true);z.setBaby(false);z.getAttribute(Attributes.ARMOR).setBaseValue(0);for(EquipmentSlot slot:EquipmentSlot.values())z.setItemSlot(slot,ItemStack.EMPTY);z.moveTo(at.x,at.y,at.z+3,0,0);w.addFreshEntity(z);return z;}
 static List<AbstractArrow> launch(boolean wild,boolean multishot,boolean offhand){
  var hand=offhand?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;var other=offhand?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;
  var item=new ItemStack(wild?WildWeapons.NIGHTWATCH.get():Items.CROSSBOW);
  if(multishot)item.enchant(Enchantments.MULTISHOT,1);
  p.setItemInHand(hand,item);p.setItemInHand(other,new ItemStack(Items.ARROW,8));
  ck(p.gameMode.useItem(p,w,item,hand).consumesAction(),"actual original crossbow use begins charge offhand="+offhand);
  item.releaseUsing(w,p,item.getUseDuration()-CrossbowItem.getChargeDuration(item)-1);
  p.stopUsingItem();
  ck(CrossbowItem.isCharged(item)&&p.getItemInHand(other).getCount()==7,"original charge consumes one ammo");
  var before=new HashSet<>(w.getEntitiesOfClass(AbstractArrow.class,new AABB(at,at).inflate(12)));
  p.gameMode.useItem(p,w,item,hand);
  var shots=new ArrayList<>(w.getEntitiesOfClass(AbstractArrow.class,new AABB(at,at).inflate(12)));
  shots.removeAll(before);
  ck(shots.size()==(multishot?3:1)&&!CrossbowItem.isCharged(item)&&item.getDamageValue()==shots.size(),"real crossbow shoots enchanted uncharged volley, native durability="+item.getDamageValue()+" arrows="+shots.size());
  int i=0;for(var a:shots){a.setNoGravity(true);a.setPos(at.x+8+i++,at.y+4,at.z);a.setDeltaMovement(Vec3.ZERO);}
  return shots;
 }
 static float impact(AbstractArrow shot){
  Zombie z=target();float hp=z.getHealth();
  shot.setPos(at.x,at.y+1.05,at.z+1);shot.setDeltaMovement(new Vec3(0,0,3));shot.setBaseDamage(2);shot.setCritArrow(false);
  shot.tick();float loss=hp-z.getHealth();System.out.println("WILD258_IMPACT damage="+loss+" target="+z.getUUID()+" shot="+shot.getUUID()+" tag="+shot.getPersistentData());z.discard();shot.discard();ck(loss>0,"native projectile tick physically hits enemy");return loss;
 }
 static void changed( AbstractArrow shot,boolean bonus,String label){float damage=impact(shot);ck(bonus?damage>baseline+.25f:Math.abs(damage-baseline)<.05f,label+" damage="+damage+" original="+baseline);}
 static net.minecraft.world.item.enchantment.Enchantment ench(String id){return net.minecraftforge.registries.ForgeRegistries.ENCHANTMENTS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",id));}
 static void staff(){
  var staff=new ItemStack(WildWeapons.DEEP_WELL.get());var efficiency=ench("mana_efficiency"); var echo=ench("mana_echo");
  ck(efficiency.canEnchant(staff)==fixed&&echo.canEnchant(staff)==fixed,"native enchantment category utility staff "+(fixed?"eligible":"original refuses"));
  ck(!ench("mana_power").canEnchant(staff)&&!ench("mana_leech").canEnchant(staff)&&!efficiency.canEnchant(new ItemStack(Items.IRON_SWORD)),"negative damage/leech/sword category unchanged");
  BlockPos block=BlockPos.containing(at).offset(2,0,0);w.setBlockAndUpdate(block,Blocks.ANVIL.defaultBlockState());
  var menu=new net.minecraft.world.inventory.AnvilMenu(3,p.getInventory(),net.minecraft.world.inventory.ContainerLevelAccess.create(w,block));p.containerMenu=menu;p.experienceLevel=30;
  menu.slots.get(0).set(staff.copy());menu.slots.get(1).set(EnchantedBookItem.createForEnchantment(new net.minecraft.world.item.enchantment.EnchantmentInstance(efficiency,3)));
  var preview=menu.slots.get(2).getItem().copy();
  ck(fixed?!preview.isEmpty():preview.isEmpty(),"native anvil preview "+(fixed?"existing Efficiency book":"original missing output"));
  if(fixed){int cost=menu.getCost();menu.clicked(2,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,p);ck(cost>0&&p.experienceLevel==30-cost&&menu.slots.get(0).getItem().isEmpty()&&menu.slots.get(1).getItem().isEmpty(),"real native anvil take consumes book, base and levels once");
   for(int i=0;i<p.getInventory().getContainerSize();i++){var candidate=p.getInventory().getItem(i);if(candidate.is(WildWeapons.DEEP_WELL.get())){staff=candidate.copy();break;}}
   ck(net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(efficiency,staff)==3,"native obtained Efficiency III staff");
  }
  p.closeContainer();p.getInventory().clearContent();w.setBlockAndUpdate(block,Blocks.AIR.defaultBlockState());p.setItemInHand(InteractionHand.MAIN_HAND,staff);p.setYRot(0);p.setXRot(0);
  var mob=target();float before=dev.riftstrata.progression.PlayerProgression.getMana(p);
  System.out.println("WILD258_STAFF_PRE pos="+p.position()+" eye="+p.getEyePosition()+" look="+p.getLookAngle()+" target="+mob.position()+" bb="+mob.getBoundingBox()+" line="+p.hasLineOfSight(mob)+" mana="+before+" cost="+dev.riftstrata.progression.PlayerProgression.castCost(staff,12)+" inv="+p.getMainHandItem()+" damage="+staff.getDamageValue()+" cool="+p.getCooldowns().isOnCooldown(staff.getItem())+" count="+staff.getCount());var use=p.gameMode.useItem(p,w,staff,InteractionHand.MAIN_HAND);System.out.println("WILD258_STAFF_POST use="+use+" vel="+mob.getDeltaMovement()+" pos="+p.position()+" mana="+dev.riftstrata.progression.PlayerProgression.getMana(p)+" damage="+staff.getDamageValue());float loss=before-dev.riftstrata.progression.PlayerProgression.getMana(p);
  ck(use.consumesAction()&&Math.abs(loss-(fixed?9:12))<.01&&staff.getDamageValue()==1&&mob.getDeltaMovement().z<-.5,"native staff cast consumed actual mana "+loss+" and pulled real mob once");
  float mana=dev.riftstrata.progression.PlayerProgression.getMana(p);p.gameMode.useItem(p,w,staff,InteractionHand.MAIN_HAND);
  ck(dev.riftstrata.progression.PlayerProgression.getMana(p)==mana&&staff.getDamageValue()==1,"real cooldown repeat fails without duplicate mana/durability consumption");mob.discard();
 }
 @SubscribeEvent public void cmd(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("wild258qa").requires(c->c.hasPermission(4)).executes(c->{try{w=c.getSource().getLevel();ck(w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"),"isolated disposable world");at=c.getSource().getPosition().add(0,2,0);BlockPos b=BlockPos.containing(at);at=new Vec3(b.getX()+.5,b.getY(),b.getZ()+.5);for(int x=-2;x<=12;x++)for(int z=-2;z<=6;z++){w.setBlockAndUpdate(b.offset(x,-1,z),Blocks.STONE.defaultBlockState());for(int y=0;y<7;y++)w.setBlockAndUpdate(b.offset(x,y,z),Blocks.AIR.defaultBlockState());}
 p=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"Wild258"));Connection conn=new Connection(PacketFlow.SERVERBOUND){@Override public void send(Packet<?> x){}@Override public void send(Packet<?> x,PacketSendListener y){}};wire=new EmbeddedChannel(conn);p.connection=new ServerGamePacketListenerImpl(w.getServer(),conn,p);p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);p.setNoGravity(true);p.moveTo(at.x,at.y,at.z,0,0);w.addNewPlayer(p);
 staff();baseline=impact(launch(false,false,false).get(0));volleyA=launch(true,true,false);changed(volleyA.get(0),true,"first real marked volley awards bounded opener");changed(volleyA.get(1),false,"same volley within 60tick cold window ordinary damage");start=w.getGameTime();phase=1;active=true;}catch(Throwable t){fail(t);}return 1;}));}
 @SubscribeEvent public void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{long age=w.getGameTime()-start;
 if(phase==1&&age>=65){p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));changed(volleyA.get(2),!fixed,"same old multicast staggered 65 ticks after switch: "+(fixed?"no duplicated opener":"reproduces duplicated opener"));start=w.getGameTime();phase=2;return;}
 if(phase==2&&age>=65){volleyB=launch(true,true,true);volleyC=launch(true,true,false);changed(volleyC.get(0),true,"later independent volley earns first opener");phase=3;start=w.getGameTime();return;}
 if(phase==3&&age>=65){changed(volleyB.get(0),true,"earlier unspent volley still legitimately eligible after later volley claimed");phase=4;start=w.getGameTime();return;}
 if(phase==4&&age>=65){var t=new net.minecraft.nbt.CompoundTag();p.saveWithoutId(t);p.load(t);changed(volleyB.get(1),!fixed,"native player save/readback same volley claim remains consumed");active=false;System.out.println("WILD258_PASS total="+checks+" fixed="+fixed);}
 }catch(Throwable t){fail(t);}}
 static void fail(Throwable t){active=false;System.out.println("WILD258_FAIL phase="+phase);t.printStackTrace();}
}
