package dev.riftstrata.progression;

import dev.riftstrata.Riftstrata;
import net.minecraft.advancements.Advancement;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ServerAdvancementManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class FirstJoinGuide {
    private static final String ROOT = "start";
    private static final String[][] ROWS = {
        { "first_tools", "grow_stronger", "signs_in_night" },
        { "first_exploration", "corruption_and_crimson", "echoes_of_deep" },
        { "visitors_in_snow", "shadow_over_peaks", "edge_of_lava_sea" },
        { "far_rift", "lost_court", "where_giants_dwell" }
    };

    private FirstJoinGuide() {}

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        // Vanilla computes positions on reload and sends them in DisplayInfo. Override only
        // journal coordinates before that sync; sibling load order is not guaranteed.
        var manager = event.getPlayerList().getServer().getAdvancements();
        place(page(manager, ROOT), 0, (ROWS.length - 1) / 2.0F);
        for (int row = 0; row < ROWS.length; row++) {
            for (int column = 0; column < ROWS[row].length; column++) {
                place(page(manager, ROWS[row][column]), column + 1, row);
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
            || player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) return;
        var tracker = player.getAdvancements();
        var manager = player.server.getAdvancements();
        var start = page(manager, ROOT);
        if (start == null) return;
        boolean firstJoin = tracker.award(start, "open");
        for (String[] row : ROWS) {
            for (String chapter : row) {
                var advancement = page(manager, chapter);
                if (advancement != null) tracker.award(advancement, "open");
            }
        }
        if (firstJoin) player.sendSystemMessage(Component.translatable("riftstrata.guide.welcome",
            Component.keybind("key.advancements")));
    }

    private static Advancement page(ServerAdvancementManager manager, String id) {
        return manager.getAdvancement(new ResourceLocation(Riftstrata.ID, "guide/" + id));
    }

    private static void place(Advancement advancement, float x, float y) {
        if (advancement != null && advancement.getDisplay() != null) {
            advancement.getDisplay().setLocation(x, y);
        }
    }
}
