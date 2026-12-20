package dev.riftstrata.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.encounter.BloodNightNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Local cosmetic tint drawn on the vanilla moon phase. Doesn't replace the sky or weather. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID, value = Dist.CLIENT)
public final class BloodNightSky {
    private static final ResourceLocation MOON = new ResourceLocation("textures/environment/moon_phases.png");
    private static ClientLevel world;
    private static int owner;
    private static long expires;

    private BloodNightSky() {}

    public static void accept(BloodNightNetwork.View view) {
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null || view.playerId() != client.player.getId()) return;
        if (!view.active()) {
            clear();
            return;
        }
        world = client.level;
        owner = view.playerId();
        expires = client.level.getGameTime() + 140; // Safety expiry even if a termination packet never arrives.
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() == world) clear();
    }

    @SubscribeEvent public static void clonePlayer(ClientPlayerNetworkEvent.Clone event) {
        // A respawn can retain the client level as well as the numerical player id.
        clear();
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    private static void clear() {
        world = null;
        owner = 0;
        expires = 0;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || world == null) return;
        var client = Minecraft.getInstance();
        if (client.level != world || client.player == null || client.player.getId() != owner
                || !Level.OVERWORLD.equals(world.dimension()) || world.getGameTime() >= expires) {
            clear();
            return;
        }
        if (event.getCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE
                || world.getRainLevel(event.getPartialTick()) > .85f) return;
        long tick = Math.floorMod(world.getDayTime(), 24000L);
        if (tick < 13000 || tick > 22950) return;
        var poses = event.getPoseStack();
        poses.pushPose();
        var previous = RenderSystem.getShaderColor().clone();
        try {
            poses.mulPose(Axis.YP.rotationDegrees(-90f));
            poses.mulPose(Axis.XP.rotationDegrees(world.getTimeOfDay(event.getPartialTick()) * 360f));
            var matrix = poses.last().pose();
            int phase = world.getMoonPhase();
            float u = (phase % 4) / 4f, v = (phase / 4) / 2f;
            var buffer = Tesselator.getInstance().getBuilder();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(false);
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, MOON);
            RenderSystem.setShaderColor(1f, .2f, .22f, .84f * (1f - world.getRainLevel(event.getPartialTick())));
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buffer.vertex(matrix, -20f, -100f, 20f).uv(u + .25f, v + .5f).endVertex();
            buffer.vertex(matrix, 20f, -100f, 20f).uv(u, v + .5f).endVertex();
            buffer.vertex(matrix, 20f, -100f, -20f).uv(u, v).endVertex();
            buffer.vertex(matrix, -20f, -100f, -20f).uv(u + .25f, v).endVertex();
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            RenderSystem.setShaderColor(previous[0], previous[1], previous[2], previous[3]);
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            poses.popPose();
        }
    }
}
