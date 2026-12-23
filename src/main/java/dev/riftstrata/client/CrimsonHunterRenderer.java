package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.underground.CrimsonHunter;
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
public final class CrimsonHunterRenderer extends GeoEntityRenderer<CrimsonHunter> {
    private CrimsonHunterRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .43f;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(UndergroundEcology.CRIMSON_HUNTER.get(), CrimsonHunterRenderer::new);
    }

    @Override protected float getDeathMaxRotation(CrimsonHunter mob){return 0;}

    private static final class Model extends GeoModel<CrimsonHunter> {
        private static final ResourceLocation GEOMETRY = new ResourceLocation(Riftstrata.ID, "geo/crimson_hunter.geo.json");
        private static final ResourceLocation TEXTURE = new ResourceLocation(Riftstrata.ID, "textures/entity/crimson_hunter.png");
        private static final ResourceLocation ANIMATIONS = new ResourceLocation(Riftstrata.ID, "animations/crimson_hunter.animation.json");
        @Override public ResourceLocation getModelResource(CrimsonHunter entity) { return GEOMETRY; }
        @Override public ResourceLocation getTextureResource(CrimsonHunter entity) { return entity.textureVariant()==0?TEXTURE:new ResourceLocation(Riftstrata.ID,"textures/entity/crimson_hunter_variant_"+entity.textureVariant()+".png"); }
        @Override public ResourceLocation getAnimationResource(CrimsonHunter entity) { return ANIMATIONS; }
    }
}
