package dev.riftstrata.world.crafts;

import dev.riftstrata.progression.PlayerProgression;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** #282: regular vanilla food items, consumed through the normal eating path. */
public final class CraftFoods {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "riftstrata");
    private static final List<RegistryObject<Item>> ALL = new ArrayList<>();
    private enum Benefit { NONE, MANA, ANTIDOTE }
    private static final FoodProperties.Builder food(int nutrition, float saturation) {
        return new FoodProperties.Builder().nutrition(nutrition).saturationMod(saturation);
    }
    private static RegistryObject<Item> add(String name, FoodProperties.Builder food, Item returnItem, Benefit benefit, int limit) {
        RegistryObject<Item> entry = ITEMS.register(name, () -> new TrailFood(name, new Item.Properties().food(food.build()).stacksTo(limit), returnItem, benefit));
        ALL.add(entry); return entry;
    }
    private static RegistryObject<Item> plain(String id,int nutrition,float saturation) {
        return add(id,food(nutrition,saturation),null,Benefit.NONE,64);
    }
    public static final RegistryObject<Item>
        STAR_APPLE = add("star_apple",food(4,.5f),null,Benefit.MANA,64),
        GEL_PUDDING = add("gel_pudding",food(5,.45f).effect(()->new MobEffectInstance(MobEffects.JUMP,400),1),Items.BOWL,Benefit.NONE,16),
        HUNTER_STEW = add("hunter_stew",food(10,.9f),Items.BOWL,Benefit.NONE,16),
        ABYSS_FISH_SOUP = add("abyss_fish_soup",food(8,.65f).effect(()->new MobEffectInstance(MobEffects.WATER_BREATHING,900),1),Items.BOWL,Benefit.NONE,16),
        CRAB_CHOWDER = add("crab_chowder",food(9,.7f).effect(()->new MobEffectInstance(MobEffects.REGENERATION,100,1),1),Items.BOWL,Benefit.NONE,16),
        HONEY_VENISON = add("honey_venison",food(8,.8f),null,Benefit.ANTIDOTE,64),
        GLOWBERRY_JAM = add("glowberry_jam",food(4,.45f).effect(()->new MobEffectInstance(MobEffects.NIGHT_VISION,600),1),Items.GLASS_BOTTLE,Benefit.NONE,16),
        EEL_SUSHI = add("eel_sushi",food(3,.55f).fast(),null,Benefit.NONE,64),
        COOKED_VENISON = plain("cooked_venison",8,.8f),
        COOKED_SHARK = plain("cooked_shark",7,.65f),
        COOKED_EEL = plain("cooked_eel",6,.6f),
        COOKED_CRAB = plain("cooked_crab",6,.6f),
        SMOKED_RABBIT = add("smoked_rabbit",food(6,.7f).fast(),null,Benefit.NONE,64),
        SMOKED_COD = add("smoked_cod",food(5,.7f).fast(),null,Benefit.NONE,64),
        SMOKED_SALMON = add("smoked_salmon",food(6,.7f).fast(),null,Benefit.NONE,64),
        DRIED_MUTTON = plain("dried_mutton",6,.85f),
        BAKED_APPLE = plain("baked_apple",5,.5f),
        BAKED_SWEET_BERRIES = plain("baked_sweet_berries",3,.35f),
        BAKED_GLOW_BERRIES = add("baked_glow_berries",food(3,.35f).effect(()->new MobEffectInstance(MobEffects.NIGHT_VISION,200),1),null,Benefit.NONE,64),
        BAKED_CARROT = plain("baked_carrot",4,.6f);

    public static void register(IEventBus bus) { ITEMS.register(bus); }
    public static void accept(Consumer<ItemStack> accept) { for (var item : ALL) accept.accept(new ItemStack(item.get())); }
    private static final class TrailFood extends Item {
        private final String id;
        private final Item returnItem;
        private final Benefit benefit;
        TrailFood(String id,Properties p,Item returnItem,Benefit benefit) { super(p); this.id=id; this.returnItem=returnItem; this.benefit=benefit; }
        @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity eater) {
            boolean creative=eater instanceof Player p && p.getAbilities().instabuild;
            // Vanilla eating awards nutrition, allowed duration and standard MobEffectInstances.
            ItemStack remaining=super.finishUsingItem(stack,level,eater);
            if (level.isClientSide) return remaining;
            if (benefit==Benefit.MANA && eater instanceof ServerPlayer player) {
                var sickness=ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation("riftstrata","mana_sickness"));
                if (sickness!=null && !player.hasEffect(sickness)) {
                    PlayerProgression.restoreMana(player,12);
                    player.addEffect(new MobEffectInstance(sickness,100));
                }
            } else if (benefit==Benefit.ANTIDOTE) eater.removeEffect(MobEffects.POISON);
            if (returnItem==null || creative) return remaining;
            ItemStack container=new ItemStack(returnItem);
            if (remaining.isEmpty()) return container;
            if (eater instanceof Player player) {
                if (!player.getInventory().add(container)) player.drop(container,false);
            } else eater.spawnAtLocation(container);
            return remaining;
        }
        @Override public void appendHoverText(ItemStack stack, Level level,List<Component> text,TooltipFlag flag) {
            text.add(Component.translatable("riftstrata.crafts.food."+id).withStyle(ChatFormatting.GRAY));
        }
    }
    private CraftFoods(){}
}
