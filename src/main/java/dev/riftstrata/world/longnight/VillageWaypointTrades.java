package dev.riftstrata.world.longnight;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import dev.riftstrata.world.wayfinding.Wayfinding;
import dev.riftstrata.world.wayfinding.WayfindingMerchantCheckout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.util.Mth;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Sole owner of the extra navigation offer. Never replaces the vanilla profession pools. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class VillageWaypointTrades {
    private static final String NEXT_FREE_LEAD = "riftstrata:wayfinding_next_area_lead";
    private static final ResourceLocation CRYSTAL = id("crystal_cavern");
    private static final ResourceLocation RING = id("far_rift_ring");
    private static final String OFFER_FLAG = "riftstrata:wayfinding_offer_issued";
    private static final int MAX_QUEUED = 24, WARM_EVERY = 40, REFRESH_DELAY = 4800;
    // Six N1 jobs may each use 121 loaded checks plus 26 placement steps.
    // Retain a refused job long enough to outlast the real shared work budget.
    private static final int WARM_RETRY_WINDOW = 2400;
    private static final int MAX_CLOSE_LEADS = 64, OPEN_WINDOW = 2, CLOSE_WINDOW = 12000;
    private static final int MAX_WATCHES = 12, WATCH_TICKS = 1200, RETRY_INTERVAL = 100;
    private static final int MAX_OPEN_OFFERS = 12, OPEN_OFFER_TICKS = 2400, MAX_NATIVE_ROWS = 64;
    private static final Map<ServerLevel, WarmQueue> WARM = new WeakHashMap<>();

    private record Recent(int tier, long until) {}
    private static final class WarmJob {
        final BlockPos origin;
        final java.util.Set<ResourceLocation> sent = new java.util.HashSet<>();
        int tier;
        long firstQueueFull = -1;
        WarmJob(BlockPos origin, int tier) { this.origin = origin.immutable(); this.tier = tier; }
    }
    private static final class PurchaseWatch {
        final BlockPos origin;
        final UUID visitor;
        final long until;
        final long delayedCheck;
        long next;
        int markedRetries;
        boolean placementChecked, awaitingLoadedRetry;
        PurchaseWatch(BlockPos origin, UUID visitor, long now) {
            this.origin = origin.immutable(); this.visitor = visitor;
            this.next = now; this.delayedCheck = now + RETRY_INTERVAL; this.until = now + WATCH_TICKS;
        }
    }
    // A container ID, not a Menu object: do not keep a player or level alive in WARM.
    private record TradeLead(UUID merchant, BlockPos origin, long clicked, long expires, boolean area,
                             boolean crystalQuestion, int menuId) {}
    // No Menu, player, villager or level reference. Ordinary native rows contain
    // only payment/result data; identity is retained to detect structural edits.
    private static final class OpenOffers {
        final UUID merchant;
        final BlockPos origin;
        final int tier;
        final long clicked,expires;
        int menuId=-1,reputation,hero=-1,probe;
        List<MerchantOffer> prefix=List.of();
        OpenOffers(UUID merchant,BlockPos origin,int tier,long now){
            this.merchant=merchant;this.origin=origin.immutable();this.tier=tier;
            clicked=now;expires=now+OPEN_OFFER_TICKS;
        }
    }
    private static final class WarmQueue {
        final LinkedHashMap<Long, WarmJob> pending = new LinkedHashMap<>();
        final LinkedHashMap<Long, Recent> cooldown = new LinkedHashMap<>();
        final LinkedHashMap<Long, PurchaseWatch> visits = new LinkedHashMap<>();
        final LinkedHashMap<UUID, TradeLead> closeLeads = new LinkedHashMap<>();
        final LinkedHashMap<UUID, OpenOffers> openOffers = new LinkedHashMap<>();
    }
    private VillageWaypointTrades() {}

    @SubscribeEvent
    public static void merchantJoined(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof AbstractVillager merchant
            && merchantTier(merchant) > 0) schedule(level, merchant.blockPosition(), merchantTier(merchant));
    }

    private static int merchantTier(AbstractVillager merchant) {
        if (merchant instanceof WanderingTrader) return 4;
        if (merchant instanceof Villager villager && villager.getVillagerData().getProfession() == VillagerProfession.CARTOGRAPHER)
            return villager.getVillagerData().getLevel();
        return 0;
    }

    private static long regionOf(BlockPos origin) {
        return ((long)(origin.getX() >> 8) << 32) ^ ((origin.getZ() >> 8) & 0xffffffffL);
    }

    private static void noteActiveVisit(ServerLevel level, BlockPos origin, net.minecraft.server.level.ServerPlayer visitor) {
        if(VillageWayfinding.merchantChart(level,origin,VillageWayfinding.CORRUPTION).isPresent())return;
        var queue = WARM.computeIfAbsent(level, ignored -> new WarmQueue());
        if (queue.visits.size() < MAX_WATCHES)
            queue.visits.putIfAbsent(regionOf(origin), new PurchaseWatch(origin, visitor.getUUID(), level.getGameTime()));
    }

    // Only an active customer can maintain this short-lived attempt. It shares the normal
    // one-request-per-dimension interval and never loads chunks itself.
    private static boolean retryActiveVisit(ServerLevel level, WarmQueue queue) {
        long now = level.getGameTime();
        var it = queue.visits.entrySet().iterator();
        while (it.hasNext()) {
            var visit = it.next().getValue();
            var visitor = level.getPlayerByUUID(visit.visitor);
            if (now >= visit.until || visitor == null || !level.hasChunkAt(visit.origin)
                || visitor.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(visit.origin)) > 16 * 16) {
                it.remove();
                continue;
            }
            var state = Wayfinding.resolve(level, visit.origin, VillageWayfinding.CORRUPTION);
            if(now<visit.next)continue;
            boolean staleEntrance=state.status()==Wayfinding.Status.ENTRANCE;
            if((staleEntrance||state.status()==Wayfinding.Status.AREA)
                    &&VillageWayfinding.merchantChart(level,visit.origin,VillageWayfinding.CORRUPTION).isPresent()){it.remove();continue;}
            if ("area_recheck".equals(state.evidence())) visit.awaitingLoadedRetry = true;
            boolean marked = visit.awaitingLoadedRetry
                && ("area_recheck".equals(state.evidence()) || "not_requested".equals(state.evidence()));
            // A FULL event may precede writing the first bounded placement hint. One delayed
            // request lets N1 read that already-loaded candidate, without starting another far search.
            boolean race = !visit.placementChecked && now >= visit.delayedCheck && (staleEntrance || state.status() == Wayfinding.Status.AREA
                && "placement_candidate".equals(state.evidence()));
            if ((!marked && !race) || now < visit.next) continue;
            var queued = Wayfinding.requestMerchant(level, visit.origin, VillageWayfinding.CORRUPTION);
            visit.next = now + RETRY_INTERVAL;
            if (marked && "pending".equals(queued.evidence())) {
                visit.awaitingLoadedRetry = false;
                if (++visit.markedRetries >= 2) it.remove();
            } else if (!marked && !"queue_full".equals(queued.evidence())) {
                // The speculative light check must not spend the confirmed FULL-load retry.
                visit.placementChecked = true;
            }
            return true;
        }
        return false;
    }

    private static void schedule(ServerLevel level, BlockPos origin, int merchantTier) {
        if (!level.hasChunkAt(origin)) return;
        int tier = Math.max(2, merchantTier);
        WarmQueue queue = WARM.computeIfAbsent(level, ignored -> new WarmQueue());
        long region = regionOf(origin);
        WarmJob pending = queue.pending.get(region);
        if (pending != null) { pending.tier = Math.max(pending.tier, tier); return; }
        Recent recent = queue.cooldown.get(region);
        if (queue.pending.size() < MAX_QUEUED
            && (recent == null || recent.until() <= level.getGameTime() || tier > recent.tier()))
            queue.pending.put(region, new WarmJob(origin, tier));
    }

    @SubscribeEvent
    public static void warm(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
            || Math.floorMod(level.getGameTime(), WARM_EVERY) != 0) return;
        WarmQueue queue = WARM.get(level);
        if (queue == null) return;
        long leadNow=level.getGameTime();
        queue.closeLeads.entrySet().removeIf(e -> {
            var player=level.getPlayerByUUID(e.getKey()); var lead=e.getValue();
            return player==null || !player.isAlive() || leadNow>lead.expires()
                    || lead.menuId()<0 && leadNow-lead.clicked()>OPEN_WINDOW;
        });
        refreshOpenOffers(level,queue); // one live session only; no new discovery request
        if (retryActiveVisit(level, queue) || queue.pending.isEmpty()) return;
        var take = queue.pending.entrySet().iterator();
        var item = take.next();
        long region = item.getKey();
        WarmJob job = item.getValue();
        take.remove();
        if (!level.hasChunkAt(job.origin)) return;

        ResourceLocation local = contextual(level, job.origin);
        List<ResourceLocation> remaining = VillageWayfinding.routes().stream().filter(r -> r.level() <= job.tier)
            .map(VillageWayfinding.Route::target).filter(id -> !job.sent.contains(id))
            .sorted(java.util.Comparator.comparingInt(id -> id.equals(VillageWayfinding.CORRUPTION) ? 0
                : id.equals(local) ? 1 : 2)).toList();
        if (!remaining.isEmpty()) {
            ResourceLocation next = remaining.get(0);
            // Transient saturation did not submit this target.
            // Yield to other regions, and do not record the long completed-refresh cooldown.
            var result = Wayfinding.requestMerchant(level, job.origin, next);
            if ("queue_full".equals(result.evidence())) {
                long now = level.getGameTime();
                if (job.firstQueueFull < 0) job.firstQueueFull = now;
                if (now - job.firstQueueFull < WARM_RETRY_WINDOW) queue.pending.put(region, job);
                return;
            }

            job.sent.add(next);
            if (remaining.size() > 1) { queue.pending.put(region, job); return; }
        }
        while (queue.cooldown.size() >= 4 * MAX_QUEUED) {
            var expired = queue.cooldown.keySet().iterator();
            expired.next(); expired.remove();
        }
        queue.cooldown.put(region, new Recent(job.tier, level.getGameTime() + REFRESH_DELAY));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeTrade(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getEntity().isSpectator()
            || !(event.getLevel() instanceof ServerLevel level) || !(event.getTarget() instanceof AbstractVillager merchant)
            || !merchant.isAlive() || merchant.getTradingPlayer() != null || merchant.isBaby()) return;
        // Skip interaction modes vanilla would not use to open a trade.
        if (event.getEntity().getItemInHand(event.getHand()).is(Items.VILLAGER_SPAWN_EGG)
            || merchant instanceof Villager villager && villager.isSleeping()) return;
        int tier = merchantTier(merchant);
        if (tier <= 0) return;
        BlockPos origin = merchant.blockPosition();
        if (!level.hasChunkAt(origin)) return;
        // Sneak + empty hand asks an experienced cartographer for the free crystal clue.
        // A normal interaction keeps the exact vanilla trade path and usual corruption lead.
        if (tier >= 3 && merchant instanceof Villager
                && event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player
                && !(player instanceof net.minecraftforge.common.util.FakePlayer)
                && player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            clearLead(level,player.getUUID());
            player.displayClientMessage(VillageWayfinding.areaLead(level,origin,CRYSTAL),true);
            Wayfinding.follow(player,CRYSTAL);
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.CONSUME);
            return;
        }
        schedule(level, origin, tier);
        // The first credible corruption chart is available to a novice; all other routes retain their level.
        boolean crystalCapable = tier >= 3 && merchant instanceof Villager;
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer customer)
            noteActiveVisit(level, origin, customer);

        if(event.getEntity() instanceof ServerPlayer visitor
                && !(visitor instanceof net.minecraftforge.common.util.FakePlayer))
            rememberOpenOffers(level,visitor,merchant,origin,tier);
        var candidates=readyCharts(level,merchant,origin,tier,event.getEntity() instanceof ServerPlayer sp?sp:null);
        if (candidates.isEmpty() && !merchant.getPersistentData().getBoolean(OFFER_FLAG)) {
            showAreaLead(event,level,origin,crystalCapable); return;
        }

        var offers = merchant.getOffers();
        // Unproven rows are denied by checkout, never discarded and recreated at
        // full stock. Repair only our result, keeping the vanilla offer economy.
        if(plainRows(offers))repairOne(level,origin,offers,candidates,0,offers.size());
        var offered=offeredTargets(offers);
        appendReadyOffers(level,merchant,origin,tier,offers,offered,candidates,null);
        if (candidates.isEmpty()||offered.isEmpty()) showAreaLead(event,level,origin,crystalCapable);
        else if (crystalCapable && !offered.contains(CRYSTAL)) showCrystalQuestion(event,level,origin);
    }

    private static List<VillageWayfinding.MerchantChart> readyCharts(ServerLevel level,AbstractVillager merchant,BlockPos origin,int tier,@javax.annotation.Nullable ServerPlayer visitor){
        ResourceLocation preferred = contextual(level, origin);
        boolean ringTier=merchant instanceof Villager && tier>=4;
        var charts = VillageWayfinding.routes().stream().filter(r -> r.level() <= tier)
            .sorted(java.util.Comparator
                .comparingInt((VillageWayfinding.Route route) ->
                    ringTier && RING.equals(route.target()) ? -1 : priority(route.target(), preferred)))
            .map(route -> VillageWayfinding.merchantChart(level, origin, route.target()))
            .flatMap(java.util.Optional::stream).toList();
        // Novices otherwise have only the purple route. The existing warm queue
        // already surveys tier-two routes; let a genuine one serve as a starter
        // if purple is not saleable yet, without inventing a target.
        if (tier != 1 || !(merchant instanceof Villager) || !charts.isEmpty()) return visitor==null?charts:VillageWayfinding.preferUnclaimed(visitor,origin,charts);
        var novice=VillageWayfinding.routes().stream().filter(r -> r.level() == 2)
            .map(route -> VillageWayfinding.merchantChart(level, origin, route.target()))
            .flatMap(java.util.Optional::stream)
            .sorted(java.util.Comparator
                .comparingDouble((VillageWayfinding.MerchantChart c) -> horizontalDistance(origin,c.anchor()))
                .thenComparing(c -> c.route().target().toString()))
            .toList();
        return (visitor==null?novice:VillageWayfinding.preferUnclaimed(visitor,origin,novice)).stream().limit(1).toList();
    }

    private static java.util.Set<ResourceLocation> offeredTargets(MerchantOffers offers){
        var offered=new java.util.HashSet<ResourceLocation>();
        for(MerchantOffer offer:offers){
            var found=VillageWayfinding.mapTarget(offer.getResult());
            if(found!=null)offered.add(found);
        }
        return offered;
    }

    private static double horizontalDistance(BlockPos a, BlockPos b){
        double dx=(double)a.getX()-b.getX(),dz=(double)a.getZ()-b.getZ();
        return dx*dx+dz*dz;
    }

    private static boolean roomForLateMap(AbstractVillager merchant,int tier,java.util.Set<ResourceLocation> offered){
        // A novice starter must not permanently displace the purple route.
        if(merchant instanceof Villager && tier==1)
            return offered.isEmpty() || offered.size()==1&&!offered.contains(VillageWayfinding.CORRUPTION);
        return offered.size() < (merchant instanceof Villager ? Math.min(3,tier)+(tier>=4?1:0) : 1);
    }

    private static void appendReadyOffers(ServerLevel level,AbstractVillager merchant,BlockPos origin,int tier,MerchantOffers offers,
            java.util.Set<ResourceLocation> offered,List<VillageWayfinding.MerchantChart> candidates,
            @javax.annotation.Nullable OpenOffers session){
        boolean ringTier=merchant instanceof Villager && tier>=4;
        int baseSlots=merchant instanceof Villager ? Math.min(3,tier) : 1;
        for(var chart:candidates){
            if(session!=null&&offers.size()>=MAX_NATIVE_ROWS)break;
            if(offered.contains(chart.route().target()))continue;
            int slots=baseSlots+(ringTier&&(offered.contains(RING)||RING.equals(chart.route().target()))?1:0);
            boolean latePurple = merchant instanceof Villager && tier==1 && offered.size()==1
                && !offered.contains(VillageWayfinding.CORRUPTION)
                && VillageWayfinding.CORRUPTION.equals(chart.route().target());
            if(offered.size()>=slots&&!latePurple)continue;
            VillageWayfinding.newMerchantRow(level,chart,merchant instanceof WanderingTrader).ifPresent(offer->{
                // Native Villager.updateSpecialPrices runs before the screen opens.
                // A late row receives exactly the original session's calculation;
                // never rerun it over existing offers or reset a live discount.
                if(session!=null && merchant instanceof Villager){
                    if(session.reputation!=0)offer.addToSpecialPriceDiff(-Mth.floor(session.reputation*offer.getPriceMultiplier()));
                    if(session.hero>=0){
                        double fraction=.3D+.0625D*session.hero;
                        int discount=(int)Math.floor(fraction*offer.getBaseCostA().getCount());
                        offer.addToSpecialPriceDiff(-Math.max(discount,1));
                    }
                }
                offers.add(offer);
                offered.add(chart.route().target());
                merchant.getPersistentData().putBoolean(OFFER_FLAG,true);
            });
        }
    }

    private static void rememberOpenOffers(ServerLevel level,ServerPlayer player,AbstractVillager merchant,BlockPos origin,int tier){
        var queue=WARM.computeIfAbsent(level,ignored->new WarmQueue());
        if(queue.openOffers.size()>=MAX_OPEN_OFFERS&&!queue.openOffers.containsKey(player.getUUID()))return;
        queue.openOffers.put(player.getUUID(),new OpenOffers(merchant.getUUID(),origin,tier,level.getGameTime()));
    }

    private static void clearOpenOffers(ServerLevel level,UUID visitor){
        var queue=WARM.get(level);if(queue!=null)queue.openOffers.remove(visitor);
    }

    private static boolean plainRows(MerchantOffers offers){
        return !offers.isEmpty()&&offers.size()<MAX_NATIVE_ROWS&&offers.stream().allMatch(o->o.getClass()==MerchantOffer.class);
    }

    private static boolean hasRouteRow(MerchantOffers rows){
        for(var row:rows)if(VillageWayfinding.mapTarget(row.getResult())!=null)return true;
        return false;
    }

    /** Replace at most one exact slot, under the same target and proof policy.
     * Preserve native uses, maxUses, reputation, demand, prices, XP, and both
     * payment stacks including custom NBT. Never edit the player's held maps. */
    private static boolean repairOne(ServerLevel level,BlockPos origin,MerchantOffers rows,
            List<VillageWayfinding.MerchantChart> ready,int first,int count){
        if(rows.isEmpty()||ready.isEmpty())return false;
        for(int i=0;i<Math.min(rows.size(),count);i++){
            int n=Math.floorMod(first+i,rows.size());
            var old=rows.get(n);
            var oldMap=old.getResult();
            var target=VillageWayfinding.mapTarget(oldMap);
            if(target==null||old.getClass()!=MerchantOffer.class||WayfindingMerchantCheckout.currentlySaleable(level,oldMap))continue;
            var candidate=ready.stream().filter(c->c.route().target().equals(target)).findFirst();
            if(candidate.isEmpty())continue;
            var replacement=VillageWayfinding.issueMerchantMap(level,candidate.get());
            if(replacement.isEmpty())continue;
            var tag=old.createTag();
            tag.put("sell",replacement.get().save(new net.minecraft.nbt.CompoundTag()));
            rows.set(n,new MerchantOffer(tag));return true;
        }
        return false;
    }

    private static boolean unchangedPrefix(MerchantOffers offers,List<MerchantOffer> prefix){
        if(offers.size()!=prefix.size())return false;
        for(int i=0;i<prefix.size();i++)if(offers.get(i)!=prefix.get(i))return false;
        return true;
    }

    private static void openOfferSession(ServerPlayer player,ServerLevel level,WarmQueue queue,
            net.minecraft.world.inventory.AbstractContainerMenu container){
        var watch=queue.openOffers.get(player.getUUID());
        if(watch==null)return;
        if(watch.menuId>=0||level.getGameTime()-watch.clicked>OPEN_WINDOW
                ||!(container instanceof MerchantMenu menu)||player.containerMenu!=menu
                ||!(level.getEntity(watch.merchant) instanceof AbstractVillager merchant)
                ||!merchant.isAlive()||merchant.getTradingPlayer()!=player||!menu.stillValid(player)
                ||merchantTier(merchant)!=watch.tier||!merchant.blockPosition().equals(watch.origin)
                ||menu.getOffers()!=merchant.getOffers()||!plainRows(merchant.getOffers())
                ||!roomForLateMap(merchant,watch.tier,offeredTargets(merchant.getOffers()))&&!hasRouteRow(merchant.getOffers())){
            clearOpenOffers(level,player.getUUID());return;
        }
        watch.menuId=menu.containerId;
        watch.prefix=List.copyOf(merchant.getOffers());
        if(merchant instanceof Villager villager){
            watch.reputation=villager.getPlayerReputation(player);
            var hero=player.getEffect(MobEffects.HERO_OF_THE_VILLAGE);
            if(hero!=null)watch.hero=hero.getAmplifier();
        }
    }

    private static boolean idlePayments(MerchantMenu menu){
        return menu.getCarried().isEmpty() && menu.getFutureTraderXp()==0
            &&menu.getSlot(0).getItem().isEmpty()&&menu.getSlot(1).getItem().isEmpty()&&menu.getSlot(2).getItem().isEmpty();
    }

    private static void refreshOpenOffers(ServerLevel level,WarmQueue queue){
        if(queue.openOffers.isEmpty())return;
        var first=queue.openOffers.entrySet().iterator();
        var row=first.next();UUID visitor=row.getKey();OpenOffers watch=row.getValue();first.remove();
        long now=level.getGameTime();
        if(now>=watch.expires||!(level.getPlayerByUUID(visitor) instanceof ServerPlayer player)
                ||!player.isAlive()||player.isSpectator()
                ||player instanceof net.minecraftforge.common.util.FakePlayer
                ||player.connection==null||!player.connection.isAcceptingMessages())return;
        if(watch.menuId<0){if(now-watch.clicked<=OPEN_WINDOW)queue.openOffers.put(visitor,watch);return;}
        if(!(player.containerMenu instanceof MerchantMenu menu)||menu.containerId!=watch.menuId
                ||!(level.getEntity(watch.merchant) instanceof AbstractVillager merchant)||!merchant.isAlive()||merchant.isBaby()
                ||merchant.getTradingPlayer()!=player||!menu.stillValid(player)||merchantTier(merchant)!=watch.tier
                ||!merchant.blockPosition().equals(watch.origin)||!level.hasChunkAt(watch.origin)
                ||player.distanceToSqr(merchant)>64||menu.getOffers()!=merchant.getOffers())return;
        var offers=merchant.getOffers();
        // Structural changes by leveling or another mod require ordinary reopen.
        // Same-object native uses/demand/price changes are left intact and sent.
        if(!plainRows(offers)||!unchangedPrefix(offers,watch.prefix))return;
        var offered=offeredTargets(offers);
        if(idlePayments(menu)){
            int size=offers.size();
            var ready=readyCharts(level,merchant,watch.origin,watch.tier,player);
            // Never change inputs, a selected result, row order, or any vanilla row.
            // One native row per bounded turn; even a full route roster can recover.
            boolean repaired=repairOne(level,watch.origin,offers,ready,watch.probe++,1);
            if(roomForLateMap(merchant,watch.tier,offered))
                appendReadyOffers(level,merchant,watch.origin,watch.tier,offers,offered,ready,watch);
            if(repaired||offers.size()>size){
                watch.prefix=List.copyOf(offers);
                // Snapshot the list (native packet holds its argument by reference).
                player.sendMerchantOffers(menu.containerId,new MerchantOffers(offers.createTag()),
                    merchant instanceof Villager?watch.tier:1,merchant.getVillagerXp(),
                    merchant.showProgressBar(),merchant.canRestock());
            }
        }
        if(offers.size()<MAX_NATIVE_ROWS&&(roomForLateMap(merchant,watch.tier,offered)||hasRouteRow(offers)))queue.openOffers.put(visitor,watch);
    }

    private static void showCrystalQuestion(PlayerInteractEvent.EntityInteract event, ServerLevel level, BlockPos origin) {
        var player = freeLeadVisitor(event,level);
        if (player == null || !needsCrystalQuestion(player,level,origin)) return;
        player.getPersistentData().putLong(NEXT_FREE_LEAD,level.getGameTime()+100);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("riftstrata.wayfinding.ask_crystal"),true);
        rememberLead(event,level,player,origin,false,true);
        // A hint only. No offer changes, no tracking, and the normal merchant interaction continues.
    }

    private static boolean needsCrystalQuestion(net.minecraft.server.level.ServerPlayer player, ServerLevel level, BlockPos origin) {
        if (VillageWayfinding.chart(level,origin,CRYSTAL).isPresent()) return false;
        var inventory=player.getInventory();
        for (int i=0;i<inventory.getContainerSize();i++) {
            var stack=inventory.getItem(i);
            if (!CRYSTAL.equals(VillageWayfinding.mapTarget(stack))
                    || net.minecraft.world.item.MapItem.getMapId(stack)==null) continue;
            var tag=stack.getTagElement(VillageWayfinding.MAP_TAG);
            if (tag!=null&&tag.contains("anchor",net.minecraft.nbt.Tag.TAG_LONG)
                    &&level.dimension().location().toString().equals(tag.getString("dimension"))
                    &&!VillageWayfinding.isOfferInvalidated(level,stack)) return false;
        }
        return true;
    }

    private static net.minecraft.server.level.ServerPlayer freeLeadVisitor(PlayerInteractEvent.EntityInteract event,
                                                                           ServerLevel level) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
                || !player.getItemInHand(event.getHand()).isEmpty()
                || player.getPersistentData().getLong(NEXT_FREE_LEAD)>level.getGameTime()) return null;
        return player;
    }

    private static void showAreaLead(PlayerInteractEvent.EntityInteract event, ServerLevel level, BlockPos origin, boolean crystalQuestion) {
        var player = freeLeadVisitor(event,level);
        if (player == null) return;
        player.getPersistentData().putLong(NEXT_FREE_LEAD,level.getGameTime()+100);
        var notice = VillageWayfinding.areaLead(level, origin, VillageWayfinding.CORRUPTION);
        if (crystalQuestion && needsCrystalQuestion(player,level,origin))
            notice.append(" · ").append(net.minecraft.network.chat.Component.translatable("riftstrata.wayfinding.ask_crystal"));
        player.displayClientMessage(notice,true);
        rememberLead(event,level,player,origin,true,crystalQuestion);
        Wayfinding.follow(player, VillageWayfinding.CORRUPTION);
    }

    private static void rememberLead(PlayerInteractEvent.EntityInteract event, ServerLevel level,
                                    net.minecraft.server.level.ServerPlayer player, BlockPos origin,
                                    boolean area, boolean crystalQuestion) {
        if (player instanceof net.minecraftforge.common.util.FakePlayer || !(event.getTarget() instanceof AbstractVillager merchant)) return;
        var queue=WARM.computeIfAbsent(level,ignored->new WarmQueue());
        if(queue.closeLeads.size()>=MAX_CLOSE_LEADS && !queue.closeLeads.containsKey(player.getUUID()))return;
        long now=level.getGameTime();
        queue.closeLeads.put(player.getUUID(),new TradeLead(merchant.getUUID(),origin.immutable(),now,now+CLOSE_WINDOW,area,crystalQuestion,-1));
    }

    private static void clearLead(ServerLevel level,UUID visitor){
        var queue=WARM.get(level);if(queue!=null)queue.closeLeads.remove(visitor);
    }

    @SubscribeEvent public static void tradeOpened(net.minecraftforge.event.entity.player.PlayerContainerEvent.Open event){
        if(!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player))return;
        var level=player.serverLevel();var queue=WARM.get(level);if(queue==null)return;
        openOfferSession(player,level,queue,event.getContainer());
        var lead=queue.closeLeads.get(player.getUUID());if(lead==null)return;
        if(lead.menuId()>=0 || level.getGameTime()-lead.clicked()>OPEN_WINDOW
                || !(event.getContainer() instanceof net.minecraft.world.inventory.MerchantMenu menu)
                || !(level.getEntity(lead.merchant()) instanceof AbstractVillager merchant)
                || !merchant.isAlive() || merchant.getTradingPlayer()!=player){clearLead(level,player.getUUID());return;}
        queue.closeLeads.put(player.getUUID(),new TradeLead(lead.merchant(),lead.origin(),lead.clicked(),lead.expires(),lead.area(),lead.crystalQuestion(),menu.containerId));
    }

    @SubscribeEvent public static void tradeClosed(net.minecraftforge.event.entity.player.PlayerContainerEvent.Close event){
        if(!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player))return;
        var level=player.serverLevel();var queue=WARM.get(level);if(queue==null)return;
        var watch=queue.openOffers.get(player.getUUID());
        if(watch!=null && watch.menuId==event.getContainer().containerId
                && player.containerMenu==event.getContainer())clearOpenOffers(level,player.getUUID());
        var lead=queue.closeLeads.get(player.getUUID());
        if(lead==null || lead.menuId()<0 || !(event.getContainer() instanceof net.minecraft.world.inventory.MerchantMenu menu)
                || lead.menuId()!=menu.containerId || player.containerMenu!=menu)return;
        clearLead(level,player.getUUID()); // exactly once, even if following preconditions fail
        if(!player.isAlive()||player.isSpectator()||player.connection==null||!player.connection.isAcceptingMessages()
                ||level.getGameTime()>lead.expires()
                || !level.hasChunkAt(lead.origin()) || player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(lead.origin()))>16*16
                || !(level.getEntity(lead.merchant()) instanceof AbstractVillager merchant) || !merchant.isAlive())return;
        net.minecraft.network.chat.MutableComponent notice=null;
        if(lead.area())notice=VillageWayfinding.areaLead(level,lead.origin(),VillageWayfinding.CORRUPTION);
        if(lead.crystalQuestion() && needsCrystalQuestion(player,level,lead.origin())){
            var question=net.minecraft.network.chat.Component.translatable("riftstrata.wayfinding.ask_crystal");
            if(notice==null)notice=question;else notice.append(" · ").append(question);
        }
        if(notice==null)return;
        player.getPersistentData().putLong(NEXT_FREE_LEAD,Math.max(player.getPersistentData().getLong(NEXT_FREE_LEAD),level.getGameTime()+100));
        player.displayClientMessage(notice,true); // native close packet already sent; do not replace navigation/follow
    }

    @SubscribeEvent public static void leadLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p){clearLead(p.serverLevel(),p.getUUID());clearOpenOffers(p.serverLevel(),p.getUUID());}
    }
    @SubscribeEvent public static void leadDimension(net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p){var old=p.getServer().getLevel(e.getFrom());if(old!=null){clearLead(old,p.getUUID());clearOpenOffers(old,p.getUUID());}}
    }
    @SubscribeEvent public static void leadDeath(net.minecraftforge.event.entity.living.LivingDeathEvent e){
        if(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p){clearLead(p.serverLevel(),p.getUUID());clearOpenOffers(p.serverLevel(),p.getUUID());}
    }
    @SubscribeEvent public static void openOffersUnload(net.minecraftforge.event.level.LevelEvent.Unload e){
        if(e.getLevel() instanceof ServerLevel level){var queue=WARM.get(level);if(queue!=null)queue.openOffers.clear();}
    }

    private static int priority(ResourceLocation target, ResourceLocation context) {
        if (target.equals(context)) return 0;
        return target.equals(VillageWayfinding.CORRUPTION) ? 1 : 2;
    }

    private static ResourceLocation contextual(ServerLevel level, BlockPos origin) {
        var biome = level.getBiome(origin);
        if (biome.is(BiomeTags.IS_BADLANDS)) return id("wild_badlands_settlement");
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_BEACH)) return id("deep_sea_trench");
        if (biome.is(net.minecraft.world.level.biome.Biomes.SNOWY_PLAINS)
            || biome.is(net.minecraft.world.level.biome.Biomes.SNOWY_TAIGA)
            || biome.is(net.minecraft.world.level.biome.Biomes.ICE_SPIKES)) return id("ice_temple");
        return VillageWayfinding.CORRUPTION;
    }

    private static ResourceLocation id(String value) { return new ResourceLocation(Riftstrata.ID, value); }
}
