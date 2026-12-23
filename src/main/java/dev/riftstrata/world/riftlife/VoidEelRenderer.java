package dev.riftstrata.world.riftlife;

import dev.riftstrata.Riftstrata;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Only the thin authored fin masks need translucent pixels; all other entities retain their renderer. */
public final class VoidEelRenderer extends GeoEntityRenderer<VoidEel>{
    public VoidEelRenderer(EntityRendererProvider.Context context){super(context,new Model());shadowRadius=.27F;addRenderLayer(new AutoGlowingGeoLayer<>(this));}
    @Override public RenderType getRenderType(VoidEel eel,ResourceLocation texture,MultiBufferSource buffers,float tick){
        return RenderType.entityTranslucent(texture);
    }
    @Override protected float getDeathMaxRotation(VoidEel eel){return 0;}
    private static final class Model extends GeoModel<VoidEel>{
        private String variant(VoidEel eel){return (eel.getUUID().getLeastSignificantBits()&1L)==0?"void_eel":"void_eel_alt";}
        @Override public ResourceLocation getModelResource(VoidEel eel){return new ResourceLocation(Riftstrata.ID,"geo/"+variant(eel)+".geo.json");}
        @Override public ResourceLocation getTextureResource(VoidEel eel){return new ResourceLocation(Riftstrata.ID,"textures/entity/"+variant(eel)+".png");}
        @Override public ResourceLocation getAnimationResource(VoidEel eel){return new ResourceLocation(Riftstrata.ID,"animations/void_eel.animation.json");}
    }
}
