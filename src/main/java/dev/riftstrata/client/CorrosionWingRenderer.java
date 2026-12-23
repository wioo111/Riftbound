package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.underground.CorrosionWing;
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
public final class CorrosionWingRenderer extends GeoEntityRenderer<CorrosionWing> {
    private CorrosionWingRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .27f;
    }

    @Override public boolean shouldRender(CorrosionWing entity,net.minecraft.client.renderer.culling.Frustum frustum,
                                          double x,double y,double z){
        return super.shouldRender(entity,frustum,x,y,z) ||
                entity.shouldRender(x,y,z) && frustum.isVisible(entity.getBoundingBoxForCulling().inflate(1.15,.55,1.0));
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(UndergroundEcology.CORROSION_WING.get(), CorrosionWingRenderer::new);
    }

    private static final class Model extends GeoModel<CorrosionWing> {
        private static final ResourceLocation GEOMETRY = new ResourceLocation(Riftstrata.ID, "geo/corrosion_wing.geo.json");
        private static final ResourceLocation TEXTURE = new ResourceLocation(Riftstrata.ID, "textures/entity/corrosion_wing.png");
        private static final ResourceLocation ANIMATIONS = new ResourceLocation(Riftstrata.ID, "animations/corrosion_wing.animation.json");
        @Override public void setCustomAnimations(CorrosionWing entity,long instance,
                software.bernie.geckolib.core.animation.AnimationState<CorrosionWing> state){
            super.setCustomAnimations(entity,instance,state);
            getBone("torn_web").ifPresent(b->b.setHidden((entity.getUUID().getLeastSignificantBits()&1L)!=0));
        }
        @Override public ResourceLocation getModelResource(CorrosionWing entity) { return GEOMETRY; }
        @Override public ResourceLocation getTextureResource(CorrosionWing entity) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(CorrosionWing entity) { return ANIMATIONS; }
    }
}
