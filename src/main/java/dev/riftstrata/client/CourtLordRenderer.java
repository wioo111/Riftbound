package dev.riftstrata.client;

import dev.riftstrata.boss.courtlord.CourtLord;
import dev.riftstrata.boss.courtlord.CourtLordContent;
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
public final class CourtLordRenderer extends GeoEntityRenderer<CourtLord> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CourtLordContent.LORD.get(),CourtLordRenderer::new);
    }
    private CourtLordRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new Model()); shadowRadius=.82F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
    @Override protected float getDeathMaxRotation(CourtLord e) { return 0; }
    private static final class Model extends GeoModel<CourtLord> {
        @Override public ResourceLocation getModelResource(CourtLord e) {
            return new ResourceLocation("riftstrata","geo/court_lord.geo.json");
        }
        @Override public ResourceLocation getTextureResource(CourtLord e) {
            return new ResourceLocation("riftstrata","textures/entity/court_lord.png");
        }
        @Override public ResourceLocation getAnimationResource(CourtLord e) {
            return new ResourceLocation("riftstrata","animations/court_lord.animation.json");
        }
        @Override public void setCustomAnimations(CourtLord e,long id,AnimationState<CourtLord> state) {
            super.setCustomAnimations(e,id,state);
            for(String b:new String[]{"plate_left","plate_right","spear_head"})
                getBone(b).ifPresent(bone->bone.setHidden(e.broken()));
            getBone("halberd_head").ifPresent(bone->bone.setHidden(!e.broken()));
        }
    }
}
