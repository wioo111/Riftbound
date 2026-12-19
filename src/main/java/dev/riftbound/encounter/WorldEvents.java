package dev.riftbound.encounter;

import dev.riftbound.Riftbound;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One persisted Overworld slot, polled at 1 Hz; only its owner can receive an event bonus. */
@Mod.EventBusSubscriber(modid = Riftbound.ID)
public final class WorldEvents {
    private static final String KEY = "riftbound_world_events";
    private static final int POLL = 20, CANDIDATE_PERIOD = 200;

    private WorldEvents() {}

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || !Level.OVERWORLD.equals(level.dimension())) return;
        long now = level.getGameTime();
        if (now % POLL != 0) return;
        long dayTime = level.getDayTime();
        var data = EncounterSavedData.get(level, KEY);
        if (data.owner != null) {
            var player = level.getPlayerByUUID(data.owner);
            var step = StarfallClock.step(now, dayTime, data.worldEventDayTime, data.due, data.expires,
                eligible(player), level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT));
            if (step == StarfallClock.Step.FINISH) {
                finish(level, data, player);
            } else if (step == StarfallClock.Step.BEGIN) {
                data.due = 0;
                data.setDirty();
                announce(player, "riftbound.world_event.starfall.start");
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.AMBIENT, 1f, .68f);
            }
            return;
        }
        if (now < data.next || !StarfallClock.mayWarn(dayTime) ||
                !level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) return;
        var candidate = EncounterScheduler.naturalCandidate(level, now, CANDIDATE_PERIOD);
        if (!eligible(candidate) || level.isThundering() || !level.canSeeSky(candidate.blockPosition())
                || level.getRandom().nextInt(18) != 0) return;
        data.owner = candidate.getUUID();
        data.worldEventDayTime = dayTime;
        data.due = now + StarfallClock.WARNING;
        data.expires = data.due + StarfallClock.ACTIVE;
        data.setDirty();
        announce(candidate, "riftbound.world_event.starfall.warn");
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        ownerDeparted(event.getEntity());
    }

    @SubscribeEvent public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (Level.OVERWORLD.equals(event.getFrom())) ownerDeparted(event.getEntity());
    }

    private static void ownerDeparted(Player player) {
        var server = player.getServer();
        if (server == null) return;
        var level = server.overworld();
        var data = EncounterSavedData.get(level, KEY);
        if (player.getUUID().equals(data.owner)) finish(level, data, null);
    }

    private static void finish(ServerLevel level, EncounterSavedData data, Player player) {
        if (player != null) announce(player, "riftbound.world_event.starfall.end");
        data.owner = null;
        data.due = 0;
        data.expires = 0;
        data.next = level.getGameTime() + StarfallClock.COOLDOWN;
        data.setDirty();
    }

    private static boolean eligible(Player player) {
        return player != null && player.isAlive() && !player.isCreative() && !player.isSpectator() && !player.isSleeping();
    }

    private static void announce(Player player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }

    /** Hook in the existing star attempt: no additional spawn pass and no direct item reward. */
    public static float starChance(ServerLevel level, Player player, float normal) {
        if (!Level.OVERWORLD.equals(level.dimension())) return normal;
        var data = EncounterSavedData.get(level, KEY);
        if (!player.getUUID().equals(data.owner) || data.due != 0) return normal;
        return StarfallClock.step(level.getGameTime(), level.getDayTime(), data.worldEventDayTime,
                data.due, data.expires, eligible(player),
                level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) == StarfallClock.Step.KEEP
            ? Math.min(1f, normal * 2f) : normal;
    }
}
