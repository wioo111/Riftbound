package dev.riftstrata.client;

import software.bernie.geckolib.renderer.GeoEntityRenderer;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.moon.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

@Mod.EventBusSubscriber(modid=Riftstrata.ID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class MoonRenderer extends ArrivalRenderer<MoonLord> {
    private MoonRenderer(EntityRendererProvider.Context context) {
        super(context,new Model<>("moon_lord"));
        shadowRadius = 1.1f;
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MoonContent.MOON.get(),MoonRenderer::new);
        event.registerEntityRenderer(MoonContent.TRUE_EYE.get(),context -> new GeoEntityRenderer<>(context,new Model<MoonTrueEye>("moon_true_eye")));
    }
    @Override public boolean shouldRender(MoonLord boss, Frustum frustum, double x, double y, double z) {
        // The palms are drawn by this root renderer, outside its body hitbox.
        // Use the authored 7.2 x 6.6 visibility envelope; keep part hitboxes independent.
        return super.shouldRender(boss, frustum, x, y, z)
            || visibleRig(boss, frustum, x, y, z, 3.6, -1.3, 5.3);
    }
    @Override protected float getDeathMaxRotation(MoonLord boss) { return 0; }

    private static final class Model<T extends Entity & GeoEntity> extends ArrivalModel<T> {
        private static final String[] ORGANS = {"forehead", "left_palm", "right_palm"};
        private final ResourceLocation geometry, texture, clips;
        Model(String id) {
            geometry = new ResourceLocation(Riftstrata.ID,"geo/"+id+".geo.json");
            texture = new ResourceLocation(Riftstrata.ID,"textures/entity/"+id+".png");
            clips = new ResourceLocation(Riftstrata.ID,"animations/"+id+".animation.json");
        }
        @Override public ResourceLocation getModelResource(T e) { return geometry; }
        @Override public ResourceLocation getTextureResource(T e) { return texture; }
        @Override public ResourceLocation getAnimationResource(T e) { return clips; }
        @Override public void setCustomAnimations(T e, long instance, AnimationState<T> state) {
            super.setCustomAnimations(e,instance,state);
            if (e instanceof MoonLord boss) {
                for (int i = 0; i < ORGANS.length; i++) {
                    final boolean open = boss.canHit(i);
                    final boolean broken = (boss.broken() & MoonAnatomy.bit(i)) != 0;
                    getBone(ORGANS[i]+"_iris").ifPresent(b -> b.setHidden(!open));
                    getBone(ORGANS[i]+"_lid").ifPresent(b -> b.setHidden(open || broken));
                    getBone(ORGANS[i]+"_rupture").ifPresent(b -> b.setHidden(!broken));
                }
                final boolean core = boss.canHit(MoonAnatomy.CORE);
                getBone("core_light").ifPresent(b -> b.setHidden(!core));
                getBone("core_plate").ifPresent(b -> b.setHidden(core));
            }
        }
    }
}
