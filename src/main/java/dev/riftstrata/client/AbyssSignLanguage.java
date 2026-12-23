package dev.riftstrata.client;

import com.mojang.logging.LogUtils;
import dev.riftstrata.Riftstrata;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.slf4j.Logger;

/** Vanilla SignText caches shaped lines across language reloads. Only clear our translated clues. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID, value = Dist.CLIENT)
public final class AbyssSignLanguage {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<LevelChunk> LOADED = Collections.newSetFromMap(new WeakHashMap<>());
    private static Field visualOrder = findRenderCache();
    private static Language previous = Language.getInstance();

    private AbyssSignLanguage() {}

    private static Field findRenderCache() {
        try {
            // Forge maps this stable 1.20.1 SRG name in both development and production.
            return ObfuscationReflectionHelper.findField(SignText.class, "f_276467_");
        } catch (RuntimeException e) {
            LOG.warn("Riftstrata clue sign render cache unavailable; reloading its chunk will refresh the text", e);
            return null;
        }
    }

    @SubscribeEvent public static void load(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ClientLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> {
            if (client.level == level) LOADED.add(chunk);
        });
    }

    @SubscribeEvent public static void unload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel && event.getChunk() instanceof LevelChunk chunk)
            Minecraft.getInstance().execute(() -> LOADED.remove(chunk));
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Language current = Language.getInstance();
        if (previous == current) return;
        previous = current;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || visualOrder == null) return;
        // No world/chunk lookups or full block scan: one pass over the already loaded client BE maps.
        for (LevelChunk chunk : LOADED) {
            if (chunk.getLevel() != level) continue;
            for (var blockEntity : chunk.getBlockEntities().values()) {
                if (!(blockEntity instanceof SignBlockEntity sign) || sign.isRemoved()) continue;
                invalidate(sign.getFrontText());
                invalidate(sign.getBackText());
            }
        }
    }

    private static void invalidate(SignText text) {
        if (visualOrder == null) return;
        for (int i = 0; i < 4; ++i) {
            if (owned(text.getMessage(i, false).getContents()) || owned(text.getMessage(i, true).getContents())) {
                try {
                    visualOrder.set(text, null);
                } catch (IllegalAccessException | RuntimeException e) {
                    LOG.warn("Cannot reset Riftstrata clue sign render cache; reloading its chunk will refresh the text", e);
                    visualOrder = null;
                }
                return;
            }
        }
    }

    private static boolean owned(Object contents) {
        if (!(contents instanceof TranslatableContents translated)) return false;
        String key = translated.getKey();
        return key.startsWith("riftstrata.abyss.sign.")
            || key.startsWith("riftstrata.wayfinding.short.")
            || key.startsWith("riftstrata.wayfinding.sign.");
    }
}
