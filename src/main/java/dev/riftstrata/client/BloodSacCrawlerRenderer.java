package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.underground.BloodSacCrawler;
import dev.riftstrata.world.underground.UndergroundEcology;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid=Riftstrata.ID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class BloodSacCrawlerRenderer extends GeoEntityRenderer<BloodSacCrawler> {
    private BloodSacCrawlerRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .29f;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(UndergroundEcology.BLOOD_SAC_CRAWLER.get(), BloodSacCrawlerRenderer::new);
    }

    private static final class Model extends GeoModel<BloodSacCrawler> {
        private static final ResourceLocation GEOMETRY = new ResourceLocation(Riftstrata.ID, "geo/blood_sac_crawler.geo.json");
        private static final ResourceLocation TEXTURE = new ResourceLocation(Riftstrata.ID, "textures/entity/blood_sac_crawler.png");
        private static final ResourceLocation ANIMATIONS = new ResourceLocation(Riftstrata.ID, "animations/blood_sac_crawler.animation.json");
        @Override public ResourceLocation getModelResource(BloodSacCrawler entity) { return GEOMETRY; }
        @Override public ResourceLocation getTextureResource(BloodSacCrawler entity) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(BloodSacCrawler entity) { return ANIMATIONS; }
    }
}
