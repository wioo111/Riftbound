package dev.riftbound.progression;

import dev.riftbound.Riftbound;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Riftbound.ID)
public final class FirstJoinGuide {
    private static final String ROOT = "guide/start";
    private static final String[] PAGES = { "first_tools", "grow_stronger", "first_exploration" };

    private FirstJoinGuide() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
            || player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) return;
        var tracker = player.getAdvancements();
        var manager = player.server.getAdvancements();
        var start = manager.getAdvancement(new ResourceLocation(Riftbound.ID, ROOT));
        if (start == null) return;
        boolean firstJoin = tracker.award(start, "open");
        for (String page : PAGES) {
            var advancement = manager.getAdvancement(new ResourceLocation(Riftbound.ID, "guide/" + page));
            if (advancement != null) tracker.award(advancement, "open");
        }
        if (firstJoin) player.sendSystemMessage(Component.translatable("riftbound.guide.welcome",
            Component.keybind("key.advancements")));
    }
}
