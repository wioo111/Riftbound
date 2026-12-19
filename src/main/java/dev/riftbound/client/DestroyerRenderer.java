package dev.riftbound.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.riftbound.Destroyer;
import dev.riftbound.DestroyerContent;
import dev.riftbound.Riftbound;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@Mod.EventBusSubscriber(modid=Riftbound.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class DestroyerRenderer extends GeoEntityRenderer<Destroyer> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(DestroyerContent.TYPE.get(),DestroyerRenderer::new);
        e.registerEntityRenderer(DestroyerContent.PART.get(),DestroyerRenderer::new);
        e.registerEntityRenderer(DestroyerContent.PROBE.get(),DestroyerRenderer::new);
    }
    private DestroyerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new Model()); shadowRadius=.08f; addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
    @Override protected float getDeathMaxRotation(Destroyer entity) { return 0; }
    @Override protected void applyRotations(Destroyer entity,PoseStack stack,float age,float yaw,float partial) {
        super.applyRotations(entity,stack,age,Mth.rotLerp(partial,entity.oldHeading,entity.heading),partial);
    }
    private static final class Model extends ArrivalModel<Destroyer> {
        private static ResourceLocation id(String path) { return new ResourceLocation(Riftbound.ID,path); }
        private static final ResourceLocation[] MODEL={
            id("geo/the_destroyer_head.geo.json"),id("geo/the_destroyer_body.geo.json"),
            id("geo/the_destroyer_tail.geo.json"),id("geo/the_destroyer_probe.geo.json")
        };
        private static final ResourceLocation LIVE=id("textures/entity/the_destroyer.png");
        private static final ResourceLocation SPENT=id("textures/entity/the_destroyer_spent.png");
        private static final ResourceLocation CHARGE=id("textures/entity/the_destroyer_charge.png");
        private static final ResourceLocation MOTION=id("animations/the_destroyer.animation.json");
        @Override public void setCustomAnimations(Destroyer entity,long id,AnimationState<Destroyer> state) {
            super.setCustomAnimations(entity,id,state);
            getBone("aim").ifPresent(bone->bone.setRotX(Mth.lerp(state.getPartialTick(),entity.oldLean,entity.lean)));
        }
        @Override public ResourceLocation getModelResource(Destroyer entity) { return MODEL[entity.role()]; }
        @Override public ResourceLocation getTextureResource(Destroyer entity) {
            return entity.charging()?CHARGE:entity.lamp()?LIVE:SPENT;
        }
        @Override public ResourceLocation getAnimationResource(Destroyer entity) { return MOTION; }
    }
}
