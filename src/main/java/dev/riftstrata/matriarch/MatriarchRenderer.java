package dev.riftstrata.matriarch;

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

@Mod.EventBusSubscriber(modid=Riftstrata.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class MatriarchRenderer extends GeoEntityRenderer<CrystalMatriarch> {
    private MatriarchRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new Model());
        shadowRadius=1.42F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(MatriarchContent.MATRIARCH.get(),MatriarchRenderer::new);
    }

    @Override protected float getDeathMaxRotation(CrystalMatriarch boss) { return 0; }

    private static final class Model extends GeoModel<CrystalMatriarch> {
        @Override public ResourceLocation getModelResource(CrystalMatriarch boss) {
            return new ResourceLocation(Riftstrata.ID,boss.broken()?"geo/crystal_matriarch_broken.geo.json":"geo/crystal_matriarch.geo.json");
        }
        @Override public ResourceLocation getTextureResource(CrystalMatriarch boss) {
            return new ResourceLocation(Riftstrata.ID,"textures/entity/crystal_matriarch.png");
        }
        @Override public ResourceLocation getAnimationResource(CrystalMatriarch boss) {
            return new ResourceLocation(Riftstrata.ID,"animations/crystal_matriarch.animation.json");
        }
    }
}
