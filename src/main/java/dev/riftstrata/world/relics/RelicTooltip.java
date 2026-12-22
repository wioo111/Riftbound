package dev.riftstrata.world.relics;

import dev.riftstrata.Riftstrata;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Riftstrata.ID, value = Dist.CLIENT)
public final class RelicTooltip {
    private RelicTooltip() {}

    @SubscribeEvent public static void details(ItemTooltipEvent event) {
        var item = event.getItemStack().getItem();
        if (!(item instanceof WildRelics.RelicItem)) return;
        var tooltip = event.getToolTip();
        for (int i = tooltip.size() - 1; i >= 0; i--) {
            if (!(tooltip.get(i).getContents() instanceof TranslatableContents text)
                || !text.getKey().equals("item.modifiers.offhand")) continue;
            while (i + 1 < tooltip.size() && tooltip.get(i + 1).getContents() instanceof TranslatableContents attr
                && attr.getKey().startsWith("attribute.modifier.")) tooltip.remove(i + 1);
            tooltip.remove(i);
            if (i > 0 && tooltip.get(i - 1).getString().isEmpty()) tooltip.remove(i - 1);
            break;
        }
        if (Screen.hasShiftDown()) {
            var key = item.getDescriptionId();
            for (String part : new String[]{".detail1", ".detail2"}) {
                for (String line : Component.translatable(key + part).getString().split("\\n"))
                    tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
            }
        } else {
            event.getToolTip().add(Component.translatable("riftstrata.tooltip.shift_details").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
