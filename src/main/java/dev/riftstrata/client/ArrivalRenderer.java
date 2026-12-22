package dev.riftstrata.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Apply the same world plane to animated geometry and its emissive pass. */
abstract class ArrivalRenderer<T extends Mob & GeoEntity> extends GeoEntityRenderer<T> {
    private boolean clipping;
    private final Vector3f up=new Vector3f();
    private float limit;
    private final Corner[] input=new Corner[4], output=new Corner[6];

    ArrivalRenderer(EntityRendererProvider.Context ctx, ArrivalModel<T> model) {
        super(ctx,model);
        for(int i=0;i<input.length;i++) input[i]=new Corner();
        for(int i=0;i<output.length;i++) output[i]=new Corner();
    }

    /**
     * Model-space visibility only. Keep the vanilla distance gate and require a
     * visible frustum box, without changing selection, damage, or collisions.
     */
    static boolean visibleRig(Mob mob, Frustum frustum, double x, double y, double z,
            double radius, double lower, double upper) {
        if (!mob.shouldRender(x,y,z)) return false;
        double px=mob.getX(), py=mob.getY(), pz=mob.getZ();
        return frustum.isVisible(new AABB(px-radius,py+lower,pz-radius,px+radius,py+upper,pz+radius));
    }

    @Override public void render(T mob,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        Manifestation fx=Manifestation.find(mob);
        if(fx==null) {
            super.render(mob,yaw,partial,pose,buffers,light);
            return;
        }
        if(fx.pending()) return;
        pose.pushPose();
        try {
            Matrix4f base=pose.last().pose();
            float cut=fx.cut(partial);
            clipping=Float.isFinite(cut);
            if(clipping) {
                base.transformDirection(0,1,0,up);
                limit=up.dot(base.m30(),base.m31(),base.m32())+cut*up.lengthSquared();
            }
            fx.pose(pose,partial);
            super.render(mob,yaw,partial,pose,buffers,light);
        } finally {
            clipping=false;
            pose.popPose();
        }
    }

    private static final class Corner {
        final Vector3f pos=new Vector3f();
        float u,v,d;
        void between(Corner a,Corner b,float f) {
            a.pos.lerp(b.pos,f,pos);
            u=a.u+(b.u-a.u)*f;
            v=a.v+(b.v-a.v)*f;
        }
    }

    @Override public void createVerticesOfQuad(GeoQuad quad,Matrix4f matrix,Vector3f normal,VertexConsumer buffer,
            int light,int overlay,float r,float g,float b,float alpha) {
        if(!clipping) {
            super.createVerticesOfQuad(quad,matrix,normal,buffer,light,overlay,r,g,b,alpha);
            return;
        }
        for(int i=0;i<4;i++) {
            var vertex=quad.vertices()[i];
            var c=input[i];
            matrix.transformPosition(vertex.position(),c.pos);
            c.u=vertex.texU();
            c.v=vertex.texV();
            c.d=up.dot(c.pos)-limit;
        }
        int n=0;
        Corner prev=input[3];
        for(Corner c:input) {
            if((prev.d<=0)!=(c.d<=0)) output[n++].between(prev,c,prev.d/(prev.d-c.d));
            if(c.d<=0) output[n++].between(c,c,0);
            prev=c;
        }
        // A clipped convex quad has at most five corners. Pad triangles for the QUADS buffer.
        for(int i=1;i<n-1;i+=2) {
            for(int j=0;j<4;j++) {
                Corner c=output[j==0?0:Math.min(n-1,i+j-1)];
                buffer.vertex(c.pos.x,c.pos.y,c.pos.z,r,g,b,alpha,c.u,c.v,overlay,light,normal.x,normal.y,normal.z);
            }
        }
    }
}
