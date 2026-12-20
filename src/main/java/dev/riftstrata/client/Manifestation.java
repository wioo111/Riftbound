package dev.riftstrata.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.riftstrata.Arrival.Shape;
import dev.riftstrata.Riftstrata;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import static java.lang.Math.*;

/** A fixed world origin, a short lifetime and no persistent effects in the save. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID,value=Dist.CLIENT)
public final class Manifestation {
    private static final ArrayList<Manifestation> active=new ArrayList<>();
    private static final double TAU=2*PI;
    private final Mob mob;
    private final Shape shape;
    private final int start,duration;
    private final Vec3 origin;
    private final double height,radius;
    private final float yaw;
    private final Matrix4f matrix=new Matrix4f();
    private final BufferBuilder mesh=Tesselator.getInstance().getBuilder();
    private double t,fade;

    private Manifestation(Mob mob,Shape shape,int duration) {
        this.mob=mob;
        this.shape=shape;
        this.duration=duration;
        start=mob.tickCount;
        yaw=(float)toRadians(-mob.getYRot());
        height=mob.getBbHeight();
        radius=max(.65,mob.getBbWidth()*.5);
        Vec3 anchor=mob.position();
        if(shape==Shape.TEAR && mob instanceof dev.riftstrata.RiftRay ray) {
            ray.heading=ray.oldHeading=mob.getYRot();
            ray.bank=ray.oldBank=0;
        }
        if(shape==Shape.FANGS || shape==Shape.COIL) {
            // The head is initially underground. Keep the debris at the actual surface.
            var hit=mob.level().clip(new ClipContext(anchor.add(0,4,0),anchor.add(0,-2,0),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mob));
            if(hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK) anchor=hit.getLocation();
        }
        origin=anchor;
    }

    static Manifestation find(Mob mob) {
        for(int i=active.size()-1;i>=0;i--) if(active.get(i).mob==mob) return active.get(i);
        return null;
    }

    boolean pending() { return shape==null; }

    public static void conceal(Mob mob) {
        if(find(mob)==null) active.add(new Manifestation(mob,null,7));
    }

    public static void start(Mob mob,Shape shape,int duration) {
        active.removeIf(f->f.mob==mob);
        active.add(new Manifestation(mob,shape,duration));
        com.mojang.logging.LogUtils.getLogger().debug("Manifestation {} started",shape);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if(event.getLevel().isClientSide()) active.clear();
    }

    private static double ease(double u) {
        u=min(1,max(0,u));
        return u*u*(3-2*u);
    }
    private double age(float partial) { return (mob.tickCount-start+partial)/duration; }

    float cut(float partial) {
        double u=age(partial);
        return switch(shape) {
            case TEAR -> u<.88 ? (float)(origin.y+.25-mob.getPosition(partial).y+6*ease((u-.68)/.20)) : Float.NaN;
            case BOUNCE -> u<.55 ? (float)(-.1+height*1.65*ease(u/.55)) : Float.NaN;
            case ECLIPSE -> u<.72 ? (float)(height*(-.08+1.75*ease(u/.65))) : Float.NaN;
            default -> Float.NaN;
        };
    }

    double rise(int section,float partial) {
        return -2.35*(1-ease((age(partial)-section*.025)/.55));
    }

    void pose(PoseStack p,float partial) {
        double u=age(partial);
        switch(shape) {
            case TEAR -> {
                // Lift the folded wings clear of the plane before pitching the nose through.
                p.translate(0,4.2*(1-ease((u-.18)/.27)),0);
                double dive=sin(PI*ease((u-.09)/.70));
                p.mulPose(com.mojang.math.Axis.YP.rotation(yaw));
                p.mulPose(com.mojang.math.Axis.XP.rotation((float)(1.02*dive)));
                p.mulPose(com.mojang.math.Axis.YP.rotation(-yaw));
            }
            case ICE -> p.translate(0,-.48*(1-ease((u-.28)/.2)),0);
            case IRIS, SYNAPSE -> {
                float s=(float)(.08+.92*ease((u-.06)/.48));
                p.translate(0,height*.5,0);
                p.scale(s,s,s);
                p.translate(0,-height*.5,0);
            }
            case ANTLERS -> {
                double walk=1.7*(1-ease(u/.58));
                p.translate(-sin(yaw)*walk,0,-cos(yaw)*walk);
            }
            case TIDE -> p.translate(0,rise(0,partial),0);
            case ECLIPSE -> p.translate(0,height*.48*(1-ease(u/.62)),0);
            default -> {}
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent e) {
        if(active.isEmpty() || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var level=Minecraft.getInstance().level;
        for(int i=active.size()-1;i>=0;i--) {
            Manifestation f=active.get(i);
            if(f.mob.level()!=level || !f.mob.isAlive() || f.mob.tickCount-f.start>=f.duration) {
                active.remove(i);
                continue;
            }
            if(f.pending()) continue;
            Vec3 v=f.origin.subtract(e.getCamera().getPosition());
            if(v.lengthSqr()>96*96) continue;
            f.t=f.age(e.getPartialTick());
            f.fade=1-ease((f.t-.82)/.18);
            f.matrix.set(e.getPoseStack().last().pose()).translate((float)v.x,(float)v.y,(float)v.z).rotateY(f.yaw);
            f.draw();
        }
    }

    private void draw() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        // The throat occludes the clouds drawn later. Translucent fragments never write depth.
        RenderSystem.depthMask(shape==Shape.TEAR && fade>.95);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        mesh.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
        try {
            switch(shape) {
                case TEAR -> breach();
                case ICE -> splitIce();
                case IRIS -> husk();
                case SYNAPSE -> nerves();
                case ANTLERS -> snow();
                case BOUNCE -> gel();
                case FANGS -> excavate(false);
                case COIL -> excavate(true);
                case TIDE -> current();
                case ECLIPSE -> descend();
            }
            Tesselator.getInstance().end();
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private void vertex(double x,double y,double z,int color,int a) {
        mesh.vertex(matrix,(float)x,(float)y,(float)z)
            .color(color>>16&255,color>>8&255,color&255,(int)(a*fade)).endVertex();
    }

    // A tapered four-sided crystal with independently shaded facets.
    private void shard(double x,double y,double z,double dx,double dy,double dz,double r,int c,int shade,int a) {
        for(int j=0;j<4;j++) {
            double u=j==0?1:j==2?-1:0,v=j==1?1:j==3?-1:0;
            int tone=j%2==0?c:shade;
            double px=x+u*r,pz=z+v*r,qx=x-v*r,qz=z+u*r;
            vertex(px,y,pz,tone,a); vertex(qx,y,qz,tone,a); vertex(x+dx,y+dy,z+dz,c,a);
            vertex(px,y,pz,shade,a); vertex(qx,y,qz,shade,a); vertex(x-dx*.38,y-dy*.45,z-dz*.38,shade,a);
        }
    }

    private void breach() {
        double span=4.15*ease(t/.2)*(1-ease((t-.8)/.2));
        double width=.04+2.33*ease((t-.09)/.28)*(1-ease((t-.61)/.29));
        for(int s=-1;s<=1;s+=2) {
            double x=-span,z=0,h=.25,last=.25;
            for(int i=1;i<=38;i++) {
                double a=i/19.-1,b=1-a*a;
                double u=span*a,v=s*b*(width+.105*sin(43*i+s))+.12*sin(i*2.2)*b;
                double k=.25+b*(.09*sin(3*i+s)+.16*width);
                double deep=.25+.66*width*b;
                vertex(x,h,z,0x411879,250); vertex(u,k,v,0x2d1768,250); vertex(u,deep,0,0x02031d,255);
                vertex(x,h,z,0x411879,250); vertex(x,last,0,0x02031d,255); vertex(u,deep,0,0x02031d,255);
                double star=(i*.618+t*.35)%1;
                if(i%2==0) shard(u,deep*star*.61+.18,v*(1-star),0,.085,0,.023,0xeeffff,0x9375ff,215);
                for(int j=0;j<2;j++) {
                    double w=j==0?.23:.055;
                    int c=j==0?0x783bff:0x8fffff;
                    int alpha=j==0?118:255;
                    vertex(x,h,z,c,alpha); vertex(u,k,v,c,alpha); vertex(u,k-w,v+s*w,c,alpha);
                    vertex(x,h,z,c,alpha); vertex(x,h-w,z+s*w,c,alpha); vertex(u,k-w,v+s*w,c,alpha);
                }
                if(i%3==1) {
                    double q=(i*.37+t)%1;
                    shard(u,k-q*.68,v+s*q*.86,.19*s,-.42*q,.2*s,.085,0x9affff,0x5826ce,190);
                }
                x=u; z=v; h=k; last=deep;
            }
        }
    }

    private void splitIce() {
        // Adjoining wedges surround the folded torso, then separate on the fist strike.
        for(int i=0;i<13;i++) {
            double a=TAU*i/13,b=a+TAU/13,mid=(a+b)*.5;
            double q=max(0,(t-.397-.047*sin(i*7))/.55),r=1.68+.17*sin(i*13);
            double fall=ease(q*1.44);
            double x=cos(mid)*q*2.7,z=sin(mid)*q*2.7,y=2.9*q-5*q*q;
            double top=(height+.52+.54*sin(i*4.7))*(1-.94*fall);
            double dx=cos(mid)*(.32+fall*3.7),dz=sin(mid)*(.32+fall*3.7);
            double ax=r*cos(a),az=r*sin(a),bx=r*cos(b),bz=r*sin(b);
            int c=i%2==0?0x82ddff:0x479ddb;
            int alpha=(int)(198*(1-ease(q)));
            vertex(x+ax,y,z+az,c,alpha); vertex(x+bx,y,z+bz,0x3375aa,alpha);
            vertex(x+dx,y+top,z+dz,0xdbffff,alpha);
            vertex(x+ax,y,z+az,c,alpha); vertex(x+dx,y+top,z+dz,0xd3ffff,alpha);
            vertex(x+ax*.82,y+top*.65,z+az*.82,0xb7faff,alpha);
            shard(x+ax*.88,y+top*.43,z+az*.88,dx*.43,top*.55,dz*.43,.49*(1-fall*.72),0xb9faff,c,alpha);
            if(t>.21 && q<.5) shard(x+ax,y+.64,z+az,-ax*.45,1.36,-az*.45,.043,0xffffff,0x70faff,230);
        }
        if(t>.43) fragments((t-.43)/.57,0xcffaff,0x4bade6,3.8);
    }

    private void fragments(double u,int c,int shade,double reach) {
        for(int i=0;i<26;i++) {
            double a=i*2.4,q=max(0,u-.055*(i%4)),r=.58+q*reach*(.56+.44*sin(i*34));
            double h=q*(5+i%6-11*q);
            if(h<-.35) continue;
            shard(cos(a)*r,h,sin(a)*r,.18*cos(a+q*14),.24*cos(q*9),.19*sin(a+q*14),
                .09+.03*(i%5),c,shade,235);
        }
    }

    private void excavate(boolean metal) {
        double u=max(0,(t-.085)*1.15);
        fragments(u,metal?0xa59a8a:0x817079,metal?0x52483e:0x422a54,4.3);
        for(int i=0;i<14;i++) {
            double a=i*2.4,r=.43+u*(1+i%4*.57),h=.6*sin(PI*u);
            if(metal) shard(r*cos(a),h,r*sin(a),.23*cos(a),.43,.23*sin(a),.036,0xffefab,0xf35316,240);
            else shard(r*cos(a),h*.36,r*sin(a),0,.35,0,.22,0x693685,0x332648,175);
        }
    }

    private void husk() {
        // Separate lobes of a closed membrane peel away from the growing eyeball.
        for(int i=0;i<11;i++) {
            double a=i*TAU/11,b=(i+1)*TAU/11;
            double q=ease((t-.17-.08*cos(i*8))/.61);
            double r=radius*(.48+q*1.44);
            for(int j=0;j<7;j++) {
                double u=(j/7.-.5)*PI,v=((j+1)/7.-.5)*PI;
                double x=r*cos(u)+q*.47,z=r*cos(v)+q*.47;
                double y=height*.5+r*sin(u)-q*q*3,h=height*.5+r*sin(v)-q*q*3;
                double edge=b-q*.23;
                int c=i%2==0?0xc43d55:0xda7583,alpha=(int)(238*(1-q));
                vertex(x*cos(a),y,x*sin(a),0x820926,alpha);
                vertex(x*cos(edge),y,x*sin(edge),c,alpha);
                vertex(z*cos(a),h,z*sin(a),c,alpha);
                vertex(x*cos(edge),y,x*sin(edge),c,alpha);
                vertex(z*cos(edge),h,z*sin(edge),0xffb3ad,alpha);
                vertex(z*cos(a),h,z*sin(a),c,alpha);
            }
        }
    }

    private void nerves() {
        // Continuous vascular cords coil into the central lobes, tips last.
        for(int i=0;i<12;i++) {
            double a=i*2.4,x=0,y=height*.5,z=0;
            for(int j=1;j<=14;j++) {
                double k=j/14.,q=ease((t-.11-k*.28)/.52);
                double r=radius*(.26+k*1.52)*(1-q);
                double angle=a+k*1.63+t*2;
                double v=height*(.46+k*.59*sin(i*7))+.18*sin(k*5+t*15);
                double u=r*cos(angle),w=r*sin(angle),thick=.12-.083*k;
                int alpha=(int)(232*(1-q));
                for(int side=-1;side<=1;side+=2) {
                    double s=side*thick;
                    vertex(x+s,y,z,0xcd435e,alpha); vertex(u+s,v,w,0xff8992,alpha); vertex(u,v,w+s,0x94102d,alpha);
                    vertex(x+s,y,z,0xcd435e,alpha); vertex(x,y,z+s,0x780f2a,alpha); vertex(u,v,w+s,0x94102d,alpha);
                }
                if(j==14 || j==8) shard(u,v,w,0,.17,0,.115,0xffb5ab,0xa70e39,alpha);
                x=u; y=v; z=w;
            }
        }
    }

    private void snow() {
        for(int i=0;i<62;i++) {
            double q=(i*.618+t)%1,a=i*2.4+t*5,r=radius*(.7+q*1.6);
            shard(r*cos(a),height*(1-q),r*sin(a)-.9,-.29*sin(a),-.18,.29*cos(a),
                .065+.14*(1-t),0xebfaff,0x87a9da,202);
        }
        if(t>.36) fragments((t-.36)/.64,0xf4ffff,0x739dc8,3.4);
    }

    private void gel() {
        for(int i=0;i<29;i++) {
            double a=i*2.4,q=ease((t-.013*(i%9))/.53),r=radius*(1.65-q*1.51);
            double h=.07+sin(PI*q)*(.27+i%5*.24);
            shard(r*cos(a),h,r*sin(a),0,h*.4+.08,0,.52*(1-q),0x6be9ff,0x1175ce,206);
        }
        if(t>.58) fragments((t-.58)/.42,0x73dbff,0x0a4fa5,3.8);
    }

    private void current() {
        for(int i=0;i<48;i++) {
            double a=i*2.4+t*3,q=(i*.381+t)%1,r=radius*(.7+q);
            shard(r*cos(a),height*(q*2-.7),r*sin(a),-.18*sin(a),.53,.18*cos(a),
                .054+.12*q,0xafffff,0x16749d,170);
        }
    }

    private void descend() {
        for(int i=0;i<26;i++) {
            double a=i*2.4,r=radius*(2.9+sin(i*8)*1.3),q=(i*.381+t)%1;
            double y=height*(1.6-q);
            shard(r*cos(a),y,r*sin(a),0,height*.56,0,.022+.075*q,0xa8ffed,0x327d88,132);
        }
    }
}
