package dev.riftstrata.client;

import dev.riftstrata.boss.skywhale.SkyWhale;
import dev.riftstrata.boss.skywhale.SkyWhaleContent;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@Mod.EventBusSubscriber(modid="riftstrata",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class SkyWhaleRenderer extends GeoEntityRenderer<SkyWhale> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SkyWhaleContent.WHALE.get(),SkyWhaleRenderer::new);
    }
    private SkyWhaleRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new Model());
        shadowRadius=1.85F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
    @Override protected float getDeathMaxRotation(SkyWhale e) { return 0; }
    private static final class Model extends GeoModel<SkyWhale> {
        @Override public ResourceLocation getModelResource(SkyWhale e) {
            return new ResourceLocation("riftstrata","geo/sky_whale.geo.json");
        }
        @Override public ResourceLocation getTextureResource(SkyWhale e) {
            return new ResourceLocation("riftstrata","textures/entity/sky_whale.png");
        }
        @Override public ResourceLocation getAnimationResource(SkyWhale e) {
            return new ResourceLocation("riftstrata","animations/sky_whale.animation.json");
        }
        @Override public void setCustomAnimations(SkyWhale e,long id,AnimationState<SkyWhale> state) {
            super.setCustomAnimations(e,id,state);
            getBone("exposed_star").ifPresent(b->b.setHidden(!e.weakPointOpen()));
        }
    }
}
