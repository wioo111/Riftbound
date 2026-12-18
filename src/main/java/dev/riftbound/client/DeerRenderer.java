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
public final class DeerRenderer extends GeoEntityRenderer<Deerclops> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Riftbound.DEER.get(),DeerRenderer::new);
    }
    private DeerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new Model());
        shadowRadius=1.35f;
        addRenderLayer(new software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer<>(this));
    }
    @Override protected float getDeathMaxRotation(Deerclops e) { return 0; }
    private static final class Model extends GeoModel<Deerclops> {
        public ResourceLocation getModelResource(Deerclops e) { return GEO; }
        public ResourceLocation getTextureResource(Deerclops e) { return SKIN; }
        public ResourceLocation getAnimationResource(Deerclops e) { return CLIP; }
        private static final ResourceLocation GEO=new ResourceLocation("riftbound","geo/deerclops.geo.json"),
            SKIN=new ResourceLocation("riftbound","textures/entity/deerclops.png"),
            CLIP=new ResourceLocation("riftbound","animations/deerclops.animation.json");
    }
}
