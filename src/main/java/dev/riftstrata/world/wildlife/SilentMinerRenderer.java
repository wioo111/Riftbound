package dev.riftstrata.world.wildlife;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Preserves miner head-look behavior when the pick is down; only the helmet lamp uses emissive pixels. */
public final class SilentMinerRenderer extends GeoEntityRenderer<SilentMiner> {
    public SilentMinerRenderer(EntityRendererProvider.Context ctx){
        super(ctx,new Model());shadowRadius=.31F;addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
    @Override protected float getDeathMaxRotation(SilentMiner mob){return 0;}
    @Override public boolean shouldRender(SilentMiner mob,Frustum frustum,double x,double y,double z){
        if(super.shouldRender(mob,frustum,x,y,z))return true;
        return mob.shouldRender(x,y,z)&&frustum.isVisible(mob.getBoundingBoxForCulling().inflate(mob.isDeadOrDying()?2.5:1.1,1,1.1));
    }
    @Override public void render(SilentMiner mob,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        // Entity-owned scratch vanishes with the entity, its chunk or work state.
        // No particle setting dependency, block changes, scan or lingering break overlay.
        mob.scratchWall().ifPresent(wall->drawScratches(mob,wall,mob.scratchFace(),partial,pose,buffers));
        super.render(mob,yaw,partial,pose,buffers,light);
    }
    private static void drawScratches(SilentMiner mob,BlockPos wall,Direction face,float partial,PoseStack pose,MultiBufferSource buffers){
        var level=mob.level();
        if(!face.getAxis().isHorizontal()||!level.hasChunkAt(wall))return;
        BlockPos adjacent=wall.relative(face);
        if(!level.hasChunkAt(adjacent))return;
        var rock=level.getBlockState(wall);
        var front=level.getBlockState(adjacent);
        if(!SilentMiner.barrenRock(rock)||!rock.isFaceSturdy(level,wall,face)
                ||!front.getFluidState().isEmpty()||!front.getCollisionShape(level,adjacent).isEmpty())return;
        Vec3 p=Vec3.atCenterOf(wall).add(Vec3.atLowerCornerOf(face.getNormal()).scale(.507)).subtract(mob.getPosition(partial));
        int light=LevelRenderer.getLightColor(level,adjacent);
        BlockState grit=(rock.is(Blocks.DEEPSLATE)||rock.is(Blocks.COBBLED_DEEPSLATE)||rock.is(Blocks.DEEPSLATE_BRICKS)||rock.is(Blocks.CRACKED_DEEPSLATE_BRICKS)
                ?Blocks.ANDESITE:Blocks.COBBLED_DEEPSLATE).defaultBlockState();
        pose.pushPose();
        pose.translate(p.x,p.y,p.z);
        pose.mulPose(Axis.YP.rotationDegrees(-face.toYRot()));
        // Three shallow irregular scratches. Local +Z faces the real open side.
        scratch(pose,buffers,grit,-.30,.10,.041F,.24F,-19,light);
        scratch(pose,buffers,grit, .23,.16,.047F,.29F,-15,light);
        scratch(pose,buffers,grit, .34,-.10,.035F,.19F,-24,light);
        pose.popPose();
    }
    private static void scratch(PoseStack pose,MultiBufferSource buffers,BlockState grit,double u,double v,float width,float height,float angle,int light){
        pose.pushPose();
        pose.translate(u,v,0);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        pose.translate(-width/2,-height/2,0);
        pose.scale(width,height,.010F);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(grit,pose,buffers,light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
    private static final class Model extends GeoModel<SilentMiner>{
        @Override public ResourceLocation getModelResource(SilentMiner mob){return new ResourceLocation("riftstrata","geo/silent_miner.geo.json");}
        @Override public ResourceLocation getTextureResource(SilentMiner mob){
            return new ResourceLocation("riftstrata","textures/entity/silent_miner"+((mob.getUUID().getLeastSignificantBits()&1L)==0?"":"_alt")+".png");
        }
        @Override public ResourceLocation getAnimationResource(SilentMiner mob){return new ResourceLocation("riftstrata","animations/silent_miner.animation.json");}
        @Override public void setCustomAnimations(SilentMiner mob,long instance,AnimationState<SilentMiner> state){
            super.setCustomAnimations(mob,instance,state);
            if(!mob.digging()&&!mob.isDeadOrDying())
                getBone("head").ifPresent(head->{
                    head.setRotY(Mth.clamp(Mth.wrapDegrees(mob.yHeadRot-mob.yBodyRot),-70,70)*Mth.DEG_TO_RAD);
                    head.setRotX(Mth.clamp(mob.getXRot(),-40,40)*Mth.DEG_TO_RAD);
                });
        }
    }
}
