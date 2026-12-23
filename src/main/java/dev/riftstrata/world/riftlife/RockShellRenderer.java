package dev.riftstrata.world.riftlife;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.riftstrata.Riftstrata;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
public final class RockShellRenderer extends GeoEntityRenderer<RockShell> {
    public RockShellRenderer(EntityRendererProvider.Context context){super(context,new Model());shadowRadius=.46F;addRenderLayer(new AutoGlowingGeoLayer<>(this));}
    @Override public void render(RockShell e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        pose.pushPose();float scale=e.bodyScale();pose.scale(scale,scale,scale);shadowRadius=.46F*scale;
        super.render(e,yaw,partial,pose,buffers,light);pose.popPose();
    }
    @Override protected float getDeathMaxRotation(RockShell e){return 0;}
    private static final class Model extends GeoModel<RockShell>{
        @Override public ResourceLocation getModelResource(RockShell e){return new ResourceLocation(Riftstrata.ID,"geo/rock_shell.geo.json");}
        @Override public ResourceLocation getTextureResource(RockShell e){
            String suffix=((e.pigment()&1)!=0?"_amber":"")+((e.pigment()&2)!=0?"_moss":"");
            return new ResourceLocation(Riftstrata.ID,"textures/entity/rock_shell"+suffix+".png");
        }
        @Override public ResourceLocation getAnimationResource(RockShell e){return new ResourceLocation(Riftstrata.ID,"animations/rock_shell.animation.json");}
    }
}
