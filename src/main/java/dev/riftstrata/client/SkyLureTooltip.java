package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.SkyLure;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Riftstrata.ID, value = Dist.CLIENT)
public final class SkyLureTooltip {
    private SkyLureTooltip() {}

    @SubscribeEvent public static void onTooltip(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof SkyLure) || !Screen.hasShiftDown()) return;
        var tooltip = event.getToolTip();
        for (int i=0; i<tooltip.size(); i++) {
            if (tooltip.get(i).getContents() instanceof TranslatableContents text
                    && text.getKey().equals("item.riftstrata.sky_lure.hint")) {
                tooltip.set(i, Component.translatable("item.riftstrata.sky_lure.conditions")
                    .withStyle(ChatFormatting.GRAY));
                return;
            }
        }
    }
}
