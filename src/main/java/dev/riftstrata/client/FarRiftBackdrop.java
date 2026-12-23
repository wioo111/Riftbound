package dev.riftstrata.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.farrift.FarRiftPortal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A distant, purely celestial rift-scar silhouette. It has no location in the
 * world: no blocks, light, particles, target markers or navigable fake islands.
 * The bounded mesh is authored once, drawn before terrain on the vanilla sky.
 */
@Mod.EventBusSubscriber(modid=Riftstrata.ID,value=Dist.CLIENT)
public final class FarRiftBackdrop {
    private static final float RADIUS = 88f;
    // Angular positions in degrees, relative aperture heights in degrees.
    // Tapered tips and fractured opposing edges, rather than level land surfaces.
    private static final float[][] PROFILES = {
        {-1,-6,-6, -0.72f,-4,-1, -0.38f,-7,2, 0,-2,5, .38f,-5,3, .72f,-1,1, 1,-3,-3},
        {-1,-2,-2, -.72f,-6,1, -.38f,-3,4, 0,-7,2, .38f,-4,5, .72f,-2,1, 1,0,0},
        {-1,1,1, -.72f,-2,3, -.38f,-5,2, 0,-1,6, .38f,-3,3, .72f,-5,-1, 1,-2,-2}
    };
    // center heading, half angular width, center elevation, profile index
    private static final float[][] SCARS = {
        {8,19,17,0}, {63,13,9,1}, {122,23,23,2},
        {184,18,13,1}, {246,22,20,0}, {304,16,11,2}
    };
    private static final float[] MESH = buildMesh();

    private FarRiftBackdrop() {}

    private static float[] buildMesh() {
        int intervals = PROFILES[0].length / 3 - 1;
        // Each strip interval contains two inward-facing triangles. The two
        // endpoints taper to zero; omit their degenerate triangles.
        float[] mesh = new float[SCARS.length * (intervals * 6 - 6) * 3];
        int at=0;
        for (float[] scar : SCARS) {
            float[] profile = PROFILES[(int)scar[3]];
            for (int i=0;i<intervals;i++) {
                int a=i*3, b=a+3;
                if(i!=0) {
                    at=vertex(mesh,at,scar,profile,a,false);
                    at=vertex(mesh,at,scar,profile,a,true);
                    at=vertex(mesh,at,scar,profile,b,false);
                }
                if(i!=intervals-1) {
                    at=vertex(mesh,at,scar,profile,b,false);
                    at=vertex(mesh,at,scar,profile,a,true);
                    at=vertex(mesh,at,scar,profile,b,true);
                }
            }
        }
        if (at != mesh.length) throw new IllegalStateException("Rift sky mesh size");
        return mesh;
    }

    private static int vertex(float[] mesh,int at,float[] scar,float[] profile,int point,boolean upper) {
        double theta=Math.toRadians(scar[0]+profile[point]*scar[1]);
        double height=Math.toRadians(scar[2]+profile[point+(upper?2:1)]);
        // Constant radial distance in the horizontal sky plane. Geometry is
        // relative to the sky camera, with no world position or ticking motion.
        mesh[at++]=(float)(RADIUS*Math.sin(theta));
        mesh[at++]=(float)(RADIUS*Math.tan(height));
        mesh[at++]=(float)(RADIUS*Math.cos(theta));
        return at;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_SKY) return;
        var client=Minecraft.getInstance();
        if(client.level==null || client.player==null
                || !FarRiftPortal.DIMENSION.equals(client.level.dimension())
                || event.getCamera().getFluidInCamera()!=FogType.NONE
                || client.gui.getBossOverlay().shouldCreateWorldFog()) return;
        // AFTER_SKY fires even if vanilla skips the sky: don't add scenery in
        // blindness/darkness where vanilla deliberately suppresses it.
        if(event.getCamera().getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS)||living.hasEffect(MobEffects.DARKNESS))) return;
        var oldShader=RenderSystem.getShader();
        var color=RenderSystem.getShaderColor();
        float r=color[0],g=color[1],b=color[2],a=color[3];
        try {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(false);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            RenderSystem.setShaderColor(1f,1f,1f,1f);
            var buffer=Tesselator.getInstance().getBuilder();
            var matrix=event.getPoseStack().last().pose();
            buffer.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
            for(int i=0;i<MESH.length;i+=3)
                buffer.vertex(matrix,MESH[i],MESH[i+1],MESH[i+2]).color(20,23,39,76).endVertex();
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            // The vanilla sky handoff has depth writes on and blending off;
            // leave fog, culling, matrix, texture bindings and projection untouched.
            RenderSystem.setShaderColor(r,g,b,a);
            RenderSystem.setShader(()->oldShader);
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }
}
