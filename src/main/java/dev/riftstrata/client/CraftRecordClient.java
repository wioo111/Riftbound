package dev.riftstrata.client;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Stop these jukebox streams on native client chunk removal, without altering vanilla song playback. */
@Mod.EventBusSubscriber(modid = "riftstrata", value = Dist.CLIENT)
public final class CraftRecordClient {
    private static final Set<String> RECORD_IDS = Set.of("record_snowline", "record_last_bell",
            "record_purple_earth", "record_sunken_ship", "record_stars_fall");
    private record Tracked(SoundInstance sound, net.minecraft.world.level.chunk.LevelChunk chunk) {}
    private static final Map<Long, Map<BlockPos, Tracked>> BY_CHUNK = new HashMap<>();
    private static int ticksUntilCheck;
    private static ClientLevel level;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlay(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound == null || sound.getSource() != SoundSource.RECORDS || sound.isRelative()
                || !"riftstrata".equals(sound.getLocation().getNamespace())
                || !RECORD_IDS.contains(sound.getLocation().getPath())) return;

        Minecraft client = Minecraft.getInstance();
        ClientLevel actualLevel = client.level;
        if (actualLevel == null) return;
        BlockPos pos = BlockPos.containing(sound.getX(), sound.getY(), sound.getZ());
        // Capture the exact SoundInstance that the normal jukebox and SoundEngine already share.
        // Do not wrap it: vanilla ejection stops by instance identity.
        client.execute(() -> {
            if (client.level != actualLevel) return;
            if (level != actualLevel) {
                BY_CHUNK.clear();
                level = actualLevel;
            }
            var chunkPos = new ChunkPos(pos);
            var original = actualLevel.getChunkSource().getChunk(chunkPos.x, chunkPos.z, ChunkStatus.FULL, false);
            if (original != null) BY_CHUNK.computeIfAbsent(chunkPos.toLong(), chunk -> new HashMap<>())
                    .put(pos, new Tracked(sound, original));
        });
    }

    @SubscribeEvent
    public static void onDrop(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ClientLevel actualLevel)) return;
        long key = event.getChunk().getPos().toLong();
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> {
            if (level != actualLevel) return;
            var local = BY_CHUNK.remove(key);
            if (local != null) local.values().forEach(tracked -> client.getSoundManager().stop(tracked.sound()));
        });
    }

    // ClientChunkCache.updateViewCenter can invalidate the old cache index before
    // a subsequent forget packet. Forge then emits no unload notification for
    // that slot. Resolve only the already tracked record positions, without
    // requesting chunks or scanning the world.
    @SubscribeEvent
    public static void verifyTrackedChunks(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || BY_CHUNK.isEmpty() || level == null) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level != level || client.isPaused() || ++ticksUntilCheck < 10) return;
        ticksUntilCheck = 0;
        var iterator = BY_CHUNK.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            long key = entry.getKey();
            var actual = level.getChunkSource().getChunk(ChunkPos.getX(key), ChunkPos.getZ(key), ChunkStatus.FULL, false);
            var sounds = entry.getValue().values().iterator();
            while (sounds.hasNext()) {
                var tracked = sounds.next();
                if (actual != tracked.chunk()) {
                    client.getSoundManager().stop(tracked.sound());
                    sounds.remove();
                }
            }
            if (entry.getValue().isEmpty()) iterator.remove();
        }
    }

    @SubscribeEvent
    public static void onLeave(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ClientLevel actualLevel)) return;
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> {
            if (level != actualLevel) return;
            for (var local : BY_CHUNK.values()) local.values().forEach(tracked -> client.getSoundManager().stop(tracked.sound()));
            BY_CHUNK.clear();
            level = null;
            ticksUntilCheck = 0;
        });
    }

    private CraftRecordClient() {}
}
