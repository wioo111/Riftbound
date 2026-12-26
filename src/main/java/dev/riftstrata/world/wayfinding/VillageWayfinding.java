package dev.riftstrata.world.wayfinding;

import dev.riftstrata.Riftstrata;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Ordinary vanilla maps and village clues; consumes cached N1 locations without synchronously discovering terrain. */
public final class VillageWayfinding {
    public static final String MAP_TAG = "RiftstrataWayfinding";
    public static final String RESERVED_SIGN = "[riftstrata:wayfinding]";
    public static final ResourceLocation CORRUPTION = id("corruption_ravine");
    private static final Map<ResourceLocation, Route> ROUTES = new LinkedHashMap<>();
    static {
        route("lost_village", 5, 2, "ruined_road");
        route("wild_badlands_settlement", 8, 2, "badlands_cliff");
        route("expansion_mine", 8, 2, "abandoned_rails");
        route("crystal_cavern", 10, 3, "crystal_growth");
        route("corruption_ravine", 12, 1, "purple_outcrop");
        route("crimson_nest", 12, 2, "living_stone");
        route("ancient_waystation", 15, 3, "copper_rails");
        route("deep_sea_trench", 15, 3, "blue_buoy");
        route("far_rift_ring", 20, 4, "broken_ring");
        route("ice_temple", 12, 3, "ice_spires");
    }

    public record Route(ResourceLocation target, int emeralds, int level, String clue) {
        public String nameKey() { return "riftstrata.wayfinding.map." + target.getPath(); }
        public String shortKey() { return "riftstrata.wayfinding.short." + target.getPath(); }
    }
    public record Chart(Route route, BlockPos anchor) {}
    public record MerchantChart(Route route,BlockPos anchor,@javax.annotation.Nullable Long surveyRoot) {}

    private VillageWayfinding() {}
    private static ResourceLocation id(String value) { return new ResourceLocation(Riftstrata.ID, value); }
    private static void route(String key, int emeralds, int level, String clue) {
        var id = id(key);
        ROUTES.put(id, new Route(id, emeralds, level, clue));
    }

    public static List<Route> routes() { return List.copyOf(ROUTES.values()); }
    static @javax.annotation.Nullable Route routeFor(ResourceLocation target){return ROUTES.get(target);}

    /** Pure server-thread cache read. AREA is deliberately never promoted to a saleable entrance. */
    public static Optional<Chart> chart(ServerLevel level, BlockPos origin, ResourceLocation target) {
        Route route = ROUTES.get(target);
        if (route == null) return Optional.empty();
        var match = Wayfinding.resolve(level, origin, target);
        if (match.status() != Wayfinding.Status.ENTRANCE || !level.dimension().equals(match.dimension())
            || match.position() == null || !level.getWorldBorder().isWithinBounds(match.position())
            || level.isOutsideBuildHeight(match.position())) return Optional.empty();
        if(!Wayfinding.saleEntrance(level,target,match.position()))return Wayfinding.nextKnownEntrance(level,origin,target,match.position())
                .map(r->new Chart(route,r.position().immutable()));
        return Optional.of(new Chart(route, match.position().immutable()));
    }

    /** A vanilla explorer chart can identify an authentic planned or stored structure root.
     * This does not claim that its ground-level entrance has already been witnessed. */
    public static Optional<MerchantChart> merchantChart(ServerLevel level, BlockPos origin, ResourceLocation target) {
        var real=chart(level,origin,target);
        if(real.isPresent()){var c=real.get();return Optional.of(new MerchantChart(c.route(),c.anchor(),null));}
        if(!WayfindingTargets.isSurveyTarget(target))return Optional.empty();
        var r=Wayfinding.cachedSaleArea(level,origin,target);
        if(r==null||!Wayfinding.saleAnchor(level,target,r.surveyRoot(),r.position()))return Optional.empty();
        return Optional.of(new MerchantChart(ROUTES.get(target),r.position(),r.surveyRoot()));
    }

