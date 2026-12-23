package dev.riftstrata.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.encounter.BloodNight;
import dev.riftstrata.encounter.BloodNightNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Local cosmetic tint drawn on the vanilla moon phase. Doesn't replace the sky or weather. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID, value = Dist.CLIENT)
public final class BloodNightSky {
    private static final ResourceLocation MOON = new ResourceLocation("textures/environment/moon_phases.png");
    private static final ResourceLocation MASK = new ResourceLocation(Riftstrata.ID, "dynamic/blood_moon_mask");
    private static volatile boolean maskReady;
    private static ClientLevel world;
    private static int owner;
    private static long expires;
    private static BloodNight.Phase phase = BloodNight.Phase.NONE;
    private static float previousStrength;
    private static long changedAt;

    private BloodNightSky() {}

    /** Vanilla's moon atlas has an opaque nearly black background. Use the
     * current resource pack atlas, subtract its unlit phase, and draw only the
     * lit moon pixels. No duplicated vanilla texture or per-frame conversion. */
    @Mod.EventBusSubscriber(modid = Riftstrata.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class MaskReload {
        @SubscribeEvent public static void register(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) resources -> {
                maskReady = false;
                try (var stream = resources.open(MOON); NativeImage moon = NativeImage.read(stream)) {
                    int width = moon.getWidth(), height = moon.getHeight();
                    if (width < 4 || height < 2 || width % 4 != 0 || height % 2 != 0) return;
                    NativeImage out = new NativeImage(width, height, false);
                    try {
                        int w = width / 4, h = height / 2;
                        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
                            int pixel = moon.getPixelRGBA(x,y);
                            int baseline = moon.getPixelRGBA(x % w,h + y % h);
                            int amount = Math.min(255, Math.max(0, (luma(pixel) - luma(baseline) - 4) * 255 / 75));
                            amount = amount * (pixel >>> 24) / 255;
                            out.setPixelRGBA(x,y,(amount << 24) | 0x00FFFFFF);
                        }
                    } catch (RuntimeException failure) {
                        out.close();
                        throw failure;
                    }
                    Runnable apply = () -> {
                        DynamicTexture texture = null;
                        try {
                            texture = new DynamicTexture(out);
                            Minecraft.getInstance().getTextureManager().register(MASK, texture);
                            maskReady = true;
                        } catch (RuntimeException failure) {
                            if (texture != null) texture.close(); else out.close();
                            com.mojang.logging.LogUtils.getLogger().warn("Unable to register blood moon mask",failure);
                        }
                    };
                    if (RenderSystem.isOnRenderThread()) apply.run(); else RenderSystem.recordRenderCall(apply::run);
                } catch (java.io.IOException | RuntimeException failure) {
                    com.mojang.logging.LogUtils.getLogger().warn("Unable to prepare blood moon mask",failure);
                }
            });
        }
    }

    private static int luma(int abgr) {
        return (54 * (abgr & 255) + 183 * ((abgr >>> 8) & 255) + 19 * ((abgr >>> 16) & 255) + 128) >>> 8;
    }

    public static void accept(BloodNightNetwork.View view) {
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null || view.playerId() != client.player.getId()) return;
        if (!view.active()) {
            clear();
            return;
        }
        if (world != client.level || owner != view.playerId()) clear();
        if (phase != view.phase()) {
            previousStrength = phaseStrength(client.level.getGameTime());
            changedAt = client.level.getGameTime();
            phase = view.phase();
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
        phase = BloodNight.Phase.NONE;
        previousStrength = 0;
        changedAt = 0;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || world == null) return;
        var client = Minecraft.getInstance();
        if (!current(client) || event.getCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE)
            return;
        float alpha = strength(event.getPartialTick());
        if (alpha <= .002f || !maskReady) return;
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
            RenderSystem.setShaderTexture(0, MASK);
            RenderSystem.setShaderColor(1f, .2f, .22f, alpha * .84f);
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

    // Existing vanilla fog distances remain intact; color only matters outdoors on the surface.
    @SubscribeEvent public static void colorFog(ViewportEvent.ComputeFogColor event) {
        var client = Minecraft.getInstance();
        if (!current(client) || event.getCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE
                || !world.canSeeSky(client.player.blockPosition())) return;
        float weight = strength(event.getPartialTick()) * .16f;
        event.setRed(blend(event.getRed(), .25f, weight));
        event.setGreen(blend(event.getGreen(), .075f, weight));
        event.setBlue(blend(event.getBlue(), .083f, weight));
    }

    private static boolean current(Minecraft client) {
        if (world == null) return false;
        if (client.level != world || client.player == null || client.player.getId() != owner
                || !Level.OVERWORLD.equals(world.dimension()) || world.getGameTime() >= expires) {
            clear();
            return false;
        }
        return true;
    }

    private static float strength(double partial) {
        long tick = Math.floorMod(world.getDayTime(), 24000L);
        float dawn = 1 - ease((tick - 21900 + partial) / 1075);
        float dusk = ease((tick - 12500 + partial) / 900);
        return phaseStrength(world.getGameTime() + partial) * dusk * dawn
            * (1f - world.getRainLevel((float) partial));
    }

    private static float phaseStrength(double now) {
        float goal = switch (phase) {
            case NONE -> 0f;
            case OMEN -> .24f;
            case RISING -> .65f;
            case DEEP -> 1f;
            case EBB -> .24f;
        };
        return blend(previousStrength, goal, ease((now - changedAt) / 80));
    }

    private static float ease(double value) {
        float t = (float)Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }

    private static float blend(float from, float to, float weight) {
        return from + (to - from) * weight;
    }
}
