package dev.riftstrata.world.longnight;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import dev.riftstrata.world.wayfinding.Wayfinding;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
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
    private static final int MAX_QUEUED = 24, WARM_EVERY = 40, REFRESH_DELAY = 4800;
    private static final Map<ServerLevel, WarmQueue> WARM = new WeakHashMap<>();

    private static final class WarmQueue {
        final LinkedHashMap<Long, BlockPos> pending = new LinkedHashMap<>();
        final LinkedHashMap<Long, Long> cooldown = new LinkedHashMap<>();
    }
    private VillageWaypointTrades() {}

    @SubscribeEvent
    public static void merchantJoined(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof AbstractVillager merchant
            && merchantTier(merchant) > 0) schedule(level, merchant.blockPosition());
    }

    private static int merchantTier(AbstractVillager merchant) {
        if (merchant instanceof WanderingTrader) return 4;
        if (merchant instanceof Villager villager && villager.getVillagerData().getProfession() == VillagerProfession.CARTOGRAPHER)
            return villager.getVillagerData().getLevel();
        return 0;
    }

    private static void schedule(ServerLevel level, BlockPos origin) {
        if (!level.hasChunkAt(origin)) return;
        WarmQueue queue = WARM.computeIfAbsent(level, ignored -> new WarmQueue());
        long region = ((long)(origin.getX() >> 8) << 32) ^ ((origin.getZ() >> 8) & 0xffffffffL);
        if (queue.pending.size() < MAX_QUEUED && queue.cooldown.getOrDefault(region, Long.MIN_VALUE) <= level.getGameTime())
            queue.pending.putIfAbsent(region, origin.immutable());
    }

    @SubscribeEvent
    public static void warm(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
            || Math.floorMod(level.getGameTime(), WARM_EVERY) != 0) return;
        WarmQueue queue = WARM.get(level);
        if (queue == null || queue.pending.isEmpty()) return;
        var take = queue.pending.entrySet().iterator();
        var item = take.next();
        long region = item.getKey();
        BlockPos origin = item.getValue();
        take.remove();
        if (!level.hasChunkAt(origin)) return;
        while (queue.cooldown.size() >= 4 * MAX_QUEUED) {
            var expired = queue.cooldown.keySet().iterator();
            expired.next(); expired.remove();
        }
        queue.cooldown.put(region, level.getGameTime() + REFRESH_DELAY);
        // Only a request receipt; N1 owns any deferred search and per-tick budgets.
        Wayfinding.request(level, origin, VillageWayfinding.CORRUPTION);
        ResourceLocation contextual = contextual(level, origin);
        if (!contextual.equals(VillageWayfinding.CORRUPTION)) Wayfinding.request(level, origin, contextual);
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
        schedule(level, origin);
        if (tier < 2) { showAreaLead(event, level, origin); return; }

        ResourceLocation preferred = contextual(level, origin);
        var candidates = VillageWayfinding.routes().stream().filter(r -> r.level() <= tier)
            .sorted(java.util.Comparator.comparingInt((VillageWayfinding.Route route) -> priority(route.target(), preferred)))
            .map(route -> VillageWayfinding.chart(level, origin, route.target()))
            .flatMap(java.util.Optional::stream).findFirst();
        if (candidates.isEmpty()) { showAreaLead(event, level, origin); return; }

        var offers = merchant.getOffers();
        if (offers.stream().anyMatch(o -> VillageWayfinding.mapTarget(o.getResult()) != null)) return;
        var chart = candidates.get();
        VillageWayfinding.newExplorationMap(level, origin, chart.route().target()).ifPresent(map ->
            offers.add(new MerchantOffer(new ItemStack(Items.EMERALD, chart.route().emeralds()),
                new ItemStack(Items.COMPASS), map, merchant instanceof WanderingTrader ? 1 : 4, 5, .05f)));
    }

    private static void showAreaLead(PlayerInteractEvent.EntityInteract event, ServerLevel level, BlockPos origin) {
        if (!event.getEntity().getItemInHand(event.getHand()).isEmpty()) return;
        var data = event.getEntity().getPersistentData();
        String key = "riftstrata:wayfinding_next_area_lead";
        if (data.getLong(key) > level.getGameTime()) return;
        data.putLong(key, level.getGameTime() + 100);
        event.getEntity().displayClientMessage(VillageWayfinding.areaLead(level, origin, VillageWayfinding.CORRUPTION), true);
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
