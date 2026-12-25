package dev.riftstrata.world.wayfinding;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;

/** Runs before vanilla moves a result or takes either payment. Vanilla owns all transfers. */
public final class WayfindingMerchantCheckout {
    private WayfindingMerchantCheckout(){}
    public static boolean mayPickup(ItemStack out,Player player){
        return !(player.level() instanceof ServerLevel level)||currentlySaleable(level,out);
    }
    public static boolean currentlySaleable(ServerLevel level,ItemStack out){
        var proof=out.getTagElement(VillageWayfinding.MAP_TAG);
        if(proof==null)return true;
        var target=VillageWayfinding.mapTarget(out);
        if(target==null||VillageWayfinding.routes().stream().noneMatch(r->r.target().equals(target))
                ||!proof.contains("anchor",Tag.TAG_LONG)||!level.dimension().location().toString().equals(proof.getString("dimension"))
                ||MapItem.getMapId(out)==null||MapItem.getSavedData(out,level)==null)return false;
        var at=BlockPos.of(proof.getLong("anchor"));
        if(level.isOutsideBuildHeight(at)||!level.getWorldBorder().isWithinBounds(at))return false;
        if(VillageWayfinding.isSurvey(out))return !VillageWayfinding.isOfferUnusableForSale(level,out);
        return !proof.contains("kind")&&Wayfinding.saleEntrance(level,target,at);
    }
    public static boolean allowQuickMove(MerchantMenu menu,Player player,int index){
        return index!=2||mayPickup(menu.getSlot(2).getItem(),player);
    }
}
