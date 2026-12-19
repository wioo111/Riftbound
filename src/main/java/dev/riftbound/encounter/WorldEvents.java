package dev.riftbound.encounter;

import dev.riftbound.Riftbound;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
    private static final int STARFALL = 0, TREMOR = 1, COLD_FRONT = 2, TIDE = 3, BLOOD = 4;
    private static final int TREMOR_WARNING = 100, TREMOR_ACTIVE = 500;
    private static final String STARFALL_KEY = "riftbound.world_event.starfall";
    private static final int COLD_WARNING = 100, COLD_ACTIVE = 700;
    private static final int TIDE_WARNING = 60, TIDE_ACTIVE = 400;
    private static final String TREMOR_KEY = "riftbound.world_event.tremor";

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
            var step = step(level, data, player);
            if (step == StarfallClock.Step.FINISH) {
                finish(level, data, player);
            } else if (step == StarfallClock.Step.BEGIN) {
                data.due = 0;
                data.setDirty();
                announce(player, messageKey(data) + ".start");
                if (data.worldEventKind != STARFALL) pulse(level, data, player, step == StarfallClock.Step.BEGIN);
                else level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.AMBIENT, 1f, .68f);
            } else if (step == StarfallClock.Step.KEEP && data.worldEventKind != STARFALL && (data.expires - now) % 100 == 0) {
                pulse(level, data, player, step == StarfallClock.Step.BEGIN);
            }
            return;
        }
        if (now < data.next || !level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) return;
        var candidate = EncounterScheduler.naturalCandidate(level, now, CANDIDATE_PERIOD);
        if (!eligible(candidate)) return;
        if (level.getRandom().nextInt(18) != 0) return;
        BlockPos pos = candidate.blockPosition();
        boolean sky = level.canSeeSky(pos);
        if (TideHint.diving(candidate)) {
            BlockPos wreck = TideHint.find(level, candidate);
            if (wreck != null) reserve(data, candidate, now, dayTime, TIDE, wreck, TIDE_WARNING, TIDE_ACTIVE);
        } else if (!sky && candidate.getY() <= 48) {
            BlockPos target = TremorHint.find(level, candidate);
            if (target != null) reserve(data, candidate, now, dayTime, TREMOR, target, TREMOR_WARNING, TREMOR_ACTIVE);
        } else if (sky && level.isRaining() && ColdFrontHint.snowy(level, pos)) {
            BlockPos shelter = ColdFrontHint.find(level, pos);
            if (shelter != null) reserve(data, candidate, now, dayTime, COLD_FRONT, shelter, COLD_WARNING, COLD_ACTIVE);
        } else if (sky && BloodNight.mayWarn(level) && level.getRandom().nextInt(4) == 0) {
            reserve(data, candidate, now, dayTime, BLOOD, null, BloodNight.WARNING, BloodNight.ACTIVE);
        } else if (sky && StarfallClock.mayWarn(dayTime) && !level.isThundering()) {
            reserve(data, candidate, now, dayTime, STARFALL, null, StarfallClock.WARNING, StarfallClock.ACTIVE);
        }
    }

    private static void pulse(ServerLevel level, EncounterSavedData data, Player player, boolean first) {
        switch (data.worldEventKind) {
            case TREMOR -> TremorHint.pulse(level, player, data.site);
            case COLD_FRONT -> ColdFrontHint.pulse(level, player, data.site);
            case TIDE -> TideHint.pulse(level, player, data.site);
            case BLOOD -> BloodNight.pulse(level, player, first);
        }
    }

    private static StarfallClock.Step step(ServerLevel level, EncounterSavedData data, Player player) {
        long now = level.getGameTime(), dayTime = level.getDayTime();
        boolean daylight = level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
        if (data.worldEventKind == STARFALL) return StarfallClock.step(now, dayTime, data.worldEventDayTime,
            data.due, data.expires, eligible(player), daylight);
        if (data.worldEventKind == BLOOD) return timed(data, now, dayTime, BloodNight.WARNING + BloodNight.ACTIVE,
            eligible(player) && BloodNight.allowed(level) && StarfallClock.night(dayTime) == StarfallClock.night(data.worldEventDayTime),
            daylight);
        if (!eligible(player) || data.site == null || data.site.distSqr(player.blockPosition()) > 24 * 24
                || level.getChunkSource().getChunkNow(data.site.getX() >> 4, data.site.getZ() >> 4) == null)
            return StarfallClock.Step.FINISH;
        return switch (data.worldEventKind) {
            case TREMOR -> timed(data, now, dayTime, TREMOR_ACTIVE + TREMOR_WARNING,
                player.getY() <= 48 && !level.canSeeSky(player.blockPosition()), daylight);
            case COLD_FRONT -> timed(data, now, dayTime, COLD_ACTIVE + COLD_WARNING,
                level.isRaining() && ColdFrontHint.snowy(level, player.blockPosition())
                    && level.canSeeSky(player.blockPosition()), daylight);
            case TIDE -> timed(data, now, dayTime, TIDE_ACTIVE + TIDE_WARNING, TideHint.diving(player)
                && (TideHint.wet(level, data.site) || TideHint.wet(level, data.site.above())), daylight);
            default -> StarfallClock.Step.FINISH;
        };
    }

    private static StarfallClock.Step timed(EncounterSavedData data, long now, long dayTime,
                                           int duration, boolean eligible, boolean daylight) {
        return StarfallClock.stepTimed(now, dayTime, data.worldEventDayTime,
            data.due, data.expires, data.expires - duration, eligible, daylight);
    }

    private static void reserve(EncounterSavedData data, Player player, long now, long dayTime,
                                int kind, BlockPos site, int warning, int active) {
        data.owner = player.getUUID();
        data.worldEventDayTime = dayTime;
        data.worldEventKind = kind;
        data.site = site;
        data.due = now + warning;
        data.expires = data.due + active;
        data.setDirty();
        announce(player, messageKey(data) + ".warn");
    }

    private static String messageKey(EncounterSavedData data) {
        return switch (data.worldEventKind) {
            case TREMOR -> TREMOR_KEY;
            case COLD_FRONT -> "riftbound.world_event.cold_front";
            case TIDE -> "riftbound.world_event.tide";
            case BLOOD -> "riftbound.world_event.blood";
            default -> STARFALL_KEY;
        };
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        ownerDeparted(event.getEntity());
    }

    @SubscribeEvent public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (Level.OVERWORLD.equals(event.getFrom())) ownerDeparted(event.getEntity());
    }

    // An immediate respawn can replace the actor between two polls while preserving its UUID.
    // Use Forge's definitive death-clone event, never a pre-commit LivingDeathEvent or inventory state.
    @SubscribeEvent public static void deathClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath() || !(event.getOriginal() instanceof ServerPlayer original)
                || !(event.getEntity() instanceof ServerPlayer replacement) || original == replacement
                || !original.getUUID().equals(replacement.getUUID())
                || original.getServer() == null || original.getServer() != replacement.getServer()
                || !Level.OVERWORLD.equals(original.level().dimension())) return;
        ownerDeparted(original);
    }

    private static void ownerDeparted(Player player) {
        var server = player.getServer();
        if (server == null) return;
        var level = server.overworld();
        var data = EncounterSavedData.get(level, KEY);
        if (player.getUUID().equals(data.owner)) finish(level, data, null);
    }

    private static void finish(ServerLevel level, EncounterSavedData data, Player player) {
        if (data.worldEventKind == BLOOD && player instanceof ServerPlayer serverPlayer)
            BloodNightNetwork.send(serverPlayer, false);
        if (player != null) announce(player, messageKey(data) + ".end");
        data.owner = null;
        data.due = 0;
        data.expires = 0;
        data.worldEventDayTime = 0;
        data.worldEventKind = STARFALL;
        data.site = null;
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
        if (!player.getUUID().equals(data.owner) || data.due != 0 || data.worldEventKind != STARFALL) return normal;
        return StarfallClock.step(level.getGameTime(), level.getDayTime(), data.worldEventDayTime,
                data.due, data.expires, eligible(player),
                level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) == StarfallClock.Step.KEEP
            ? Math.min(1f, normal * 2f) : normal;
    }
}
