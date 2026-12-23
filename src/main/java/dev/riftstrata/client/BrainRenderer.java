package dev.riftstrata.client;

import software.bernie.geckolib.renderer.GeoEntityRenderer;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.brain.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.model.GeoModel;

@Mod.EventBusSubscriber(modid=Riftstrata.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class BrainRenderer extends ArrivalRenderer<CthulhuBrain> {
    private float echoAlpha=1;
    private BrainRenderer(EntityRendererProvider.Context context) {
        super(context,new Model<>("brain_of_cthulhu"));
        shadowRadius=.78f;
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(BrainContent.BRAIN.get(),BrainRenderer::new);
        e.registerEntityRenderer(BrainContent.GUARD.get(),ctx->new GeoEntityRenderer<BrainGuard>(ctx,new Model<>("brain_guard")) {});
    }
    @Override protected float getDeathMaxRotation(CthulhuBrain e) { return 0; }
    @Override public RenderType getRenderType(CthulhuBrain e,ResourceLocation texture,MultiBufferSource buffers,float tick) {
        return echoAlpha<1?RenderType.entityTranslucent(texture):super.getRenderType(e,texture,buffers,tick);
    }
    @Override public Color getRenderColor(CthulhuBrain e,float partial,int light) {
        return echoAlpha<1?Color.ofRGBA(.86f,.64f,.79f,echoAlpha):Color.WHITE;
    }
    @Override public boolean shouldRender(CthulhuBrain e,Frustum frustum,double x,double y,double z) {
        if (super.shouldRender(e,frustum,x,y,z)) return true;
        if (!e.shouldRender(x,y,z) || !echoPhase(e)) return false;
        Vec3 toward=echoDirection(e);
        if(toward.lengthSqr()<2) return false;
        // The three illusions are emitted by this renderer, not independent entities.
        // Keep the real distance gate and the same loaded/free checks as the draw pass.
        for(int i=1;i<=3;i++) {
            AABB box=e.getBoundingBox().move(echoOffset(toward,i));
            if(frustum.isVisible(box.inflate(.5))&&echoSpace(e,box)) return true;
        }
        return false;
    }
    private static boolean echoPhase(CthulhuBrain e) {
        return e.action()==CthulhuBrain.WINDUP && e.level().getDifficulty()==Difficulty.HARD;
    }
    private static Vec3 echoDirection(CthulhuBrain e) { return new Vec3(e.echoX(),0,e.echoZ()); }
    private static Vec3 echoOffset(Vec3 toward,int i) {
        return toward.add(toward.scale(-1).yRot(i*(float)(Math.PI/2)));
    }
    private static boolean echoSpace(CthulhuBrain e,AABB box) {
        return e.level().hasChunksAt(net.minecraft.core.BlockPos.containing(box.minX,box.minY,box.minZ),
            net.minecraft.core.BlockPos.containing(box.maxX,box.maxY,box.maxZ)) && e.level().noCollision(e,box);
    }
    @Override public void render(CthulhuBrain e,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light) {
        super.render(e,yaw,partial,stack,buffers,light);
        if(!echoPhase(e)) return;
        Vec3 toward=echoDirection(e);
        if(toward.lengthSqr()<2) return;
        for(int i=1;i<=3;i++) {
            Vec3 offset=echoOffset(toward,i);
            if(!echoSpace(e,e.getBoundingBox().move(offset)))continue;
            stack.pushPose();
            try {
                stack.translate(offset.x,0,offset.z);
                // False silhouettes pulse out of phase, with an alpha ceiling below the real core.
                echoAlpha=.27f+.22f*(.5f+.5f*(float)Math.sin((e.tickCount+partial)*.55+i*1.7));
                super.render(e,yaw,partial,stack,buffers,light);
            } finally {
                echoAlpha=1;
                stack.popPose();
            }
        }
    }
    private static final class Model<T extends net.minecraft.world.entity.Entity & GeoEntity> extends ArrivalModel<T> {
        private final ResourceLocation geo,skin,clip;
        Model(String name) {
            geo=new ResourceLocation(Riftstrata.ID,"geo/"+name+".geo.json");
            skin=new ResourceLocation(Riftstrata.ID,"textures/entity/"+name+".png");
            clip=new ResourceLocation(Riftstrata.ID,"animations/"+name+".animation.json");
        }
        @Override public ResourceLocation getModelResource(T e) { return geo; }
        @Override public ResourceLocation getTextureResource(T e) { return skin; }
        @Override public ResourceLocation getAnimationResource(T e) { return clip; }
        @Override public void setCustomAnimations(T e,long id,software.bernie.geckolib.core.animation.AnimationState<T> state) {
            super.setCustomAnimations(e,id,state);
            if(e instanceof CthulhuBrain brain) {
                boolean closed=brain.action()==CthulhuBrain.SHIELDED;
                getBone("core").ifPresent(b->b.setHidden(closed));
            }
        }
    }
}
