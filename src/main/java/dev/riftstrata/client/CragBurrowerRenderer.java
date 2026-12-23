package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import dev.riftstrata.world.underground.CragBurrower;
import dev.riftstrata.world.underground.UndergroundEcology;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid=Riftstrata.ID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class CragBurrowerRenderer extends GeoEntityRenderer<CragBurrower> {
    private CragBurrowerRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .36f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(UndergroundEcology.CRAG_BURROWER.get(), CragBurrowerRenderer::new);
    }

    @Override public void render(CragBurrower e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        pose.pushPose();float scale=e.bodyScale();pose.scale(scale,scale,scale);shadowRadius=.36F*scale;
        super.render(e,yaw,partial,pose,buffers,light);pose.popPose();
    }
    @Override protected float getDeathMaxRotation(CragBurrower e){return 0;}

    private static final class Model extends GeoModel<CragBurrower> {
        private static final ResourceLocation GEOMETRY = new ResourceLocation(Riftstrata.ID, "geo/crag_burrower.geo.json");
        private static final ResourceLocation TEXTURE = new ResourceLocation(Riftstrata.ID, "textures/entity/crag_burrower.png");
        private static final ResourceLocation ANIMATIONS = new ResourceLocation(Riftstrata.ID, "animations/crag_burrower.animation.json");
        @Override public ResourceLocation getModelResource(CragBurrower entity) { return GEOMETRY; }
        @Override public ResourceLocation getTextureResource(CragBurrower entity) { return entity.ochre()?new ResourceLocation(Riftstrata.ID,"textures/entity/crag_burrower_ochre.png"):TEXTURE; }
        @Override public ResourceLocation getAnimationResource(CragBurrower entity) { return ANIMATIONS; }
    }
}
