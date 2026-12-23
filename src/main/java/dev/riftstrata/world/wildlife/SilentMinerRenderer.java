package dev.riftstrata.world.wildlife;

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
