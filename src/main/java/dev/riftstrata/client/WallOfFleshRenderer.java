package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.wall.WallContent;
import dev.riftstrata.wall.WallOfFlesh;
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
public final class WallOfFleshRenderer extends GeoEntityRenderer<WallOfFlesh> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(WallContent.WALL.get(),WallOfFleshRenderer::new);
    }
    private WallOfFleshRenderer(EntityRendererProvider.Context context) {
        super(context,new Model());
        shadowRadius=1.45f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
    @Override protected float getDeathMaxRotation(WallOfFlesh entity){return 0;}
    private static final class Model extends GeoModel<WallOfFlesh> {
        private static ResourceLocation id(String path){return new ResourceLocation(Riftstrata.ID,path);}
        @Override public ResourceLocation getModelResource(WallOfFlesh e){return id("geo/wall_of_flesh.geo.json");}
        @Override public ResourceLocation getTextureResource(WallOfFlesh e){return id("textures/entity/wall_of_flesh.png");}
        @Override public ResourceLocation getAnimationResource(WallOfFlesh e){return id("animations/wall_of_flesh.animation.json");}
    }
}
