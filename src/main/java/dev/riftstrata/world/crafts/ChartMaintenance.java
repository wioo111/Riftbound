package dev.riftstrata.world.crafts;

import dev.riftstrata.world.wayfinding.VillageWayfinding;
import dev.riftstrata.world.wayfinding.Wayfinding;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;

/** Narrow server-side extension of vanilla cartography. Vanilla owns the input slots and consumption. */
public final class ChartMaintenance {
    private static final String PENDING = "RiftstrataRechartPending";
    private ChartMaintenance() {}

    public static boolean compass(ItemStack stack) {
        return stack.is(Items.COMPASS) && (stack.getTag()==null
                || (!stack.getTag().contains("LodestonePos") && !stack.getTag().contains("LodestoneDimension")));
    }

    public static boolean preview(CartographyTableMenu menu, ItemStack old, ItemStack input, Level level, BlockPos origin) {
        if (!compass(input) || !(level instanceof ServerLevel server)) return false;
        ItemStack output=ItemStack.EMPTY;
        var target=VillageWayfinding.mapTarget(old);
        var state=target==null ? null : MapItem.getSavedData(old,level);
        var id=MapItem.getMapId(old);
        if (state!=null && !state.locked && id!=null && old.getTagElement(VillageWayfinding.MAP_TAG)!=null && demolished(server,old,target)) {
            var proof=old.getTagElement(VillageWayfinding.MAP_TAG);
            BlockPos previous=BlockPos.of(proof.getLong("anchor"));
            var settled=Wayfinding.rechartedMap(server,id);
            if (!settled.isEmpty() || Wayfinding.canRememberRechart(server)) {
                var replacement=settled.isEmpty()
                        ? Wayfinding.otherEntrance(server,origin,target,previous,0).map(Wayfinding.Result::position).orElse(null)
                        : validSettled(server,settled,target,previous);
                if (replacement!=null) {
                    output=old.copyWithCount(1);
                    var pending=output.getOrCreateTagElement(PENDING);
                    pending.putLong("new",replacement.asLong());
                    pending.putLong("origin",origin.asLong());
                } else if (settled.isEmpty()) Wayfinding.requestMerchant(server,origin,target);
            }
        }
        if (!ItemStack.matches(menu.getSlot(2).getItem(),output)) {
            menu.getSlot(2).set(output);
            menu.broadcastChanges();
        }
        return true;
    }

    private static BlockPos validSettled(ServerLevel level,ItemStack map,ResourceLocation target,BlockPos old) {
        var proof=map.getTagElement(VillageWayfinding.MAP_TAG);
        if (VillageWayfinding.isSurvey(map) || !target.equals(VillageWayfinding.mapTarget(map)) || proof==null
                || !level.dimension().location().toString().equals(proof.getString("dimension"))
                || !proof.contains("anchor",Tag.TAG_LONG)) return null;
        var position=BlockPos.of(proof.getLong("anchor"));
        return !position.equals(old) && Wayfinding.saleEntrance(level,target,position) ? position : null;
    }

    private static boolean demolished(ServerLevel level,ItemStack old,ResourceLocation target) {
        if(VillageWayfinding.isSurvey(old))return false;
        var proof=old.getTagElement(VillageWayfinding.MAP_TAG);
        return proof!=null && proof.contains("anchor",Tag.TAG_LONG)
                && level.dimension().location().toString().equals(proof.getString("dimension"))
                && Wayfinding.isDemolished(level,target,BlockPos.of(proof.getLong("anchor")));
    }

    private record Take(int id, ItemStack existing, ResourceLocation target, Wayfinding.Result proof) {}
    private static Take verify(ItemStack out, ServerLevel level) {
        var pending=out.getTagElement(PENDING);
        var target=VillageWayfinding.mapTarget(out);
        var id=MapItem.getMapId(out);
        var state=MapItem.getSavedData(out,level);
        if (pending==null || target==null || id==null || state==null || state.locked
                || !pending.contains("new",Tag.TAG_LONG) || !pending.contains("origin",Tag.TAG_LONG)
                || !demolished(level,out,target)) return null;
        var proof=out.getTagElement(VillageWayfinding.MAP_TAG);
        var old=BlockPos.of(proof.getLong("anchor"));
        var expected=BlockPos.of(pending.getLong("new"));
        var map=Wayfinding.rechartedMap(level,id);
        if (!map.isEmpty()) return expected.equals(validSettled(level,map,target,old)) ? new Take(id,map,target,null) : null;
        if (!Wayfinding.canRememberRechart(level)) return null;
        var result=Wayfinding.otherEntrance(level,BlockPos.of(pending.getLong("origin")),target,old,0)
                .filter(r -> expected.equals(r.position())).orElse(null);
        return result==null ? null : new Take(id,ItemStack.EMPTY,target,result);
    }

    public static boolean mayPickup(ItemStack out, Player player) {
        return out.getTagElement(PENDING)==null || !(player.level() instanceof ServerLevel level) || verify(out,level)!=null;
    }

    public static boolean allowQuickMove(CartographyTableMenu menu, Player player, int index) {
        if (index!=2 || !(player.level() instanceof ServerLevel level)) return true;
        var out=menu.getSlot(2).getItem();
        return out.getTagElement(PENDING)==null || (player.getInventory().getFreeSlot()>=0 && verify(out,level)!=null);
    }

    public static void crafted(ItemStack out, Level level) {
        if (!(level instanceof ServerLevel server) || out.getTagElement(PENDING)==null) return;
        var choice=verify(out,server);
        if (choice==null) return;
        var item=choice.existing();
        if (item.isEmpty()) {
            item=VillageWayfinding.issueObserved(server,choice.target(),choice.proof()).orElse(null);
            if (item==null) return;
            Wayfinding.rememberRechart(server,choice.id(),item);
        }
        out.setTag(item.getTag().copy());
    }
}
