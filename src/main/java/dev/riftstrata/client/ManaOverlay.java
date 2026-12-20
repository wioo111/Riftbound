package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.progression.ProgressionContent;
import dev.riftstrata.progression.ProgressionNetwork.View;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Riftstrata.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ManaOverlay {
    private static final ResourceLocation STARS = new ResourceLocation(Riftstrata.ID, "textures/gui/mana_stars.png");
    private static final TagKey<Item> HUD_CASTERS = TagKey.create(Registries.ITEM, new ResourceLocation(Riftstrata.ID, "mana_hud_casters"));
    private static View current;
    private static long changed;
    private static boolean spent;

    private ManaOverlay() {}

    public static void accept(View view) {
        if (current == null || current.playerId() != view.playerId()) {
            changed = 0;
            spent = false;
        } else if (current.mana() != view.mana()) {
            changed = System.nanoTime();
            spent = view.mana() < current.mana();
        }
        current = view;
    }

    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ProgressionContent.STAR_ENTITY.get(), context -> new ThrownItemRenderer<>(context, 1.2f, true));
        event.registerEntityRenderer(ProgressionContent.BOLT.get(), context -> new ThrownItemRenderer<>(context, .75f, true));
    }

    @SubscribeEvent public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.MOUNT_HEALTH.id(), "mana", ManaOverlay::render);
    }

    private static boolean showsWhileHeld(ItemStack stack) {
        // This presentation-only tag does not widen enchanting or alter server-side mana regeneration.
        return ProgressionContent.isMagicItem(stack) || stack.is(HUD_CASTERS);
    }

    private static void render(ForgeGui gui, GuiGraphics graphics, float partial, int width, int height) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var view = current;
        if (minecraft.options.hideGui || player == null || player.isSpectator() || player.isCreative()
            || minecraft.getCameraEntity() != player || view == null || view.playerId() != player.getId()) return;
        if (view.manaCrystals() == 0 && view.maximum() == 20 && view.mana() == 20
            && !showsWhileHeld(player.getMainHandItem()) && !showsWhileHeld(player.getOffhandItem())) return;

        gui.setupOverlayRenderState(true, false);
        int stars = Mth.positiveCeilDiv(view.maximum(), 20);
        int right = width / 2 + 91;
        int elapsed = changed == 0 ? 250 : (int) Math.min(250, (System.nanoTime() - changed) / 1_000_000);
        for (int index = 0; index < stars; index++) {
            int x = right - 8 - (index % 10) * 8;
            int y = height - gui.rightHeight - (index / 10) * 10;
            int fill = Mth.clamp(Mth.positiveCeilDiv(Math.max(0, view.mana() - index * 20) * 7, 20), 0, 7);
            graphics.blit(STARS, x, y, 0, 0, 8, 8, 24, 8);
            if (fill > 0) {
                if (elapsed < 180 && index == (view.mana() - 1) / 20)
                    graphics.setColor(spent ? .79f : .86f, spent ? .83f : 1, 1, 1);
                graphics.blit(STARS, x, y + 7 - fill, 8, 7 - fill, 8, fill + 1, 24, 8);
                graphics.setColor(1, 1, 1, 1);
            }
        }
        gui.rightHeight += 10 * Mth.positiveCeilDiv(stars, 10);
    }

    @Mod.EventBusSubscriber(modid = Riftstrata.ID, value = Dist.CLIENT)
    public static final class Disconnect {
        @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
            current = null;
            changed = 0;
            spent = false;
        }
    }
}