    public static Optional<ItemStack> newMerchantExplorationMap(ServerLevel level, BlockPos origin, ResourceLocation target) {
        return merchantChart(level,origin,target).flatMap(c->issueMerchantMap(level,c));
    }
    public static Optional<ItemStack> issueMerchantMap(ServerLevel level,MerchantChart c){
        ResourceLocation target=c.route().target();if(!c.route().equals(ROUTES.get(target)))return Optional.empty();
        if(c.surveyRoot()==null)return Wayfinding.saleEntrance(level,target,c.anchor())
                ?Optional.of(createMap(level,new Chart(c.route(),c.anchor()))):Optional.empty();
        if(!Wayfinding.saleAnchor(level,target,c.surveyRoot(),c.anchor()))return Optional.empty();
        var map=createMap(level,new Chart(c.route(),c.anchor()));
        var proof=map.getOrCreateTagElement(MAP_TAG);
        proof.putString("kind","planned_structure");proof.putLong("root",c.surveyRoot());proof.putBoolean("sourceAnchor",true);
        map.setHoverName(Component.translatable("riftstrata.wayfinding.map.planned",Component.translatable(c.route().nameKey())));
        return Optional.of(map);
    }
    public static List<MerchantChart> preferUnclaimed(net.minecraft.server.level.ServerPlayer visitor,BlockPos origin,List<MerchantChart> charts){
        return TownRewardHistory.preferred(visitor,origin,charts);
    }
    /** Recheck and issue the same selected route, preserving vanilla prices and the nearest still-usable alternate entrance. */
    public static Optional<net.minecraft.world.item.trading.MerchantOffer> newMerchantRow(ServerLevel level,MerchantChart chart,boolean wandering){
        var route=chart.route();return issueMerchantMap(level,chart).map(map->new net.minecraft.world.item.trading.MerchantOffer(
                new ItemStack(Items.EMERALD,route.emeralds()),new ItemStack(Items.COMPASS),map,wandering?1:4,5,.05f));
    }
    public static Optional<net.minecraft.world.item.trading.MerchantOffer> newMerchantRow(ServerLevel level,BlockPos origin,ResourceLocation target,boolean wandering){
        return merchantChart(level,origin,target).flatMap(chart->newMerchantRow(level,chart,wandering));
    }

    public static boolean isSurvey(ItemStack map) {
        var proof=map.getTagElement(MAP_TAG);
        return proof!=null && "planned_structure".equals(proof.getString("kind"));
    }

    public static Optional<ItemStack> newExplorationMap(ServerLevel level, BlockPos origin, ResourceLocation target) {
        // Recheck again at the actual issuance boundary (including edits without a normal player-break event).
        // The resolver only inspects already-loaded evidence; existing map NBT is left unchanged.
        return chart(level, origin, target)
            .filter(chart -> !Wayfinding.isInvalidated(level, target, chart.anchor()))
            .map(chart -> createMap(level, chart));
    }

    /** One actual archaeological find or rechart consumes this known entrance; no allocation in previews. */
    public static Optional<ItemStack> issueObserved(ServerLevel level, ResourceLocation id, Wayfinding.Result proof) {
        Route route = ROUTES.get(id);
        if (route == null || proof.status() != Wayfinding.Status.ENTRANCE || proof.position() == null
                || !level.dimension().equals(proof.dimension()) || !level.getWorldBorder().isWithinBounds(proof.position())
                || level.isOutsideBuildHeight(proof.position()) || !Wayfinding.saleEntrance(level,id,proof.position()))
            return Optional.empty();
        return Optional.of(createMap(level,new Chart(route,proof.position())));
    }

