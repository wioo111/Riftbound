package dev.riftstrata.world.wildweapons;

import dev.riftstrata.Riftstrata;
import java.util.ArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Riftstrata.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WildWeaponsClient {
    private WildWeaponsClient() {}

    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WildWeapons.ARROW.get(), context -> new ArrowRenderer<WildArrow>(context) {
            @Override public ResourceLocation getTextureLocation(WildArrow arrow) {
                return new ResourceLocation(Riftstrata.ID, "textures/entity/wildweapons/"
                    + switch (arrow.kind()) {
                        case RINGING -> "ringing_arrow.png";
                        case SILVERLIGHT -> "silverlight_arrow.png";
                        case PIERCING -> "armor_piercing_arrow.png";
                    });
            }
        });
        event.registerEntityRenderer(WildWeapons.BOTTLE.get(), ThrownItemRenderer::new);
    }

    @SubscribeEvent public static void itemProperties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(WildWeapons.PALE_HUNTER.get(), new ResourceLocation("pull"), (stack, level, user, id) ->
                user == null || user.getUseItem() != stack ? 0f : (stack.getUseDuration() - user.getUseItemRemainingTicks()) / 20f);
            ItemProperties.register(WildWeapons.PALE_HUNTER.get(), new ResourceLocation("pulling"), (stack, level, user, id) ->
                user != null && user.isUsingItem() && user.getUseItem() == stack ? 1f : 0f);
            ItemProperties.register(WildWeapons.NIGHTWATCH.get(), new ResourceLocation("pull"), (stack, level, user, id) ->
                user == null || CrossbowItem.isCharged(stack) || user.getUseItem() != stack ? 0f
                    : (stack.getUseDuration() - user.getUseItemRemainingTicks()) / (float) CrossbowItem.getChargeDuration(stack));
            ItemProperties.register(WildWeapons.NIGHTWATCH.get(), new ResourceLocation("pulling"), (stack, level, user, id) ->
                user != null && user.isUsingItem() && user.getUseItem() == stack && !CrossbowItem.isCharged(stack) ? 1f : 0f);
            ItemProperties.register(WildWeapons.NIGHTWATCH.get(), new ResourceLocation("charged"), (stack, level, user, id) ->
                CrossbowItem.isCharged(stack) ? 1f : 0f);
            ItemProperties.register(WildWeapons.NIGHTWATCH.get(), new ResourceLocation("firework"), (stack, level, user, id) ->
                CrossbowItem.isCharged(stack) && CrossbowItem.containsChargedProjectile(stack, Items.FIREWORK_ROCKET) ? 1f : 0f);
        });
    }

    @Mod.EventBusSubscriber(modid = Riftstrata.ID, value = Dist.CLIENT)
    public static final class Copy {
        @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
            var item = event.getItemStack().getItem();
            if (!(item instanceof WildWeaponItems.Nightwatch || item instanceof WildWeaponItems.Gravedigger
                || item instanceof WildWeaponItems.FuneralBell || item instanceof WildWeaponItems.PaleHunter
                || item instanceof WildWeaponItems.Nameless || item instanceof WildWeaponItems.DeepWell
                || item instanceof WildWeaponItems.AshOath || item instanceof WildWeaponItems.Ammunition
                || item instanceof WildWeaponItems.Bottle)) return;
            String key = item.getDescriptionId();
            var lines = new ArrayList<Component>();
            if (!(item instanceof dev.riftstrata.HintedItem))
                lines.add(Component.translatable(key + ".hint").withStyle(ChatFormatting.GRAY));
            if (Screen.hasShiftDown()) lines.add(Component.translatable(key + ".detail").withStyle(ChatFormatting.DARK_AQUA));
            event.getToolTip().addAll(Math.min(1, event.getToolTip().size()), lines);
        }
    }
}
