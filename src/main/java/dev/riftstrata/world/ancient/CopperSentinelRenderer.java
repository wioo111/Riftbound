package dev.riftstrata.world.ancient;

import dev.riftstrata.Riftstrata;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@Mod.EventBusSubscriber(modid = Riftstrata.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CopperSentinelRenderer extends GeoEntityRenderer<CopperSentinel> {
    private CopperSentinelRenderer(EntityRendererProvider.Context context) {
        super(context, new SentinelModel());
        shadowRadius = .37f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AncientMobContent.COPPER_SENTINEL.get(), CopperSentinelRenderer::new);
    }

    @Override protected float getDeathMaxRotation(CopperSentinel sentinel) {
        return 0;
    }

    private static final class SentinelModel extends GeoModel<CopperSentinel> {
        private static final ResourceLocation MODEL = resource("geo/copper_sentinel.geo.json");
        private static final ResourceLocation TEXTURE = resource("textures/entity/copper_sentinel.png");
        private static final ResourceLocation ANIMATION = resource("animations/copper_sentinel.animation.json");

        private static ResourceLocation resource(String path) {
            return new ResourceLocation(Riftstrata.ID, path);
        }

        @Override public ResourceLocation getModelResource(CopperSentinel entity) { return MODEL; }
        @Override public ResourceLocation getTextureResource(CopperSentinel entity) {
            int variant=Math.floorMod(entity.getUUID().hashCode(),3);
            return variant==0?TEXTURE:resource("textures/entity/copper_sentinel_worn"+variant+".png");
        }
        @Override public ResourceLocation getAnimationResource(CopperSentinel entity) { return ANIMATION; }
    }
}
