package dev.riftbound.client;

import dev.riftbound.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid=Riftbound.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class RayRenderer extends GeoEntityRenderer<RiftRay> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Riftbound.RAY.get(),RayRenderer::new);
        event.registerEntityRenderer(Riftbound.PUP.get(),ctx->new RayRenderer(ctx).withScale(.30f));
    }
    private RayRenderer(EntityRendererProvider.Context context) {
        super(context,new Model());
        shadowRadius=1.15f;
        addRenderLayer(new software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer<>(this));
    }
    @Override protected float getDeathMaxRotation(RiftRay ray) { return 0; }
    @Override protected void applyRotations(RiftRay ray,com.mojang.blaze3d.vertex.PoseStack stack,float age,float yaw,float partial) {
        super.applyRotations(ray,stack,age,net.minecraft.util.Mth.lerp(partial,ray.oldHeading,ray.heading),partial);
    }

    private static class Model extends GeoModel<RiftRay> {
        static final ResourceLocation GEO=new ResourceLocation("riftbound","geo/rift_ray.geo.json");
        static final ResourceLocation SKIN=new ResourceLocation("riftbound","textures/entity/rift_ray.png");
        static final ResourceLocation CLIPS=new ResourceLocation("riftbound","animations/rift_ray.animation.json");
        static final ResourceLocation GOLD=new ResourceLocation("riftbound","textures/entity/rift_ray_gold.png");
        @Override public void setCustomAnimations(RiftRay ray,long id,software.bernie.geckolib.core.animation.AnimationState<RiftRay> state) {
            super.setCustomAnimations(ray,id,state);
            float t=state.getPartialTick();
            float bank=net.minecraft.util.Mth.lerp(t,ray.oldBank,ray.bank)*net.minecraft.util.Mth.DEG_TO_RAD;
            float sweep=net.minecraft.util.Mth.lerp(t,ray.oldSweep,ray.sweep);
            getBone("bank").ifPresent(b->b.setRotZ(-bank));
            getBone("left_sweep").ifPresent(b->b.setRotY(.67f*sweep));
            getBone("right_sweep").ifPresent(b->b.setRotY(-.67f*sweep));
        }
        public ResourceLocation getModelResource(RiftRay e) { return GEO; }
        public ResourceLocation getTextureResource(RiftRay e) { return e.second()?GOLD:SKIN; }
        public ResourceLocation getAnimationResource(RiftRay e) { return CLIPS; }
    }
}
