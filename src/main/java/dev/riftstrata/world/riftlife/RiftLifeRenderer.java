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
        event.registerEntityRenderer(RiftLife.FLOATING_WHALE.get(), FloatingWhaleRenderer::new);
        event.registerEntityRenderer(RiftLife.ROCK_SHELL.get(), ctx -> new Renderer<>(ctx, "rock_shell", .46F));
        event.registerEntityRenderer(RiftLife.RIFT_HOUND.get(), ctx -> new Renderer<>(ctx, "rift_hound", .48F));
        event.registerEntityRenderer(RiftLife.VOID_EEL.get(), ctx -> new Renderer<>(ctx, "void_eel", .27F));
        event.registerEntityRenderer(RiftLife.LOST_SENTINEL.get(), ctx -> new Renderer<>(ctx, "lost_sentinel", .45F));
        event.registerEntityRenderer(RiftLife.COURT_GUARD.get(), ctx -> new Renderer<>(ctx, "court_guard", .54F));
        event.registerEntityRenderer(RiftLife.STAR_DEER.get(), ctx -> new Renderer<>(ctx, "star_deer", .43F));
        event.registerEntityRenderer(RiftLife.CRYSTAL_BUTTERFLY.get(), CrystalButterflyRenderer::new);
    }

    private static final class Renderer<T extends Entity & GeoEntity> extends GeoEntityRenderer<T> {
        Renderer(EntityRendererProvider.Context context, String id, float shadow) {
            super(context, new Model<>(id));
            shadowRadius = shadow;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
        // Every entity rendered here now has a rig-authored death pose.
        // Suppress GeckoLib's generic corpse roll so it is not applied twice.
        @Override protected float getDeathMaxRotation(T animatable) { return 0F; }
        @Override public boolean shouldRender(T mob, net.minecraft.client.renderer.culling.Frustum frustum,
                                              double x, double y, double z) {
            if (super.shouldRender(mob, frustum, x, y, z)) return true;
            // A lying large rig extends beyond its still-upright live hitbox. Keep only
            // the existing death-animation tail visible near a frustum edge, not at longer range.
            return mob instanceof net.minecraft.world.entity.LivingEntity living && living.isDeadOrDying()
                    && mob.shouldRender(x, y, z)
                    && frustum.isVisible(mob.getBoundingBoxForCulling().inflate(2.5, 1.0, 2.5));
        }


    }

    private static final class Model<T extends Entity & GeoEntity> extends GeoModel<T> {
        private final ResourceLocation geometry, skin, clips;
        Model(String id) {
            geometry = new ResourceLocation(Riftstrata.ID, "geo/" + id + ".geo.json");
            skin = new ResourceLocation(Riftstrata.ID, "textures/entity/" + id + ".png");
            clips = new ResourceLocation(Riftstrata.ID, "animations/" + id + ".animation.json");
        }
        @Override public ResourceLocation getModelResource(T mob) {
            if (mob instanceof StarDeer && (mob.getUUID().getLeastSignificantBits()&1L)!=0)
                return new ResourceLocation(Riftstrata.ID,"geo/star_deer_alt.geo.json");
            if (mob instanceof RiftHound && (mob.getUUID().getLeastSignificantBits()&1L)!=0)
                return new ResourceLocation(Riftstrata.ID,"geo/rift_hound_alt.geo.json");
            return geometry;
        }
        @Override public ResourceLocation getTextureResource(T mob) {
            if (mob instanceof CourtGuard) {
                int variant = Math.floorMod(mob.getUUID().hashCode(),3);
                if (variant > 0) return new ResourceLocation(Riftstrata.ID, "textures/entity/court_guard_worn" + variant + ".png");
            }
            if (mob instanceof LostSentinel) {
                int variant = Math.floorMod(mob.getUUID().hashCode(),3);
                if (variant>0) return new ResourceLocation(Riftstrata.ID,"textures/entity/lost_sentinel_worn"+variant+".png");
            }
            if (mob instanceof StarDeer && (mob.getUUID().getLeastSignificantBits()&1L)!=0)
                return new ResourceLocation(Riftstrata.ID,"textures/entity/star_deer_alt.png");
            if (mob instanceof RiftHound && (mob.getUUID().getLeastSignificantBits()&1L)!=0)
                return new ResourceLocation(Riftstrata.ID,"textures/entity/rift_hound_alt.png");
            return skin;
        }
        @Override public ResourceLocation getAnimationResource(T mob) { return clips; }
    }
}
