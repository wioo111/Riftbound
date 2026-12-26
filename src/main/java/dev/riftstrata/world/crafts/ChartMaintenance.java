package dev.riftstrata.world.crafts;

import dev.riftstrata.world.wayfinding.VillageWayfinding;
import dev.riftstrata.world.wayfinding.Wayfinding;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.Level;

/** Narrow server-side extension of vanilla cartography. Vanilla owns the input slots and consumption. */
public final class ChartMaintenance {
    private static final String PENDING = "RiftstrataRechartPending";
    // Existing paid relinks only; bounded, no rechart-map mutation or new survey.
    private static final int MAX_EXISTING_RECHART_LINKS = 16;
    private static final String SETTLED_ID = "settledId";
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
                var chain=settled.isEmpty()?null:resolvedExisting(server,target,id,previous,state,old,settled);
                var replacement=settled.isEmpty()
                        ? Wayfinding.otherEntrance(server,origin,target,previous,0).map(Wayfinding.Result::position).orElse(null)
                        : chain==null?null:chain.position();
                if (replacement!=null) {
                    output=old.copyWithCount(1);
                    var pending=output.getOrCreateTagElement(PENDING);
                    pending.putLong("new",replacement.asLong());
                    pending.putLong("origin",origin.asLong());
                    if(chain!=null)pending.putInt(SETTLED_ID,chain.id());
                    else pending.remove(SETTLED_ID);
                } else if (settled.isEmpty()) Wayfinding.requestMerchant(server,origin,target);
            }
        }
        if (!ItemStack.matches(menu.getSlot(2).getItem(),output)) {
            menu.getSlot(2).set(output);
            menu.broadcastChanges();
        }
        return true;
    }

    private record Existing(int id, BlockPos position, ItemStack item) {}

    /** Follow an already stored A->B->C relink only when B's own anchor was
     * positively demolished. An unknown/temporarily blocked doorway is not
     * authority to skip B. Never register a new link for an old copy here. */
    private static Existing resolvedExisting(ServerLevel level,ResourceLocation target,int oldId,BlockPos old,
            MapItemSavedData original,ItemStack originalMap,ItemStack map) {
        var originalProof=originalMap.getTagElement(VillageWayfinding.MAP_TAG);
        if(originalProof==null||originalProof.contains("kind")||oldId<0||original.locked||!level.dimension().equals(original.dimension)
                ||level.isOutsideBuildHeight(old)||!level.getWorldBorder().isWithinBounds(old))return null;
        var seenIds=new HashSet<Integer>();seenIds.add(oldId);
        var seenAnchors=new HashSet<Long>();seenAnchors.add(old.asLong());
        for(int step=0;step<MAX_EXISTING_RECHART_LINKS;step++){
            if(map.isEmpty()||!map.is(Items.FILLED_MAP)||!target.equals(VillageWayfinding.mapTarget(map)))return null;
            var proof=map.getTagElement(VillageWayfinding.MAP_TAG);
            // A pending menu preview is never a stored, already paid map.
            if(map.getTag()==null||map.getTag().contains(PENDING))return null;
            var id=MapItem.getMapId(map);
            var state=MapItem.getSavedData(map,level);
            if(proof==null||proof.contains("kind")||!proof.contains("anchor",Tag.TAG_LONG)
                    ||!level.dimension().location().toString().equals(proof.getString("dimension"))
                    ||id==null||id<0||!seenIds.add(id)||state==null||state.locked
                    ||!level.dimension().equals(state.dimension))return null;
            var position=BlockPos.of(proof.getLong("anchor"));
            if(!seenAnchors.add(position.asLong())||level.isOutsideBuildHeight(position)
                    ||!level.getWorldBorder().isWithinBounds(position))return null;
            if(Wayfinding.saleEntrance(level,target,position))return new Existing(id,position,map);
            if(!Wayfinding.isDemolished(level,target,position)||step+1>=MAX_EXISTING_RECHART_LINKS)return null;
            map=Wayfinding.rechartedMap(level,id);
        }
        return null;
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
        if (!map.isEmpty()) {
            if(!pending.contains(SETTLED_ID,Tag.TAG_INT))return null;
            var chain=resolvedExisting(level,target,id,old,state,out,map);
            return chain!=null&&chain.id()==pending.getInt(SETTLED_ID)&&expected.equals(chain.position())
                    ?new Take(id,chain.item(),target,null):null;
        }
        if (pending.contains(SETTLED_ID)||!Wayfinding.canRememberRechart(level)) return null;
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
