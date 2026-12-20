package dev.riftbound.world.echoes;

import dev.riftbound.Riftbound;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Reveals an open existing bypass after a committed, managed court duel. Never changes the route itself. */
@Mod.EventBusSubscriber(modid = Riftbound.ID)
public final class CourtVictoryEcho {
    private static final ResourceLocation LORD = new ResourceLocation(Riftbound.ID, "court_lord");
    private static final int MAX_PENDING = 8, MAX_COURTS = 256;
    private static final WeakHashMap<ServerLevel, LinkedHashMap<UUID, Death>> PENDING = new WeakHashMap<>();

    private CourtVictoryEcho() {}

    private record Death(UUID killer, long checkAt) {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void deathEvent(LivingDeathEvent event) {
        var actor = event.getEntity();
        if (!(actor.level() instanceof ServerLevel level) || !CourtBypassRoom.REALM.equals(level.dimension().location())
                || !LORD.equals(EntityType.getKey(actor.getType()))
                || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || !eligible(level, player)) return;
        var pending = PENDING.computeIfAbsent(level, k -> new LinkedHashMap<>());
        if (pending.size() < MAX_PENDING) pending.putIfAbsent(actor.getUUID(),
            new Death(player.getUUID(), level.getGameTime() + 1));
    }

    @SubscribeEvent public static void checkCommitted(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var pending = PENDING.get(level);
        if (pending == null) return;
        long now = level.getGameTime();
        for (var it = pending.entrySet().iterator(); it.hasNext();) {
            var item = it.next();
            var death = item.getValue();
            if (now < death.checkAt()) continue;
            it.remove();
            if (now != death.checkAt() || !(level.getEntity(item.getKey()) instanceof LivingEntity actor)
                    || !LORD.equals(EntityType.getKey(actor.getType())) || actor.getPose() != Pose.DYING
                    || !(level.getPlayerByUUID(death.killer()) instanceof ServerPlayer player)
                    || !eligible(level, player)) continue;
            var nativeTag = actor.saveWithoutId(new CompoundTag());
            if (!nativeTag.getBoolean("CourtManaged") || !nativeTag.contains("CourtHome", Tag.TAG_LONG)) continue;
            BlockPos home = BlockPos.of(nativeTag.getLong("CourtHome"));
            var piece = CourtBypassRoom.resolve(level, home, CourtBypassLine.FOREFRONT);
            if (piece == null || player.distanceToSqr(home.getX()+.5, home.getY()+.5, home.getZ()+.5) > 32*32) continue;
            var data = Data.get(level);
            if (!data.claim(home, actor.getUUID())) continue;
            data.setDirty();
            if (CourtBypassRoom.open(level, piece)) signal(level, player, piece, data, home);
        }
        if (pending.isEmpty()) PENDING.remove(level);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void revisit(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !CourtBypassRoom.REALM.equals(level.dimension().location())
                || !(event.getEntity() instanceof ServerPlayer player) || !eligible(level, player)
                || event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()) return;
        var pos = event.getPos();
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || !chunk.getBlockState(pos).is(Blocks.SEA_LANTERN)) return;
        var piece = CourtBypassRoom.resolve(level, pos, CourtBypassLine.LAMP);
        if (piece == null) return;
        var data = Data.get(level);
        var home = CourtBypassRoom.world(piece, CourtBypassLine.FOREFRONT);
        if (!data.courts.containsKey(home)
                || level.getGameTime() < data.nextSignal.getOrDefault(home, 0L)
                || !CourtBypassRoom.open(level, piece)) return;
        signal(level, player, piece, data, home);
    }

    private static boolean eligible(ServerLevel level, ServerPlayer player) {
        return player.level() == level && !(player instanceof FakePlayer) && player.isAlive()
            && !player.isCreative() && !player.isSpectator();
    }

    private static void signal(ServerLevel level, ServerPlayer player,
                               net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece piece, Data data, BlockPos home) {
        data.nextSignal.put(home, level.getGameTime() + 60);
        CourtBypassRoom.signal(level, piece);
        player.displayClientMessage(Component.translatable("riftbound.world_echo.court_bypass"), true);
    }

    private static final class Data extends SavedData {
        final Map<BlockPos, UUID> courts = new LinkedHashMap<>();
        final Map<BlockPos, Long> nextSignal = new LinkedHashMap<>();

        static Data get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(Data::load, Data::new, "riftbound_court_bypass_echo");
        }

        boolean claim(BlockPos home, UUID victory) {
            return courts.size() < MAX_COURTS && !courts.containsValue(victory)
                && courts.putIfAbsent(home, victory) == null;
        }

        static Data load(CompoundTag tag) {
            var data = new Data();
            var entries = tag.getList("Courts", Tag.TAG_COMPOUND);
            if (entries.size() > MAX_COURTS) return data;
            var possible = new LinkedHashMap<BlockPos, UUID>();
            var seenWins = new HashSet<UUID>();
            var ambiguousHomes = new HashSet<BlockPos>();
            var ambiguousWins = new HashSet<UUID>();
            for (int i = 0; i < entries.size(); i++) {
                var entry = entries.getCompound(i);
                if (!entry.contains("Home", Tag.TAG_LONG) || !entry.hasUUID("Victory")) continue;
                var home = BlockPos.of(entry.getLong("Home"));
                var victory = entry.getUUID("Victory");
                if (possible.putIfAbsent(home, victory) != null) ambiguousHomes.add(home);
                if (!seenWins.add(victory)) ambiguousWins.add(victory);
            }
            // A conflicting row cannot authorize either location. Keep unambiguous sites.
            possible.forEach((home, victory) -> {
                if (!ambiguousHomes.contains(home) && !ambiguousWins.contains(victory))
                    data.courts.put(home, victory);
            });
            return data;
        }

        @Override public CompoundTag save(CompoundTag tag) {
            var entries = new ListTag();
            courts.forEach((home, victory) -> {
                var entry = new CompoundTag();
                entry.putLong("Home", home.asLong());
                entry.putUUID("Victory", victory);
                entries.add(entry);
            });
            tag.put("Courts", entries);
            return tag;
        }
    }
}
