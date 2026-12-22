package dev.riftstrata.client;

import dev.riftstrata.*;
import net.minecraft.client.Minecraft;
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
public final class EaterRenderer extends ArrivalRenderer<Eater> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Riftstrata.SPIT.get(),EaterRenderer::new);
        e.registerEntityRenderer(Riftstrata.EATER.get(),EaterRenderer::new);
        e.registerEntityRenderer(Riftstrata.SEGMENT.get(),EaterRenderer::new);
    }
    private EaterRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new Model());
        shadowRadius=0;
        addRenderLayer(new software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer<>(this));
    }

    // Authored rig envelope, independent from the smaller physical body.
    @Override public boolean shouldRender(Eater boss,Frustum frustum,double x,double y,double z) {
        if (boss.form()==Eater.ROOT) return false;
        return super.shouldRender(boss,frustum,x,y,z) || boss.form()!=Eater.SPIT && visibleRig(boss,frustum,x,y,z,boss.large()?2.4:2.0,-1.9,3.1);
    }
    @Override protected float getDeathMaxRotation(Eater e) { return 0; }
    @Override protected void applyRotations(Eater e,com.mojang.blaze3d.vertex.PoseStack stack,float age,float yaw,float partial) {
        super.applyRotations(e,stack,age,Mth.lerp(partial,e.oldHeading,e.heading),partial);
    }
    @Override public void render(Eater eye,float yaw,float partial,com.mojang.blaze3d.vertex.PoseStack poses,
            net.minecraft.client.renderer.MultiBufferSource buffers,int light) {
        if(eye.form()==Eater.ROOT) return;
        // A body segment is a separate visible entity. Its center-distance bubble used
        // to erase the entire segment even when the camera was outside its body.
        if(eye.form()==Eater.SPIT && eye.getPosition(partial).add(0,.56,0)
                .distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())<.3) return;
        poses.pushPose();
        if (eye.large()) poses.scale(1.2f,1.2f,1.2f);
        if (eye.form()==Eater.SPIT) poses.translate(0,-.34,0);
        super.render(eye,yaw,partial,poses,buffers,light);
        poses.popPose();
    }
    private static final class Model extends ArrivalModel<Eater> {
        private static ResourceLocation id(String s) { return new ResourceLocation(Riftstrata.ID,s); }
        private static final ResourceLocation[] GEO={null,id("geo/eater_head.geo.json"),id("geo/eater_body.geo.json"),
            id("geo/eater_tail.geo.json"),id("geo/eater_spit.geo.json")};
        private static final ResourceLocation SKIN=id("textures/entity/eater.png"),CLIP=id("animations/eater.animation.json");
        @Override public void setCustomAnimations(Eater e,long id,software.bernie.geckolib.core.animation.AnimationState<Eater> state) {
            super.setCustomAnimations(e,id,state);
            getBone("aim").ifPresent(b->b.setRotX(Mth.lerp(state.getPartialTick(),e.oldLean,e.lean)));
        }
        public ResourceLocation getModelResource(Eater e) { return GEO[Math.max(1,e.form())]; }
        public ResourceLocation getTextureResource(Eater e) { return SKIN; }
        public ResourceLocation getAnimationResource(Eater e) { return CLIP; }
    }
}
