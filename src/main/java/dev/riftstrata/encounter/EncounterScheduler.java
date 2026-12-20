package dev.riftstrata.encounter;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/** Bounded warning, spawn, expiry and cooldown for one dimension-local encounter slot. */
public final class EncounterScheduler {
    public interface Rules {
        boolean canStart(ServerLevel level, Player player, boolean manual);
        BlockPos findSite(ServerLevel level, Player player);
        void warn(ServerLevel level, Player player, BlockPos site);
        Mob spawn(ServerLevel level, Player player, BlockPos site);
        void refund(Player player);
        default boolean needsOfflineRefund() { return true; }
        default void started(ServerLevel level, Player player, BlockPos site) {}
    }

    private static final int POLL = 20, NATURAL_POLL = 200;
    private final String key;
    private final Rules rules;
    private final int cooldown;
    private final int phase;

    public EncounterScheduler(String key, Rules rules, int cooldown) {
        this.key = key;
        this.rules = rules;
        this.cooldown = cooldown;
        this.phase = Math.floorMod(key.hashCode(), NATURAL_POLL);
    }

    public enum RequestResult { ACCEPTED, BUSY, CONDITIONS, NO_SITE }

    public boolean request(ServerLevel level, Player player, boolean manual) {
        return requestWithResult(level, player, manual) == RequestResult.ACCEPTED;
    }

    public RequestResult requestWithResult(ServerLevel level, Player player, boolean manual) {
        var data = EncounterSavedData.get(level, key);
        return request(level, player, manual, data, null);
    }

    /** A deliberate interaction at an already identified and validated world feature. */
    public boolean requestAt(ServerLevel level, Player player, BlockPos site) {
        if (site == null) return false;
        var data = EncounterSavedData.get(level, key);
        return level.getGameTime() >= data.next
            && request(level, player, true, data, site.immutable()) == RequestResult.ACCEPTED;
    }

    private RequestResult request(ServerLevel level, Player player, boolean manual, EncounterSavedData data, BlockPos site) {
        if (data.owner != null || data.active != null || manual && data.refund != null)
            return RequestResult.BUSY;
        if (!rules.canStart(level, player, manual)) return RequestResult.CONDITIONS;
        if (site == null) site = rules.findSite(level, player);
        if (site == null) return RequestResult.NO_SITE;
        data.owner = player.getUUID();
        data.site = site;
        data.manual = manual;
        data.due = level.getGameTime() + (manual ? 100 : 400);
        data.setDirty();
        rules.warn(level, player, site);
        return RequestResult.ACCEPTED;
    }

    public void tick(ServerLevel level) {
        long now = level.getGameTime();
        long phased = now + phase;
        if (phased % POLL != 0) return;
        var data = EncounterSavedData.get(level, key);
        if (data.refund != null) {
            var player = level.getServer().getPlayerList().getPlayer(data.refund);
            if (player != null && player.isAlive()) {
                rules.refund(player);
                data.refund = null;
                data.setDirty();
            }
        }
        if (data.active != null) {
            // An absent UUID may belong to an unloaded chunk. Keep the reservation.
            if ((now >= data.expires || level.getDifficulty() == Difficulty.PEACEFUL)
                    && level.getEntity(data.active) instanceof Mob mob) {
                mob.discard();
                finish(level, data);
            }
            return;
        }
        if (data.owner != null) {
            if (now < data.due) return;
            var player = level.getPlayerByUUID(data.owner);
            if (player == null && data.manual && rules.needsOfflineRefund() && now < data.due + 600) return;
            if (player != null && player.isAlive() && rules.canStart(level, player, data.manual)) {
                Mob mob = rules.spawn(level, player, data.site);
                if (mob != null && level.addFreshEntity(mob)) {
                    if (mob instanceof dev.riftstrata.Arrival.Summoned summoned) summoned.beginArrival();
                    data.active = mob.getUUID();
                    data.expires = now + 12000;
                    rules.started(level, player, data.site);
                    data.owner = null;
                    data.site = null;
                    data.setDirty();
                    return;
                }
            }
            if (data.manual) {
                if (player != null && player.isAlive()) rules.refund(player);
                else if (rules.needsOfflineRefund()) data.refund = data.owner;
            }
            finish(level, data);
            return;
        }
        if (now < data.next) return;
        Player candidate = naturalCandidate(level, phased, NATURAL_POLL);
        if (candidate != null) request(level, candidate, false, data, null);
    }

    /** Returns at most one rotating candidate on the supplied schedule. */
    public static Player naturalCandidate(ServerLevel level, long phasedTick, int period) {
        var players = level.players();
        if (phasedTick % period != 0 || players.isEmpty()) return null;
        return players.get((int) Math.floorMod(phasedTick / period, (long) players.size()));
    }

    public boolean owns(ServerLevel level, UUID id) {
        return id.equals(EncounterSavedData.get(level, key).active);
    }

    public void finish(ServerLevel level, UUID id) {
        var data = EncounterSavedData.get(level, key);
        if (id.equals(data.active)) finish(level, data);
    }

    private void finish(ServerLevel level, EncounterSavedData data) {
        data.active = null;
        data.owner = null;
        data.site = null;
        data.next = level.getGameTime() + cooldown;
        data.setDirty();
    }
}
