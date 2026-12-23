package privateqa.exact;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.progression.PlayerProgression;

@Mod("craftsexactqa")
public final class ExactClosure {
 int n;ServerPlayer p;EmbeddedChannel wire;ServerLevel l;BlockPos o;
 public ExactClosure(){MinecraftForge.EVENT_BUS.addListener(this::commands);}
 void commands(RegisterCommandsEvent e){if(Boolean.getBoolean("riftstrata.crafts.exact"))e.getDispatcher().register(Commands.literal("craftsexact").requires(c->c.hasPermission(4)).executes(c->run(c.getSource().getLevel())));}
 void check(String s,boolean pass){if(!pass)throw new AssertionError(s);System.out.println("EXACT_CRAFTS_ASSERT "+(++n)+" "+s);}
 static ResourceLocation key(String v){return new ResourceLocation("riftstrata",v);}
 static Item item(String id){return ForgeRegistries.ITEMS.getValue(key(id));}
 static MobEffect effect(String id){return ForgeRegistries.MOB_EFFECTS.getValue(key(id));}
 static Potion potion(String id){return ForgeRegistries.POTIONS.getValue(key(id));}
 ItemStack drink(String id){return PotionUtils.setPotion(new ItemStack(Items.POTION),potion(id)).finishUsingItem(l,p);}
 void reset(){p.removeAllEffects();p.getFoodData().setFoodLevel(2);p.getFoodData().setSaturation(0);}
 int drops(Item it){return l.getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(4),e->e.getItem().is(it)).stream().mapToInt(e->e.getItem().getCount()).sum();}
 void craftFull(String name,Item[] ins,int[] counts,Item out,int outN,Item remainder,boolean dropped){
    p.getInventory().clearContent();for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
    var menu=new CraftingMenu(77,p.getInventory(),ContainerLevelAccess.create(l,o));p.containerMenu=menu;
    for(int i=0;i<ins.length;i++)menu.getSlot(1+i).set(new ItemStack(ins[i],counts[i]));
    check("#282 actual crafting menu result "+name,menu.getSlot(0).getItem().is(out)&&menu.getSlot(0).getItem().getCount()==outN);
    int before=drops(remainder);var taken=menu.getSlot(0).safeTake(64,64,p);
    check("#282 full inventory direct result consumption "+name,taken.is(out)&&taken.getCount()==outN);
    int remaining=0;for(int i=1;i<=9;i++)if(menu.getSlot(i).getItem().is(remainder))remaining+=menu.getSlot(i).getItem().getCount();
    check("#282 full inventory craft container conserved "+name,(dropped?drops(remainder)==before+1&&remaining==0:remaining==1&&drops(remainder)==before));
    p.closeContainer();p.getInventory().clearContent();
 }
 void convert(String from,Item ingredient,String to){
    var source=PotionUtils.setPotion(new ItemStack(Items.POTION),potion(from));
    var result=BrewingRecipeRegistry.getOutput(source,new ItemStack(ingredient));
    check("#287 native variant "+from+" → "+to,!result.isEmpty()&&PotionUtils.getPotion(result)==potion(to));
 }
 void reject(String from,Item ingredient){var a=PotionUtils.setPotion(new ItemStack(Items.POTION),potion(from));check("#287 unsupported variant rejected "+from+" "+ingredient,BrewingRecipeRegistry.getOutput(a,new ItemStack(ingredient)).isEmpty());}
 int run(ServerLevel level){
    if(!level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString().contains("Synthetic"))throw new IllegalArgumentException("private QA only");
    try{
      l=level;n=0;var s=l.getSharedSpawnPos();o=new BlockPos(s.getX(),270,s.getZ());
      p=new ServerPlayer(l.getServer(),l,new GameProfile(UUID.randomUUID(),"CraftsExactSynthetic"));
      var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();l.getServer().getPlayerList().placeNewPlayer(conn,p);p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.teleportTo(l,o.getX()+.5,o.getY(),o.getZ()-1.5,0,0);
      l.setBlockAndUpdate(o,Blocks.CRAFTING_TABLE.defaultBlockState());
      reset();PlayerProgression.tryConsumeMana(p,Math.min(15,(int)PlayerProgression.getMana(p)));float before=PlayerProgression.getMana(p);
      new ItemStack(item("star_apple")).finishUsingItem(l,p);
      check("#282 star apple exact nutrition and native mana",p.getFoodData().getFoodLevel()==6&&Math.abs(PlayerProgression.getMana(p)-Math.min(PlayerProgression.getMaxMana(p),before+12))<.01&&p.hasEffect(effect("mana_sickness")));
      reset();p.addEffect(new MobEffectInstance(MobEffects.POISON,120));new ItemStack(item("honey_venison")).finishUsingItem(l,p);
      check("#282 honey venison exact nutrition and detox",p.getFoodData().getFoodLevel()==10&&!p.hasEffect(MobEffects.POISON));
      reset();var stew=new ItemStack(item("hunter_stew")).finishUsingItem(l,p);
      check("#282 hunter stew high sat",p.getFoodData().getFoodLevel()==12&&Math.abs(p.getFoodData().getSaturationLevel()-12)<.01&&stew.is(Items.BOWL));
      reset();var jam=new ItemStack(item("glowberry_jam")).finishUsingItem(l,p);
      check("#282 jam exact duration, food and bottle",p.getFoodData().getFoodLevel()==6&&p.getEffect(MobEffects.NIGHT_VISION).getDuration()==600&&jam.is(Items.GLASS_BOTTLE));
      craftFull("honey_venison",new Item[]{item("cooked_venison"),item("cooked_venison"),Items.HONEY_BOTTLE},new int[]{1,1,2},item("honey_venison"),2,Items.GLASS_BOTTLE,true);
      craftFull("gel_pudding",new Item[]{Items.SLIME_BALL,Items.SUGAR,Items.SUGAR,Items.MILK_BUCKET,Items.BOWL,Items.BOWL},new int[]{1,1,1,1,1,1},item("gel_pudding"),2,Items.BUCKET,false);
      for(var base:List.of("spirit_sight","warmth","steadfast","hunter_sight","deep_dive","blood_fury"))convert(base,Items.REDSTONE,"long_"+base);
      for(var base:List.of("steadfast","deep_dive","blood_fury"))convert(base,Items.GLOWSTONE_DUST,"strong_"+base);
      for(var base:List.of("spirit_sight","warmth","hunter_sight","purity"))reject(base,Items.GLOWSTONE_DUST);
      reject("purity",Items.REDSTONE);convert("mana",Items.GLOWSTONE_DUST,"strong_mana");
      for(var base:List.of("mana_regeneration","mana_expansion")){convert(base,Items.REDSTONE,"long_"+base);convert(base,Items.GLOWSTONE_DUST,"strong_"+base);}
      for(var id:List.of("spirit_sight","long_spirit_sight","warmth","long_warmth","steadfast","long_steadfast","strong_steadfast","hunter_sight","long_hunter_sight","purity","deep_dive","long_deep_dive","strong_deep_dive","blood_fury","long_blood_fury","strong_blood_fury",
          "mana","strong_mana","mana_regeneration","long_mana_regeneration","strong_mana_regeneration","mana_expansion","long_mana_expansion","strong_mana_expansion")){
        var base=PotionUtils.setPotion(new ItemStack(Items.POTION),potion(id));var splash=BrewingRecipeRegistry.getOutput(base,new ItemStack(Items.GUNPOWDER));
        var linger=BrewingRecipeRegistry.getOutput(splash,new ItemStack(Items.DRAGON_BREATH));
        check("#287 actual splash "+id,splash.is(Items.SPLASH_POTION)&&PotionUtils.getPotion(splash)==potion(id));
        check("#287 vanilla lingering "+id,linger.is(Items.LINGERING_POTION)&&PotionUtils.getPotion(linger)==potion(id));
      }
      p.removeAllEffects();int base=PlayerProgression.getMaxMana(p);drink("strong_mana_expansion");check("#287 legacy strong expansion preserved",PlayerProgression.getMaxMana(p)==base+80&&p.getEffect(effect("mana_expansion")).getDuration()==1200);
      PlayerProgression.restoreMana(p,1000);PlayerProgression.tryConsumeMana(p,90);before=PlayerProgression.getMana(p);drink("strong_mana");
      check("#287 legacy strong mana actual restore80 + sickness",Math.abs(PlayerProgression.getMana(p)-before-80)<.01&&p.hasEffect(effect("mana_sickness")));
      System.out.println("EXACT_CRAFTS_PASS "+n);return 1;
    }catch(Throwable ex){ex.printStackTrace();System.out.println("EXACT_CRAFTS_FAIL "+n+" "+ex);return 0;}
    finally{if(p!=null)l.getServer().getPlayerList().remove(p);if(wire!=null)wire.finishAndReleaseAll();}
 }
}
