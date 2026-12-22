package dev.riftstrata.crafts.smithing;

import java.util.Map;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.GrindstoneEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

public final class SmithWorkstations {
    private record Repair(String addition,int percent,int levels){}
    private static final Map<String,Repair> REPAIRS=Map.of(
        "riftstrata:rimeblade",new Repair("minecraft:blue_ice",20,2),
        "riftstrata:prism_lance",new Repair("minecraft:redstone_block",20,3),
        "riftstrata:amethyst_staff",new Repair("minecraft:amethyst_shard",25,1),
        "riftstrata:starlight_staff",new Repair("riftstrata:fallen_star",30,2),
        "riftstrata:nightwatch_crossbow",new Repair("minecraft:iron_ingot",20,1),
        "riftstrata:pale_hunter_bow",new Repair("minecraft:phantom_membrane",25,2));
    private SmithWorkstations(){}

    static Repair repair(ItemStack left,ItemStack right){
        if(left.isEmpty()||right.isEmpty())return null;
        var key=ForgeRegistries.ITEMS.getKey(left.getItem());
        var found=key==null?null:REPAIRS.get(key.toString());
        return found!=null&&CraftSmithing.id(right,found.addition)?found:null;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void anvil(AnvilUpdateEvent event){
        if(!event.getOutput().isEmpty())return;
        var left=event.getLeft();
        var rule=repair(left,event.getRight());
        if(rule==null||!left.isDamageableItem()||!left.isDamaged())return;
        var repaired=left.copyWithCount(1);
        int restored=Math.max(1,left.getMaxDamage()*rule.percent/100);
        repaired.setDamageValue(Math.max(0,left.getDamageValue()-restored));
        event.setOutput(repaired);
        event.setCost(rule.levels);
        event.setMaterialCost(1);
    }
    private static boolean reagent(ItemStack stack){
        return stack.is(Items.BLUE_ICE)||stack.is(Items.AMETHYST_SHARD)||stack.is(Items.PRISMARINE_CRYSTALS)
            ||CraftSmithing.id(stack,"riftstrata:holy_salt_bottle");
    }
    private static boolean removes(ItemStack top,ItemStack bottom){
        var mark=CraftSmithing.mark(top);
        return mark!=null&&top.getCount()==1&&bottom.getCount()==1&&mark.requires(bottom);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void grindPreview(GrindstoneEvent.OnPlaceItem event){
        if(removes(event.getTopItem(),event.getBottomItem())){
            event.setOutput(CraftSmithing.strip(event.getTopItem()));
            event.setXp(0);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void grindTake(GrindstoneEvent.OnTakeItem event){
        if(!removes(event.getTopItem(),event.getBottomItem()))return;
        event.setNewTopItem(ItemStack.EMPTY);
        event.setNewBottomItem(CraftSmithing.id(event.getBottomItem(),"riftstrata:holy_salt_bottle")
                ?new ItemStack(Items.GLASS_BOTTLE):ItemStack.EMPTY);
        event.setXp(0);
    }

    @SubscribeEvent public static void opened(PlayerContainerEvent.Open event){
        var menu=event.getContainer();
        extendGrindstone(menu);
        if(menu instanceof SmithingMenu && !(menu.slots.get(3) instanceof BottleResultSlot))
            menu.slots.set(3,new BottleResultSlot(menu,menu.slots.get(3)));
    }
    /**
     * Native smithing shrinks recipe ingredients without their crafting remainders.
     * Wrap only the native result take so a real #82 pick-up (including shift-click)
     * returns the empty bottle exactly once, without changing other recipes.
     */
    private static final class BottleResultSlot extends Slot {
        private final AbstractContainerMenu menu;
        private final Slot vanilla;
        BottleResultSlot(AbstractContainerMenu menu,Slot original){
            super(original.container,original.getSlotIndex(),original.x,original.y);
            this.menu=menu;vanilla=original;index=original.index;
        }
        @Override public boolean mayPlace(ItemStack item){return vanilla.mayPlace(item);}
        @Override public boolean mayPickup(Player player){return vanilla.mayPickup(player);}
        @Override public void onQuickCraft(ItemStack current,ItemStack prior){vanilla.onQuickCraft(current,prior);}
        @Override public void onTake(Player player,ItemStack taken){
            var input=menu.slots.get(2);
            var addition=input.getItem();
            int before=addition.getCount();
            boolean returns=!player.level().isClientSide
                    &&container instanceof ResultContainer result
                    &&result.getRecipeUsed() instanceof ImbueRecipe recipe
                    &&recipe.mark()==CraftSmithing.Mark.CORROSION_BLADE
                    &&recipe.matches(menu.slots.get(0).container,player.level())
                    &&CraftSmithing.id(addition,"riftstrata:corrosion_bottle");
            vanilla.onTake(player,taken);
            if(returns&&input.getItem().getCount()==before-1
                    && !player.getInventory().add(new ItemStack(Items.GLASS_BOTTLE)))
                player.drop(new ItemStack(Items.GLASS_BOTTLE),false);
        }
    }
    static void extendGrindstone(AbstractContainerMenu menu){
        if(!(menu instanceof GrindstoneMenu)||menu.slots.get(1) instanceof SolventSlot)return;
        Slot original=menu.slots.get(1);
        menu.slots.set(1,new SolventSlot(menu,original));
    }
    private static final class SolventSlot extends Slot {
        private final Slot vanilla;
        private final AbstractContainerMenu menu;
        SolventSlot(AbstractContainerMenu menu,Slot original){
            super(original.container,original.getSlotIndex(),original.x,original.y);
            this.menu=menu;vanilla=original;index=original.index;
        }
        @Override public boolean mayPlace(ItemStack stack){
            if(vanilla.mayPlace(stack))return true;
            if(!reagent(stack))return false;
            var top=menu.slots.get(0).getItem();
            var mark=CraftSmithing.mark(top);
            return top.isEmpty()||(mark!=null&&mark.requires(stack));
        }
        @Override public int getMaxStackSize(ItemStack stack){return reagent(stack)?1:vanilla.getMaxStackSize(stack);}
        @Override public int getMaxStackSize(){return vanilla.getMaxStackSize();}
    }
}
