package dev.riftstrata.client;

import dev.riftstrata.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;

@Mod.EventBusSubscriber(modid=Riftstrata.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class DeerRenderer extends ArrivalRenderer<Deerclops> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Riftstrata.DEER.get(),DeerRenderer::new);
    }
    private DeerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new Model());
        shadowRadius=1.35f;
        addRenderLayer(new software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer<>(this));
    }
    // The animated model can reach beyond the physical box; this bounds only frustum testing.
    @Override public boolean shouldRender(Deerclops boss, Frustum frustum, double x, double y, double z) {
        return super.shouldRender(boss, frustum, x, y, z)
            || visibleRig(boss, frustum, x, y, z, 4.5, -1.5, 7.5);
    }
    @Override protected float getDeathMaxRotation(Deerclops e) { return 0; }
    private static final class Model extends ArrivalModel<Deerclops> {
        @Override public void setCustomAnimations(Deerclops e,long id,software.bernie.geckolib.core.animation.AnimationState<Deerclops> state) {
            super.setCustomAnimations(e,id,state);
            getBone("shardR").ifPresent(b->b.setHidden(!e.crystal()||e.shards()<2));
            getBone("shardL").ifPresent(b->b.setHidden(!e.crystal()||e.shards()<1));
        }
        public ResourceLocation getModelResource(Deerclops e) { return GEO; }
        public ResourceLocation getTextureResource(Deerclops e) { return e.crystal()?CRYSTAL:SKIN; }
        public ResourceLocation getAnimationResource(Deerclops e) { return CLIP; }
        private static final ResourceLocation GEO=new ResourceLocation("riftstrata","geo/deerclops.geo.json"),
            CRYSTAL=new ResourceLocation("riftstrata","textures/entity/deerclops_crystal.png"),
            SKIN=new ResourceLocation("riftstrata","textures/entity/deerclops.png"),
            CLIP=new ResourceLocation("riftstrata","animations/deerclops.animation.json");
    }
}
