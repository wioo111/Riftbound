package dev.riftbound.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.riftbound.*;
import dev.riftbound.combat.*;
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

@Mod.EventBusSubscriber(modid=Riftbound.ID, value=Dist.CLIENT)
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
            if (!r.isAlive() || r.action()!=RayAction.WINDUP) continue;
            Vec3 at=r.lock().subtract(event.getCamera().getPosition());
            var matrix=new Matrix4f(event.getPoseStack().last().pose()).translate((float)at.x,(float)at.y-.26f,(float)at.z);
            Warnings w=new Warnings(matrix);
            w.begin();
            w.color=r.age()>=(r.second()?8:14)?0xff8228:0x56eeff;
            w.sector(1.45,1.72,360);
            w.sector(.04,.24,360);
            w.end();
        }
    }

    @SubscribeEvent
    public static void bearing(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null || mc.options.hideGui) return;
        for (var ray:mc.level.getEntitiesOfClass(RiftRay.class,mc.player.getBoundingBox().inflate(42))) {
            if (!ray.isAlive() || ray.action()!=RayAction.WINDUP) continue;
            var offset=ray.position().subtract(mc.player.position());
            double yaw=Math.toDegrees(Math.atan2(-offset.x,offset.z));
            double diff=net.minecraft.util.Mth.wrapDegrees(yaw-mc.player.getYRot());
            String side=Math.abs(diff)>130?"back":diff>42?"right":diff< -42?"left":"above";
            boolean locked=ray.age()>=(ray.second()?8:14);
            String text=net.minecraft.network.chat.Component.translatable("riftbound.bearing."+side).getString()
                +"  "+(locked?"◆":"◇")+" "+ray.segment();
            var gui=event.getGuiGraphics();
            int x=gui.guiWidth()/2,y=gui.guiHeight()/2-34;
            gui.drawCenteredString(mc.font,text,x,y,locked?0xffffae48:0xff65f6ff);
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
