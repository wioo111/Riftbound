package dev.riftstrata.client;

import dev.riftstrata.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;

@Mod.EventBusSubscriber(modid=Riftstrata.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class RayRenderer extends ArrivalRenderer<RiftRay> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Riftstrata.RAY.get(),RayRenderer::new);
        event.registerEntityRenderer(Riftstrata.PUP.get(),ctx->new RayRenderer(ctx).withScale(.30f));
    }
    private RayRenderer(EntityRendererProvider.Context context) {
        super(context,new Model());
        shadowRadius=1.15f;
        addRenderLayer(new software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer<>(this));
    }
    static final java.util.Map<RiftRay,net.minecraft.world.phys.Vec3[]> tips=new java.util.WeakHashMap<>();

    @Override public void render(RiftRay ray,float yaw,float partial,com.mojang.blaze3d.vertex.PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffers,int light) {
        super.render(ray,yaw,partial,stack,buffers,light);
        if (ray.action()!=dev.riftstrata.combat.RayAction.WEAVE) { tips.remove(ray); return; }
        var points=tips.computeIfAbsent(ray,key->new net.minecraft.world.phys.Vec3[2]);
        for (int i=0;i<2;i++) {
            var bone=getGeoModel().getBone(i==0?"left_tail4":"right_tail4").orElse(null);
            if (bone==null) continue;
            var v=bone.getWorldPosition();
            var point=new net.minecraft.world.phys.Vec3(v.x,v.y,v.z);
            points[i]=point.distanceToSqr(ray.position())<42?point:null;
        }
    }

    // Authored rig envelope, independent from the smaller physical body.
    @Override public boolean shouldRender(RiftRay boss,Frustum frustum,double x,double y,double z) {
        return super.shouldRender(boss,frustum,x,y,z) || boss.getType()==Riftstrata.RAY.get() && visibleRig(boss,frustum,x,y,z,7.0,-4.0,6.0);
    }
    @Override protected float getDeathMaxRotation(RiftRay ray) { return 0; }
    @Override protected void applyRotations(RiftRay ray,com.mojang.blaze3d.vertex.PoseStack stack,float age,float yaw,float partial) {
        super.applyRotations(ray,stack,age,net.minecraft.util.Mth.lerp(partial,ray.oldHeading,ray.heading),partial);
    }

    private static class Model extends ArrivalModel<RiftRay> {
        static final ResourceLocation GEO=new ResourceLocation("riftstrata","geo/rift_ray.geo.json");
        static final ResourceLocation SKIN=new ResourceLocation("riftstrata","textures/entity/rift_ray.png");
        static final ResourceLocation CLIPS=new ResourceLocation("riftstrata","animations/rift_ray.animation.json");
        static final ResourceLocation GOLD=new ResourceLocation("riftstrata","textures/entity/rift_ray_gold.png");
        @Override public void setCustomAnimations(RiftRay ray,long id,software.bernie.geckolib.core.animation.AnimationState<RiftRay> state) {
            super.setCustomAnimations(ray,id,state);
            getBone("left_tail4").ifPresent(b->b.setTrackingMatrices(true));
            getBone("right_tail4").ifPresent(b->b.setTrackingMatrices(true));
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
