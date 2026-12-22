package dev.riftstrata.client;

import dev.riftstrata.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;

@Mod.EventBusSubscriber(modid = Riftstrata.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GuardianRenderer extends ArrivalRenderer<FroststoneGuardian> {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Riftstrata.TYPE.get(), GuardianRenderer::new);
    }

    private GuardianRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = 1.1f;
    }


    // Authored rig envelope, independent from the smaller physical body.
    @Override public boolean shouldRender(FroststoneGuardian boss,Frustum frustum,double x,double y,double z) {
        return super.shouldRender(boss,frustum,x,y,z) || visibleRig(boss,frustum,x,y,z,3.0,-1.5,5.5);
    }
    @Override protected float getDeathMaxRotation(FroststoneGuardian entity) { return 0; }

    private static final class Model extends ArrivalModel<FroststoneGuardian> {
        private static final ResourceLocation GEO = new ResourceLocation("riftstrata", "geo/froststone_guardian.geo.json");
        private static final ResourceLocation SKIN = new ResourceLocation("riftstrata", "textures/entity/froststone_guardian.png");
        private static final ResourceLocation RAGE = variant("awakened");
        private static final ResourceLocation ICE = variant("armored");
        private static final ResourceLocation ICE_RAGE = variant("armored_awakened");
        private static ResourceLocation variant(String suffix) {
            return new ResourceLocation("riftstrata","textures/entity/froststone_guardian_"+suffix+".png");
        }
        private static final ResourceLocation CLIPS = new ResourceLocation("riftstrata", "animations/froststone_guardian.animation.json");
        public ResourceLocation getModelResource(FroststoneGuardian entity) { return GEO; }
        public ResourceLocation getTextureResource(FroststoneGuardian entity) {
            if (entity.armored()) return entity.second() ? ICE_RAGE : ICE;
            return entity.second() ? RAGE : SKIN;
        }
        public ResourceLocation getAnimationResource(FroststoneGuardian entity) { return CLIPS; }
    }
}
