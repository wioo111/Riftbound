package dev.riftstrata.world.riftlife;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.riftstrata.Riftstrata;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.List;
import java.util.ArrayList;
import java.util.UUID;
import java.util.HashMap;
import java.util.HashSet;
import org.joml.Matrix4f;
import org.joml.Matrix3f;

/** Local client projection over actual loaded solid surfaces. No decals in world saves.
 * Unlike vanilla near-foot shadows, visible from below while the whale is outside the camera frustum.
 */
@Mod.EventBusSubscriber(modid=Riftstrata.ID, value=Dist.CLIENT)
public final class FloatingWhaleGroundShadow {
    private static final RenderType TYPE=RenderType.entityShadow(new ResourceLocation("minecraft","textures/misc/shadow.png"));
    private record Tile(int x,int y,int z) {}
    private record Window(long refresh,int x,int z,int y,List<Tile> tiles) {}
    private static final HashMap<UUID,Window> CACHE=new HashMap<>();
    private static Object lastLevel;
    private FloatingWhaleGroundShadow() {}
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance();
        if(mc.level!=lastLevel) { CACHE.clear(); lastLevel=mc.level; }
        if(mc.level==null || mc.player==null || !mc.options.entityShadows().get()) { CACHE.clear(); return; }
        Vec3 camera=event.getCamera().getPosition();
        // Bounded camera-near client entity query; maximum two drawn shadows.
        var whales=mc.level.getEntitiesOfClass(FloatingWhale.class,
                new AABB(camera.x-28,camera.y-4,camera.z-28,camera.x+28,camera.y+22,camera.z+28),
                w->w.isAlive() && w.bodyScale()>=.8F);
        whales.sort(java.util.Comparator.comparingDouble(w->w.distanceToSqr(camera)));
        HashSet<UUID> present=new HashSet<>();
        var source=mc.renderBuffers().bufferSource();
        VertexConsumer out=source.getBuffer(TYPE);
        Matrix4f mat=event.getPoseStack().last().pose();
        Matrix3f normal=event.getPoseStack().last().normal();
        for(var whale:whales) {
            if(present.size()>=2) break;
            present.add(whale.getUUID());
            Vec3 pos=whale.getPosition(event.getPartialTick());
            float radius=6.6F*whale.bodyScale();
            int x=Mth.floor(pos.x), y=Mth.floor(pos.y), z=Mth.floor(pos.z);
            long now=mc.level.getGameTime();
            Window win=CACHE.get(whale.getUUID());
            if(win==null || win.refresh<=now || win.x!=x || win.z!=z || win.y!=y) {
                List<Tile> tiles=new ArrayList<>();
                // At most 17*17 height samples, refreshed at most on integer motion or 6 ticks.
                int r=Mth.ceil(radius);
                for(int dx=-r;dx<=r;dx++) for(int dz=-r;dz<=r;dz++) {
                    BlockPos column=new BlockPos(x+dx,y,z+dz);
                    if(!mc.level.hasChunkAt(column)) continue;
                    int top=mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column.getX(),column.getZ());
                    if(top>y || top<y-20) continue; // avoid overlying islands and distant void
                    BlockPos support=new BlockPos(column.getX(),top-1,column.getZ());
                    if(mc.level.getBlockState(support).isFaceSturdy(mc.level,support,Direction.UP)
                            && mc.level.getBlockState(support.above()).isAir())
                        tiles.add(new Tile(support.getX(),top,support.getZ()));
                }
                win=new Window(now+6,x,z,y,List.copyOf(tiles));
                CACHE.put(whale.getUUID(),win);
            }
            for(Tile tile:win.tiles) {
                float u0=(float)((tile.x-pos.x)/(2*radius)+.5), u1=u0+1/(2*radius);
                float v0=(float)((tile.z-pos.z)/(2*radius)+.5), v1=v0+1/(2*radius);
                if(u1<=0||v1<=0||u0>=1||v0>=1) continue;
                float alpha=.38F*Mth.clamp(1-(float)(pos.y-tile.y)/22F,0F,1F);
                float lx=(float)(tile.x-camera.x), lz=(float)(tile.z-camera.z);
                float ly=(float)(tile.y+.012-camera.y);
                vertex(out,mat,normal,lx,ly,lz,u0,v0,alpha);
                vertex(out,mat,normal,lx,ly,lz+1,u0,v1,alpha);
                vertex(out,mat,normal,lx+1,ly,lz+1,u1,v1,alpha);
                vertex(out,mat,normal,lx+1,ly,lz,u1,v0,alpha);
            }
        }
        CACHE.keySet().retainAll(present); // immediate unload/death/leave cleanup
        source.endBatch(TYPE);
    }
    private static void vertex(VertexConsumer out,Matrix4f mat,Matrix3f norm,float x,float y,float z,float u,float v,float a) {
        out.vertex(mat,x,y,z).color(1F,1F,1F,a).uv(Mth.clamp(u,0,1),Mth.clamp(v,0,1))
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm,0,1,0).endVertex();
    }
}
