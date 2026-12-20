package dev.riftbound.client;

import dev.riftbound.Riftbound;
import dev.riftbound.world.underground.CrimsonHunter;
import dev.riftbound.world.underground.UndergroundEcology;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid=Riftbound.ID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class CrimsonHunterRenderer extends GeoEntityRenderer<CrimsonHunter> {
    private CrimsonHunterRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .43f;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(UndergroundEcology.CRIMSON_HUNTER.get(), CrimsonHunterRenderer::new);
    }

    private static final class Model extends GeoModel<CrimsonHunter> {
        private static final ResourceLocation GEOMETRY = new ResourceLocation(Riftbound.ID, "geo/crimson_hunter.geo.json");
        private static final ResourceLocation TEXTURE = new ResourceLocation(Riftbound.ID, "textures/entity/crimson_hunter.png");
        private static final ResourceLocation ANIMATIONS = new ResourceLocation(Riftbound.ID, "animations/crimson_hunter.animation.json");
        @Override public ResourceLocation getModelResource(CrimsonHunter entity) { return GEOMETRY; }
        @Override public ResourceLocation getTextureResource(CrimsonHunter entity) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(CrimsonHunter entity) { return ANIMATIONS; }
    }
}
