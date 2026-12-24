package dev.riftstrata.world.longnight;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import dev.riftstrata.world.wayfinding.Wayfinding;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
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
    private static final class WarmQueue {
        final LinkedHashMap<Long, WarmJob> pending = new LinkedHashMap<>();
        final LinkedHashMap<Long, Recent> cooldown = new LinkedHashMap<>();
        final LinkedHashMap<Long, PurchaseWatch> visits = new LinkedHashMap<>();
        final LinkedHashMap<UUID, TradeLead> closeLeads = new LinkedHashMap<>();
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
        var state = Wayfinding.resolve(level, origin, VillageWayfinding.CORRUPTION);
        if (state.status() == Wayfinding.Status.ENTRANCE) return;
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
            if (state.status() == Wayfinding.Status.ENTRANCE) { it.remove(); continue; }
            if ("area_recheck".equals(state.evidence())) visit.awaitingLoadedRetry = true;
            boolean marked = visit.awaitingLoadedRetry
                && ("area_recheck".equals(state.evidence()) || "not_requested".equals(state.evidence()));
            // A FULL event may precede writing the first bounded placement hint. One delayed
            // request lets N1 read that already-loaded candidate, without starting another far search.
            boolean race = !visit.placementChecked && now >= visit.delayedCheck && state.status() == Wayfinding.Status.AREA
                && "placement_candidate".equals(state.evidence());
            if ((!marked && !race) || now < visit.next) continue;
            var queued = Wayfinding.request(level, visit.origin, VillageWayfinding.CORRUPTION);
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
            var result = Wayfinding.request(level, job.origin, next);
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

        ResourceLocation preferred = contextual(level, origin);
        boolean ringTier=merchant instanceof Villager && tier>=4;
        var candidates = VillageWayfinding.routes().stream().filter(r -> r.level() <= tier)
            .sorted(java.util.Comparator
                .comparingInt((VillageWayfinding.Route route) ->
                    ringTier && RING.equals(route.target()) ? -1 : priority(route.target(), preferred)))
            .map(route -> VillageWayfinding.merchantChart(level, origin, route.target()))
            .flatMap(java.util.Optional::stream).toList();
        if (candidates.isEmpty() && !merchant.getPersistentData().getBoolean(OFFER_FLAG)) {
            showAreaLead(event,level,origin,crystalCapable); return;
        }

        var offers = merchant.getOffers();
        offers.removeIf(offer -> VillageWayfinding.isOfferInvalidated(level, offer.getResult()));
        var offered = new java.util.HashSet<ResourceLocation>();
        for (MerchantOffer offer : offers) {
            var found = VillageWayfinding.mapTarget(offer.getResult());
            if (found != null) offered.add(found);
        }
        int baseSlots = merchant instanceof Villager ? Math.min(3,tier) : 1;
        for (var chart : candidates) {
            if (offered.contains(chart.route().target())) continue;
            // The novice map does not consume the apprentice's unlock. The
            // expert's optional fourth slot is reserved for a real ring chart.
            int slots=baseSlots+(ringTier && (offered.contains(RING) || RING.equals(chart.route().target()))?1:0);
            if(offered.size()>=slots)continue;
            VillageWayfinding.newMerchantExplorationMap(level, origin, chart.route().target()).ifPresent(map -> {
                offers.add(new MerchantOffer(new ItemStack(Items.EMERALD, chart.route().emeralds()),
                    new ItemStack(Items.COMPASS), map, merchant instanceof WanderingTrader ? 1 : 4, 5, .05f));
                offered.add(chart.route().target());
                merchant.getPersistentData().putBoolean(OFFER_FLAG, true);
            });
        }
        if (offered.isEmpty()) showAreaLead(event,level,origin,crystalCapable);
        else if (crystalCapable && !offered.contains(CRYSTAL)) showCrystalQuestion(event,level,origin);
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
        if(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)clearLead(p.serverLevel(),p.getUUID());
    }
    @SubscribeEvent public static void leadDimension(net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p){var old=p.getServer().getLevel(e.getFrom());if(old!=null)clearLead(old,p.getUUID());}
    }
    @SubscribeEvent public static void leadDeath(net.minecraftforge.event.entity.living.LivingDeathEvent e){
        if(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)clearLead(p.serverLevel(),p.getUUID());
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
