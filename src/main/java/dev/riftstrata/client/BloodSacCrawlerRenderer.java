package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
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
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(UndergroundEcology.BLOOD_SAC_CRAWLER.get(), BloodSacCrawlerRenderer::new);
    }

    @Override public RenderType getRenderType(BloodSacCrawler e,ResourceLocation texture,MultiBufferSource buffer,float partial){
        return RenderType.entityTranslucent(texture);
    }
    @Override public void render(BloodSacCrawler e,float yaw,float partial,PoseStack pose,MultiBufferSource buffer,int light){
        pose.pushPose();float scale=e.bodyScale();pose.scale(scale,scale,scale);shadowRadius=.29F*scale;
        super.render(e,yaw,partial,pose,buffer,light);pose.popPose();
    }
    @Override protected float getDeathMaxRotation(BloodSacCrawler e){return 0F;}

    private static final class Model extends GeoModel<BloodSacCrawler> {
        private static final ResourceLocation GEOMETRY = new ResourceLocation(Riftstrata.ID, "geo/blood_sac_crawler.geo.json");
        private static final ResourceLocation TEXTURE = new ResourceLocation(Riftstrata.ID, "textures/entity/blood_sac_crawler.png");
        private static final ResourceLocation ANIMATIONS = new ResourceLocation(Riftstrata.ID, "animations/blood_sac_crawler.animation.json");
        @Override public ResourceLocation getModelResource(BloodSacCrawler entity) { return GEOMETRY; }
        @Override public ResourceLocation getTextureResource(BloodSacCrawler entity) { return entity.violet()?new ResourceLocation(Riftstrata.ID,"textures/entity/blood_sac_crawler_violet.png"):TEXTURE; }
        @Override public ResourceLocation getAnimationResource(BloodSacCrawler entity) { return ANIMATIONS; }
    }
}
