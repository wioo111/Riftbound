package dev.riftstrata.client;

import dev.riftstrata.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;

@Mod.EventBusSubscriber(modid=Riftstrata.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class EyeRenderer extends ArrivalRenderer<CthulhuEye> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Riftstrata.EYE.get(),EyeRenderer::new);
        e.registerEntityRenderer(Riftstrata.SERVANT.get(),ctx->new EyeRenderer(ctx).withScale(.25f));
    }
    private EyeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new Model());
        shadowRadius=1.1f;
        addRenderLayer(new software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer<>(this));
    }
    // The animated model can reach beyond the physical box; this bounds only frustum testing.
    @Override public boolean shouldRender(CthulhuEye boss, Frustum frustum, double x, double y, double z) {
        return super.shouldRender(boss, frustum, x, y, z)
            || boss.getType()==Riftstrata.EYE.get() && visibleRig(boss, frustum, x, y, z, 5.0, -4.0, 6.0);
    }
    @Override protected float getDeathMaxRotation(CthulhuEye e) { return 0; }
    @Override protected void applyRotations(CthulhuEye e,com.mojang.blaze3d.vertex.PoseStack stack,float age,float yaw,float partial) {
        super.applyRotations(e,stack,age,Mth.lerp(partial,e.oldHeading,e.heading),partial);
    }
    private static class Model extends ArrivalModel<CthulhuEye> {
        private static ResourceLocation id(String s) { return new ResourceLocation(Riftstrata.ID,s); }
        private static final ResourceLocation GEO=id("geo/eye_of_cthulhu.geo.json"),
            CLIPS=id("animations/eye_of_cthulhu.animation.json"), SKIN=id("textures/entity/eye_of_cthulhu.png"),
            TEETH=id("textures/entity/eye_of_cthulhu_maw.png"),
            FRENZY=id("textures/entity/eye_of_cthulhu_frenzy.png");
        @Override public void setCustomAnimations(CthulhuEye e,long id,software.bernie.geckolib.core.animation.AnimationState<CthulhuEye> state) {
            super.setCustomAnimations(e,id,state);
            getBone("aim").ifPresent(b->b.setRotX(Mth.lerp(state.getPartialTick(),e.oldLean,e.lean)));
            getBone("iris").ifPresent(b->b.setHidden(e.teeth()));
            for (String name:new String[]{"maw","upper","lower"})
                getBone(name).ifPresent(b->b.setHidden(!e.teeth()));
        }
        public ResourceLocation getModelResource(CthulhuEye e) { return GEO; }
        public ResourceLocation getTextureResource(CthulhuEye e) { return e.frenzy()?FRENZY:e.teeth()?TEETH:SKIN; }
        public ResourceLocation getAnimationResource(CthulhuEye e) { return CLIPS; }
    }
}
