package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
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
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(UndergroundEcology.CRAG_BURROWER.get(), CragBurrowerRenderer::new);
    }

    private static final class Model extends GeoModel<CragBurrower> {
        private static final ResourceLocation GEOMETRY = new ResourceLocation(Riftstrata.ID, "geo/crag_burrower.geo.json");
        private static final ResourceLocation TEXTURE = new ResourceLocation(Riftstrata.ID, "textures/entity/crag_burrower.png");
        private static final ResourceLocation ANIMATIONS = new ResourceLocation(Riftstrata.ID, "animations/crag_burrower.animation.json");
        @Override public ResourceLocation getModelResource(CragBurrower entity) { return GEOMETRY; }
        @Override public ResourceLocation getTextureResource(CragBurrower entity) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(CragBurrower entity) { return ANIMATIONS; }
    }
}
