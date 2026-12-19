package dev.riftbound.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.riftbound.Arrival.Shape;
import dev.riftbound.Riftbound;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import static java.lang.Math.*;

/** Transient, depth-tested light ribbons. One vanilla event per entrance, no particle setting dependency. */
@Mod.EventBusSubscriber(modid=Riftbound.ID, value=Dist.CLIENT)
public final class Manifestation {
    private static final ArrayList<Manifestation> active = new ArrayList<>();
    private static final double TAU=2*PI;
    private final Mob mob;
    private final Shape shape;
    private final int start, duration;
    private final Matrix4f matrix=new Matrix4f();
    private double t, light;

    private Manifestation(Mob mob,Shape shape,int duration) {
        this.mob=mob;
        this.shape=shape;
        this.duration=duration;
        start=mob.tickCount;
    }

    public static void start(Mob mob,Shape shape,int duration) {
        active.add(new Manifestation(mob,shape,duration));
        com.mojang.logging.LogUtils.getLogger().debug("Manifestation {} started",shape);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) active.clear();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (active.isEmpty() || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var level=Minecraft.getInstance().level;
        for (int i=active.size()-1;i>=0;i--) {
            var fx=active.get(i);
            Mob m=fx.mob;
            int age=m.tickCount-fx.start;
            if (m.level()!=level || !m.isAlive() || age>=fx.duration) {
                active.remove(i);
                continue;
            }
            var camera=event.getCamera();
            var pos=m.getPosition(event.getPartialTick()).add(0,m.getBbHeight()*.5,0).subtract(camera.getPosition());
            if (pos.lengthSqr()>96*96) continue;
            float size=min(6f,max(1.55f,max(m.getBbWidth(),m.getBbHeight())*.72f));
            // Keep nearby strokes on screen without shrinking the entire motif inside the model.
            size=(float)min(size,max(size*.64,pos.length()*.32));
            fx.t=(age+event.getPartialTick())/fx.duration;
            fx.light=min(1,min(fx.t*8,(1-fx.t)*5));
            fx.matrix.set(event.getPoseStack().last().pose()).translate((float)pos.x,(float)pos.y,(float)pos.z)
                .rotate(camera.rotation()).scale(size);
            fx.draw();
        }
    }

