package dev.riftstrata.world.riftlife;

import dev.riftstrata.Riftstrata;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@Mod.EventBusSubscriber(modid = Riftstrata.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RiftLifeRenderer {
    private RiftLifeRenderer() {}

    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RiftLife.FLOATING_WHALE.get(), ctx -> new Renderer<>(ctx, "floating_whale", 1.10F));
        event.registerEntityRenderer(RiftLife.ROCK_SHELL.get(), ctx -> new Renderer<>(ctx, "rock_shell", .46F));
        event.registerEntityRenderer(RiftLife.RIFT_HOUND.get(), ctx -> new Renderer<>(ctx, "rift_hound", .48F));
        event.registerEntityRenderer(RiftLife.VOID_EEL.get(), ctx -> new Renderer<>(ctx, "void_eel", .27F));
        event.registerEntityRenderer(RiftLife.LOST_SENTINEL.get(), ctx -> new Renderer<>(ctx, "lost_sentinel", .45F));
        event.registerEntityRenderer(RiftLife.COURT_GUARD.get(), ctx -> new Renderer<>(ctx, "court_guard", .54F));
        event.registerEntityRenderer(RiftLife.STAR_DEER.get(), ctx -> new Renderer<>(ctx, "star_deer", .43F));
        event.registerEntityRenderer(RiftLife.CRYSTAL_BUTTERFLY.get(), ctx -> new Renderer<>(ctx, "crystal_butterfly", .17F));
    }

    private static final class Renderer<T extends Entity & GeoEntity> extends GeoEntityRenderer<T> {
        Renderer(EntityRendererProvider.Context context, String id, float shadow) {
            super(context, new Model<>(id));
            shadowRadius = shadow;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }

    private static final class Model<T extends Entity & GeoEntity> extends GeoModel<T> {
        private final ResourceLocation geometry, skin, clips;
        Model(String id) {
            geometry = new ResourceLocation(Riftstrata.ID, "geo/" + id + ".geo.json");
            skin = new ResourceLocation(Riftstrata.ID, "textures/entity/" + id + ".png");
            clips = new ResourceLocation(Riftstrata.ID, "animations/" + id + ".animation.json");
        }
        @Override public ResourceLocation getModelResource(T mob) { return geometry; }
        @Override public ResourceLocation getTextureResource(T mob) { return skin; }
        @Override public ResourceLocation getAnimationResource(T mob) { return clips; }
    }
}
