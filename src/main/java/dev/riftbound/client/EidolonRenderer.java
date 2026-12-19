package dev.riftbound.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.riftbound.Riftbound;
import dev.riftbound.combat.WormPath;
import dev.riftbound.wyrm.EidolonWyrm;
import dev.riftbound.wyrm.WyrmContent;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@Mod.EventBusSubscriber(modid=Riftbound.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class EidolonRenderer extends GeoEntityRenderer<EidolonWyrm> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WyrmContent.ADULT.get(),EidolonRenderer::new);
        event.registerEntityRenderer(WyrmContent.YOUNG.get(),EidolonRenderer::new);
    }
    private EidolonRenderer(EntityRendererProvider.Context context) {
        super(context,new Model());
        shadowRadius=0;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
    @Override protected void applyRotations(EidolonWyrm entity,PoseStack stack,float age,float yaw,float partial) {
        // World axes stay stable for trajectory bones; the head has a separate physical heading bone.
    }
    @Override public boolean shouldRender(EidolonWyrm entity, Frustum frustum,double x,double y,double z) {
        return super.shouldRender(entity,frustum,x,y,z) ||
            entity.shouldRender(x,y,z) && frustum.isVisible(entity.getBoundingBox().inflate(27,21,27));
    }
    private static final class Model extends ArrivalModel<EidolonWyrm> {
        private static final ResourceLocation MODEL=id("geo/eidolon_wyrm.geo.json");
        private static final ResourceLocation NORMAL=id("textures/entity/eidolon_wyrm.png");
        private static final ResourceLocation ENRAGED=id("textures/entity/eidolon_wyrm_rage.png");
        private static final ResourceLocation ACTION=id("animations/eidolon_wyrm.animation.json");
        private static final String[] PART_NAMES = java.util.stream.IntStream.range(0,EidolonWyrm.PARTS)
            .mapToObj(i->"section_"+i).toArray(String[]::new);
        private static ResourceLocation id(String path) { return new ResourceLocation(Riftbound.ID,path); }

        @Override public ResourceLocation getModelResource(EidolonWyrm entity) { return MODEL; }
        @Override public ResourceLocation getTextureResource(EidolonWyrm entity) { return entity.phase()>1?ENRAGED:NORMAL; }
        @Override public ResourceLocation getAnimationResource(EidolonWyrm entity) { return ACTION; }

        @Override public void setCustomAnimations(EidolonWyrm entity,long id,AnimationState<EidolonWyrm> state) {
            super.setCustomAnimations(entity,id,state);
            float partial=state.getPartialTick();
            Vec3 headAt=entity.getPosition(partial).add(0,entity.getBbHeight()*.5,0);
            Vec3 camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            float scale=entity.juvenile()?.52f:1;
            float yaw=(float)Math.toRadians(-Mth.rotLerp(partial,entity.yRotO,entity.getYRot()));
            float pitch=(float)Math.toRadians(Mth.lerp(partial,entity.xRotO,entity.getXRot()));
            getBone("heading").ifPresent(bone->{
                bone.setRotY(yaw); bone.setRotX(pitch);
                bone.setScaleX(scale); bone.setScaleY(scale); bone.setScaleZ(scale);
                bone.setPosY((float)(entity.getBbHeight()*8));
                boolean hide=headAt.distanceToSqr(camera)<(entity.juvenile()?1.1:3.8);
                bone.setHidden(hide); bone.setChildrenHidden(hide);
            });
            List<WormPath.Pose> trail=entity.lerpedTrail(partial);
            float stableYaw=yaw;
            for (int i=0;i<PART_NAMES.length;i++) {
                final int slot=entity.juvenile() && i==PART_NAMES.length-1?trail.size()-1:i;
                if (slot>=trail.size() || entity.juvenile() && i==trail.size()-1) {
                    getBone(PART_NAMES[i]).ifPresent(b->{b.setHidden(true);b.setChildrenHidden(true);});
                    continue;
                }
                WormPath.Pose along=trail.get(slot);
                var p=along.position(); var f=along.forward();
                Vec3 mark=new Vec3(p.x(),p.y()+entity.getBbHeight()*.5,p.z());
                Vec3 delta=mark.subtract(entity.getPosition(partial));
                double horizontal=Math.hypot(f.x(),f.z());
                if (horizontal>.12) stableYaw=(float)Math.atan2(f.x(),f.z());
                final float renderYaw=stableYaw;
                boolean local=entity.level().hasChunkAt(BlockPos.containing(mark));
                boolean wet=local && entity.level().getFluidState(BlockPos.containing(mark)).is(FluidTags.WATER);
                getBone(PART_NAMES[i]).ifPresent(b->{
                    boolean hide=!wet || mark.distanceToSqr(camera)<(entity.juvenile()?.85:2.2);
                    b.setHidden(hide);b.setChildrenHidden(hide);
                    b.setPosX((float)(-delta.x*16));
                    b.setPosY((float)(delta.y*16));
                    b.setPosZ((float)(delta.z*16));
                    b.setRotY(renderYaw); b.setRotX((float)-Math.atan2(f.y(),horizontal));
                    b.setScaleX(scale); b.setScaleY(scale); b.setScaleZ(scale);
                });
            }
        }
    }
}
