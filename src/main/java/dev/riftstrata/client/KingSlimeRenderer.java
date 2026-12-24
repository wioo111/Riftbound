package dev.riftstrata.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.kingslime.KingSlime;
import dev.riftstrata.kingslime.KingSlimeContent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SlimeRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;

@Mod.EventBusSubscriber(modid=Riftstrata.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class KingSlimeRenderer extends ArrivalRenderer<KingSlime> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(KingSlimeContent.KING.get(),KingSlimeRenderer::new);
        e.registerEntityRenderer(KingSlimeContent.MINION.get(),SlimeRenderer::new);
    }

    private KingSlimeRenderer(EntityRendererProvider.Context context) {
        super(context,new Model());
        shadowRadius=1.65f;
    }

    @Override public RenderType getRenderType(KingSlime e,ResourceLocation texture,MultiBufferSource source,float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override public void render(KingSlime e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        float scale=e.width()/4.2f;
        shadowRadius=1.65f*scale;
        pose.pushPose();
        pose.scale(scale,scale,scale);
        super.render(e,yaw,partial,pose,buffers,light);
        pose.popPose();
    }

    @Override public boolean shouldRender(KingSlime e, Frustum frustum, double x, double y, double z) {
        // The crown is independent of the gel body's squash/stretch and can
        // be above the vanilla inflated collision box. At maximum health,
        // its idle top is 3.65625 blocks while the default culling top is 3.188.
        // The animated gel's largest horizontal radial sweep is 3.5925 blocks;
        // use a bounded render-only envelope, scaled exactly like render().
        float scale=e.width()/4.2f;
        return super.shouldRender(e,frustum,x,y,z)
            || visibleRig(e,frustum,x,y,z,3.75*scale,-1.0*scale,5.0*scale);
    }

    @Override protected float getDeathMaxRotation(KingSlime e) { return 0; }

    private static final class Model extends ArrivalModel<KingSlime> {
        private static final ResourceLocation GEO=new ResourceLocation(Riftstrata.ID,"geo/king_slime.geo.json");
        private static final ResourceLocation TEX=new ResourceLocation(Riftstrata.ID,"textures/entity/king_slime.png");
        private static final ResourceLocation ANIM=new ResourceLocation(Riftstrata.ID,"animations/king_slime.animation.json");
        @Override public ResourceLocation getModelResource(KingSlime boss) { return GEO; }
        @Override public ResourceLocation getTextureResource(KingSlime boss) { return TEX; }
        @Override public ResourceLocation getAnimationResource(KingSlime boss) { return ANIM; }
    }
}
