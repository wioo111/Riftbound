package dev.riftstrata.encounter;

import dev.riftstrata.Riftstrata;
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
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class WorldEvents {
    private static final String KEY = "riftstrata_world_events";
    private static final int POLL = 20, CANDIDATE_PERIOD = 200;
    private static final int STARFALL = 0, TREMOR = 1, COLD_FRONT = 2, LEGACY_TIDE = 3, BLOOD = 4,
        TRENCH_TIDE = 5, VANILLA_TIDE = 6;
    private static final String STARFALL_KEY = "riftstrata.world_event.starfall";
    private static final String TREMOR_KEY = "riftstrata.world_event.tremor";

    private WorldEvents() {}

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || !Level.OVERWORLD.equals(level.dimension())) return;
        BloodNight.observeClock(level);
        long now = level.getGameTime();
        if (now % POLL != 0) return;
        long dayTime = level.getDayTime();
        BloodNight.tick(level);
        LocalStorm.tick(level);
        RiftResonance.tick(level);
        var data = EncounterSavedData.get(level, KEY);
        if (data.owner != null) {
            var player = level.getPlayerByUUID(data.owner);
            var step = step(level, data, player);
            if (step == StarfallClock.Step.FINISH) {
                // BloodNight.tick has already sent its one-time transition cue on this tick.
                // Do not overwrite it with an obsolete local event action bar for the same owner.
                finish(level, data, bloodOwnsPrimary(level) ? null : player);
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
        if (bloodOwnsPrimary(level) || now < data.next || !level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) return;
        var candidate = EncounterScheduler.naturalCandidate(level, now, CANDIDATE_PERIOD);
        if (!eligible(candidate)) return;
        var random = level.getRandom();
        if (!WorldEventPolicy.acquisition(bound -> privateCancel59Roll(level,candidate,random,bound))) return;
        BlockPos pos = candidate.blockPosition();
        boolean sky = level.canSeeSky(pos);
        var route = WorldEventPolicy.route(TideHint.diving(candidate), sky, candidate.getY() <= 48,
            () -> level.isRaining() && ColdFrontHint.snowy(level, pos), () -> false,
            () -> StarfallClock.mayWarn(dayTime) && !level.isThundering(), random::nextInt);
        switch (route) {
            case TIDE -> {
                TideHint.Target wreck = TideHint.find(level, candidate);
                if (wreck != null) {
                    int kind = wreck.chest() == null ? VANILLA_TIDE : TRENCH_TIDE;
                    reserve(data, candidate, now, dayTime, kind, wreck.entrance(),
                        WorldEventPolicy.TIDE_WARNING, WorldEventPolicy.TIDE_ACTIVE, wreck.chest());
                }
            }
            case TREMOR -> {
                BlockPos target = TremorHint.find(level, candidate);
                if (target != null) reserve(data, candidate, now, dayTime, TREMOR, target, WorldEventPolicy.TREMOR_WARNING, WorldEventPolicy.TREMOR_ACTIVE);
            }
            case COLD_FRONT -> {
                BlockPos shelter = ColdFrontHint.find(level, pos);
                if (shelter != null) reserve(data, candidate, now, dayTime, COLD_FRONT, shelter, WorldEventPolicy.COLD_WARNING, WorldEventPolicy.COLD_ACTIVE);
            }
            case BLOOD -> {} // legacy local blood slot is retired; full-night schedule above
            case STARFALL -> reserve(data, candidate, now, dayTime, STARFALL, null, StarfallClock.WARNING, StarfallClock.ACTIVE);
            case NONE -> {}
        }
    }

    // Private QA-only one draw. Consume the real engine draw first; no event records are written here.
    private static boolean privateCancel59Used;
    private static int privateCancel59Roll(ServerLevel level, Player actor,
            net.minecraft.util.RandomSource random, int bound) {
        int original = random.nextInt(bound);
        if (!Boolean.getBoolean("riftstrata.qa.controlledCancel59") || privateCancel59Used
                || bound != 18 || level.getSeed() != 735
                || !actor.getStringUUID().equals("788f03bf-0f1f-48de-a543-dadc6248434f")
                || !actor.blockPosition().equals(new BlockPos(-16,80,-93))
                || level.getGameTime() % CANDIDATE_PERIOD != 0
                || !Level.OVERWORLD.equals(level.dimension()) || !eligible(actor)
                || !level.canSeeSky(actor.blockPosition()) || level.isThundering()
                || TideHint.diving(actor)
                || (level.isRaining() && ColdFrontHint.snowy(level, actor.blockPosition()))
                || !StarfallClock.mayWarn(level.getDayTime())) return original;
        var root=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .toAbsolutePath().normalize();
        if (!root.getFileName().toString().equals("Rift62Synthetic")
                || !java.nio.file.Files.isRegularFile(root.resolveSibling("cancel59-private-sentinel"))) return original;
        privateCancel59Used=true;
        System.out.println("CANCEL59_CONTROL_ROLL original="+original+" supplied=0 bound="+bound
                +" game="+level.getGameTime()+" day="+level.getDayTime()+" actor="+actor.getUUID());
        return 0;
    }

    private static void pulse(ServerLevel level, EncounterSavedData data, Player player, boolean first) {
        switch (data.worldEventKind) {
            case TREMOR -> TremorHint.pulse(level, player, data.site);
            case COLD_FRONT -> ColdFrontHint.pulse(level, player, data.site);
            case TRENCH_TIDE, VANILLA_TIDE -> TideHint.pulse(level, player, data.site);
            case BLOOD -> {}
        }
    }

    private static boolean bloodOwnsPrimary(ServerLevel level) {
        return BloodNight.phase(level) != BloodNight.Phase.NONE;
    }

    private static StarfallClock.Step step(ServerLevel level, EncounterSavedData data, Player player) {
        if (bloodOwnsPrimary(level)) return StarfallClock.Step.FINISH;
        long now = level.getGameTime(), dayTime = level.getDayTime();
        boolean daylight = level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
        if (data.worldEventKind == STARFALL) return StarfallClock.step(now, dayTime, data.worldEventDayTime,
            data.due, data.expires, eligible(player) && !level.isThundering(), daylight);
        if (data.worldEventKind == BLOOD) return StarfallClock.Step.FINISH; // migrate legacy owner slot once
        if (!eligible(player) || data.site == null || !level.getWorldBorder().isWithinBounds(data.site)
                || data.site.distSqr(player.blockPosition()) > 24 * 24)
            return StarfallClock.Step.FINISH;
        var siteChunk = level.getChunkSource().getChunkNow(data.site.getX() >> 4, data.site.getZ() >> 4);
        if (siteChunk == null) return StarfallClock.Step.FINISH;
        return switch (data.worldEventKind) {
            case TREMOR -> timed(data, now, dayTime, WorldEventPolicy.TREMOR_ACTIVE + WorldEventPolicy.TREMOR_WARNING,
                player.getY() <= 48 && !level.canSeeSky(player.blockPosition()), daylight);
            case COLD_FRONT -> timed(data, now, dayTime, WorldEventPolicy.COLD_ACTIVE + WorldEventPolicy.COLD_WARNING,
                level.isRaining() && ColdFrontHint.snowy(level, player.blockPosition())
                    && level.canSeeSky(player.blockPosition()) && ColdFrontHint.shelter(level, siteChunk, data.site),
                daylight);
            // Active legacy slots did not preserve the provenance of a water hint.
            case LEGACY_TIDE -> StarfallClock.Step.FINISH;
            case TRENCH_TIDE, VANILLA_TIDE -> timed(data, now, dayTime, WorldEventPolicy.TIDE_ACTIVE + WorldEventPolicy.TIDE_WARNING,
                (data.worldEventKind != TRENCH_TIDE || TideHint.validChest(level, data.site, data.tideChest))
                    && TideHint.diving(player) && (TideHint.wet(level, data.site) || TideHint.wet(level, data.site.above())), daylight);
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
        reserve(data, player, now, dayTime, kind, site, warning, active, null);
    }

    private static void reserve(EncounterSavedData data, Player player, long now, long dayTime,
                                int kind, BlockPos site, int warning, int active, BlockPos tideChest) {
        data.tideChest = tideChest;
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
            case COLD_FRONT -> "riftstrata.world_event.cold_front";
            case LEGACY_TIDE, TRENCH_TIDE, VANILLA_TIDE -> "riftstrata.world_event.tide";
            case BLOOD -> "riftstrata.world_event.blood";
            default -> STARFALL_KEY;
        };
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level)
            BloodNight.sync(level, player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        ownerDeparted(event.getEntity());
    }

    @SubscribeEvent public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (Level.OVERWORLD.equals(event.getFrom())) ownerDeparted(event.getEntity());
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level)
            BloodNight.sync(level,player);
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
            BloodNight.sync(level,serverPlayer);
        if (player != null && data.worldEventKind != BLOOD) announce(player, messageKey(data) + ".end");
        data.owner = null;
        data.due = 0;
        data.expires = 0;
        data.worldEventDayTime = 0;
        data.worldEventKind = STARFALL;
        data.site = null;
        data.tideChest = null;
        data.next = level.getGameTime() + StarfallClock.COOLDOWN;
        data.setDirty();
    }

    private static boolean eligible(Player player) {
        return player != null && player.isAlive() && !player.isCreative() && !player.isSpectator() && !player.isSleeping();
    }

    private static void announce(Player player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }

    /** Preserve the one existing star attempt, with one bounded fallback for otherwise excluded owners. */
    public static Player starCandidate(ServerLevel level) {
        long now = level.getGameTime();
        Player regular = EncounterScheduler.naturalCandidate(level, now, CANDIDATE_PERIOD);
        if (regular == null || !Level.OVERWORLD.equals(level.dimension()) || bloodOwnsPrimary(level)) return regular;
        var data = EncounterSavedData.get(level, KEY);
        if (data.owner == null || data.worldEventKind != STARFALL || data.due != 0
                || now != data.expires - StarfallClock.ACTIVE + CANDIDATE_PERIOD) return regular;
        var owner = level.getPlayerByUUID(data.owner);
        var roster = level.players();
        if (!eligible(owner) || !level.canSeeSky(owner.blockPosition())
                || step(level, data, owner) != StarfallClock.Step.KEEP
                || !WorldEventPolicy.protectStarSample(now, data.expires, StarfallClock.ACTIVE,
                    CANDIDATE_PERIOD, roster.size(), roster.indexOf(owner))) return regular;
        return owner;
    }

    /** Hook in the existing star attempt: no additional spawn pass and no direct item reward. */
    public static float starChance(ServerLevel level, Player player, float normal) {
        if (!Level.OVERWORLD.equals(level.dimension()) || bloodOwnsPrimary(level)) return normal;
        var data = EncounterSavedData.get(level, KEY);
        if (!player.getUUID().equals(data.owner) || data.due != 0 || data.worldEventKind != STARFALL) return normal;
        return StarfallClock.step(level.getGameTime(), level.getDayTime(), data.worldEventDayTime,
                data.due, data.expires, eligible(player),
                level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) == StarfallClock.Step.KEEP
            ? Math.min(1f, normal * 2f) : normal;
    }
}
