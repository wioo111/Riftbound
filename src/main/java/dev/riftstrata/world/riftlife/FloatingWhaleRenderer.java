package dev.riftstrata.world.riftlife;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.riftstrata.Riftstrata;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** A moving, vanilla-projected soft shadow: no persisted mark and no level mutation. */
public final class FloatingWhaleRenderer extends GeoEntityRenderer<FloatingWhale> {
    public FloatingWhaleRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = 0F;
        shadowStrength = .55F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
    @Override public void render(FloatingWhale whale,float yaw,float partial,PoseStack pose,
                                 MultiBufferSource buffers,int light) {
        float scale = whale.bodyScale();
        shadowRadius = scale < .8F ? 1.1F : 0F;
        pose.pushPose();
        pose.scale(scale,scale,scale);
        super.render(whale,yaw,partial,pose,buffers,light);
        pose.popPose();
    }
    @Override protected float getDeathMaxRotation(FloatingWhale whale) { return 0F; }
    private static final class Model extends GeoModel<FloatingWhale> {
        @Override public ResourceLocation getModelResource(FloatingWhale whale) {
            return new ResourceLocation(Riftstrata.ID,"geo/floating_whale.geo.json");
        }
        @Override public ResourceLocation getTextureResource(FloatingWhale whale) {
            return new ResourceLocation(Riftstrata.ID,"textures/entity/floating_whale.png");
        }
        @Override public ResourceLocation getAnimationResource(FloatingWhale whale) {
            return new ResourceLocation(Riftstrata.ID,"animations/floating_whale.animation.json");
        }
    }
}
