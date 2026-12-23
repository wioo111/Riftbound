package dev.riftstrata.world.riftlife;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.riftstrata.Riftstrata;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
/** Separate translucent crystal-wing renderer, no common entity pipeline change. */
public final class CrystalButterflyRenderer extends GeoEntityRenderer<CrystalButterfly> {
    public CrystalButterflyRenderer(EntityRendererProvider.Context context){
        super(context,new Model());shadowRadius=.17F;addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
    @Override public RenderType getRenderType(CrystalButterfly e,ResourceLocation texture,MultiBufferSource buffers,float tick){
        return RenderType.entityTranslucent(texture);
    }
    @Override public void render(CrystalButterfly e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        pose.pushPose();float scale=e.bodyScale();pose.scale(scale,scale,scale);shadowRadius=.17F*scale;
        super.render(e,yaw,partial,pose,buffers,light);pose.popPose();
    }
    @Override protected float getDeathMaxRotation(CrystalButterfly e){return 0;}
    private static final class Model extends GeoModel<CrystalButterfly>{
        @Override public ResourceLocation getModelResource(CrystalButterfly e){return new ResourceLocation(Riftstrata.ID,"geo/crystal_butterfly.geo.json");}
        @Override public ResourceLocation getTextureResource(CrystalButterfly e){
            String suffix=switch(e.pigment()){case 1->"_violet";case 2->"_teal";default->"";};
            return new ResourceLocation(Riftstrata.ID,"textures/entity/crystal_butterfly"+suffix+".png");
        }
        @Override public ResourceLocation getAnimationResource(CrystalButterfly e){return new ResourceLocation(Riftstrata.ID,"animations/crystal_butterfly.animation.json");}
    }
}
