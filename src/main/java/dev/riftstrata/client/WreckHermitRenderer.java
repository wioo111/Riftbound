package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import dev.riftstrata.world.abyss.AbyssEcology;
import dev.riftstrata.world.abyss.WreckHermit;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid = Riftstrata.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WreckHermitRenderer extends GeoEntityRenderer<WreckHermit> {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbyssEcology.WRECK_HERMIT.get(), WreckHermitRenderer::new);
    }

    private WreckHermitRenderer(EntityRendererProvider.Context context) {
        super(context, new HermitModel());
        shadowRadius = 0.18F;
    }

    @Override public void render(WreckHermit e,float yaw,float partial,PoseStack pose,MultiBufferSource buffer,int light){
        pose.pushPose(); float scale=e.bodyScale();pose.scale(scale,scale,scale);shadowRadius=.18F*scale;
        super.render(e,yaw,partial,pose,buffer,light);pose.popPose();
    }
    @Override protected float getDeathMaxRotation(WreckHermit hermit) {
        return 0;
    }

    private static final class HermitModel extends GeoModel<WreckHermit> {
        private static final ResourceLocation GEO = new ResourceLocation(Riftstrata.ID, "geo/wreck_hermit.geo.json");
        private static final ResourceLocation SKIN = new ResourceLocation(Riftstrata.ID, "textures/entity/wreck_hermit.png");
        private static final ResourceLocation CLIPS =
            new ResourceLocation(Riftstrata.ID, "animations/wreck_hermit.animation.json");

        @Override public ResourceLocation getModelResource(WreckHermit hermit) { return hermit.shellVariant()==0?GEO:new ResourceLocation(Riftstrata.ID,"geo/wreck_hermit_"+hermit.shellVariant()+".geo.json"); }
        @Override public ResourceLocation getTextureResource(WreckHermit hermit) { return hermit.shellVariant()==0?SKIN:new ResourceLocation(Riftstrata.ID,"textures/entity/wreck_hermit_"+hermit.shellVariant()+".png"); }
        @Override public ResourceLocation getAnimationResource(WreckHermit hermit) { return CLIPS; }
    }
}
