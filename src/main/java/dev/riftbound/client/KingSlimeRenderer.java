package dev.riftbound.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.riftbound.Riftbound;
import dev.riftbound.kingslime.KingSlime;
import dev.riftbound.kingslime.KingSlimeContent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SlimeRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid=Riftbound.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class KingSlimeRenderer extends GeoEntityRenderer<KingSlime> {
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

    @Override protected float getDeathMaxRotation(KingSlime e) { return 0; }

    private static final class Model extends ArrivalModel<KingSlime> {
        private static final ResourceLocation GEO=new ResourceLocation(Riftbound.ID,"geo/king_slime.geo.json");
        private static final ResourceLocation TEX=new ResourceLocation(Riftbound.ID,"textures/entity/king_slime.png");
        private static final ResourceLocation ANIM=new ResourceLocation(Riftbound.ID,"animations/king_slime.animation.json");
        @Override public ResourceLocation getModelResource(KingSlime boss) { return GEO; }
        @Override public ResourceLocation getTextureResource(KingSlime boss) { return TEX; }
        @Override public ResourceLocation getAnimationResource(KingSlime boss) { return ANIM; }
    }
}
