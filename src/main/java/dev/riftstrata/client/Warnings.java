package dev.riftstrata.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.riftstrata.*;
import dev.riftstrata.combat.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid=Riftstrata.ID, value=Dist.CLIENT)
public final class Warnings {
    @SubscribeEvent
    public static void impact(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof FroststoneGuardian boss) || !boss.level().isClientSide || !boss.isAlive()) return;
        var action = boss.action();
        if (action==Action.NONE) return;
        int age = boss.age();
        if (action==Action.CHARGE && age!=Action.DASH_START) return;
        for (Strike hit : action.events) {
            if (hit.tick()!=age) continue;
            var forward = Vec3.directionFromRotation(0,boss.aim());
            if (hit.shape()==Strike.Shape.ARC)
                boss.level().addParticle(ParticleTypes.SWEEP_ATTACK,boss.getX()+forward.x*2,boss.getY()+1.4,boss.getZ()+forward.z*2,0,0,0);
            for (int i=0; i<14; i++) {
                double angle = i*Math.PI/7;
                Vec3 at = hit.shape()==Strike.Shape.LINE ? forward.scale(i*.9) :
                    new Vec3(Math.cos(angle),0,Math.sin(angle)).scale(Math.min(5,hit.reach()));
                boss.level().addParticle(ParticleTypes.SNOWFLAKE,boss.getX()+at.x,boss.getY()+.3,boss.getZ()+at.z,0,.15,0);
            }
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level==null || mc.player==null) return;
        for (var boss : mc.level.getEntitiesOfClass(FroststoneGuardian.class,mc.player.getBoundingBox().inflate(40))) {
            if (!boss.isAlive() || boss.action().events.isEmpty()) continue;
            var pos = boss.getPosition(event.getPartialTick()).subtract(event.getCamera().getPosition());
            var matrix = new Matrix4f(event.getPoseStack().last().pose()).translate((float)pos.x,(float)pos.y+.05f,(float)pos.z)
                .rotateY((float)Math.toRadians(-boss.aim()));
            new Warnings(matrix).draw(boss.action(),boss.age()+event.getPartialTick());
        }
    }

    @SubscribeEvent
    public static void lockPoint(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null) return;
        for (var r:mc.level.getEntitiesOfClass(RiftRay.class,mc.player.getBoundingBox().inflate(45))) {
            if (!r.isAlive() || r.action()!=RayAction.WEAVE) continue;
            for (int i=0;i<(r.second()?2:1);i++) {
                var wave=RiftWave.of(r,i);
                int t=wave.local(r.age());
                if (t<0 || t>RiftWave.WARN+RiftWave.RUN) continue;
                Vec3 at=wave.origin().subtract(event.getCamera().getPosition());
                var matrix=new Matrix4f(event.getPoseStack().last().pose()).translate((float)at.x,(float)at.y,(float)at.z)
                    .rotateY((float)Math.atan2(wave.forward().x,wave.forward().z));
                new Warnings(matrix).ripple(r,wave,t,event.getPartialTick());
            }
        }
    }

    // Build the moving front in the same frozen lateral/depth frame as RiftWave.touches.
    private void ripple(RiftRay ray,RiftWave w,int t,float partial) {
        double z=w.depth(ray.age());
        double time=t+partial;
        int danger=w.index()==0?0xff7140:0xff46b6;
        int rim=w.index()==0?0xffe5ac:0xffcafa;
        boolean running=t>=RiftWave.WARN;
        begin();
        for (double x=-6.875;x<7;x+=RiftWave.STEP) {
            double y=w.ground(ray.level(),x,z)-w.origin().y+.06;
            if (!Double.isFinite(y)) continue;
            if(x>w.edge(-1) && x<w.edge(1)) continue;
            double left=-x-.125,right=-x+.125;
            double a=crest(left,time,running),b=crest(right,time,running);
            double curl=running?.21:.08;
            // Near lip, luminous breaking edge and the tapered wake behind it.
            color=w.index()==0?0x9a2646:0x672b99;
            strip(left,right,y,z-.14,y,z-.14,y+a*.53,z-.04,y+b*.53,z-.04,206,180);
            color=danger;
            strip(left,right,y+a*.53,z-.04,y+b*.53,z-.04,y+a,z,y+b,z,184,245);
            color=rim;
            strip(left,right,y+a,z,y+b,z,y+a*.87,z-curl,y+b*.87,z-curl,250,190);
            color=danger;
            strip(left,right,y+a,z,y+b,z,y,z+(running?.64:.16),y,z+(running?.64:.16),175,12);
            if(running) {
                double f=(time*.074+x*5+40)%1;
                double h=y+a+.46*f*(1-f)*4;
                color=rim;
                vertex(left,h,z+.45*f,205);
                vertex(left+.037,h+.06,z+.45*f,220);
                vertex(left+.02,h-.09,z+.36*f,40);
            }
        }
        var tips=RayRenderer.tips.get(ray);
        if (tips!=null && t<RiftWave.WARN) for (int i=0;i<2;i++) {
            if (tips[i]==null) continue;
            var v=tips[i].subtract(w.origin());
            double x=-v.dot(w.axis()), d=v.dot(w.forward());
            double u=net.minecraft.util.Mth.clamp((time-7)/(RiftWave.WARN-8.),0,1);
            double target=i==0? -7+(7+w.edge(-1))*u : 7-(7-w.edge(1))*u;
            double h=w.ground(ray.level(),target,z)-w.origin().y+.1;
            if (!Double.isFinite(h)) continue;
            // Two twisting strands follow the tracked tail tips into the wave.
            for(int strand=0;strand<2;strand++) {
                double px=x,py=v.y,pz=d;
                for(int k=1;k<=18;k++) {
                    double f=k/18., twist=12*f-time*.44+strand*Math.PI;
                    double r=.135*Math.sin(Math.PI*f);
                    double nx=x-(target+x)*f+r*Math.cos(twist);
                    double ny=v.y+(h-v.y)*f*f;
                    double nz=d+(z-d)*f+r*Math.sin(twist);
                    color=strand==0?danger:rim;
                    double width=strand==0?.056:.022;
                    vertex(px-width,py,pz,214); vertex(px+width,py,pz,214); vertex(nx+width,ny,nz,214);
                    vertex(px-width,py,pz,214); vertex(nx-width,ny,nz,214); vertex(nx+width,ny,nz,214);
                    vertex(px,py,pz-width,190); vertex(px,py,pz+width,190); vertex(nx,ny,nz+width,190);
                    vertex(px,py,pz-width,190); vertex(nx,ny,nz-width,190); vertex(nx,ny,nz+width,190);
                    px=nx; py=ny; pz=nz;
                }
            }
        }
        color=0x53ffd6;
        for (int side:new int[]{-1,1}) {
            double x=w.edge(side);
            for (double d=z;d>=-4;d-=.5) {
                double y=w.ground(ray.level(),x,d)-w.origin().y+.065;
                if (Double.isFinite(y)) tile(-x,y,d,.055,.2,205);
            }
        }
        end();
    }

    private static double crest(double x,double time,boolean running) {
        double ripple=.5+.32*Math.sin(2.8*x-time*.44)+.18*Math.cos(5*x+time*.26);
        return running?.41+.55*ripple:.08+.23*ripple+.17*time/RiftWave.WARN;
    }

    private void strip(double x,double u,double y,double z,double v,double w,
                       double a,double b,double c,double d,int base,int top) {
        vertex(x,y,z,base); vertex(u,v,w,base); vertex(u,c,d,top);
        vertex(x,y,z,base); vertex(u,c,d,top); vertex(x,a,b,top);
    }

    private void tile(double x,double y,double z,double a,double b,int opacity) {
        vertex(x-a,y,z-b,opacity); vertex(x+a,y,z-b,opacity); vertex(x+a,y,z+b,opacity);
        vertex(x-a,y,z-b,opacity); vertex(x+a,y,z+b,opacity); vertex(x-a,y,z+b,opacity);
    }

    @SubscribeEvent
    public static void bearing(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null || mc.options.hideGui) return;
        for (var eye:mc.level.getEntitiesOfClass(CthulhuEye.class,mc.player.getBoundingBox().inflate(42))) {
            if (!eye.isAlive() || !eye.clip().equals("windup")) continue;
            Vec3 v=eye.position().subtract(mc.player.position());
            double angle=net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(Math.atan2(-v.x,v.z))-mc.player.getYRot());
            String arrow=Math.abs(angle)>135?"↓":Math.abs(angle)<45?"↑":angle>0?"→":"←";
            var gui=event.getGuiGraphics();
            gui.drawCenteredString(mc.font,arrow+"  "+(eye.locked()?"◆":"◇")+" "+eye.pass(),
                gui.guiWidth()/2,gui.guiHeight()/2-36,eye.locked()?0xffff5e50:0xffd5adff);
        }
        for (var ray:mc.level.getEntitiesOfClass(RiftRay.class,mc.player.getBoundingBox().inflate(42))) {
            if (!ray.isAlive() || ray.action()!=RayAction.WEAVE) continue;
            int i=ray.second() && ray.age()>=RiftWave.DELAY+24?1:0;
            var wave=RiftWave.of(ray,i);
            double x=wave.lateral(mc.player.position());
            boolean safe=x>wave.edge(-1)+.38 && x<wave.edge(1)-.38;
            Vec3 toward=wave.axis().scale(wave.gap()-x);
            double diff=net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(Math.atan2(-toward.x,toward.z))-mc.player.getYRot());
            String cue=safe?"✓":Math.abs(diff)>135?"↓":Math.abs(diff)<45?"↑":diff>0?"→":"←";
            var gui=event.getGuiGraphics();
            gui.drawCenteredString(mc.font,(i==0?"▲  ":"◆  ")+cue,gui.guiWidth()/2,gui.guiHeight()/2+24,
                safe?0xff53ffd6:i==0?0xffff944a:0xffff62bc);
            return;
        }
    }

    private final Matrix4f matrix;
    private final BufferBuilder buf = Tesselator.getInstance().getBuilder();
    private int color;

    private Warnings(Matrix4f matrix) { this.matrix = matrix; }

    private void begin() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buf.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
    }

    private void draw(Action action, float age) {
        begin();
        for (Strike hit : action.events) {
            double until = hit.tick()-age;
            color = until<=5 ? 0xffb34c : 0x45eaff;
            if (action==Action.CHARGE) {
                double length = Math.max(0,Action.DASH_END-Math.max(age,Action.DASH_START-1))*Action.STEP;
                lane(hit.reach(),length+hit.reach());
                break;
            }
            if (until < 0) {
                if (until > -9 && hit.shape()==Strike.Shape.LINE) crystals(-until);
                continue;
            }
            double start = hit.shape()==Strike.Shape.RING ? hit.width() : 0;
            switch (hit.shape()) {
                case ARC -> sector(0,hit.reach(),hit.width());
                case DISK, RING -> sector(start,hit.reach(),360);
                case LINE -> lane(hit.width(),hit.reach());
                default -> {}
            }
            break;
        }
        end();
    }

    private void end() {
        BufferUploader.drawWithShader(buf.end());
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private void vertex(double x, double y, double z, int alpha) {
        buf.vertex(matrix,(float)x,(float)y,(float)z).color(color>>16,(color>>8)&255,color&255,alpha).endVertex();
    }

    private void quad(double x,double z,double u,double v,double a,double b,double c,double d,int alpha) {
        vertex(x,0,z,alpha); vertex(u,0,v,alpha); vertex(a,0,b,alpha);
        vertex(x,0,z,alpha); vertex(a,0,b,alpha); vertex(c,0,d,alpha);
    }

    private void lane(double w,double l) {
        quad(-w,0,w,0,w,l,-w,l,45);
        for (int s : new int[]{-1,1}) quad(s*w,0,s*(w-.1),0,s*(w-.1),l,s*w,l,210);
        quad(-w,l-.1,w,l-.1,w,l,-w,l,210);
    }

    private void sector(double inner,double outer,double degrees) {
        double step = Math.toRadians(degrees)/64;
        for (int i=-32; i<32; i++) {
            double x=Math.sin(i*step), z=Math.cos(i*step), u=Math.sin((i+1)*step), v=Math.cos((i+1)*step);
            quad(x*inner,z*inner,x*outer,z*outer,u*outer,v*outer,u*inner,v*inner,48);
            for (double r : new double[]{inner,outer}) if (r>0)
                quad(x*(r-.1),z*(r-.1),x*r,z*r,u*r,v*r,u*(r-.1),v*(r-.1),220);
        }
    }

    private void crystals(double elapsed) {
        for (int i=1; i<=12; i++) {
            double x = (i%2==0 ? .32 : -.32);
            double height = Math.min(1,elapsed)*Math.min(1,(9-elapsed)/5)*(1.3+i%3*.38);
            for (int j=0; j<5; j++) {
                double a = j*2*Math.PI/5, b = (j+1)*2*Math.PI/5;
                color = j%2==0 ? 0x429acf : 0x85eaff;
                vertex(x+.56*Math.sin(a),0,i+.56*Math.cos(a),225);
                vertex(x+.56*Math.sin(b),0,i+.56*Math.cos(b),225);
                color = 0xf3ffff;
                vertex(x*1.45,height,i+.28,245);
            }
        }
    }
}
