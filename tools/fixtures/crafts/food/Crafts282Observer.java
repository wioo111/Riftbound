package privateqa.crafts282;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.progression.PlayerProgression;

@Mod("crafts282qa") public final class Crafts282Observer {
  int passed;
  public Crafts282Observer(){MinecraftForge.EVENT_BUS.addListener(this::commands);}
  void check(boolean ok,String label){if(!ok)throw new AssertionError(label);System.out.println("CRAFTS282_ASSERT "+(++passed)+" "+label);}
  Item id(String n){return Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata",n)));}
  void commands(RegisterCommandsEvent e){if(Boolean.getBoolean("riftstrata.qa282"))
    e.getDispatcher().register(Commands.literal("crafts282qa").requires(c->c.hasPermission(4)).executes(c->run(c.getSource().getLevel())));}
  @SuppressWarnings({"unchecked","rawtypes"})
  int run(ServerLevel level){
    if(!level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().toString().contains("Synthetic"))throw new IllegalStateException("private test world only");
    ServerPlayer p=null;EmbeddedChannel wire=null;passed=0;
    try{
      var server=level.getServer();p=new ServerPlayer(server,level,new GameProfile(UUID.randomUUID(),"Crafts282QA"));
      var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
      server.getPlayerList().placeNewPlayer(conn,p);p.setGameMode(GameType.SURVIVAL);
      var spawn=level.getSharedSpawnPos();p.moveTo(spawn.getX()+.5,220,spawn.getZ()+.5,0,0);p.setNoGravity(true);
      var types=List.of(RecipeType.CRAFTING,RecipeType.SMELTING,RecipeType.SMOKING,RecipeType.CAMPFIRE_COOKING);
      int count=0;var outputs=new HashSet<Item>();
      for(var type:types)for(var value:level.getRecipeManager().getAllRecipesFor((RecipeType)type)){
        var recipe=(net.minecraft.world.item.crafting.Recipe)value;
        var recipeId=recipe.getId();
        if(!recipeId.getNamespace().equals("riftstrata")||!recipeId.getPath().startsWith("crafts/food/"))continue;
        var ingredients=recipe.getIngredients();
        net.minecraft.world.Container grid;
        if(type==RecipeType.CRAFTING){
          var menu=new AbstractContainerMenu(null,-1){
            public ItemStack quickMoveStack(Player player,int n){return ItemStack.EMPTY;}
            public boolean stillValid(Player player){return true;}
          };
          grid=new TransientCraftingContainer(menu,3,3);
        }else grid=new SimpleContainer(1);
        for(int i=0;i<ingredients.size();i++){var possibilities=((net.minecraft.world.item.crafting.Ingredient)ingredients.get(i)).getItems();if(possibilities.length==0)throw new AssertionError("no ingredient "+recipeId);grid.setItem(i,possibilities[0].copyWithCount(1));}
        check(((net.minecraft.world.item.crafting.Recipe)recipe).matches(grid,level),"native match "+recipeId);
        var out=((net.minecraft.world.item.crafting.Recipe)recipe).assemble(grid,level.registryAccess());
        var expected=recipe.getResultItem(level.registryAccess());
        check(!out.isEmpty()&&ItemStack.matches(out,expected),"native output "+recipeId+" "+out);
        outputs.add(out.getItem());count++;
        if(recipeId.getPath().endsWith("gel_pudding")||recipeId.getPath().endsWith("crab_chowder")||recipeId.getPath().endsWith("honey_venison")){
          Item remainder=recipeId.getPath().endsWith("honey_venison")?Items.GLASS_BOTTLE:Items.BUCKET;
          var returned=((net.minecraft.world.item.crafting.Recipe)recipe).getRemainingItems(grid);
          check(((java.util.List<ItemStack>)returned).stream().filter(i->i.is(remainder)).mapToInt(ItemStack::getCount).sum()==1,"one native crafting remainder "+recipeId);
        }
      }
      check(count==28&&outputs.size()==20,"exact #282 recipes 28 distinct foods20");
      p.getFoodData().setFoodLevel(5);var stew=new ItemStack(id("hunter_stew"));
      var remainder=stew.finishUsingItem(level,p);
      check(remainder.is(Items.BOWL)&&remainder.getCount()==1&&p.getFoodData().getFoodLevel()==15,"actual one stew nutrition and single bowl");
      p.getFoodData().setFoodLevel(5);var jam=new ItemStack(id("glowberry_jam"));
      var bottle=jam.finishUsingItem(level,p);
      check(bottle.is(Items.GLASS_BOTTLE)&&p.hasEffect(MobEffects.NIGHT_VISION)&&p.getFoodData().getFoodLevel()==9,"actual jam potion and single bottle");
      p.addEffect(new MobEffectInstance(MobEffects.POISON,90));
      new ItemStack(id("honey_venison")).finishUsingItem(level,p);
      check(!p.hasEffect(MobEffects.POISON),"actual honey removes poison");
      var sickness=ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation("riftstrata","mana_sickness"));
      if(sickness==null)throw new AssertionError("mana sickness registration");
      p.removeEffect(sickness);float max=PlayerProgression.getMaxMana(p);
      PlayerProgression.tryConsumeMana(p,Math.min(12,(int)PlayerProgression.getMana(p)));
      float before=PlayerProgression.getMana(p);p.getFoodData().setFoodLevel(4);
      new ItemStack(id("star_apple")).finishUsingItem(level,p);
      check(Math.abs(PlayerProgression.getMana(p)-Math.min(max,before+12))<.01&&p.hasEffect(sickness),"actual apple mana restoration and sickness");
      before=PlayerProgression.getMana(p);new ItemStack(id("star_apple")).finishUsingItem(level,p);
      check(Math.abs(PlayerProgression.getMana(p)-before)<.01,"sickness prevents repeat mana gain");
      check(id("eel_sushi").getUseDuration(new ItemStack(id("eel_sushi")))==16,"fast sushi duration");
      System.out.println("CRAFTS282_NATIVE_PASS "+passed);
      return 1;
    }catch(Throwable e){e.printStackTrace();System.out.println("CRAFTS282_NATIVE_FAIL "+passed+" "+e);return 0;}
    finally{if(p!=null)level.getServer().getPlayerList().remove(p);if(wire!=null)wire.finishAndReleaseAll();}
  }
}