    private void draw() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Tesselator.getInstance().getBuilder().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        try {
            switch (shape) {
                case TEAR -> tear();
                case IRIS -> iris();
                case SYNAPSE -> nerves();
                case ICE -> crystals();
                case ANTLERS -> antlers();
                case BOUNCE -> bounce();
                case FANGS -> fangs();
                case COIL -> coil();
                case TIDE -> tide();
                case ECLIPSE -> eclipse();
            }
            Tesselator.getInstance().end();
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private void vertex(double x,double y,double z,int rgb,int alpha) {
        Tesselator.getInstance().getBuilder().vertex(matrix,(float)x,(float)y,(float)z)
            .color(rgb>>16&255,rgb>>8&255,rgb&255,(int)(alpha*light)).endVertex();
    }

    // A tapered stroke in the camera plane, with independent depth at each endpoint.
    private void stroke(double x,double y,double z,double u,double v,double w,double a,double b,int c,int alpha) {
        double dx=u-x,dy=v-y,len=sqrt(dx*dx+dy*dy+1e-9);
        dx/=len;
        dy/=len;
        vertex(x-dy*a,y+dx*a,z,c,alpha);
        vertex(x+dy*a,y-dx*a,z,c,alpha);
        vertex(u+dy*b,v-dx*b,w,c,alpha);
        vertex(u-dy*b,v+dx*b,w,c,alpha);
    }

    private void arc(double x,double y,double rx,double ry,double depth,double start,double span,double width,int c) {
        double a=start,px=x+rx*cos(a),py=y+ry*sin(a),pz=depth*sin(a);
        int steps=1+(int)(abs(span)*8);
        for(int i=1;i<=steps;i++) {
            a=start+span*i/steps;
            double u=x+rx*cos(a),v=y+ry*sin(a),w=depth*sin(a);
            // Shared radial edges avoid seams where successive chords turn.
            double prev=a-span/steps;
            vertex(px+width*cos(prev),py+width*sin(prev),pz,c,210);
            vertex(px-width*cos(prev),py-width*sin(prev),pz,c,210);
            vertex(u-width*cos(a),v-width*sin(a),w,c,210);
            vertex(u+width*cos(a),v+width*sin(a),w,c,210);
            px=u; py=v; pz=w;
        }
    }

    private void tear() {
        matrix.rotateZ(.43f);
        double open=sin(PI*t);
        for(int side=-1;side<=1;side+=2) {
            double py=0;
            for(int i=1;i<=24;i++) {
                double x=(i-12)*.2, y=side*open*(1-abs(x)/2.4)*(.94+.16*sin(i*13.7));
                stroke(x-.2,py,-.45,x,y,-.45,.12,.12,0x6822ef,100);
                stroke(x-.2,py,-.4,x,y,-.4,.034,.021,0x79fffc,255);
                vertex(x-.2,py,-.5,0x150831,210);
                vertex(x,y,-.5,0x150831,210);
                vertex(x,0,-.5,0x371275,180);
                vertex(x-.2,0,-.5,0x371275,180);
                if(i%3==0) stroke(x,y,0,x+.6*t,y+side*t,.3,.075,0,0xafffff,230);
                py=y;
            }
        }
    }

    private void iris() {
        double r=1.55-.68*t;
        for(int side=-1;side<=1;side+=2) {
            double h=side*sin(PI*t);
            for(int i=-18;i<18;i++) {
                double x=i*.1,u=x+.1;
                stroke(x,h*(1-x*x/3.24),0,u,h*(1-u*u/3.24),0,.048,.048,0xff5262,240);
            }
        }
        arc(0,0,r,r,0,0,TAU,.028,0xffbb73);
        for(int i=0;i<32;i++) {
            double a=i*TAU/32+t*.7,d=r+(i%4==0?.45:.16);
            stroke(r*cos(a),r*sin(a),0,d*cos(a),d*sin(a),.25,.047,0,0xff374c,240);
        }
    }

    private void nerves() {
        for(int side=-1;side<=1;side+=2) {
            double pulse=.5+.5*sin(4*PI*t+side*PI/2);
            for(int j=-2;j<=2;j++) {
                double x=side*(1+.34*pulse-.09*abs(j)),y=j*.53;
                stroke(0,j*.09,0,x,y,.25,.014,.035,0xff3268,220);
                stroke(x,y,.25,x*1.32,y*.72,.42,.04,.008,0xff9db6,230);
                double r=.08+.14*pulse;
                arc(x,y,r,r,0,0,TAU,.035,0xffb3cb);
            }
        }
    }

    private void crystals() {
        for(int i=-4;i<=4;i++) {
            double x=i*.39,y=(1.3+.5*cos(i*3))*min(1,3*t);
            stroke(x,-.85,0,x*1.2,y-1,-.3,.18,0,0x42caff,205);
            stroke(x,-.85,0,x*1.2,y-1,-.3,.06,0,0xe4ffff,255);
        }
        arc(0,-.72,2*t,.36*t,1.5*t,0,TAU,.035,0xbaffff);
    }

    private void antlers() {
        for(int s=-1;s<=1;s+=2) {
            double h=min(1,2*t);
            stroke(0,-.5,0,1.64*s,h,-.3,.14,.01,0x936bff,240);
            for(int i=1;i<=4;i++) {
                double x=s*.32*i,y=-.5+(h+.5)*i*.195;
                stroke(x,y,0,x+s*.09,y+h*(1.32-.14*i),0,.095,0,0xe7ccff,250);
            }
        }
    }

    private void bounce() {
        for(int i=0;i<3;i++) {
            double k=(t+i/3.)%1;
            arc(0,-.67+.55*sin(PI*k),1.8*k,.36*k,1.5*k,0,TAU,.062*(1-k),0x49cfff);
        }
        for(int i=-5;i<=5;i++) {
            double k=(t+abs(i)*.14)%1;
            arc(i*.37,1.9*sin(PI*k)-.7,.09,.13,0,0,TAU,.045,0x9dffde);
        }
    }

    private void fangs() {
        for(int i=0;i<20;i++) {
            double a=i*TAU/20+t,r=1.5-.43*t;
            stroke(r*cos(a),r*sin(a),0,(r-.54)*cos(a+.22),(r-.54)*sin(a+.22),.35,.17,0,0xdb9dff,235);
        }
        arc(0,0,1.5-.43*t,1.5-.43*t,0,0,TAU,.055,0x812bd6);
    }

    private void coil() {
        for(int i=0;i<12;i++) {
            double a=i*TAU/12+t*2;
            arc(0,0,1.18,1.18,0,a,.39,.072,0xff5030);
            arc(0,0,1.37,1.37,0,-a,.2,.023,0xffde83);
            if(i%3==0) {
                stroke(cos(a),sin(a),0,1.65*cos(a+.24),1.65*sin(a+.24),0,.05,.015,0x7efcff,255);
                stroke(1.65*cos(a+.24),1.65*sin(a+.24),0,2*cos(a),2*sin(a),0,.044,0,0xeaffff,255);
            }
        }
    }

    private void tide() {
        for(int i=0;i<5;i++) {
            double k=(t+i*.2)%1;
            arc(0,2.5*k-1.25,1.5-.5*k,.4,1.35,t*TAU+i,4,.054,i%2==0?0x43eaff:0x928aff);
        }
    }

    private void eclipse() {
        arc(0,.42,1.15,1.15,0,0,TAU,.035,0xc1ffee);
        arc(.65-t,.42,1.12,1.12,0,PI*.48,PI*1.04,.09,0x59ffd1);
        for(int i=0;i<24;i++) {
            double a=i*TAU/24-t*.3,d=1.3+(i%3==0?.68:.25)*sin(PI*t);
            stroke(1.2*cos(a),.42+1.2*sin(a),0,d*cos(a),.42+d*sin(a),0,.053,0,0x93ffe6,235);
        }
    }
}