    /** Called once when issuing the item, never on tooltip, frame display, inventory transfer or trade refresh. */
    private static ItemStack createMap(ServerLevel level, Chart chart) {
        BlockPos anchor = chart.anchor();
        // Vanilla owns SavedData, map IDs, frame display and exploration fills. Do not pre-render distant chunks.
        ItemStack map = MapItem.create(level, anchor.getX(), anchor.getZ(), (byte) 2, true, true);
        MapItemSavedData.addTargetDecoration(map, anchor, "+", MapDecoration.Type.TARGET_X);
        map.setHoverName(Component.translatable(chart.route().nameKey()));
        CompoundTag proof = map.getOrCreateTagElement(MAP_TAG);
        proof.putString("target", chart.route().target().toString());
        proof.putString("dimension", level.dimension().location().toString());
        proof.putLong("anchor", anchor.asLong());
        return map;
    }

    /** Caller must first establish the actual native slot transfer. This also checks the exact cache signature, residency and new owner. */
    public static void rewardedBadlands(net.minecraft.server.level.ServerPlayer player,dev.riftstrata.world.badlands.BadlandsProductionTown.Instance site,BlockPos chest,ItemStack receipt){
        TownRewardHistory.record(player,site,chest,receipt);
    }

    public static @javax.annotation.Nullable ResourceLocation fieldTarget(ItemStack item){return FieldRouteReading.target(item);}

    public static ResourceLocation mapTarget(ItemStack map) {
        if (!map.is(Items.FILLED_MAP)) return null;
        CompoundTag proof = map.getTagElement(MAP_TAG);
        return proof == null ? null : ResourceLocation.tryParse(proof.getString("target"));
    }

