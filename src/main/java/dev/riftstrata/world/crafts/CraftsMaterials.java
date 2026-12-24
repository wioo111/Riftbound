package dev.riftstrata.world.crafts;

import dev.riftstrata.HintedItem;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.abyss.AbyssEcology;
import dev.riftstrata.world.ancient.AncientMobContent;
import dev.riftstrata.world.riftlife.RiftLife;
import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** #281 owns only these seven items. Cooked foods and actual recipes belong to #282. */
public final class CraftsMaterials {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Riftstrata.ID);
    private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT=
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,Riftstrata.ID);
    static { LOOT.register("crafts_cache_roll",()->CraftsCacheLoot.CODEC); }
    public static final RegistryObject<Item> RAW_VENISON=food("raw_venison",3);
    public static final RegistryObject<Item> RAW_SHARK=food("raw_shark",2);
    public static final RegistryObject<Item> RAW_EEL=food("raw_eel",2);
    public static final RegistryObject<Item> RAW_CRAB=food("raw_crab",2);
    public static final RegistryObject<Item> ROCK_SHELL_FRAGMENT=material("rock_shell_fragment");
    public static final RegistryObject<Item> RUSTED_IRON_PARTS=material("rusted_iron_parts");
    public static final RegistryObject<Item> SCRAP_COPPER_PARTS=material("scrap_copper_parts");

    private CraftsMaterials() {}
    private static RegistryObject<Item> food(String id,int nutrition){
        return ITEMS.register(id,()->new HintedItem(new Item.Properties().food(
                new FoodProperties.Builder().nutrition(nutrition).saturationMod(.25f).meat().build())));
    }
    private static RegistryObject<Item> material(String id){
        return ITEMS.register(id,()->new HintedItem(new Item.Properties()));
    }
    public static void register(IEventBus bus){
        ITEMS.register(bus);LOOT.register(bus);BlastYieldRecipe.register(bus);
        bus.addListener(CraftsMaterials::creative);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL,CraftsMaterials::drops);
        BlastSalvage.register();
    }
    private static void creative(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.FOOD_AND_DRINKS)
            for(var item:List.of(RAW_VENISON,RAW_SHARK,RAW_EEL,RAW_CRAB))e.accept(item.get());
        if(e.getTabKey()==CreativeModeTabs.INGREDIENTS)
            for(var item:List.of(ROCK_SHELL_FRAGMENT,RUSTED_IRON_PARTS,SCRAP_COPPER_PARTS))e.accept(item.get());
    }
    static void drops(LivingDropsEvent e){
        var victim=e.getEntity();
        if(!(victim.level() instanceof ServerLevel level)||!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))return;
        boolean direct=e.getSource().getEntity() instanceof Player;
        // Vanilla ON_FIRE has no causing entity. Retain actual recent player
        // credit and a player as last attacker, not the tame-owner fallback.
        boolean delayedPlayerBurn=e.getSource().getEntity()==null && e.isRecentlyHit()
                && victim.getLastHurtByMob() instanceof Player && e.getSource().is(DamageTypes.ON_FIRE);
        if(!direct&&!delayedPlayerBurn)return;
        var t=victim.getType();
        RegistryObject<Item> id;
        int max;
        boolean food;
        if(t==RiftLife.STAR_DEER.get()){id=RAW_VENISON;max=2;food=true;}
        else if(t==AbyssEcology.ABYSS_STALKER.get()){id=RAW_SHARK;max=3;food=true;}
        else if(t==RiftLife.VOID_EEL.get()){id=RAW_EEL;max=2;food=true;}
        else if(t==AbyssEcology.WRECK_HERMIT.get()){id=RAW_CRAB;max=2;food=true;}
        else if(t==RiftLife.ROCK_SHELL.get()){id=ROCK_SHELL_FRAGMENT;max=3;food=false;}
        else if(t==AncientMobContent.RUIN_SCAVENGER.get()){id=RUSTED_IRON_PARTS;max=2;food=false;}
        else if(t==AncientMobContent.COPPER_SENTINEL.get()){
            if(!direct)return; // Preserve the original non-food drop and RNG semantics.
            boolean iron=victim.getRandom().nextBoolean();
            id=iron?RUSTED_IRON_PARTS:SCRAP_COPPER_PARTS;max=iron?2:3;food=false;
        }else return;
        if(!direct&&!food)return;
        int looting=Math.min(3,Math.max(0,e.getLootingLevel()));
        // Looting tilts the roll inside the reviewed per-mob bounds; one new drop per death.
        int count=1+Math.min(max-1,(victim.getRandom().nextInt(max)+victim.getRandom().nextInt(looting+1)));
        var stack=new ItemStack(id.get(),count);
        if(food&&(victim.isOnFire()||delayedPlayerBurn))stack=cooked(level,stack);
        for(var old:e.getDrops())if(old.getItem().is(id.get())||old.getItem().is(stack.getItem())
                ||(t==AncientMobContent.COPPER_SENTINEL.get()
                    && (old.getItem().is(RUSTED_IRON_PARTS.get())||old.getItem().is(SCRAP_COPPER_PARTS.get()))))return;
        var drop=new ItemEntity(level,victim.getX(),victim.getY(),victim.getZ(),stack);
        drop.setDefaultPickUpDelay();
        e.getDrops().add(drop);
    }
    private static ItemStack cooked(ServerLevel level,ItemStack raw){
        var slot=new SimpleContainer(raw.copyWithCount(1));
        var recipe=level.getRecipeManager().getRecipeFor(RecipeType.SMELTING,slot,level).orElse(null);
        if(recipe==null)return raw;
        var cooked=recipe.assemble(slot,level.registryAccess());
        if(cooked.isEmpty() || cooked.getCount()!=1 || cooked.getMaxStackSize()<raw.getCount())return raw;
        return cooked.copyWithCount(raw.getCount());
    }
}
