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
    private static final java.util.Map<Player,Integer> LAST_DENIAL=new java.util.WeakHashMap<>();
    public static boolean mayPickup(ItemStack out,Player player){
        if(!(player.level() instanceof ServerLevel level)||currentlySaleable(level,out))return true;
        // Explicit native trade action only, never the background row probe.
        // This queues the existing bounded survey and takes neither payment.
        if(player instanceof net.minecraft.server.level.ServerPlayer buyer&&!(buyer instanceof net.minecraftforge.common.util.FakePlayer)
                &&buyer.containerMenu instanceof MerchantMenu menu&&menu.getSlot(2).getItem()==out){
            Integer last=LAST_DENIAL.get(buyer);
            if(last==null||buyer.tickCount<last||buyer.tickCount-last>=100){
                LAST_DENIAL.put(buyer,buyer.tickCount);
                var target=VillageWayfinding.mapTarget(out);
                var route=VillageWayfinding.routeFor(target);
                if(route!=null){
                    var origin=buyer.blockPosition();
                    var search=Wayfinding.requestMerchant(level,origin,target);
                    // Shared rows are only repaired with empty payment slots. Explain that concrete next action
                    // only when the same service genuinely has a current destination; otherwise offer the local trail.
                    var available=VillageWayfinding.merchantChart(level,origin,target);
                    var message=available.isPresent()?net.minecraft.network.chat.Component.translatable("riftstrata.wayfinding.field.trade_refresh"):
                            net.minecraft.network.chat.Component.translatable("riftstrata.wayfinding.field.no_charge",
                                VillageWayfinding.fieldStatus(route,search,net.minecraft.network.chat.Component.translatable("riftstrata.wayfinding.sign."+route.clue())));
                    buyer.displayClientMessage(message,true);
                }
            }
        }
        return false;
    }
    public static boolean currentlySaleable(ServerLevel level,ItemStack out){
        var proof=out.getTagElement(VillageWayfinding.MAP_TAG);
        if(proof==null)return true;
        var target=VillageWayfinding.mapTarget(out);
        if(target==null||VillageWayfinding.routeFor(target)==null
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