    /** Only confirmed invalidation of this exact anchor removes a future trade. Held maps stay untouched. */
    public static boolean isOfferInvalidated(ServerLevel level, ItemStack map) {
        ResourceLocation target = mapTarget(map);
        var proof = map.getTagElement(MAP_TAG);
        if(isSurvey(map)){
            if(!WayfindingTargets.isSurveyTarget(target) || !proof.contains("root",net.minecraft.nbt.Tag.TAG_LONG)
                    || !proof.contains("anchor",net.minecraft.nbt.Tag.TAG_LONG)
                    || !"minecraft:overworld".equals(proof.getString("dimension")))return true;
            var root=new net.minecraft.world.level.ChunkPos(proof.getLong("root"));
            var site=BlockPos.of(proof.getLong("anchor"));
            if(!proof.getBoolean("sourceAnchor")&&(site.getX()!=root.getMiddleBlockX() || site.getZ()!=root.getMiddleBlockZ() || site.getY()!=64))return true;
            // Old maps held by players are never edited. This only filters new merchant offers.
            return level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD) && !Wayfinding.knownSurvey(level,target,root.toLong());
        }
        if (target == null || proof == null || !proof.contains("anchor", net.minecraft.nbt.Tag.TAG_LONG)
            || !level.dimension().location().toString().equals(proof.getString("dimension"))) return false;
        return Wayfinding.isInvalidated(level, target, BlockPos.of(proof.getLong("anchor")));
    }

    /** New trades only: a historical planned map remains unchanged in inventories. */
    public static boolean isOfferUnusableForSale(ServerLevel level,ItemStack map){
        if(isOfferInvalidated(level,map))return true;
        if(!isSurvey(map))return false;
        var proof=map.getTagElement(MAP_TAG);
        return !Wayfinding.saleAnchor(level,mapTarget(map),proof.getLong("root"),BlockPos.of(proof.getLong("anchor")),!proof.getBoolean("sourceAnchor"));
    }

    public static ItemStack newClueBook(ServerLevel level, BlockPos origin, ResourceLocation target) {
        Route route = ROUTES.get(target);
        Component contents = route == null ? Component.translatable("riftstrata.wayfinding.missing") :
            Component.translatable(route.nameKey()).append("\n\n").append(clue(level, origin, route));
        return clueBook(level,target,contents);
    }

    /** The genuine native hunting-camp cache may contain a field record.
     * It never issues a chart or schedules a survey on chest unpack. */
    public static Optional<ItemStack> campClueBook(ServerLevel level,BlockPos origin) {
        var target=id("lost_village");var route=ROUTES.get(target);
        if(route==null||!level.getServer().isSameThread()||!level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
                ||level.isOutsideBuildHeight(origin)||!level.getWorldBorder().isWithinBounds(origin))return Optional.empty();
        var result=Wayfinding.currentLead(level,origin,target,Wayfinding.resolve(level,origin,target));
        var hint=Component.translatable("riftstrata.wayfinding.clue."+route.clue());
        Component lead;
        boolean local=result.position()!=null&&level.dimension().equals(result.dimension())
            &&!level.isOutsideBuildHeight(result.position())&&level.getWorldBorder().isWithinBounds(result.position());
        if(local&&result.status()==Wayfinding.Status.ENTRANCE&&Wayfinding.saleEntrance(level,target,result.position()))
            lead=Component.translatable("riftstrata.wayfinding.entrance",direction(origin,result.position())).append("\n").append(hint);
        else if(local&&result.status()==Wayfinding.Status.AREA&&result.surveyRoot()!=null
                &&Wayfinding.saleAnchor(level,target,result.surveyRoot(),result.position()))
            lead=Component.translatable("riftstrata.wayfinding.area",direction(origin,result.position())).append("\n").append(hint);
        else if(result.status()==Wayfinding.Status.UNAVAILABLE&&("not_requested".equals(result.evidence())||"pending".equals(result.evidence())))
            // A real field note persists longer than any search job. No
            // claimed direction, target coordinates, or transient countdown.
            lead=Component.translatable("riftstrata.wayfinding.search.unconfirmed",Component.translatable(route.shortKey()),hint);
        else return Optional.empty();
        var contents=Component.translatable(route.nameKey()).append("\n\n").append(lead)
            .append("\n\n").append(Component.translatable("riftstrata.wayfinding.field.tip"));
        return Optional.of(clueBook(level,target,contents));
    }

    private static ItemStack clueBook(ServerLevel level,ResourceLocation target,Component contents) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        var tag = book.getOrCreateTag();
        tag.putString("title", "Wayfinding / 寻路");
        tag.putString("author", "Riftstrata");
        tag.putBoolean("resolved", true);
        var pages = new ListTag();
        pages.add(StringTag.valueOf(Component.Serializer.toJson(contents)));
        tag.put("pages", pages);
        FieldRouteReading.mark(book,level,target);
        return book;
    }

    private static Component clue(ServerLevel level, BlockPos origin, Route route) {
        var found = chart(level, origin, route.target())
            .filter(c -> !Wayfinding.isInvalidated(level, route.target(), c.anchor()));
        Component hint = Component.translatable("riftstrata.wayfinding.clue." + route.clue());
        if (found.isEmpty()) return areaLead(level, origin, route.target(),false).append("\n").append(hint);
        return Component.translatable("riftstrata.wayfinding.entrance", direction(origin, found.get().anchor()))
            .append("\n").append(hint);
    }

    /** A free lead, never a sale: nominal area hints are explicitly distinguished from an actual entrance. */
    public static net.minecraft.network.chat.MutableComponent areaLead(ServerLevel level,BlockPos origin,ResourceLocation target){
        return areaLead(level,origin,target,true);
    }
    /** Physical notes live longer than a search job. Do not print stale "searching" or "no result" on a permanent book page. */
    private static net.minecraft.network.chat.MutableComponent areaLead(ServerLevel level,BlockPos origin,ResourceLocation target,boolean live){
        if (!ROUTES.containsKey(target)) return Component.translatable("riftstrata.wayfinding.missing");
        var result = Wayfinding.currentLead(level,origin,target,Wayfinding.resolve(level,origin,target));
        // A known entrance remains useful even if this visit has no chart for sale.
        if (result.status() == Wayfinding.Status.ENTRANCE && level.dimension().equals(result.dimension())
            && result.position() != null && level.getWorldBorder().isWithinBounds(result.position())
            && !level.isOutsideBuildHeight(result.position())
            && !Wayfinding.isInvalidated(level, target, result.position()))
            return Component.translatable("riftstrata.wayfinding.entrance", direction(origin, result.position()));
        if (result.status() == Wayfinding.Status.AREA && !"feature_cave_range".equals(result.evidence())
            && level.dimension().equals(result.dimension())
            && result.position() != null && level.getWorldBorder().isWithinBounds(result.position()))
            return Component.translatable("riftstrata.wayfinding.area", direction(origin, result.position()));
        var hint=Component.translatable("riftstrata.wayfinding.sign."+ROUTES.get(target).clue());
        return live&&result.status()==Wayfinding.Status.UNAVAILABLE?fieldStatus(ROUTES.get(target),result,hint):
                Component.translatable("riftstrata.wayfinding.short."+target.getPath()).append(" · ").append(hint);
    }

    static net.minecraft.network.chat.MutableComponent fieldStatus(Route route,Wayfinding.Result result,Component next){
        String key=switch(result.evidence()){
            case "pending"->"seeking";
            case "not_requested"->"no_record";
            case "no_evidence_in_range"->"not_found";
            case "queue_full","survey_interrupted"->"incomplete";
            case "no_verified_lead","invalid_lead","invalidated_entrance","area_recheck"->"unconfirmed";
            default->null;
        };
        var name=Component.translatable(route.shortKey());
        return key==null?name.append(" · ").append(next):Component.translatable("riftstrata.wayfinding.search."+key,name,next);
    }

    private static Component direction(BlockPos origin, BlockPos anchor) {
        double x = (double) anchor.getX() - origin.getX(), z = (double) anchor.getZ() - origin.getZ();
        if (x*x + z*z <= 16) return Component.translatable("riftstrata.wayfinding.dir.near");
        int sector = Math.floorMod((int) Math.round(Math.atan2(x, -z) * 4 / Math.PI), 8);
        return Component.translatable("riftstrata.wayfinding.dir."
            + List.of("n", "ne", "e", "se", "s", "sw", "w", "nw").get(sector));
    }

    private static Component boardDirection(ServerLevel level, BlockPos sign, ResourceLocation target) {
        var found = Wayfinding.currentLead(level,sign,target,Wayfinding.resolve(level,sign,target));
        if (found.status() == Wayfinding.Status.AREA && !"feature_cave_range".equals(found.evidence())
            && level.dimension().equals(found.dimension())
            && found.position() != null && level.getWorldBorder().isWithinBounds(found.position()))
            return Component.translatable("riftstrata.wayfinding.sign.area", direction(sign, found.position()));
        return Component.translatable("riftstrata.wayfinding.sign.no_map");
    }

    /** B supplies the reserved template board. Global compass directions stay correct under template rotation. */
    public static boolean refreshReservedSign(ServerLevel level, BlockPos signPos, BlockPos origin, ResourceLocation target) {
        if (!level.hasChunkAt(signPos) || !(level.getBlockEntity(signPos) instanceof SignBlockEntity sign) || sign.isWaxed())
            return false;
        Route route = ROUTES.get(target);
        if (route == null) return false;
        var front = sign.getFrontText();
        for (boolean filtered : new boolean[]{false, true}) {
            if (!RESERVED_SIGN.equals(front.getMessage(0, filtered).getString())) return false;
            for (int i = 1; i < 4; i++) if (!front.getMessage(i, filtered).getString().isBlank()) return false;
            for (int i = 0; i < 4; i++) if (!sign.getBackText().getMessage(i, filtered).getString().isBlank()) return false;
        }
        var found = chart(level, origin, target);
        var text = front.setMessage(0, Component.translatable(route.shortKey()))
            .setMessage(1, found.isPresent() ? direction(signPos, found.get().anchor())
                : boardDirection(level, signPos, target))
            .setMessage(2, Component.translatable("riftstrata.wayfinding.sign." + route.clue()))
            .setMessage(3, Component.empty());
        boolean changed = sign.setText(text, true);
        if (changed) level.sendBlockUpdated(signPos, sign.getBlockState(), sign.getBlockState(), 3);
        return changed;
    }
}
