package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.abyss.AbyssEcology;
import dev.riftstrata.world.abyss.AbyssStalker;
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
public final class AbyssStalkerRenderer extends GeoEntityRenderer<AbyssStalker> {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbyssEcology.ABYSS_STALKER.get(), AbyssStalkerRenderer::new);
    }

    private AbyssStalkerRenderer(EntityRendererProvider.Context context) {
        super(context, new StalkerModel());
        shadowRadius = 0.35F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override protected float getDeathMaxRotation(AbyssStalker stalker) {
        return 0;
    }

    private static final class StalkerModel extends GeoModel<AbyssStalker> {
        private static final ResourceLocation GEO = new ResourceLocation(Riftstrata.ID, "geo/abyss_stalker.geo.json");
        private static final ResourceLocation SKIN = new ResourceLocation(Riftstrata.ID, "textures/entity/abyss_stalker.png");
        private static final ResourceLocation CLIPS =
            new ResourceLocation(Riftstrata.ID, "animations/abyss_stalker.animation.json");

        @Override public ResourceLocation getModelResource(AbyssStalker stalker) { return GEO; }
        @Override public ResourceLocation getTextureResource(AbyssStalker stalker) { return stalker.textureVariant()==0?SKIN:new ResourceLocation(Riftstrata.ID,"textures/entity/abyss_stalker_variant_"+stalker.textureVariant()+".png"); }
        @Override public ResourceLocation getAnimationResource(AbyssStalker stalker) { return CLIPS; }
    }
}
