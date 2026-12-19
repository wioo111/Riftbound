package dev.riftbound.client;

import dev.riftbound.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid=Riftbound.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class EyeRenderer extends GeoEntityRenderer<CthulhuEye> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Riftbound.EYE.get(),EyeRenderer::new);
        e.registerEntityRenderer(Riftbound.SERVANT.get(),ctx->new EyeRenderer(ctx).withScale(.25f));
    }
    private EyeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new Model());
        shadowRadius=1.1f;
        addRenderLayer(new software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer<>(this));
    }
    @Override protected float getDeathMaxRotation(CthulhuEye e) { return 0; }
    @Override protected void applyRotations(CthulhuEye e,com.mojang.blaze3d.vertex.PoseStack stack,float age,float yaw,float partial) {
        super.applyRotations(e,stack,age,Mth.lerp(partial,e.oldHeading,e.heading),partial);
    }
    @Override public void render(CthulhuEye eye,float yaw,float partial,com.mojang.blaze3d.vertex.PoseStack poses,
            net.minecraft.client.renderer.MultiBufferSource buffers,int light) {
        if (!eye.servant() && Minecraft.getInstance().options.getCameraType().isFirstPerson() &&
            eye.getPosition(partial).add(0,1.25,0).distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())<3.25)
            return;
        super.render(eye,yaw,partial,poses,buffers,light);
    }

    private static class Model extends ArrivalModel<CthulhuEye> {
        private static ResourceLocation id(String s) { return new ResourceLocation(Riftbound.ID,s); }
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
