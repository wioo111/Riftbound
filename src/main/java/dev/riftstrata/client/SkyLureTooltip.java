package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.progression.PlayerProgression;
import dev.riftstrata.wyrm.AbyssalFocus;
import java.util.List;
import java.util.Map;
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
    private record Text(String hint, String detail, List<String> detailLines) {
        private Text(String hint, String detail) { this(hint, detail, List.of()); }
    }
    private static final Map<String, Text> SUMMON_TEXT = Map.ofEntries(
        Map.entry("item.riftstrata.suspicious_lens", new Text("item.riftstrata.suspicious_lens.hint", "item.riftstrata.suspicious_lens.hint_detail", List.of(
            "item.riftstrata.suspicious_lens.hint_detail_2",
            "item.riftstrata.suspicious_lens.hint_detail_3"))),
        Map.entry("item.riftstrata.worm_food", new Text("item.riftstrata.worm_food.hint", "item.riftstrata.worm_food.hint_detail", List.of(
            "item.riftstrata.worm_food.hint_detail_2",
            "item.riftstrata.worm_food.hint_detail_3"))),
        Map.entry("item.riftstrata.hostile_flare", new Text("item.riftstrata.hostile_flare.hint", "item.riftstrata.hostile_flare.hint_detail", List.of(
            "item.riftstrata.hostile_flare.hint_detail_stance",
            "item.riftstrata.hostile_flare.hint_detail_site",
            "item.riftstrata.hostile_flare.hint_detail_busy"))),
        Map.entry("item.riftstrata.slime_crown", new Text("riftstrata.king_slime.crown_hint", "riftstrata.king_slime.crown_hint_detail", List.of(
            "riftstrata.king_slime.crown_hint_detail_2",
            "riftstrata.king_slime.crown_hint_detail_3"))),
        Map.entry("item.riftstrata.mechanical_worm", new Text("item.riftstrata.mechanical_worm.hint", "item.riftstrata.mechanical_worm.hint_detail", List.of(
            "item.riftstrata.mechanical_worm.hint_detail_2",
            "item.riftstrata.mechanical_worm.hint_detail_3",
            "item.riftstrata.mechanical_worm.hint_detail_4"))),
        Map.entry("item.riftstrata.celestial_sigil", new Text("riftstrata.moon.sigil_hint", "riftstrata.moon.sigil_hint_detail", List.of(
            "riftstrata.moon.sigil_hint_detail_2",
            "riftstrata.moon.sigil_hint_detail_3"))),
        Map.entry("item.riftstrata.sky_lure", new Text("item.riftstrata.sky_lure.hint", "item.riftstrata.sky_lure.conditions", List.of(
            "item.riftstrata.sky_lure.conditions_position",
            "item.riftstrata.sky_lure.conditions_space",
            "item.riftstrata.sky_lure.conditions_nearby"))),
        Map.entry("item.riftstrata.frost_sigil", new Text("riftstrata.sigil.hint", "riftstrata.sigil.hint_detail", List.of(
            "riftstrata.sigil.hint_detail_2",
            "riftstrata.sigil.hint_detail_3"))),
        Map.entry("item.riftstrata.bloody_spine", new Text("item.riftstrata.bloody_spine.hint", "item.riftstrata.bloody_spine.hint_detail", List.of(
            "item.riftstrata.bloody_spine.hint_detail_2",
            "item.riftstrata.bloody_spine.hint_detail_3"))),
        Map.entry("item.riftstrata.abyssal_conch", new Text("item.riftstrata.abyssal_conch.hint", "item.riftstrata.abyssal_conch.hint_detail", List.of(
            "item.riftstrata.abyssal_conch.hint_detail_2",
            "item.riftstrata.abyssal_conch.hint_detail_3",
            "item.riftstrata.abyssal_conch.hint_detail_4")))
    );
    private static final Map<String, String> ITEM_DETAILS = Map.of(
        "item.riftstrata.life_crystal", "riftstrata.progression.life_full_hint",
        "item.riftstrata.mana_crystal", "riftstrata.progression.mana_full_hint",
        "item.riftstrata.rift_wing", "riftstrata.progression.wing_restrictions",
        "item.riftstrata.iris_focus", "riftstrata.progression.iris_shared_cooldown"
    );

    private SkyLureTooltip() {}

    @SubscribeEvent public static void onTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        String item = stack.getItem().getDescriptionId(stack);
        boolean detail = Screen.hasShiftDown();
        var tooltip = event.getToolTip();
        if (stack.getItem() instanceof AbyssalFocus) {
            tooltip.add(Component.translatable("item.riftstrata.abyssal_focus.hint").withStyle(ChatFormatting.GRAY));
            if (detail) {
                tooltip.add(Component.translatable("item.riftstrata.abyssal_focus.conditions").withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.translatable("item.riftstrata.abyssal_focus.cost",
                    PlayerProgression.castCost(stack, AbyssalFocus.BASE_MANA),
                    Double.toString(AbyssalFocus.COOLDOWN_TICKS / 20.0)).withStyle(ChatFormatting.GRAY));
            } else {
                tooltip.add(Component.translatable("riftstrata.tooltip.shift_details").withStyle(ChatFormatting.DARK_GRAY));
            }
            return;
        }
        String itemDetail = ITEM_DETAILS.get(item);
        if (itemDetail != null) {
            tooltip.add(Component.translatable(detail ? itemDetail : "riftstrata.tooltip.shift_details")
                .withStyle(detail ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
            return;
        }
        Text copy = SUMMON_TEXT.get(item);
        if (copy == null) return;
        for (int i = 0; i < tooltip.size(); i++) {
            var line = tooltip.get(i);
            if (line.getContents() instanceof TranslatableContents text && text.getKey().equals(copy.hint())) {
                if (detail) {
                    tooltip.set(i, Component.translatable(copy.detail()).withStyle(line.getStyle()));
                    appendDetails(tooltip, i + 1, copy, line.getStyle());
                } else {
                    tooltip.add(i + 1, shiftConditions());
                }
                return;
            }
        }
        var first = Component.translatable(detail ? copy.detail() : copy.hint()).withStyle(ChatFormatting.GRAY);
        tooltip.add(first);
        if (detail) appendDetails(tooltip, tooltip.size(), copy, first.getStyle());
        else tooltip.add(shiftConditions());
    }

    private static Component shiftConditions() {
        return Component.translatable("riftstrata.tooltip.shift_conditions").withStyle(ChatFormatting.DARK_GRAY);
    }

    private static void appendDetails(List<Component> tooltip, int index, Text copy, net.minecraft.network.chat.Style style) {
        for (String key : copy.detailLines()) tooltip.add(index++, Component.translatable(key).withStyle(style));
    }
}
