package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.abyss.AbyssEcology;
import dev.riftstrata.world.abyss.LanternJelly;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@Mod.EventBusSubscriber(modid = Riftstrata.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class LanternJellyRenderer extends GeoEntityRenderer<LanternJelly> {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbyssEcology.LANTERN_JELLY.get(), LanternJellyRenderer::new);
    }

    private LanternJellyRenderer(EntityRendererProvider.Context context) {
        super(context, new JellyModel());
        shadowRadius = 0.18F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override protected float getDeathMaxRotation(LanternJelly jelly) {
        return 0;
    }

    private static final class JellyModel extends GeoModel<LanternJelly> {
        private static final ResourceLocation GEO = new ResourceLocation(Riftstrata.ID, "geo/lantern_jelly.geo.json");
        private static final ResourceLocation SKIN = new ResourceLocation(Riftstrata.ID, "textures/entity/lantern_jelly.png");
        private static final ResourceLocation CLIPS =
            new ResourceLocation(Riftstrata.ID, "animations/lantern_jelly.animation.json");

        @Override public ResourceLocation getModelResource(LanternJelly jelly) { return GEO; }
        @Override public ResourceLocation getTextureResource(LanternJelly jelly) { return SKIN; }
        @Override public ResourceLocation getAnimationResource(LanternJelly jelly) { return CLIPS; }
    }
}
