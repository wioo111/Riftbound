package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.abyss.AbyssEcology;
import dev.riftstrata.world.abyss.LanternJelly;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import software.bernie.geckolib.core.animation.AnimationState;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@Mod.EventBusSubscriber(modid = Riftstrata.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class LanternJellyRenderer extends GeoEntityRenderer<LanternJelly> {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbyssEcology.LANTERN_JELLY.get(), LanternJellyRenderer::new);
    }

    private LanternJellyRenderer(EntityRendererProvider.Context context) {
        super(context, new JellyModel());
        shadowRadius = 0.18F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override public RenderType getRenderType(LanternJelly jelly,ResourceLocation texture,MultiBufferSource buffers,float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override protected float getDeathMaxRotation(LanternJelly jelly) {
        return 0;
    }

    private static final class JellyModel extends GeoModel<LanternJelly> {
        private static final ResourceLocation GEO = new ResourceLocation(Riftstrata.ID, "geo/lantern_jelly.geo.json");
        private static final ResourceLocation[][] SKINS=new ResourceLocation[3][3];
        static {
            for(int v=0;v<3;v++)for(int p=0;p<3;p++)SKINS[v][p]=new ResourceLocation(Riftstrata.ID,
                "textures/entity/lantern_jelly_v"+v+"_p"+p+".png");
        }
        private static final ResourceLocation CLIPS =
            new ResourceLocation(Riftstrata.ID, "animations/lantern_jelly.animation.json");

        @Override public ResourceLocation getModelResource(LanternJelly jelly) { return GEO; }
        @Override public ResourceLocation getTextureResource(LanternJelly jelly) {
            int variant=Math.floorMod(jelly.getUUID().hashCode(),3);
            int pulse=jelly.isDeadOrDying()?0:Math.min(2,(int)(jelly.pulseContraction(0)*3));
            return SKINS[variant][pulse];
        }
        @Override public void setCustomAnimations(LanternJelly jelly,long instance,AnimationState<LanternJelly> state){
            super.setCustomAnimations(jelly,instance,state);
            if(jelly.isDeadOrDying()||jelly.hurtTime>0)return;
            float partial=state.getPartialTick();
            float c=jelly.pulseContraction(partial),p=jelly.pulsePhase(partial);
            getBone("umbrella_outer").ifPresent(b->{b.setScaleX(1-.17F*c);b.setScaleZ(1-.17F*c);b.setScaleY(1+.22F*c);});
            getBone("umbrella_inner").ifPresent(b->{b.setScaleX(1-.12F*c);b.setScaleZ(1-.12F*c);b.setScaleY(1+.16F*c);});
            getBone("core").ifPresent(b->{b.setScaleX(1+.06F*c);b.setScaleZ(1+.06F*c);b.setScaleY(1+.06F*c);});
            for(int i=0;i<8;i++){
                final int index=i;
                float lag=(float)Math.sin((p-index*2.7)*Math.PI/20);
                getBone("tentacle_"+i).ifPresent(b->{
                    b.setRotX(.10F*lag);b.setRotZ(.085F*lag*((index&1)==0?1:-1));
                    b.setScaleY(jelly.condensed()?.65F:1-.12F*c);
                });
                getBone("filament_"+i).ifPresent(b->{
                    b.setRotX(.075F*lag);b.setRotZ(.06F*lag);
                    b.setScaleX(.35F);b.setScaleZ(.35F);
                    b.setScaleY(jelly.condensed()?.67F:1-.09F*c);
                });
            }
        }
        @Override public ResourceLocation getAnimationResource(LanternJelly jelly) { return CLIPS; }
    }
}
