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

@Mod.EventBusSubscriber(modid = Riftstrata.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RuinScavengerRenderer extends GeoEntityRenderer<RuinScavenger> {
    private RuinScavengerRenderer(EntityRendererProvider.Context context) {
        super(context, new ScavengerModel());
        shadowRadius = .24f;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AncientMobContent.RUIN_SCAVENGER.get(), RuinScavengerRenderer::new);
    }

    @Override protected float getDeathMaxRotation(RuinScavenger sentinel) {
        return 0;
    }

    private static final class ScavengerModel extends GeoModel<RuinScavenger> {
        private static final ResourceLocation MODEL = resource("geo/ruin_scavenger.geo.json");
        private static final ResourceLocation TEXTURE = resource("textures/entity/ruin_scavenger.png");
        private static final ResourceLocation ANIMATION = resource("animations/ruin_scavenger.animation.json");

        private static ResourceLocation resource(String path) {
            return new ResourceLocation(Riftstrata.ID, path);
        }

        @Override public ResourceLocation getModelResource(RuinScavenger entity) {
            int v=Math.floorMod(entity.getUUID().hashCode(),3);return v==0?MODEL:resource("geo/ruin_scavenger_worn"+v+".geo.json");
        }
        @Override public ResourceLocation getTextureResource(RuinScavenger entity) {
            int v=Math.floorMod(entity.getUUID().hashCode(),3);return v==0?TEXTURE:resource("textures/entity/ruin_scavenger_worn"+v+".png");
        }
        @Override public ResourceLocation getAnimationResource(RuinScavenger entity) { return ANIMATION; }
    }
}
